package com.gridlock.domain

/** One choice offered in the post-stage draft. Tile-changing options name their deck indices up front. */
sealed interface DraftOption {
    data class AddModifier(val modifier: Modifier) : DraftOption
    /** +1 value (max [GameRules.MAX_TILE_VALUE]) to the deck tiles at these indices. */
    data class UpgradeTiles(val deckIndices: List<Int>) : DraftOption
    data class RemoveTiles(val deckIndices: List<Int>) : DraftOption
    data class DuplicateTile(val deckIndex: Int) : DraftOption
}

/**
 * Complete, immutable snapshot of a run. Every engine call returns a new state, so saving is
 * "serialize this object", undo/replay is trivial, and the simulator can branch freely.
 */
data class GameState(
    val ascension: Int,
    val stage: Int,
    val phase: Phase,
    val board: Board,
    val movesLeft: Int,
    /** Moves made in the current stage (First Strike checks for 0). */
    val movesMade: Int,
    val stageScore: Int,
    val totalScore: Long,
    val hand: List<Tile>,
    val handSize: Int,
    /** The run's deck composition; draft options change it. */
    val deck: List<TileSpec>,
    /** Remaining draws; reshuffled from [deck] when empty. */
    val drawPile: List<TileSpec>,
    /** Active modifiers in evaluation order (slot 1 first). */
    val modifiers: List<Modifier>,
    /** Permanent extra mult in hundredths (Compound). */
    val permanentMult: Int,
    val clearedThisStage: Boolean,
    val draftOptions: List<DraftOption>,
    val lossReason: LossReason?,
    val nextTileId: Int,
    val rngState: Long,
    val balance: Balance = Balance.DEFAULT,
) {
    val target: Int get() = balance.target(stage, ascension)

    fun has(m: Modifier) = m in modifiers

    /** Stage 5 (mid-boss) locks the center cell. */
    fun isLocked(p: Pos) = stage == GameRules.MID_BOSS_STAGE && p.isCenter

    fun canPlace(p: Pos) = phase == Phase.PLAYING && board.isEmpty(p) && !isLocked(p)

    fun placeableCells(): List<Pos> = Pos.ALL.filter { board.isEmpty(it) && !isLocked(it) }
}
