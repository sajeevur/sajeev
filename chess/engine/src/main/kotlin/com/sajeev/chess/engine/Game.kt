package com.sajeev.chess.engine

enum class EndReason { CHECKMATE, STALEMATE, FIFTY_MOVES, REPETITION, INSUFFICIENT, TIMEOUT, RESIGN, AGREED }

/** How a game ended. [winner] is WHITE, BLACK or null for a draw. */
data class Outcome(val reason: EndReason, val winner: Int?) {
    val isDraw: Boolean get() = winner == null

    /** PGN result token. */
    val pgnResult: String
        get() = when (winner) { WHITE -> "1-0"; BLACK -> "0-1"; else -> "1/2-1/2" }
}

/** One played move with everything the UI needs. */
data class PlayedMove(
    val move: Int,
    val san: String,
    val piece: Int,
    val captured: Int,
    val color: Int,
)

/** A game: start position plus the moves played, with SAN and outcome detection. */
class Game(val startFen: String = START_FEN) {
    private var pos: Position = Position.fromFen(startFen)
    private val played = ArrayList<PlayedMove>()

    /** An outcome set from outside (time out, resignation, agreed draw). */
    var forcedOutcome: Outcome? = null

    val position: Position get() = pos
    val moves: List<PlayedMove> get() = played
    val sideToMove: Int get() = pos.side
    val ply: Int get() = played.size

    fun legalMoves(): IntArray = pos.legalMoves()

    /** Independent copy (replays the moves), safe to hand to another thread. */
    fun copy(): Game {
        val g = Game(startFen)
        for (m in played) g.play(m.move)
        g.forcedOutcome = forcedOutcome
        return g
    }

    fun legalMovesFrom(sq: Int): List<Int> = pos.legalMoves().filter { moveFrom(it) == sq }

    fun findMove(from: Int, to: Int, promo: Int = 0): Int? =
        pos.legalMoves().firstOrNull { moveFrom(it) == from && moveTo(it) == to && (movePromo(it) == promo || (promo == 0 && movePromo(it) == QUEEN)) }

    fun findUci(uci: String): Int? {
        if (uci.length < 4) return null
        val from = runCatching { parseSquare(uci.substring(0, 2)) }.getOrNull() ?: return null
        val to = runCatching { parseSquare(uci.substring(2, 4)) }.getOrNull() ?: return null
        val promo = if (uci.length > 4) "nbrq".indexOf(uci[4]) + KNIGHT else 0
        return pos.legalMoves().firstOrNull { moveFrom(it) == from && moveTo(it) == to && movePromo(it) == promo }
    }

    /** Plays a legal move and returns its record. */
    fun play(m: Int): PlayedMove {
        val san = san(pos, m)
        val piece = pos.board[moveFrom(m)]
        val color = pos.side
        check(pos.make(m)) { "Illegal move ${moveToUci(m)}" }
        val rec = PlayedMove(m, san, piece, pos.lastCaptured(), color)
        played += rec
        return rec
    }

    fun undo(): PlayedMove? {
        if (played.isEmpty()) return null
        forcedOutcome = null
        val rec = played.removeAt(played.size - 1)
        pos.unmake(rec.move)
        return rec
    }

    fun outcome(): Outcome? {
        forcedOutcome?.let { return it }
        val legal = pos.legalMoves()
        if (legal.isEmpty()) {
            return if (pos.inCheck()) Outcome(EndReason.CHECKMATE, 1 - pos.side) else Outcome(EndReason.STALEMATE, null)
        }
        if (pos.insufficientMaterial()) return Outcome(EndReason.INSUFFICIENT, null)
        if (pos.halfmove >= 100) return Outcome(EndReason.FIFTY_MOVES, null)
        if (pos.repetitionCount() >= 2) return Outcome(EndReason.REPETITION, null)
        return null
    }

    fun inCheck(): Boolean = pos.inCheck()

    fun fen(): String = pos.toFen()

    fun uciMoves(): List<String> = played.map { moveToUci(it.move) }

    /** Position after the first [plies] moves (fresh copy). */
    fun positionAt(plies: Int): Position {
        val p = Position.fromFen(startFen)
        for (i in 0 until plies.coerceAtMost(played.size)) p.make(played[i].move)
        return p
    }

    /** Material balance in pawns from White's point of view (Q9 R5 B3 N3 P1). */
    fun materialBalance(): Int {
        val v = intArrayOf(0, 1, 3, 3, 5, 9, 0)
        var s = 0
        for (sq in 0..63) {
            val p = pos.board[sq]
            if (p != EMPTY) s += if (colorOf(p) == WHITE) v[typeOf(p)] else -v[typeOf(p)]
        }
        return s
    }

    fun pgn(headers: Map<String, String>): String {
        val sb = StringBuilder()
        val all = LinkedHashMap<String, String>()
        all["Event"] = "Casual game"
        all["Site"] = "Aurora Chess"
        all.putAll(headers)
        val result = outcome()?.pgnResult ?: "*"
        all["Result"] = result
        if (startFen != START_FEN) { all["SetUp"] = "1"; all["FEN"] = startFen }
        for ((k, v) in all) sb.append("[").append(k).append(" \"").append(v.replace("\"", "'")).append("\"]\n")
        sb.append('\n')
        val start = Position.fromFen(startFen)
        var moveNo = start.fullmove
        var white = start.side == WHITE
        val line = StringBuilder()
        if (!white && played.isNotEmpty()) line.append(moveNo).append("... ")
        for (m in played) {
            if (white) line.append(moveNo).append(". ")
            line.append(m.san).append(' ')
            if (!white) moveNo++
            white = !white
        }
        line.append(result)
        // wrap at ~80 columns
        var col = 0
        for (word in line.split(' ')) {
            if (col + word.length > 79) { sb.append('\n'); col = 0 }
            else if (col > 0) { sb.append(' '); col++ }
            sb.append(word); col += word.length
        }
        sb.append('\n')
        return sb.toString()
    }

    companion object {
        /** Standard algebraic notation for a legal move [m] in [pos] (position left unchanged). */
        fun san(pos: Position, m: Int): String {
            val from = moveFrom(m)
            val to = moveTo(m)
            val p = pos.board[from]
            val type = typeOf(p)
            val sb = StringBuilder()
            if (moveFlag(m) == FLAG_CASTLE) {
                sb.append(if (fileOf(to) == 6) "O-O" else "O-O-O")
            } else {
                val capture = pos.board[to] != EMPTY || moveFlag(m) == FLAG_EP
                if (type == PAWN) {
                    if (capture) sb.append('a' + fileOf(from)).append('x')
                    sb.append(squareName(to))
                    if (movePromo(m) != 0) sb.append('=').append(" PNBRQK"[movePromo(m)])
                } else {
                    sb.append(" PNBRQK"[type])
                    val others = pos.legalMoves().filter { o ->
                        o != m && moveTo(o) == to && pos.board[moveFrom(o)] == p
                    }
                    if (others.isNotEmpty()) {
                        val sameFile = others.any { fileOf(moveFrom(it)) == fileOf(from) }
                        val sameRank = others.any { rankOf(moveFrom(it)) == rankOf(from) }
                        when {
                            !sameFile -> sb.append('a' + fileOf(from))
                            !sameRank -> sb.append('1' + rankOf(from))
                            else -> sb.append(squareName(from))
                        }
                    }
                    if (capture) sb.append('x')
                    sb.append(squareName(to))
                }
            }
            if (pos.make(m)) {
                if (pos.inCheck()) sb.append(if (pos.legalMoves().isEmpty()) '#' else '+')
                pos.unmake(m)
            }
            return sb.toString()
        }
    }
}
