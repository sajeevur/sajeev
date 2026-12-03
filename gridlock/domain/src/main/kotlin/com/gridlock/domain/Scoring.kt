package com.gridlock.domain

/** One human-readable step of a score calculation (for the UI's score popup and modifier tooltips). */
data class ScoreLine(val source: String, val text: String)

/**
 * Full result of placing a tile, computed without changing anything. Used for the score preview
 * on touch-down, by [GameEngine.place], and by the simulator.
 *
 * Mults are in hundredths: [mult] = 250 means 2.5x.
 */
data class TurnBreakdown(
    val placed: Pos,
    /** Shape chain, number chain, or a lone tile. */
    val kind: ChainKind,
    val chain: List<Pos>,
    val base: Int,
    val mult: Int,
    /** Product of whole-score multipliers (Singularity), 1 if none. */
    val finalFactor: Int,
    val score: Int,
    val clears: Boolean,
    /** Value of the merged tile a clear spawns at [placed]; null if no clear. */
    val spawnValue: Int?,
    val lines: List<ScoreLine>,
)

/**
 * TurnScore = round( Base x (ChainMult + ModifierMult + PermanentMult) x FinalFactor ), never below 0.
 *
 *  - Base = sum of chain values (+clear bonus) + flat modifier points.
 *  - ChainMult = 1.0 + 0.5 x (ChainSize - 1) by default (see [Balance]).
 *  - Modifiers apply one by one in slot order. Order matters for Prism Echo, which doubles the
 *    base points and mult that the modifiers to its left have added up to that point.
 */
object Scoring {

    fun evaluate(state: GameState, tile: Tile, pos: Pos): TurnBreakdown {
        val mods = state.modifiers
        val bal = state.balance
        val placedBoard = state.board.with(pos, tile)
        val found = ChainFinder.best(placedBoard, pos, Modifier.ALCHEMIST in mods)
        val chain = found.cells
        val tiles = chain.map { placedBoard[it]!! }
        val n = chain.size
        val clears = n >= bal.clearChainSize
        val lines = ArrayList<ScoreLine>()

        var base = tiles.sumOf { it.value }
        lines += ScoreLine("Chain", "$n tile${if (n == 1) "" else "s"}: +$base")
        if (clears) {
            base += bal.clearBonus
            lines += ScoreLine("Clear", "+${bal.clearBonus}")
        }

        // Occupied cells after the move: a clear removes the chain and spawns 1 tile.
        val occupiedAfter = if (clears) placedBoard.occupiedCount - n + 1 else placedBoard.occupiedCount
        val firstMove = state.movesMade == 0
        val lastMove = state.movesLeft == 1

        var modMult = 0
        var finalFactor = 1

        fun addBase(m: Modifier, v: Int) { base += v; lines += ScoreLine(m.title, "${sign(v)}$v") }
        fun addMult(m: Modifier, v: Int) { modMult += v; lines += ScoreLine(m.title, "+${fmtMult(v)}x") }

        for (m in mods) when (m) {
            Modifier.CORNERSTONE -> if (pos.isCorner) addBase(m, 15)
            Modifier.ODDITY -> tiles.count { it.value % 2 == 1 }.let { if (it > 0) addBase(m, 6 * it) }
            Modifier.EVEN_FLOW -> tiles.count { it.value % 2 == 0 }.let { if (it > 0) addMult(m, 40 * it) }
            Modifier.MINIMALIST -> if (occupiedAfter <= 12) addMult(m, 150)
            Modifier.CROWDED_HOUSE -> if (occupiedAfter >= 18) addBase(m, 25)
            Modifier.CENTERPIECE -> if (pos.isCenter) addBase(m, tile.value)
            Modifier.TWIN_SPARK ->
                if (tiles.groupingBy { it.value }.eachCount().values.any { it >= 2 }) addMult(m, 100)
            Modifier.MONO_SUIT -> if (n >= 2 && tiles.all { it.suit == tile.suit }) addMult(m, 120)
            Modifier.RAINBOW_BRIDGE -> if (tiles.map { it.suit }.distinct().size >= 3) addBase(m, 20)
            Modifier.FIRST_STRIKE -> if (firstMove) addMult(m, 200)
            Modifier.CLUTCH_MOVE -> if (lastMove) addMult(m, 300)
            Modifier.PRISM_ECHO -> if (clears) {
                // Echo what has been built so far (chain points + modifiers to the left).
                lines += ScoreLine(m.title, "echo +$base, +${fmtMult(modMult)}x")
                base *= 2
                modMult *= 2
            }
            Modifier.CROSSHAIR -> {
                val k = Pos.ALL.count { (it.r == pos.r || it.c == pos.c) && it != pos && placedBoard.isEmpty(it) }
                if (k > 0) addBase(m, 8 * k)
            }
            Modifier.FIBONACCI -> {
                val v = tiles.map { it.value }.toSet()
                if (v.containsAll(listOf(1, 2, 3)) || v.containsAll(listOf(2, 3, 5))) addMult(m, 250)
            }
            Modifier.HEAVYWEIGHT -> tiles.count { it.value >= 5 }.let { if (it > 0) addMult(m, 150 * it) }
            Modifier.EDGE_RUNNER -> if (pos.isBorder) {
                val k = pos.neighbors().count { it.isBorder && placedBoard.isEmpty(it) }
                if (k > 0) addBase(m, 8 * k)
            }
            Modifier.OVERCLOCK -> addMult(m, 250)
            Modifier.SYMMETRY -> if (pos.c != 2 && placedBoard[Pos(pos.r, 4 - pos.c)]?.suit == tile.suit) addMult(m, 200)
            Modifier.SINGULARITY -> if (n >= 6) {
                finalFactor *= 3
                lines += ScoreLine(m.title, "x3")
            }
            Modifier.GLASS_CANNON -> {
                addMult(m, 400)
                if (!clears) addBase(m, -15)
            }
            // Effects outside the score formula are applied by GameEngine.
            Modifier.SEEDLING, Modifier.RECYCLER, Modifier.ALCHEMIST, Modifier.COMPOUND -> Unit
        }

        val chainMult = bal.chainMultBase + bal.chainMultPerTile * (n - 1)
        if (state.permanentMult > 0) lines += ScoreLine("Compound", "+${fmtMult(state.permanentMult)}x")
        val mult = chainMult + modMult + state.permanentMult
        val score = if (base <= 0) 0 else roundDiv(base.toLong() * mult * finalFactor, 100)
        val spawnValue = if (clears) minOf(GameRules.MAX_TILE_VALUE, tiles.maxOf { it.value } + 1) else null
        return TurnBreakdown(pos, found.kind, chain, base, mult, finalFactor, score, clears, spawnValue, lines)
    }

    /** Round half up; inputs are non-negative. */
    private fun roundDiv(a: Long, b: Long): Int = ((a + b / 2) / b).toInt()

    private fun sign(v: Int) = if (v >= 0) "+" else ""

    fun fmtMult(hundredths: Int): String {
        val whole = hundredths / 100
        val frac = hundredths % 100
        return when {
            frac == 0 -> "$whole.0"
            frac % 10 == 0 -> "$whole.${frac / 10}"
            else -> "$whole.${frac.toString().padStart(2, '0')}"
        }
    }
}
