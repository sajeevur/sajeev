package com.gridlock.domain

/** Fixed structural rules. Difficulty numbers live in [Balance]. */
object GameRules {
    const val STAGES = 10
    const val START_HAND_SIZE = 3
    const val MAX_HAND_SIZE = 4
    const val MAX_MODIFIERS = 5
    const val MAX_TILE_VALUE = 9
    const val MAX_ASCENSION = 4

    const val MID_BOSS_STAGE = 5
    const val HAND_SIZE_BONUS_AFTER_STAGE = 3

    /** Draft rarity weights (common, rare, legendary). Stage 9's draft doubles legendary. */
    val RARITY_WEIGHTS = intArrayOf(70, 25, 5)
    const val LEGENDARY_DOUBLED_AFTER_STAGE = 9

    /** 24 tiles: values 1-4 in every suit, plus an extra 1 and 2 in every suit. */
    fun standardDeck(): List<TileSpec> =
        Suit.entries.flatMap { s -> (1..4).map { TileSpec(s, it) } + listOf(TileSpec(s, 1), TileSpec(s, 2)) }
}
