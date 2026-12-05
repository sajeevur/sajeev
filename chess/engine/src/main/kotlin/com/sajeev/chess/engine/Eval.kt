package com.sajeev.chess.engine

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Material values used for move ordering, pruning and display. */
val PIECE_VALUE = intArrayOf(0, 100, 320, 330, 500, 900, 20000)

/**
 * Piece-square tables (material included), tapered between middlegame (MG) and endgame (EG).
 * Tables are written from White's point of view with rank 8 on the first row.
 */
object Pst {
    private val MAT_MG = intArrayOf(0, 100, 320, 335, 500, 920, 0)
    private val MAT_EG = intArrayOf(0, 125, 300, 320, 530, 960, 0)

    private val PAWN_MG = intArrayOf(
        0, 0, 0, 0, 0, 0, 0, 0,
        45, 50, 50, 50, 50, 50, 50, 45,
        10, 12, 20, 30, 30, 20, 12, 10,
        4, 6, 10, 26, 26, 10, 6, 4,
        0, 0, 6, 22, 22, 2, 0, 0,
        4, -4, -8, 4, 4, -8, -4, 4,
        4, 10, 10, -22, -22, 10, 10, 4,
        0, 0, 0, 0, 0, 0, 0, 0,
    )
    private val PAWN_EG = intArrayOf(
        0, 0, 0, 0, 0, 0, 0, 0,
        90, 90, 85, 80, 80, 85, 90, 90,
        55, 55, 50, 45, 45, 50, 55, 55,
        30, 28, 24, 20, 20, 24, 28, 30,
        14, 12, 10, 8, 8, 10, 12, 14,
        4, 4, 2, 2, 2, 2, 4, 4,
        0, 0, 0, 0, 0, 0, 0, 0,
        0, 0, 0, 0, 0, 0, 0, 0,
    )
    private val KNIGHT_T = intArrayOf(
        -50, -40, -30, -30, -30, -30, -40, -50,
        -40, -20, 0, 2, 2, 0, -20, -40,
        -30, 2, 12, 16, 16, 12, 2, -30,
        -30, 6, 16, 22, 22, 16, 6, -30,
        -30, 2, 16, 22, 22, 16, 2, -30,
        -30, 6, 12, 16, 16, 12, 6, -30,
        -40, -20, 0, 6, 6, 0, -20, -40,
        -50, -36, -30, -30, -30, -30, -36, -50,
    )
    private val BISHOP_T = intArrayOf(
        -20, -10, -10, -10, -10, -10, -10, -20,
        -10, 0, 0, 0, 0, 0, 0, -10,
        -10, 0, 6, 10, 10, 6, 0, -10,
        -10, 6, 6, 12, 12, 6, 6, -10,
        -10, 0, 12, 12, 12, 12, 0, -10,
        -10, 12, 10, 10, 10, 10, 12, -10,
        -10, 8, 0, 4, 4, 0, 8, -10,
        -20, -10, -12, -10, -10, -12, -10, -20,
    )
    private val ROOK_MG = intArrayOf(
        2, 4, 4, 6, 6, 4, 4, 2,
        12, 16, 16, 16, 16, 16, 16, 12,
        -4, 0, 0, 0, 0, 0, 0, -4,
        -4, 0, 0, 0, 0, 0, 0, -4,
        -4, 0, 0, 0, 0, 0, 0, -4,
        -4, 0, 0, 0, 0, 0, 0, -4,
        -6, 0, 0, 0, 0, 0, 0, -6,
        -2, 0, 4, 8, 8, 6, 0, -2,
    )
    private val ROOK_EG = intArrayOf(
        6, 6, 6, 6, 6, 6, 6, 6,
        10, 10, 10, 10, 10, 10, 10, 10,
        2, 2, 2, 2, 2, 2, 2, 2,
        0, 0, 0, 0, 0, 0, 0, 0,
        0, 0, 0, 0, 0, 0, 0, 0,
        0, 0, 0, 0, 0, 0, 0, 0,
        0, 0, 0, 0, 0, 0, 0, 0,
        0, 0, 0, 0, 0, 0, 0, 0,
    )
    private val QUEEN_T = intArrayOf(
        -20, -10, -10, -5, -5, -10, -10, -20,
        -10, 0, 0, 0, 0, 0, 0, -10,
        -10, 0, 5, 5, 5, 5, 0, -10,
        -5, 0, 5, 6, 6, 5, 0, -5,
        -2, 0, 5, 6, 6, 5, 0, -5,
        -10, 4, 5, 5, 5, 5, 0, -10,
        -10, 0, 4, 2, 2, 0, 0, -10,
        -20, -10, -10, -2, -5, -10, -10, -20,
    )
    private val KING_MG = intArrayOf(
        -30, -40, -40, -50, -50, -40, -40, -30,
        -30, -40, -40, -50, -50, -40, -40, -30,
        -30, -40, -40, -50, -50, -40, -40, -30,
        -30, -40, -40, -50, -50, -40, -40, -30,
        -20, -30, -30, -40, -40, -30, -30, -20,
        -10, -20, -20, -24, -24, -20, -20, -10,
        14, 14, -6, -12, -12, -6, 14, 14,
        18, 32, 12, -8, 0, 4, 34, 20,
    )
    private val KING_EG = intArrayOf(
        -50, -36, -28, -20, -20, -28, -36, -50,
        -30, -16, -6, 2, 2, -6, -16, -30,
        -26, -6, 18, 26, 26, 18, -6, -26,
        -26, -6, 26, 36, 36, 26, -6, -26,
        -26, -6, 26, 36, 36, 26, -6, -26,
        -26, -8, 16, 24, 24, 16, -8, -26,
        -30, -24, -2, 0, 0, -2, -24, -30,
        -50, -34, -28, -26, -26, -28, -34, -50,
    )

    /** MG[piece][square] including material, indexed by piece code. */
    val MG: Array<IntArray> = Array(16) { IntArray(64) }
    val EG: Array<IntArray> = Array(16) { IntArray(64) }

    init {
        val mgT = arrayOf(null, PAWN_MG, KNIGHT_T, BISHOP_T, ROOK_MG, QUEEN_T, KING_MG)
        val egT = arrayOf(null, PAWN_EG, KNIGHT_T, BISHOP_T, ROOK_EG, QUEEN_T, KING_EG)
        for (type in PAWN..KING) {
            for (sq in 0..63) {
                val f = fileOf(sq)
                val r = rankOf(sq)
                val whiteIdx = (7 - r) * 8 + f   // table row 0 is rank 8
                val blackIdx = r * 8 + f         // mirrored for black
                MG[pieceOf(WHITE, type)][sq] = MAT_MG[type] + mgT[type]!![whiteIdx]
                EG[pieceOf(WHITE, type)][sq] = MAT_EG[type] + egT[type]!![whiteIdx]
                MG[pieceOf(BLACK, type)][sq] = MAT_MG[type] + mgT[type]!![blackIdx]
                EG[pieceOf(BLACK, type)][sq] = MAT_EG[type] + egT[type]!![blackIdx]
            }
        }
    }
}

object Eval {
    private val PASSED_MG = intArrayOf(0, 4, 8, 14, 24, 40, 64, 0)
    private val PASSED_EG = intArrayOf(0, 10, 18, 32, 56, 92, 140, 0)

    /** Static evaluation in centipawns from the side to move's point of view. */
    fun evaluate(pos: Position): Int {
        val b = pos.board
        var mgW = pos.mg[WHITE]
        var mgB = pos.mg[BLACK]
        var egW = pos.eg[WHITE]
        var egB = pos.eg[BLACK]

        var wp = 0L
        var bp = 0L
        for (sq in 0..63) {
            val p = b[sq]
            if (p == pieceOf(WHITE, PAWN)) wp = wp or (1L shl sq)
            else if (p == pieceOf(BLACK, PAWN)) bp = bp or (1L shl sq)
        }

        val wk = pos.kingSq[WHITE]
        val bk = pos.kingSq[BLACK]

        // Pawn structure
        var bits = wp
        while (bits != 0L) {
            val sq = java.lang.Long.numberOfTrailingZeros(bits); bits = bits and (bits - 1)
            val f = fileOf(sq)
            if (java.lang.Long.bitCount(wp and Tables.FILE_MASK[f]) > 1) { mgW -= 10; egW -= 18 }
            if ((wp and Tables.ADJ_FILES[f]) == 0L) { mgW -= 12; egW -= 16 }
            if ((bp and Tables.PASSED_MASK[WHITE][sq]) == 0L) {
                val rr = rankOf(sq)
                mgW += PASSED_MG[rr]; egW += PASSED_EG[rr]
                val promo = square(f, 7)
                egW += (dist(bk, promo) - dist(wk, promo)) * 4 * rr / 2
            }
        }
        bits = bp
        while (bits != 0L) {
            val sq = java.lang.Long.numberOfTrailingZeros(bits); bits = bits and (bits - 1)
            val f = fileOf(sq)
            if (java.lang.Long.bitCount(bp and Tables.FILE_MASK[f]) > 1) { mgB -= 10; egB -= 18 }
            if ((bp and Tables.ADJ_FILES[f]) == 0L) { mgB -= 12; egB -= 16 }
            if ((wp and Tables.PASSED_MASK[BLACK][sq]) == 0L) {
                val rr = 7 - rankOf(sq)
                mgB += PASSED_MG[rr]; egB += PASSED_EG[rr]
                val promo = square(f, 0)
                egB += (dist(wk, promo) - dist(bk, promo)) * 4 * rr / 2
            }
        }

        // Pieces: mobility, rooks on open files, bishop pair
        var wBishops = 0
        var bBishops = 0
        for (sq in 0..63) {
            val p = b[sq]
            if (p == EMPTY) continue
            val c = colorOf(p)
            val type = typeOf(p)
            if (type == PAWN || type == KING) continue
            var mgS = 0
            var egS = 0
            when (type) {
                KNIGHT -> {
                    var cnt = 0
                    for (t in Tables.KNIGHT_TARGETS[sq]) { val q = b[t]; if (q == EMPTY || colorOf(q) != c) cnt++ }
                    mgS += (cnt - 4) * 4; egS += (cnt - 4) * 4
                }
                BISHOP -> {
                    if (c == WHITE) wBishops++ else bBishops++
                    val cnt = slideCount(b, sq, 4, 7, c)
                    mgS += (cnt - 6) * 5; egS += (cnt - 6) * 5
                }
                ROOK -> {
                    val cnt = slideCount(b, sq, 0, 3, c)
                    mgS += (cnt - 7) * 2; egS += (cnt - 7) * 4
                    val f = fileOf(sq)
                    val own = if (c == WHITE) wp else bp
                    val opp = if (c == WHITE) bp else wp
                    if ((own and Tables.FILE_MASK[f]) == 0L) {
                        if ((opp and Tables.FILE_MASK[f]) == 0L) { mgS += 24; egS += 10 } else { mgS += 11; egS += 5 }
                    }
                }
                QUEEN -> {
                    val cnt = slideCount(b, sq, 0, 7, c)
                    mgS += (cnt - 13); egS += (cnt - 13) * 2
                }
            }
            if (c == WHITE) { mgW += mgS; egW += egS } else { mgB += mgS; egB += egS }
        }
        if (wBishops >= 2) { mgW += 28; egW += 48 }
        if (bBishops >= 2) { mgB += 28; egB += 48 }

        // King shelter (middlegame)
        mgW += kingShelter(wk, WHITE, wp, bp)
        mgB += kingShelter(bk, BLACK, bp, wp)

        // Tempo
        if (pos.side == WHITE) mgW += 12 else mgB += 12

        val phase = min(24, pos.phase)
        var score = ((mgW - mgB) * phase + (egW - egB) * (24 - phase)) / 24

        // Mop-up: drive a lone king to the edge when we have mating material.
        score += mopUp(pos, wk, bk)

        // Without pawns, a small material edge cannot win.
        score = scaleDrawish(pos, score)

        return if (pos.side == WHITE) score else -score
    }

    private fun slideCount(b: IntArray, sq: Int, d0: Int, d1: Int, c: Int): Int {
        var cnt = 0
        val rays = Tables.RAYS[sq]
        for (d in d0..d1) {
            for (t in rays[d]) {
                val q = b[t]
                if (q == EMPTY) cnt++
                else { if (colorOf(q) != c) cnt++; break }
            }
        }
        return cnt
    }

    private fun kingShelter(k: Int, c: Int, own: Long, opp: Long): Int {
        val rel = if (c == WHITE) rankOf(k) else 7 - rankOf(k)
        if (rel > 1) return -12
        var s = 0
        val f = fileOf(k)
        for (ff in max(0, f - 1)..min(7, f + 1)) {
            val r1 = if (c == WHITE) rankOf(k) + 1 else rankOf(k) - 1
            val r2 = if (c == WHITE) rankOf(k) + 2 else rankOf(k) - 2
            when {
                r1 in 0..7 && (own and (1L shl square(ff, r1))) != 0L -> s += 12
                r2 in 0..7 && (own and (1L shl square(ff, r2))) != 0L -> s += 6
                (own and Tables.FILE_MASK[ff]) == 0L -> s -= if ((opp and Tables.FILE_MASK[ff]) == 0L) 22 else 14
                else -> s -= 4
            }
        }
        return s
    }

    private fun mopUp(pos: Position, wk: Int, bk: Int): Int {
        val c = pos.count
        fun loneKing(color: Int): Boolean =
            c[pieceOf(color, PAWN)] + c[pieceOf(color, KNIGHT)] + c[pieceOf(color, BISHOP)] + c[pieceOf(color, ROOK)] + c[pieceOf(color, QUEEN)] == 0
        fun mating(color: Int): Boolean =
            c[pieceOf(color, QUEEN)] > 0 || c[pieceOf(color, ROOK)] > 0 ||
                c[pieceOf(color, BISHOP)] >= 2 || (c[pieceOf(color, BISHOP)] >= 1 && c[pieceOf(color, KNIGHT)] >= 1)
        if (loneKing(BLACK) && mating(WHITE)) return 10 * centerDist(bk) + 4 * (14 - manhattan(wk, bk)) + 200
        if (loneKing(WHITE) && mating(BLACK)) return -(10 * centerDist(wk) + 4 * (14 - manhattan(wk, bk)) + 200)
        return 0
    }

    private fun scaleDrawish(pos: Position, score: Int): Int {
        val c = pos.count
        val strong = if (score > 0) WHITE else BLACK
        if (c[pieceOf(strong, PAWN)] > 0) return score
        val heavy = c[pieceOf(strong, ROOK)] + c[pieceOf(strong, QUEEN)]
        val minors = c[pieceOf(strong, KNIGHT)] + c[pieceOf(strong, BISHOP)]
        if (heavy == 0 && minors <= 1) return score / 16
        if (heavy == 0 && minors == 2 && c[pieceOf(strong, KNIGHT)] == 2) return score / 16
        return score
    }

    private fun dist(a: Int, b: Int): Int = max(abs(fileOf(a) - fileOf(b)), abs(rankOf(a) - rankOf(b)))
    private fun manhattan(a: Int, b: Int): Int = abs(fileOf(a) - fileOf(b)) + abs(rankOf(a) - rankOf(b))
    private fun centerDist(sq: Int): Int {
        val f = fileOf(sq); val r = rankOf(sq)
        return max(3 - f, f - 4) + max(3 - r, r - 4)
    }
}
