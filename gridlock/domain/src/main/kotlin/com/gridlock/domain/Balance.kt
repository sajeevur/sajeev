package com.gridlock.domain

/**
 * The tunable numbers that decide difficulty. Lives inside [GameState] so the simulator can try
 * variants side by side; the shipped game always uses [DEFAULT].
 *
 * Mults are in hundredths (150 = 1.5x) so scoring is exact integer maths.
 */
data class Balance(
    val baseMoves: Int = 6,
    /** A chain this long or longer clears and merges. */
    val clearChainSize: Int = 4,
    val clearBonus: Int = 25,
    val chainMultBase: Int = 100,
    val chainMultPerTile: Int = 50,
    /**
     * Stage 1..10 targets at Ascension 0 and Ascension 4; tiers 1-3 interpolate.
     * Calibrated with the simulator (see RULES.md): the lookahead bot wins ~41% at tier 0
     * and ~7% at tier 4, and every stage gets a little harder with no sudden walls.
     */
    val targetsTier0: List<Int> = listOf(30, 65, 115, 185, 270, 370, 490, 640, 840, 1150),
    val targetsTier4: List<Int> = listOf(35, 110, 195, 320, 480, 740, 1080, 1450, 1900, 2350),
) {
    init {
        require(targetsTier0.size == GameRules.STAGES && targetsTier4.size == GameRules.STAGES)
    }

    /** Stage target score. Tiers 1-3 are linear between tier 0 and tier 4, rounded to 5. */
    fun target(stage: Int, ascension: Int): Int {
        require(stage in 1..GameRules.STAGES) { "stage $stage" }
        val a = ascension.coerceIn(0, GameRules.MAX_ASCENSION)
        val lo = targetsTier0[stage - 1]
        val hi = targetsTier4[stage - 1]
        val raw = lo + (hi - lo) * a / GameRules.MAX_ASCENSION.toDouble()
        return (Math.round(raw / 5.0) * 5).toInt()
    }

    companion object {
        val DEFAULT = Balance()
    }
}
