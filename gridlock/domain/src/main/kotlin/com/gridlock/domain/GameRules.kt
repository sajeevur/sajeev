package com.gridlock.domain

/** Every tunable number in one place, so balancing never means hunting through logic. */
object GameRules {
    const val STAGES = 10
    const val BASE_MOVES = 6
    const val START_HAND_SIZE = 3
    const val MAX_HAND_SIZE = 4
    const val MAX_MODIFIERS = 5
    const val MAX_TILE_VALUE = 9
    const val CLEAR_CHAIN_SIZE = 4
    const val CLEAR_BONUS = 25
    const val MAX_ASCENSION = 4

    /** Mults are kept in hundredths (150 = 1.5x) so scoring is exact integer maths. */
    const val CHAIN_MULT_BASE = 100
    const val CHAIN_MULT_PER_TILE = 50

    const val MID_BOSS_STAGE = 5
    const val HAND_SIZE_BONUS_AFTER_STAGE = 3

    /** Draft rarity weights (common, rare, legendary). Stage 9's draft doubles legendary. */
    val RARITY_WEIGHTS = intArrayOf(70, 25, 5)
    const val LEGENDARY_DOUBLED_AFTER_STAGE = 9

    private val TARGET_TIER0 = intArrayOf(60, 110, 190, 320, 520, 820, 1250, 1850, 2650, 3800)
    private val TARGET_TIER4 = intArrayOf(85, 155, 270, 460, 760, 1220, 1900, 2850, 4100, 6000)

    /** Stage target score. Tiers 1-3 are linear between tier 0 and tier 4, rounded to 5. */
    fun target(stage: Int, ascension: Int): Int {
        require(stage in 1..STAGES) { "stage $stage" }
        val a = ascension.coerceIn(0, MAX_ASCENSION)
        val lo = TARGET_TIER0[stage - 1]
        val hi = TARGET_TIER4[stage - 1]
        val raw = lo + (hi - lo) * a / MAX_ASCENSION.toDouble()
        return (Math.round(raw / 5.0) * 5).toInt()
    }

    /** 24 tiles: values 1-4 in every suit, plus an extra 1 and 2 in every suit. */
    fun standardDeck(): List<TileSpec> =
        Suit.entries.flatMap { s -> (1..4).map { TileSpec(s, it) } + listOf(TileSpec(s, 1), TileSpec(s, 2)) }
}
