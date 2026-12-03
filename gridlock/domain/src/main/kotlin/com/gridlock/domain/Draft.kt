package com.gridlock.domain

/** Builds the post-stage draft (stage table in the GDD, section 03). */
object Draft {

    /** Options offered after clearing [GameState.stage]. */
    fun options(state: GameState, rng: SeededRng): List<DraftOption> {
        val cleared = state.stage
        val legendaryWeight = GameRules.RARITY_WEIGHTS[2] *
            if (cleared == GameRules.LEGENDARY_DOUBLED_AFTER_STAGE) 2 else 1
        val weights = intArrayOf(GameRules.RARITY_WEIGHTS[0], GameRules.RARITY_WEIGHTS[1], legendaryWeight)

        val picks = ArrayList<Modifier>()
        repeat(3) {
            pickModifier(state.modifiers + picks, weights, rng)?.let { picks += it }
        }
        // Mid-boss reward: guarantee at least one Rare or Legendary.
        if (cleared == GameRules.MID_BOSS_STAGE && picks.none { it.rarity != Rarity.COMMON }) {
            val pool = Modifier.entries.filter { it.rarity != Rarity.COMMON && it !in state.modifiers && it !in picks }
            if (pool.isNotEmpty()) {
                if (picks.size == 3) picks.removeAt(2)
                picks += rng.pick(pool)
            }
        }

        val options = picks.map<Modifier, DraftOption> { DraftOption.AddModifier(it) }.toMutableList()
        val deck = state.deck
        when (cleared) {
            2 -> if (deck.size >= 2) options += DraftOption.UpgradeTiles(randomIndices(deck.size, 2, rng))
            4 -> if (deck.size > 8) options += DraftOption.RemoveTiles(randomIndices(deck.size, 2, rng))
            7 -> if (deck.isNotEmpty()) options += DraftOption.DuplicateTile(rng.nextInt(deck.size))
        }
        return options
    }

    private fun pickModifier(exclude: List<Modifier>, weights: IntArray, rng: SeededRng): Modifier? {
        val available = Modifier.entries.filter { it !in exclude }
        if (available.isEmpty()) return null
        var roll = rng.nextInt(weights.sum())
        val rarity = Rarity.entries.first { r -> roll -= weights[r.ordinal]; roll < 0 }
        val pool = available.filter { it.rarity == rarity }.ifEmpty { available }
        return rng.pick(pool)
    }

    private fun randomIndices(size: Int, count: Int, rng: SeededRng): List<Int> =
        rng.shuffled((0 until size).toList()).take(count).sorted()
}
