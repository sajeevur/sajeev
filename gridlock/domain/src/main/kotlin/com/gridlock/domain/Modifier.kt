package com.gridlock.domain

/**
 * The 24 Rule Modifiers (M01-M24). The effects themselves live in [Scoring] and [GameEngine];
 * this enum is the catalog the UI shows. Players hold up to [GameRules.MAX_MODIFIERS] and they
 * evaluate left to right (slot order).
 */
enum class Modifier(val code: String, val title: String, val rarity: Rarity, val text: String) {
    CORNERSTONE("M01", "Cornerstone", Rarity.COMMON, "Placed in a corner: +15 base points."),
    ODDITY("M02", "Oddity", Rarity.COMMON, "+6 base points per odd tile in the chain."),
    EVEN_FLOW("M03", "Even Flow", Rarity.COMMON, "+0.4x mult per even tile in the chain."),
    MINIMALIST("M04", "Minimalist", Rarity.COMMON, "12 or fewer occupied cells after the move: +1.5x mult."),
    CROWDED_HOUSE("M05", "Crowded House", Rarity.COMMON, "18 or more occupied cells after the move: +25 base points."),
    CENTERPIECE("M06", "Centerpiece", Rarity.COMMON, "Placed in the center: the placed tile's value counts double."),
    TWIN_SPARK("M07", "Twin Spark", Rarity.COMMON, "Chain has 2+ tiles of equal value: +1.0x mult."),
    MONO_SUIT("M08", "Mono-Suit", Rarity.COMMON, "Chain of 2+ tiles, all one suit: +1.2x mult."),
    RAINBOW_BRIDGE("M09", "Rainbow Bridge", Rarity.COMMON, "Chain has 3+ different suits: +20 base points."),
    FIRST_STRIKE("M10", "First Strike", Rarity.COMMON, "First move of the stage: +2.0x mult."),
    CLUTCH_MOVE("M11", "Clutch Move", Rarity.COMMON, "Last move of the stage: +3.0x mult."),
    SEEDLING("M12", "Seedling", Rarity.COMMON, "After scoring, value-1 tiles in the chain become 2s."),
    PRISM_ECHO("M13", "Prism Echo", Rarity.RARE, "On a clear: doubles the base points and mult from the modifiers to its left."),
    CROSSHAIR("M14", "Crosshair", Rarity.RARE, "+8 base points per empty cell in the placed row and column."),
    FIBONACCI("M15", "Fibonacci", Rarity.RARE, "Chain holds 1,2,3 or 2,3,5: +2.5x mult."),
    HEAVYWEIGHT("M16", "Heavyweight", Rarity.RARE, "+1.5x mult per tile of value 5+ in the chain."),
    RECYCLER("M17", "Recycler", Rarity.RARE, "First clear each stage refunds 1 move."),
    EDGE_RUNNER("M18", "Edge Runner", Rarity.RARE, "Placed on the border: +8 base points per empty adjacent border cell."),
    OVERCLOCK("M19", "Overclock", Rarity.RARE, "-1 move every stage, but +2.5x mult on every turn."),
    SYMMETRY("M20", "Symmetry", Rarity.RARE, "Mirror cell (r, 4-c) holds the same suit: +2.0x mult. Not in the middle column."),
    SINGULARITY("M21", "Singularity", Rarity.LEGENDARY, "Chain of 6+ tiles: x3 turn score."),
    ALCHEMIST("M22", "Alchemist", Rarity.LEGENDARY, "Diamond tiles match every suit and value."),
    COMPOUND("M23", "Compound", Rarity.LEGENDARY, "Clear a stage with 2+ moves left: permanent +0.25x mult for the run."),
    GLASS_CANNON("M24", "Glass Cannon", Rarity.LEGENDARY, "+4.0x mult every turn, but moves that don't clear lose 15 base points.");

    companion object {
        fun byRarity(r: Rarity) = entries.filter { it.rarity == r }
    }
}
