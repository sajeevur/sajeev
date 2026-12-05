package com.sajeev.chess.engine

// Colours
const val WHITE = 0
const val BLACK = 1

// Piece types. A piece code is type | (colour << 3), so white pieces are 1..6 and black 9..14.
const val EMPTY = 0
const val PAWN = 1
const val KNIGHT = 2
const val BISHOP = 3
const val ROOK = 4
const val QUEEN = 5
const val KING = 6

fun pieceOf(color: Int, type: Int): Int = type or (color shl 3)
fun typeOf(piece: Int): Int = piece and 7
fun colorOf(piece: Int): Int = piece shr 3

// Squares: a1 = 0, b1 = 1 ... h8 = 63.
fun fileOf(sq: Int): Int = sq and 7
fun rankOf(sq: Int): Int = sq shr 3
fun square(file: Int, rank: Int): Int = rank * 8 + file
fun squareName(sq: Int): String = "${'a' + fileOf(sq)}${1 + rankOf(sq)}"
fun parseSquare(s: String): Int {
    require(s.length == 2) { "Bad square: $s" }
    val f = s[0] - 'a'
    val r = s[1] - '1'
    require(f in 0..7 && r in 0..7) { "Bad square: $s" }
    return square(f, r)
}

// Moves are packed into an Int: from (6 bits) | to (6) | promotion type (3) | flag (2).
const val FLAG_NONE = 0
const val FLAG_DOUBLE = 1
const val FLAG_EP = 2
const val FLAG_CASTLE = 3

fun makeMove(from: Int, to: Int, promo: Int = 0, flag: Int = FLAG_NONE): Int =
    from or (to shl 6) or (promo shl 12) or (flag shl 15)

fun moveFrom(m: Int): Int = m and 63
fun moveTo(m: Int): Int = (m shr 6) and 63
fun movePromo(m: Int): Int = (m shr 12) and 7
fun moveFlag(m: Int): Int = (m shr 15) and 3

const val NO_MOVE = 0

fun moveToUci(m: Int): String {
    val p = movePromo(m)
    val promo = if (p == 0) "" else "nbrq"[p - KNIGHT].toString()
    return squareName(moveFrom(m)) + squareName(moveTo(m)) + promo
}

const val START_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

/** Precomputed attack tables. */
object Tables {
    val KNIGHT_TARGETS: Array<IntArray> = Array(64) { sq -> jumps(sq, intArrayOf(1, 2, 2, 1, -1, -2, -2, -1), intArrayOf(2, 1, -1, -2, -2, -1, 1, 2)) }
    val KING_TARGETS: Array<IntArray> = Array(64) { sq -> jumps(sq, intArrayOf(1, 1, 1, 0, 0, -1, -1, -1), intArrayOf(1, 0, -1, 1, -1, 1, 0, -1)) }

    /** Rays per square: directions 0..3 are rook-like (N, S, E, W), 4..7 bishop-like (NE, NW, SE, SW). */
    val RAYS: Array<Array<IntArray>> = Array(64) { sq ->
        val df = intArrayOf(0, 0, 1, -1, 1, -1, 1, -1)
        val dr = intArrayOf(1, -1, 0, 0, 1, 1, -1, -1)
        Array(8) { d ->
            val out = ArrayList<Int>()
            var f = fileOf(sq) + df[d]
            var r = rankOf(sq) + dr[d]
            while (f in 0..7 && r in 0..7) {
                out += square(f, r); f += df[d]; r += dr[d]
            }
            out.toIntArray()
        }
    }

    /** Squares attacked by a pawn of [color] standing on a square. */
    val PAWN_ATTACKS: Array<Array<IntArray>> = Array(2) { c ->
        Array(64) { sq ->
            val dir = if (c == WHITE) 1 else -1
            jumps(sq, intArrayOf(-1, 1), intArrayOf(dir, dir))
        }
    }

    val FILE_MASK = LongArray(8) { f -> var m = 0L; for (r in 0..7) m = m or (1L shl square(f, r)); m }
    val ADJ_FILES = LongArray(8) { f ->
        (if (f > 0) FILE_MASK[f - 1] else 0L) or (if (f < 7) FILE_MASK[f + 1] else 0L)
    }

    /** Squares in front of a pawn (same and neighbouring files) that must be free of enemy pawns for it to be passed. */
    val PASSED_MASK: Array<LongArray> = Array(2) { c ->
        LongArray(64) { sq ->
            var m = 0L
            val f = fileOf(sq)
            val r = rankOf(sq)
            for (ff in maxOf(0, f - 1)..minOf(7, f + 1)) {
                val ranks = if (c == WHITE) (r + 1)..7 else 0 until r
                for (rr in ranks) m = m or (1L shl square(ff, rr))
            }
            m
        }
    }

    private fun jumps(sq: Int, df: IntArray, dr: IntArray): IntArray {
        val out = ArrayList<Int>()
        for (i in df.indices) {
            val f = fileOf(sq) + df[i]
            val r = rankOf(sq) + dr[i]
            if (f in 0..7 && r in 0..7) out += square(f, r)
        }
        return out.toIntArray()
    }
}

object Zobrist {
    val PIECE: Array<LongArray>
    val CASTLE: LongArray
    val EP: LongArray
    val SIDE: Long

    init {
        var s = 0x2545F4914F6CDD1DL
        fun next(): Long {
            s = s xor (s shl 13); s = s xor (s ushr 7); s = s xor (s shl 17)
            return s
        }
        PIECE = Array(16) { LongArray(64) { next() } }
        CASTLE = LongArray(16) { next() }
        EP = LongArray(8) { next() }
        SIDE = next()
    }
}
