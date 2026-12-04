package com.sajeev.chess.engine

import kotlin.math.max

enum class MoveQuality(val label: String) {
    BOOK("Book"),
    BEST("Best move"),
    GOOD("Good"),
    INACCURACY("Inaccuracy"),
    MISTAKE("Mistake"),
    BLUNDER("Blunder"),
}

class MoveAnalysis(
    val ply: Int,
    val san: String,
    val color: Int,
    /** Evaluation after this move, White's point of view (centipawns, mates clamped to ±2000). */
    val evalAfterWhite: Int,
    /** Evaluation before this move, White's point of view. */
    val evalBeforeWhite: Int,
    val bestSan: String?,
    val loss: Int,
    val quality: MoveQuality,
)

/** Reviews a finished game: evaluates every position and grades each move by how much it lost. */
class Analyzer(ttBits: Int = 19) {
    private val search = Search(ttBits)
    @Volatile private var cancelled = false

    fun cancel() { cancelled = true; search.stop() }

    fun analyze(
        startFen: String,
        uciMoves: List<String>,
        msPerPosition: Long,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): List<MoveAnalysis>? {
        cancelled = false
        val game = Game(startFen)
        val moves = ArrayList<Int>()
        for (u in uciMoves) { val m = game.findUci(u) ?: break; moves += m; game.play(m) }
        val n = moves.size
        val total = n + 1

        // evals[i]: score of the position before move i, from the side to move's point of view.
        val evals = IntArray(n + 1)
        val bests = IntArray(n + 1)
        val walker = Game(startFen)
        for (i in 0..n) {
            if (cancelled) return null
            val pos = walker.position
            if (pos.legalMoves().isEmpty()) {
                evals[i] = if (pos.inCheck()) -MATE else 0
                bests[i] = NO_MOVE
            } else if (pos.insufficientMaterial() || pos.repetitionCount() >= 2 || pos.halfmove >= 100) {
                evals[i] = 0
                bests[i] = NO_MOVE
            } else {
                val r = search.think(pos, msPerPosition)
                if (cancelled) return null
                evals[i] = r.score
                bests[i] = r.move
            }
            onProgress(i + 1, total)
            if (i < n) walker.play(moves[i])
        }

        val out = ArrayList<MoveAnalysis>(n)
        val replay = Game(startFen)
        val bookLen = if (startFen == START_FEN) bookDepth(uciMoves) else 0
        for (i in 0 until n) {
            val color = replay.sideToMove
            val bestSan = bests[i].takeIf { it != NO_MOVE }?.let { Game.san(replay.position, it) }
            val rec = replay.play(moves[i])
            val before = clamp(evals[i])
            val after = clamp(-evals[i + 1])          // from the mover's point of view
            val loss = if (moves[i] == bests[i]) 0 else max(0, before - after)
            val quality = when {
                i < bookLen -> MoveQuality.BOOK
                moves[i] == bests[i] || loss <= 15 -> MoveQuality.BEST
                loss <= 50 -> MoveQuality.GOOD
                loss <= 110 -> MoveQuality.INACCURACY
                loss <= 250 -> MoveQuality.MISTAKE
                else -> MoveQuality.BLUNDER
            }
            val sign = if (color == WHITE) 1 else -1
            out += MoveAnalysis(
                ply = i, san = rec.san, color = color,
                evalAfterWhite = after * sign, evalBeforeWhite = before * sign,
                bestSan = if (moves[i] == bests[i]) null else bestSan,
                loss = loss, quality = quality,
            )
        }
        return out
    }

    private fun bookDepth(uci: List<String>): Int {
        var best = 0
        for (line in Book.LINES) {
            var k = 0
            while (k < line.size && k < uci.size && line[k] == uci[k]) k++
            best = max(best, k)
        }
        return best
    }

    companion object {
        fun clamp(s: Int): Int = when {
            s >= MATE_BOUND -> 2000
            s <= -MATE_BOUND -> -2000
            else -> s.coerceIn(-2000, 2000)
        }

        /** Rough accuracy percentage (0..100) from average centipawn loss. */
        fun accuracy(analysis: List<MoveAnalysis>, color: Int): Int {
            val mine = analysis.filter { it.color == color }
            if (mine.isEmpty()) return 100
            val avg = mine.sumOf { minOf(it.loss, 600) }.toDouble() / mine.size
            return (100.0 * Math.exp(-avg / 160.0)).toInt().coerceIn(0, 100)
        }
    }
}
