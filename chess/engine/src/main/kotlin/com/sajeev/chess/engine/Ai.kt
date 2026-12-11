package com.sajeev.chess.engine

import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

enum class Level(val label: String, val blurb: String, val strength: Int, val thinkMs: Long) {
    EASY("Easy", "Makes obvious mistakes. Great for learning.", 1, 0),
    MEDIUM("Medium", "Plays sensibly but misses some tactics.", 2, 300),
    HARD("Hard", "Spots most tactics. Club-player level.", 3, 800),
    EXPERT("Expert", "Calculates deep. Tough for most players.", 4, 1500),
    EXTREME("Extreme", "Full-strength engine. Thinks up to 3 seconds per move.", 5, 3000);

    val next: Level? get() = entries.getOrNull(ordinal + 1)
}

class AiMove(
    val move: Int,
    /** Score from the moving side's point of view (centipawns or mate score). */
    val score: Int,
    val depth: Int,
    val fromBook: Boolean,
)

/** The computer opponent: an opening book plus [Search], weakened on purpose for the lower levels. */
class Ai(ttBits: Int = 20) {
    private val search = Search(ttBits)

    fun stop() = search.stop()

    fun newGame() = search.clear()

    /**
     * Chooses a move for the side to move in [game].
     * [maxTimeMs] caps thinking time (used when a clock is running).
     */
    fun choose(game: Game, level: Level, random: Random = Random.Default, maxTimeMs: Long? = null): AiMove {
        val pos = game.position
        val legal = pos.legalMoves()
        require(legal.isNotEmpty()) { "No legal moves" }
        if (legal.size == 1) return AiMove(legal[0], 0, 0, false)

        // Opening book (the easiest level only sometimes knows it)
        if (game.startFen == START_FEN && game.ply < 12 && (level != Level.EASY || random.nextInt(2) == 0)) {
            Book.pick(game.uciMoves(), random)?.let { uci ->
                game.findUci(uci)?.let { return AiMove(it, 0, 0, true) }
            }
        }

        return when (level) {
            Level.EASY -> weak(pos, legal, depth = 1, quiescence = false, noise = 130, randomChance = 0.15, random = random)
            Level.MEDIUM -> weak(pos, legal, depth = 2, quiescence = true, noise = 45, randomChance = 0.0, random = random)
            else -> {
                val time = min(level.thinkMs, maxTimeMs ?: Long.MAX_VALUE).coerceAtLeast(60)
                val depth = if (level == Level.HARD) 6 else 64
                val r = search.think(pos, time, depth)
                AiMove(r.move, r.score, r.depth, false)
            }
        }
    }

    /** Best move for the side to move at full strength, used for hints. */
    fun hint(game: Game, timeMs: Long = 1000): AiMove {
        val r = search.think(game.position, timeMs)
        return AiMove(r.move, r.score, r.depth, false)
    }

    /** Quick evaluation of the current position from White's point of view. */
    fun evaluateWhite(game: Game, timeMs: Long = 250): Int {
        val pos = game.position
        if (pos.legalMoves().isEmpty()) return if (pos.inCheck()) (if (pos.side == WHITE) -MATE else MATE) else 0
        val r = search.think(pos, timeMs)
        return if (pos.side == WHITE) r.score else -r.score
    }

    private fun weak(
        pos: Position, legal: IntArray, depth: Int, quiescence: Boolean,
        noise: Int, randomChance: Double, random: Random,
    ): AiMove {
        if (random.nextDouble() < randomChance) {
            val m = legal[random.nextInt(legal.size)]
            return AiMove(m, 0, 0, false)
        }
        var bestMove = legal[0]
        var bestScore = -INF
        var bestTrue = -INF
        for (m in legal) {
            val s = search.scoreMoveFixedDepth(pos, m, depth, quiescence)
            // Never "miss" a mate in one; noise is added to everything else.
            val noisy = if (s >= MATE_BOUND) s else s + random.nextInt(-noise, noise + 1)
            if (noisy > bestScore) { bestScore = noisy; bestMove = m; bestTrue = s }
        }
        return AiMove(bestMove, max(-INF, bestTrue), depth, false)
    }
}
