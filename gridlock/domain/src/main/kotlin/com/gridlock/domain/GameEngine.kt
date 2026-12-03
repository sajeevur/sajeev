package com.gridlock.domain

/** Result of a placement: the new state plus the breakdown that produced the score. */
data class MoveResult(val state: GameState, val turn: TurnBreakdown)

/**
 * All rules transitions. Pure functions: GameState in, GameState out. No Android, no clocks,
 * no global randomness (the RNG state lives inside GameState).
 */
object GameEngine {

    fun newRun(
        seed: Long,
        ascension: Int = 0,
        deck: List<TileSpec> = GameRules.standardDeck(),
        modifiers: List<Modifier> = emptyList(),
        balance: Balance = Balance.DEFAULT,
    ): GameState {
        require(ascension in 0..GameRules.MAX_ASCENSION)
        require(modifiers.size <= GameRules.MAX_MODIFIERS)
        val rng = SeededRng(seed)
        val s = GameState(
            ascension = ascension,
            stage = 1,
            phase = Phase.PLAYING,
            board = Board.empty(),
            movesLeft = movesForStage(modifiers, balance),
            movesMade = 0,
            stageScore = 0,
            totalScore = 0,
            hand = emptyList(),
            handSize = GameRules.START_HAND_SIZE,
            deck = deck,
            drawPile = rng.shuffled(deck),
            modifiers = modifiers,
            permanentMult = 0,
            clearedThisStage = false,
            draftOptions = emptyList(),
            lossReason = null,
            nextTileId = 1,
            rngState = rng.state,
            balance = balance,
        )
        return fillHand(s)
    }

    /** Score preview for the UI / bots; null if the move is illegal. */
    fun preview(state: GameState, handIndex: Int, pos: Pos): TurnBreakdown? {
        if (handIndex !in state.hand.indices || !state.canPlace(pos)) return null
        return Scoring.evaluate(state, state.hand[handIndex], pos)
    }

    fun place(state: GameState, handIndex: Int, pos: Pos): MoveResult {
        check(state.phase == Phase.PLAYING) { "Not playing (phase=${state.phase})" }
        require(handIndex in state.hand.indices) { "No hand tile $handIndex" }
        require(state.canPlace(pos)) { "Cannot place at $pos" }

        val tile = state.hand[handIndex]
        val turn = Scoring.evaluate(state, tile, pos)
        var nextId = state.nextTileId
        var board = state.board.with(pos, tile)

        if (turn.clears) {
            // Remove the chain; spawn an upgraded tile of the placed suit where it was placed.
            val maxValue = turn.chain.maxOf { board[it]!!.value }
            board = board.withAll(turn.chain.associateWith { null })
            board = board.with(pos, Tile(nextId++, tile.suit, minOf(GameRules.MAX_TILE_VALUE, maxValue + 1)))
        } else if (state.has(Modifier.SEEDLING)) {
            val ones = turn.chain.filter { board[it]!!.value == 1 }
            board = board.withAll(ones.associateWith { board[it]!!.copy(value = 2) })
        }

        var movesLeft = state.movesLeft - 1
        if (turn.clears && !state.clearedThisStage && state.has(Modifier.RECYCLER)) movesLeft++

        var s = state.copy(
            board = board,
            movesLeft = movesLeft,
            movesMade = state.movesMade + 1,
            stageScore = state.stageScore + turn.score,
            totalScore = state.totalScore + turn.score,
            hand = state.hand.filterIndexed { i, _ -> i != handIndex },
            clearedThisStage = state.clearedThisStage || turn.clears,
            nextTileId = nextId,
        )
        s = fillHand(s)

        s = when {
            s.stageScore >= s.target -> clearStage(s)
            s.movesLeft == 0 -> s.copy(phase = Phase.LOST, lossReason = LossReason.OUT_OF_MOVES)
            s.placeableCells().isEmpty() -> s.copy(phase = Phase.LOST, lossReason = LossReason.BOARD_FULL)
            else -> s
        }
        return MoveResult(s, turn)
    }

    /**
     * Take draft option [index]. Taking a modifier with all slots full requires [replaceSlot].
     * Then the next stage starts (the board is kept).
     */
    fun chooseDraft(state: GameState, index: Int, replaceSlot: Int? = null): GameState {
        check(state.phase == Phase.DRAFT) { "No draft (phase=${state.phase})" }
        require(index in state.draftOptions.indices) { "No draft option $index" }
        var s = state
        when (val o = state.draftOptions[index]) {
            is DraftOption.AddModifier -> {
                val mods = state.modifiers.toMutableList()
                if (mods.size < GameRules.MAX_MODIFIERS) {
                    mods += o.modifier
                } else {
                    require(replaceSlot != null && replaceSlot in mods.indices) { "Slots full: choose a slot to replace" }
                    mods[replaceSlot] = o.modifier
                }
                s = s.copy(modifiers = mods)
            }
            is DraftOption.UpgradeTiles -> s = changeDeck(s, s.deck.mapIndexed { i, t ->
                if (i in o.deckIndices) t.copy(value = minOf(GameRules.MAX_TILE_VALUE, t.value + 1)) else t
            })
            is DraftOption.RemoveTiles -> s = changeDeck(s, s.deck.filterIndexed { i, _ -> i !in o.deckIndices })
            is DraftOption.DuplicateTile -> s = changeDeck(s, s.deck + s.deck[o.deckIndex])
        }
        return startNextStage(s)
    }

    fun skipDraft(state: GameState): GameState {
        check(state.phase == Phase.DRAFT)
        return startNextStage(state)
    }

    /** Drag a modifier badge from slot [from] to slot [to] (allowed any time). */
    fun moveModifier(state: GameState, from: Int, to: Int): GameState {
        require(from in state.modifiers.indices && to in state.modifiers.indices)
        val mods = state.modifiers.toMutableList()
        mods.add(to, mods.removeAt(from))
        return state.copy(modifiers = mods)
    }

    // ---------------------------------------------------------------------------------------

    private fun movesForStage(mods: List<Modifier>, balance: Balance) =
        balance.baseMoves - if (Modifier.OVERCLOCK in mods) 1 else 0

    private fun clearStage(state: GameState): GameState {
        var s = state
        if (s.has(Modifier.COMPOUND) && s.movesLeft >= 2) s = s.copy(permanentMult = s.permanentMult + 25)
        if (s.stage == GameRules.STAGES) return s.copy(phase = Phase.WON)
        if (s.stage == GameRules.HAND_SIZE_BONUS_AFTER_STAGE) {
            s = s.copy(handSize = minOf(GameRules.MAX_HAND_SIZE, s.handSize + 1))
        }
        val rng = SeededRng(s.rngState)
        val options = Draft.options(s, rng)
        return s.copy(phase = Phase.DRAFT, draftOptions = options, rngState = rng.state)
    }

    private fun startNextStage(state: GameState): GameState {
        var s = state.copy(
            stage = state.stage + 1,
            phase = Phase.PLAYING,
            movesLeft = movesForStage(state.modifiers, state.balance),
            movesMade = 0,
            stageScore = 0,
            clearedThisStage = false,
            draftOptions = emptyList(),
        )
        s = fillHand(s)
        if (s.placeableCells().isEmpty()) s = s.copy(phase = Phase.LOST, lossReason = LossReason.BOARD_FULL)
        return s
    }

    /** Deck changed by a draft: reshuffle the draw pile from the new deck. */
    private fun changeDeck(state: GameState, deck: List<TileSpec>): GameState {
        val rng = SeededRng(state.rngState)
        return state.copy(deck = deck, drawPile = rng.shuffled(deck), rngState = rng.state)
    }

    private fun fillHand(state: GameState): GameState {
        if (state.hand.size >= state.handSize || state.deck.isEmpty()) return state
        val rng = SeededRng(state.rngState)
        val hand = state.hand.toMutableList()
        var pile = state.drawPile
        var id = state.nextTileId
        while (hand.size < state.handSize) {
            if (pile.isEmpty()) pile = rng.shuffled(state.deck)
            val spec = pile.first()
            pile = pile.drop(1)
            hand += Tile(id++, spec.suit, spec.value)
        }
        return state.copy(hand = hand, drawPile = pile, nextTileId = id, rngState = rng.state)
    }
}
