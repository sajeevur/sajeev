package com.sajeev.chess.engine

/**
 * A chess position with make/unmake, legal move generation and incremental
 * material / piece-square scores.
 */
class Position private constructor() {
    val board = IntArray(64)
    var side = WHITE
        private set
    /** Castling rights: 1 = white king-side, 2 = white queen-side, 4 = black king-side, 8 = black queen-side. */
    var castle = 0
        private set
    /** En-passant target square, or -1. Only set when an enemy pawn could actually capture. */
    var ep = -1
        private set
    var halfmove = 0
        private set
    var fullmove = 1
        private set
    var hash = 0L
        private set
    val kingSq = IntArray(2)

    /** Incremental piece-square + material scores, per colour. */
    val mg = IntArray(2)
    val eg = IntArray(2)
    /** Game phase: knights/bishops 1, rooks 2, queens 4 (24 = full board). */
    var phase = 0
        private set
    /** Number of each piece code on the board. */
    val count = IntArray(16)

    // Undo stack.
    private val stCaptured = IntArray(MAX_HISTORY)
    private val stCastle = IntArray(MAX_HISTORY)
    private val stEp = IntArray(MAX_HISTORY)
    private val stHalf = IntArray(MAX_HISTORY)
    /** Hash of the position before each move made. */
    private val hashHist = LongArray(MAX_HISTORY)
    var ply = 0
        private set

    fun copy(): Position {
        val p = Position()
        board.copyInto(p.board)
        p.side = side; p.castle = castle; p.ep = ep; p.halfmove = halfmove; p.fullmove = fullmove
        p.hash = hash; kingSq.copyInto(p.kingSq); mg.copyInto(p.mg); eg.copyInto(p.eg)
        p.phase = phase; count.copyInto(p.count)
        stCaptured.copyInto(p.stCaptured, 0, 0, ply)
        stCastle.copyInto(p.stCastle, 0, 0, ply)
        stEp.copyInto(p.stEp, 0, 0, ply)
        stHalf.copyInto(p.stHalf, 0, 0, ply)
        hashHist.copyInto(p.hashHist, 0, 0, ply)
        p.ply = ply
        return p
    }

    // ------------------------------------------------------------------ board edits

    private fun put(sq: Int, p: Int) {
        board[sq] = p
        hash = hash xor Zobrist.PIECE[p][sq]
        val c = colorOf(p)
        mg[c] += Pst.MG[p][sq]
        eg[c] += Pst.EG[p][sq]
        phase += PHASE_INC[typeOf(p)]
        count[p]++
        if (typeOf(p) == KING) kingSq[c] = sq
    }

    private fun remove(sq: Int) {
        val p = board[sq]
        board[sq] = EMPTY
        hash = hash xor Zobrist.PIECE[p][sq]
        val c = colorOf(p)
        mg[c] -= Pst.MG[p][sq]
        eg[c] -= Pst.EG[p][sq]
        phase -= PHASE_INC[typeOf(p)]
        count[p]--
    }

    // ------------------------------------------------------------------ attacks

    fun isAttacked(sq: Int, by: Int): Boolean {
        val b = board
        val pawn = pieceOf(by, PAWN)
        for (t in Tables.PAWN_ATTACKS[1 - by][sq]) if (b[t] == pawn) return true
        val knight = pieceOf(by, KNIGHT)
        for (t in Tables.KNIGHT_TARGETS[sq]) if (b[t] == knight) return true
        val king = pieceOf(by, KING)
        for (t in Tables.KING_TARGETS[sq]) if (b[t] == king) return true
        val rook = pieceOf(by, ROOK)
        val bishop = pieceOf(by, BISHOP)
        val queen = pieceOf(by, QUEEN)
        val rays = Tables.RAYS[sq]
        for (d in 0..3) {
            for (t in rays[d]) {
                val p = b[t]
                if (p != EMPTY) {
                    if (p == rook || p == queen) return true
                    break
                }
            }
        }
        for (d in 4..7) {
            for (t in rays[d]) {
                val p = b[t]
                if (p != EMPTY) {
                    if (p == bishop || p == queen) return true
                    break
                }
            }
        }
        return false
    }

    fun inCheck(): Boolean = isAttacked(kingSq[side], 1 - side)

    /** Type of the cheapest piece of colour [by] attacking [sq], or EMPTY if none. */
    fun leastAttacker(sq: Int, by: Int): Int {
        val b = board
        for (t in Tables.PAWN_ATTACKS[1 - by][sq]) if (b[t] == pieceOf(by, PAWN)) return PAWN
        for (t in Tables.KNIGHT_TARGETS[sq]) if (b[t] == pieceOf(by, KNIGHT)) return KNIGHT
        var best = EMPTY
        val rays = Tables.RAYS[sq]
        for (d in 0..7) {
            for (t in rays[d]) {
                val p = b[t]
                if (p == EMPTY) continue
                if (colorOf(p) == by) {
                    val ty = typeOf(p)
                    val ok = ty == QUEEN || (d < 4 && ty == ROOK) || (d >= 4 && ty == BISHOP)
                    if (ok && (best == EMPTY || PIECE_VALUE[ty] < PIECE_VALUE[best])) best = ty
                }
                break
            }
        }
        if (best != EMPTY) return best
        for (t in Tables.KING_TARGETS[sq]) if (b[t] == pieceOf(by, KING)) return KING
        return EMPTY
    }

    // ------------------------------------------------------------------ make / unmake

    /** Plays a pseudo-legal move. Returns false (and leaves the position unchanged) if it leaves the king in check. */
    fun make(m: Int): Boolean {
        val from = moveFrom(m)
        val to = moveTo(m)
        val flag = moveFlag(m)
        val promo = movePromo(m)
        val p = board[from]
        val us = side
        val them = 1 - us

        stCastle[ply] = castle
        stEp[ply] = ep
        stHalf[ply] = halfmove
        hashHist[ply] = hash

        var cap: Int
        if (flag == FLAG_EP) {
            val capSq = if (us == WHITE) to - 8 else to + 8
            cap = board[capSq]
            remove(capSq)
        } else {
            cap = board[to]
            if (cap != EMPTY) remove(to)
        }
        remove(from)
        put(to, if (promo != 0) pieceOf(us, promo) else p)

        if (flag == FLAG_CASTLE) {
            when (to) {
                6 -> { val r = board[7]; remove(7); put(5, r) }
                2 -> { val r = board[0]; remove(0); put(3, r) }
                62 -> { val r = board[63]; remove(63); put(61, r) }
                58 -> { val r = board[56]; remove(56); put(59, r) }
            }
        }

        hash = hash xor Zobrist.CASTLE[castle]
        castle = castle and CASTLE_MASK[from] and CASTLE_MASK[to]
        hash = hash xor Zobrist.CASTLE[castle]

        if (ep != -1) hash = hash xor Zobrist.EP[fileOf(ep)]
        ep = -1
        if (flag == FLAG_DOUBLE) {
            // Only record the en-passant square if an enemy pawn stands next to the pawn.
            val enemyPawn = pieceOf(them, PAWN)
            val f = fileOf(to)
            if ((f > 0 && board[to - 1] == enemyPawn) || (f < 7 && board[to + 1] == enemyPawn)) {
                ep = (from + to) / 2
                hash = hash xor Zobrist.EP[fileOf(ep)]
            }
        }

        halfmove = if (typeOf(p) == PAWN || cap != EMPTY) 0 else halfmove + 1
        if (us == BLACK) fullmove++
        side = them
        hash = hash xor Zobrist.SIDE
        stCaptured[ply] = cap
        ply++

        if (isAttacked(kingSq[us], them)) {
            unmake(m)
            return false
        }
        return true
    }

    fun unmake(m: Int) {
        ply--
        val from = moveFrom(m)
        val to = moveTo(m)
        val flag = moveFlag(m)
        val promo = movePromo(m)
        side = 1 - side
        val us = side

        val p = board[to]
        remove(to)
        put(from, if (promo != 0) pieceOf(us, PAWN) else p)
        val cap = stCaptured[ply]
        if (flag == FLAG_EP) {
            put(if (us == WHITE) to - 8 else to + 8, cap)
        } else if (cap != EMPTY) {
            put(to, cap)
        }
        if (flag == FLAG_CASTLE) {
            when (to) {
                6 -> { val r = board[5]; remove(5); put(7, r) }
                2 -> { val r = board[3]; remove(3); put(0, r) }
                62 -> { val r = board[61]; remove(61); put(63, r) }
                58 -> { val r = board[59]; remove(59); put(56, r) }
            }
        }
        castle = stCastle[ply]
        ep = stEp[ply]
        halfmove = stHalf[ply]
        hash = hashHist[ply]
        if (us == BLACK) fullmove--
    }

    fun makeNull() {
        stCastle[ply] = castle
        stEp[ply] = ep
        stHalf[ply] = halfmove
        hashHist[ply] = hash
        stCaptured[ply] = EMPTY
        if (ep != -1) hash = hash xor Zobrist.EP[fileOf(ep)]
        ep = -1
        halfmove++
        side = 1 - side
        hash = hash xor Zobrist.SIDE
        ply++
    }

    fun unmakeNull() {
        ply--
        side = 1 - side
        castle = stCastle[ply]
        ep = stEp[ply]
        halfmove = stHalf[ply]
        hash = hashHist[ply]
    }

    /** Piece captured by the last move made (EMPTY if none). */
    fun lastCaptured(): Int = if (ply == 0) EMPTY else stCaptured[ply - 1]

    // ------------------------------------------------------------------ draws

    /** True if the current position occurred before since the last irreversible move. */
    fun isRepetition(): Boolean {
        var i = ply - 2
        val stop = maxOf(0, ply - halfmove)
        while (i >= stop) {
            if (hashHist[i] == hash) return true
            i -= 2
        }
        return false
    }

    /** How many times the current position occurred before (in the recorded history). */
    fun repetitionCount(): Int {
        var n = 0
        var i = ply - 2
        val stop = maxOf(0, ply - halfmove)
        while (i >= stop) {
            if (hashHist[i] == hash) n++
            i -= 2
        }
        return n
    }

    fun insufficientMaterial(): Boolean {
        val c = count
        if (c[pieceOf(WHITE, PAWN)] + c[pieceOf(BLACK, PAWN)] > 0) return false
        if (c[pieceOf(WHITE, ROOK)] + c[pieceOf(BLACK, ROOK)] + c[pieceOf(WHITE, QUEEN)] + c[pieceOf(BLACK, QUEEN)] > 0) return false
        val wn = c[pieceOf(WHITE, KNIGHT)]; val bn = c[pieceOf(BLACK, KNIGHT)]
        val wb = c[pieceOf(WHITE, BISHOP)]; val bb = c[pieceOf(BLACK, BISHOP)]
        val minors = wn + bn + wb + bb
        if (minors <= 1) return true
        if (wn + bn == 0 && wb == 1 && bb == 1) {
            // K+B vs K+B with bishops on the same colour
            var colours = 0
            for (sq in 0..63) if (typeOf(board[sq]) == BISHOP) colours = colours or (1 shl ((fileOf(sq) + rankOf(sq)) and 1))
            return colours != 3
        }
        return false
    }

    /** Can [color] still deliver mate with its own material (used when the opponent's flag falls)? */
    fun canMate(color: Int): Boolean {
        val c = count
        if (c[pieceOf(color, PAWN)] + c[pieceOf(color, ROOK)] + c[pieceOf(color, QUEEN)] > 0) return true
        val minors = c[pieceOf(color, KNIGHT)] + c[pieceOf(color, BISHOP)]
        return minors >= 2
    }

    fun hasNonPawnMaterial(color: Int): Boolean =
        count[pieceOf(color, KNIGHT)] + count[pieceOf(color, BISHOP)] + count[pieceOf(color, ROOK)] + count[pieceOf(color, QUEEN)] > 0

    // ------------------------------------------------------------------ move generation

    /** Generates pseudo-legal moves into [list]; returns the count. With [capturesOnly], also queen promotions. */
    fun generate(list: IntArray, capturesOnly: Boolean = false): Int {
        var n = 0
        val us = side
        val them = 1 - us
        val b = board
        for (sq in 0..63) {
            val p = b[sq]
            if (p == EMPTY || colorOf(p) != us) continue
            when (typeOf(p)) {
                PAWN -> {
                    val dir = if (us == WHITE) 8 else -8
                    val rank = rankOf(sq)
                    val promoRank = if (us == WHITE) 6 else 1
                    val startRank = if (us == WHITE) 1 else 6
                    for (t in Tables.PAWN_ATTACKS[us][sq]) {
                        val q = b[t]
                        if (q != EMPTY && colorOf(q) == them) {
                            if (rank == promoRank) {
                                list[n++] = makeMove(sq, t, QUEEN)
                                if (!capturesOnly) {
                                    list[n++] = makeMove(sq, t, ROOK)
                                    list[n++] = makeMove(sq, t, BISHOP)
                                    list[n++] = makeMove(sq, t, KNIGHT)
                                }
                            } else list[n++] = makeMove(sq, t)
                        } else if (t == ep) {
                            list[n++] = makeMove(sq, t, 0, FLAG_EP)
                        }
                    }
                    val t = sq + dir
                    if (b[t] == EMPTY) {
                        if (rank == promoRank) {
                            list[n++] = makeMove(sq, t, QUEEN)
                            if (!capturesOnly) {
                                list[n++] = makeMove(sq, t, ROOK)
                                list[n++] = makeMove(sq, t, BISHOP)
                                list[n++] = makeMove(sq, t, KNIGHT)
                            }
                        } else if (!capturesOnly) {
                            list[n++] = makeMove(sq, t)
                            if (rank == startRank && b[t + dir] == EMPTY) list[n++] = makeMove(sq, t + dir, 0, FLAG_DOUBLE)
                        }
                    }
                }
                KNIGHT -> n = jumpMoves(list, n, sq, Tables.KNIGHT_TARGETS[sq], them, capturesOnly)
                KING -> {
                    n = jumpMoves(list, n, sq, Tables.KING_TARGETS[sq], them, capturesOnly)
                    if (!capturesOnly) n = castleMoves(list, n, us)
                }
                BISHOP -> n = slideMoves(list, n, sq, 4, 7, them, capturesOnly)
                ROOK -> n = slideMoves(list, n, sq, 0, 3, them, capturesOnly)
                QUEEN -> n = slideMoves(list, n, sq, 0, 7, them, capturesOnly)
            }
        }
        return n
    }

    private fun jumpMoves(list: IntArray, n0: Int, sq: Int, targets: IntArray, them: Int, capturesOnly: Boolean): Int {
        var n = n0
        for (t in targets) {
            val q = board[t]
            if (q == EMPTY) { if (!capturesOnly) list[n++] = makeMove(sq, t) }
            else if (colorOf(q) == them) list[n++] = makeMove(sq, t)
        }
        return n
    }

    private fun slideMoves(list: IntArray, n0: Int, sq: Int, d0: Int, d1: Int, them: Int, capturesOnly: Boolean): Int {
        var n = n0
        val rays = Tables.RAYS[sq]
        for (d in d0..d1) {
            for (t in rays[d]) {
                val q = board[t]
                if (q == EMPTY) {
                    if (!capturesOnly) list[n++] = makeMove(sq, t)
                } else {
                    if (colorOf(q) == them) list[n++] = makeMove(sq, t)
                    break
                }
            }
        }
        return n
    }

    private fun castleMoves(list: IntArray, n0: Int, us: Int): Int {
        var n = n0
        val them = 1 - us
        val b = board
        if (us == WHITE) {
            if (kingSq[WHITE] != 4) return n
            if ((castle and 1) != 0 && b[7] == pieceOf(WHITE, ROOK) && b[5] == EMPTY && b[6] == EMPTY &&
                !isAttacked(4, them) && !isAttacked(5, them)) list[n++] = makeMove(4, 6, 0, FLAG_CASTLE)
            if ((castle and 2) != 0 && b[0] == pieceOf(WHITE, ROOK) && b[1] == EMPTY && b[2] == EMPTY && b[3] == EMPTY &&
                !isAttacked(4, them) && !isAttacked(3, them)) list[n++] = makeMove(4, 2, 0, FLAG_CASTLE)
        } else {
            if (kingSq[BLACK] != 60) return n
            if ((castle and 4) != 0 && b[63] == pieceOf(BLACK, ROOK) && b[61] == EMPTY && b[62] == EMPTY &&
                !isAttacked(60, them) && !isAttacked(61, them)) list[n++] = makeMove(60, 62, 0, FLAG_CASTLE)
            if ((castle and 8) != 0 && b[56] == pieceOf(BLACK, ROOK) && b[57] == EMPTY && b[58] == EMPTY && b[59] == EMPTY &&
                !isAttacked(60, them) && !isAttacked(59, them)) list[n++] = makeMove(60, 58, 0, FLAG_CASTLE)
        }
        return n
    }

    fun legalMoves(): IntArray {
        val buf = IntArray(256)
        val n = generate(buf)
        val out = IntArray(n)
        var k = 0
        for (i in 0 until n) {
            if (make(buf[i])) { unmake(buf[i]); out[k++] = buf[i] }
        }
        return out.copyOf(k)
    }

    fun perft(depth: Int): Long {
        if (depth == 0) return 1
        val buf = IntArray(256)
        val n = generate(buf)
        var total = 0L
        for (i in 0 until n) {
            if (!make(buf[i])) continue
            total += perft(depth - 1)
            unmake(buf[i])
        }
        return total
    }

    // ------------------------------------------------------------------ FEN

    fun toFen(): String {
        val sb = StringBuilder()
        for (r in 7 downTo 0) {
            var empty = 0
            for (f in 0..7) {
                val p = board[square(f, r)]
                if (p == EMPTY) { empty++; continue }
                if (empty > 0) { sb.append(empty); empty = 0 }
                sb.append(pieceChar(p))
            }
            if (empty > 0) sb.append(empty)
            if (r > 0) sb.append('/')
        }
        sb.append(if (side == WHITE) " w " else " b ")
        var cs = ""
        if (castle and 1 != 0) cs += "K"
        if (castle and 2 != 0) cs += "Q"
        if (castle and 4 != 0) cs += "k"
        if (castle and 8 != 0) cs += "q"
        sb.append(cs.ifEmpty { "-" })
        sb.append(' ').append(if (ep == -1) "-" else squareName(ep))
        sb.append(' ').append(halfmove).append(' ').append(fullmove)
        return sb.toString()
    }

    companion object {
        const val MAX_HISTORY = 4096
        private val PHASE_INC = intArrayOf(0, 0, 1, 1, 2, 4, 0)
        private val CASTLE_MASK = IntArray(64) { 15 }.also {
            it[4] = 15 and 1.inv() and 2.inv()
            it[7] = 15 and 1.inv()
            it[0] = 15 and 2.inv()
            it[60] = 15 and 4.inv() and 8.inv()
            it[63] = 15 and 4.inv()
            it[56] = 15 and 8.inv()
        }

        fun pieceChar(p: Int): Char {
            val c = " pnbrqk"[typeOf(p)]
            return if (colorOf(p) == WHITE) c.uppercaseChar() else c
        }

        fun fromFen(fen: String): Position {
            val pos = Position()
            val parts = fen.trim().split(Regex("\\s+"))
            require(parts.size >= 2) { "Bad FEN: $fen" }
            var r = 7
            var f = 0
            for (ch in parts[0]) {
                when {
                    ch == '/' -> { r--; f = 0 }
                    ch.isDigit() -> f += ch - '0'
                    else -> {
                        val type = " pnbrqk".indexOf(ch.lowercaseChar())
                        require(type > 0 && f < 8 && r >= 0) { "Bad FEN: $fen" }
                        pos.put(square(f, r), pieceOf(if (ch.isUpperCase()) WHITE else BLACK, type))
                        f++
                    }
                }
            }
            require(pos.count[pieceOf(WHITE, KING)] == 1 && pos.count[pieceOf(BLACK, KING)] == 1) { "FEN needs one king each" }
            pos.side = if (parts[1] == "b") BLACK else WHITE
            if (pos.side == BLACK) pos.hash = pos.hash xor Zobrist.SIDE
            val cs = parts.getOrElse(2) { "-" }
            var c = 0
            if ('K' in cs) c = c or 1
            if ('Q' in cs) c = c or 2
            if ('k' in cs) c = c or 4
            if ('q' in cs) c = c or 8
            pos.castle = c
            pos.hash = pos.hash xor Zobrist.CASTLE[c]
            val eps = parts.getOrElse(3) { "-" }
            if (eps != "-") {
                pos.ep = parseSquare(eps)
                pos.hash = pos.hash xor Zobrist.EP[fileOf(pos.ep)]
            }
            pos.halfmove = parts.getOrElse(4) { "0" }.toIntOrNull() ?: 0
            pos.fullmove = parts.getOrElse(5) { "1" }.toIntOrNull() ?: 1
            return pos
        }

        fun start(): Position = fromFen(START_FEN)
    }
}
