package com.sajeev.chess.engine

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

const val INF = 32000
const val MATE = 31000
const val MATE_BOUND = MATE - 512

fun isMateScore(s: Int): Boolean = abs(s) >= MATE_BOUND

/** Moves until mate (positive: side to move mates), or null if not a mate score. */
fun mateIn(s: Int): Int? = if (!isMateScore(s)) null else if (s > 0) (MATE - s + 1) / 2 else -((MATE + s + 1) / 2)

class SearchResult(
    val move: Int,
    /** Score from the searching side's point of view. */
    val score: Int,
    val depth: Int,
    val pv: IntArray,
    val nodes: Long,
)

/**
 * Alpha-beta (PVS) search with iterative deepening, transposition table, quiescence search,
 * null-move pruning, late-move reductions, killer and history move ordering.
 * One instance is used by one thread at a time; [stop] may be called from any thread.
 */
class Search(ttBits: Int = 20) {
    private val ttSize = 1 shl ttBits
    private val ttMask = (ttSize - 1).toLong()
    private val ttKeys = LongArray(ttSize)
    private val ttData = LongArray(ttSize)

    @Volatile private var stopFlag = false
    private var deadline = Long.MAX_VALUE
    private var nodes = 0L
    private var useQuiescence = true

    private val killers = Array(MAX_PLY + 2) { IntArray(2) }
    private val history = Array(16) { IntArray(64) }
    private val moveBuf = Array(MAX_PLY + 2) { IntArray(256) }
    private val scoreBuf = Array(MAX_PLY + 2) { IntArray(256) }
    private val pvTable = Array(MAX_PLY + 2) { IntArray(MAX_PLY + 2) }
    private val pvLen = IntArray(MAX_PLY + 2)

    private var rootBest = NO_MOVE
    private var rootBestScore = -INF
    private lateinit var pos: Position

    fun stop() { stopFlag = true }

    fun clear() {
        ttKeys.fill(0); ttData.fill(0)
        for (h in history) h.fill(0)
    }

    /**
     * Searches [position] (left unchanged) for up to [timeMs] milliseconds or [maxDepth] plies.
     * [onIteration] is called after each finished depth.
     */
    fun think(
        position: Position,
        timeMs: Long,
        maxDepth: Int = 64,
        quiescence: Boolean = true,
        onIteration: ((SearchResult) -> Unit)? = null,
    ): SearchResult {
        pos = position.copy()
        stopFlag = false
        nodes = 0
        useQuiescence = quiescence
        val start = System.currentTimeMillis()
        deadline = if (timeMs <= 0) Long.MAX_VALUE else start + timeMs
        for (k in killers) k.fill(0)
        for (h in history) for (i in h.indices) h[i] = h[i] / 4

        val legal = pos.legalMoves()
        if (legal.isEmpty()) {
            return SearchResult(NO_MOVE, if (pos.inCheck()) -MATE else 0, 0, IntArray(0), 0)
        }

        var best = SearchResult(legal[0], 0, 0, intArrayOf(legal[0]), 0)
        var prevScore = 0
        val limit = min(maxDepth, MAX_PLY - 4)
        for (depth in 1..limit) {
            rootBest = NO_MOVE
            rootBestScore = -INF
            var score: Int
            var delta = 30
            var alpha = -INF
            var beta = INF
            if (depth >= 5) { alpha = max(-INF, prevScore - delta); beta = min(INF, prevScore + delta) }
            while (true) {
                score = pvs(depth, alpha, beta, 0, true)
                if (stopFlag) break
                if (score <= alpha) { alpha = max(-INF, alpha - delta); delta *= 2 }
                else if (score >= beta) { beta = min(INF, beta + delta); delta *= 2 }
                else break
            }
            if (stopFlag) {
                // Use a move from the unfinished iteration only if it was fully searched and is better.
                if (rootBest != NO_MOVE && rootBestScore > best.score && depth > 1) {
                    best = SearchResult(rootBest, rootBestScore, best.depth, intArrayOf(rootBest), nodes)
                }
                break
            }
            prevScore = score
            val pv = pvTable[0].copyOf(pvLen[0])
            val move = if (pv.isNotEmpty()) pv[0] else rootBest
            if (move != NO_MOVE) best = SearchResult(move, score, depth, pv, nodes)
            onIteration?.invoke(best)

            val elapsed = System.currentTimeMillis() - start
            if (timeMs > 0 && elapsed > timeMs * 0.5) break
            if (legal.size == 1 && depth >= 4) break
            val mate = mateIn(score)
            if (mate != null && depth >= abs(mate) * 2 + 2) break
        }
        return SearchResult(best.move, best.score, best.depth, best.pv, nodes)
    }

    /** Scores one root move at a fixed depth (full window). Used by the weaker levels. */
    fun scoreMoveFixedDepth(position: Position, move: Int, depth: Int, quiescence: Boolean): Int {
        pos = position.copy()
        stopFlag = false
        deadline = Long.MAX_VALUE
        useQuiescence = quiescence
        if (!pos.make(move)) return -INF
        val s = -pvs(depth - 1, -INF, INF, 1, true)
        pos.unmake(move)
        return s
    }

    private fun checkTime() {
        if (System.currentTimeMillis() >= deadline) stopFlag = true
    }

    private fun pvs(depth0: Int, alpha0: Int, beta0: Int, ply: Int, nullOk: Boolean): Int {
        var alpha = alpha0
        var beta = beta0
        var depth = depth0
        pvLen[ply] = ply
        if ((++nodes and 2047L) == 0L) checkTime()
        if (stopFlag) return 0
        val pvNode = beta - alpha > 1

        if (ply > 0) {
            if (pos.halfmove >= 100 || pos.isRepetition() || pos.insufficientMaterial()) return 0
            alpha = max(alpha, -MATE + ply)
            beta = min(beta, MATE - ply - 1)
            if (alpha >= beta) return alpha
        }
        if (ply >= MAX_PLY - 2) return Eval.evaluate(pos)

        val inCheck = pos.inCheck()
        if (inCheck) depth++
        if (depth <= 0) return qsearch(alpha, beta, ply)

        // Transposition table
        val key = pos.hash
        val idx = (key and ttMask).toInt()
        var ttMove = NO_MOVE
        if (ttKeys[idx] == key) {
            val d = ttData[idx]
            ttMove = (d and 0x3FFFF).toInt()
            val ttDepth = ((d shr 18) and 0x7F).toInt()
            val ttFlag = ((d shr 25) and 3).toInt()
            val ttScore = scoreFromTt(((d shr 27) and 0xFFFF).toInt() - 32768, ply)
            if (!pvNode && ttDepth >= depth && ply > 0) {
                when (ttFlag) {
                    TT_EXACT -> return ttScore
                    TT_LOWER -> if (ttScore >= beta) return ttScore
                    TT_UPPER -> if (ttScore <= alpha) return ttScore
                }
            }
        }

        val staticEval = if (inCheck) -INF else Eval.evaluate(pos)

        if (!pvNode && !inCheck && ply > 0) {
            // Reverse futility pruning
            if (depth <= 4 && staticEval - 100 * depth >= beta && !isMateScore(beta)) return staticEval
            // Null-move pruning
            if (nullOk && depth >= 3 && staticEval >= beta && pos.hasNonPawnMaterial(pos.side)) {
                val r = 2 + depth / 4 + min(2, (staticEval - beta) / 200)
                pos.makeNull()
                val s = -pvs(depth - 1 - r, -beta, -beta + 1, ply + 1, false)
                pos.unmakeNull()
                if (stopFlag) return 0
                if (s >= beta) return if (isMateScore(s)) beta else s
            }
        }

        val moves = moveBuf[ply]
        val scores = scoreBuf[ply]
        val n = pos.generate(moves)
        scoreMoves(moves, scores, n, ttMove, ply)

        var best = -INF
        var bestMove = NO_MOVE
        var legal = 0
        var flag = TT_UPPER
        for (i in 0 until n) {
            pickNext(moves, scores, i, n)
            val m = moves[i]
            val to = moveTo(m)
            val isCapture = pos.board[to] != EMPTY || moveFlag(m) == FLAG_EP
            val quiet = !isCapture && movePromo(m) == 0
            if (!pos.make(m)) continue
            legal++
            val givesCheck = pos.inCheck()

            if (!pvNode && !inCheck && quiet && !givesCheck && legal > 1 && !isMateScore(alpha)) {
                // Futility pruning
                if (depth <= 2 && staticEval + 90 + 120 * depth <= alpha) { pos.unmake(m); continue }
                // Late move pruning
                if (depth <= 3 && legal > 5 + depth * depth * 2) { pos.unmake(m); continue }
            }

            var s: Int
            if (legal == 1) {
                s = -pvs(depth - 1, -beta, -alpha, ply + 1, true)
            } else {
                var r = 0
                if (depth >= 3 && quiet && !inCheck && !givesCheck && legal > 3) {
                    r = LMR[min(depth, 63)][min(legal, 63)]
                    if (pvNode) r--
                    if (m == killers[ply][0] || m == killers[ply][1]) r--
                    r = r.coerceIn(0, depth - 2)
                }
                s = -pvs(depth - 1 - r, -alpha - 1, -alpha, ply + 1, true)
                if (s > alpha && r > 0) s = -pvs(depth - 1, -alpha - 1, -alpha, ply + 1, true)
                if (s > alpha && s < beta) s = -pvs(depth - 1, -beta, -alpha, ply + 1, true)
            }
            pos.unmake(m)
            if (stopFlag) return 0

            if (s > best) {
                best = s
                bestMove = m
                if (s > alpha) {
                    alpha = s
                    flag = TT_EXACT
                    pvTable[ply][ply] = m
                    for (k in ply + 1 until pvLen[ply + 1]) pvTable[ply][k] = pvTable[ply + 1][k]
                    pvLen[ply] = pvLen[ply + 1]
                    if (ply == 0) { rootBest = m; rootBestScore = s }
                    if (s >= beta) {
                        flag = TT_LOWER
                        if (quiet) {
                            if (killers[ply][0] != m) { killers[ply][1] = killers[ply][0]; killers[ply][0] = m }
                            val h = history[pos.board[moveFrom(m)]]
                            h[to] = min(h[to] + depth * depth, 1_000_000)
                        }
                        break
                    }
                }
            }
        }

        if (legal == 0) return if (inCheck) -MATE + ply else 0

        ttKeys[idx] = key
        ttData[idx] = (bestMove.toLong() and 0x3FFFF) or
            (min(depth, 127).toLong() shl 18) or
            (flag.toLong() shl 25) or
            ((scoreToTt(best, ply) + 32768).toLong() shl 27)
        return best
    }

    private fun qsearch(alpha0: Int, beta: Int, ply: Int): Int {
        if ((++nodes and 2047L) == 0L) checkTime()
        if (stopFlag) return 0
        pvLen[ply] = ply
        if (!useQuiescence || ply >= MAX_PLY - 2) return Eval.evaluate(pos)
        if (pos.insufficientMaterial()) return 0

        var alpha = alpha0
        val inCheck = pos.inCheck()
        var best: Int
        val stand: Int
        if (!inCheck) {
            stand = Eval.evaluate(pos)
            if (stand >= beta) return stand
            if (stand > alpha) alpha = stand
            best = stand
        } else {
            stand = -INF
            best = -MATE + ply
        }

        val moves = moveBuf[ply]
        val scores = scoreBuf[ply]
        val n = pos.generate(moves, capturesOnly = !inCheck)
        scoreMoves(moves, scores, n, NO_MOVE, ply)
        var legal = 0
        val them = 1 - pos.side
        for (i in 0 until n) {
            pickNext(moves, scores, i, n)
            val m = moves[i]
            val to = moveTo(m)
            if (!inCheck) {
                val victim = if (moveFlag(m) == FLAG_EP) PAWN else typeOf(pos.board[to])
                val attacker = typeOf(pos.board[moveFrom(m)])
                if (movePromo(m) == 0) {
                    // Delta pruning
                    if (stand + PIECE_VALUE[victim] + 200 < alpha) continue
                    // Skip clearly losing captures (cheap SEE approximation)
                    if (PIECE_VALUE[attacker] > PIECE_VALUE[victim] + 50 && pos.isAttacked(to, them)) continue
                }
            }
            if (!pos.make(m)) continue
            legal++
            val s = -qsearch(-beta, -alpha, ply + 1)
            pos.unmake(m)
            if (stopFlag) return 0
            if (s > best) {
                best = s
                if (s > alpha) {
                    alpha = s
                    if (s >= beta) break
                }
            }
        }
        if (inCheck && legal == 0) return -MATE + ply
        return best
    }

    private fun scoreMoves(moves: IntArray, scores: IntArray, n: Int, ttMove: Int, ply: Int) {
        val b = pos.board
        val k0 = killers[ply][0]
        val k1 = killers[ply][1]
        for (i in 0 until n) {
            val m = moves[i]
            val to = moveTo(m)
            val victim = if (moveFlag(m) == FLAG_EP) PAWN else typeOf(b[to])
            scores[i] = when {
                m == ttMove -> 10_000_000
                victim != EMPTY -> 5_000_000 + victim * 100 - typeOf(b[moveFrom(m)]) + (if (movePromo(m) == QUEEN) 1000 else 0)
                movePromo(m) == QUEEN -> 4_900_000
                m == k0 -> 4_000_000
                m == k1 -> 3_900_000
                movePromo(m) != 0 -> -1_000_000
                else -> history[b[moveFrom(m)]][to]
            }
        }
    }

    private fun pickNext(moves: IntArray, scores: IntArray, i: Int, n: Int) {
        var bi = i
        var bs = scores[i]
        for (j in i + 1 until n) if (scores[j] > bs) { bs = scores[j]; bi = j }
        if (bi != i) {
            val tm = moves[i]; moves[i] = moves[bi]; moves[bi] = tm
            val ts = scores[i]; scores[i] = scores[bi]; scores[bi] = ts
        }
    }

    private fun scoreToTt(s: Int, ply: Int): Int = when {
        s >= MATE_BOUND -> s + ply
        s <= -MATE_BOUND -> s - ply
        else -> s
    }

    private fun scoreFromTt(s: Int, ply: Int): Int = when {
        s >= MATE_BOUND -> s - ply
        s <= -MATE_BOUND -> s + ply
        else -> s
    }

    companion object {
        const val MAX_PLY = 96
        private const val TT_EXACT = 0
        private const val TT_LOWER = 1
        private const val TT_UPPER = 2
        private val LMR: Array<IntArray> = Array(64) { d ->
            IntArray(64) { m -> if (d == 0 || m == 0) 0 else (0.75 + ln(d.toDouble()) * ln(m.toDouble()) / 2.25).toInt() }
        }
    }
}
