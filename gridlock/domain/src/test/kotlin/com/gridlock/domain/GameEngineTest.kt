package com.gridlock.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import com.gridlock.domain.Suit.CIRCLE as C
import com.gridlock.domain.Suit.DIAMOND as D
import com.gridlock.domain.Suit.SQUARE as S
import com.gridlock.domain.Suit.TRIANGLE as T

private var ids = 1000
private fun t(suit: Suit, v: Int) = Tile(ids++, suit, v)

/** A mid-stage state with a chosen board, hand and modifiers. */
private fun state(
    board: Board = Board.empty(),
    hand: List<Tile> = listOf(t(C, 1)),
    mods: List<Modifier> = emptyList(),
    movesLeft: Int = 4,
    movesMade: Int = 2,
    stage: Int = 1,
    stageScore: Int = 0,
) = GameEngine.newRun(seed = 42).copy(
    board = board, hand = hand, handSize = hand.size, modifiers = mods,
    movesLeft = movesLeft, movesMade = movesMade, stage = stage, stageScore = stageScore,
)

/** Board where placing S2 at (1,3) makes the 4-chain S1-S1-S3-S2 (sum 7, +25 clear = 32). */
private fun clearSetup(mods: List<Modifier> = emptyList()) = state(
    board = Board.of(Pos(1, 0) to t(S, 1), Pos(1, 1) to t(S, 1), Pos(1, 2) to t(S, 3)),
    hand = listOf(t(S, 2)),
    mods = mods,
)

class ChainFinderTest {

    @Test
    fun `shapes and numbers never mix in one chain`() {
        // C2 - T2 share a number, T2 - T5 share a shape, but C2 only chains with T2.
        val b = Board.of(Pos(0, 0) to t(C, 2), Pos(0, 1) to t(T, 2), Pos(0, 2) to t(T, 5), Pos(1, 2) to t(S, 9))
        val chain = ChainFinder.best(b, Pos(0, 0))
        assertEquals(ChainKind.VALUE, chain.kind)
        assertEquals(listOf(Pos(0, 0), Pos(0, 1)), chain.cells)
    }

    @Test
    fun `the bigger of the shape chain and the number chain wins`() {
        // Placed T2 at (1,1): shape chain T2,T4,T5 (3) beats number chain T2,C2 (2).
        val b = Board.of(
            Pos(1, 1) to t(T, 2), Pos(0, 1) to t(T, 4), Pos(0, 2) to t(T, 5), Pos(1, 0) to t(C, 2),
        )
        val chain = ChainFinder.best(b, Pos(1, 1))
        assertEquals(ChainKind.SUIT, chain.kind)
        assertEquals(3, chain.cells.size)
    }

    @Test
    fun `diagonals never link`() {
        val b = Board.of(Pos(0, 0) to t(C, 1), Pos(1, 1) to t(C, 1))
        assertEquals(1, ChainFinder.find(b, Pos(0, 0)).size)
    }

    @Test
    fun `alchemist makes diamonds wild`() {
        val b = Board.of(Pos(0, 0) to t(C, 1), Pos(0, 1) to t(D, 4), Pos(0, 2) to t(S, 3))
        assertEquals(1, ChainFinder.find(b, Pos(0, 0), alchemist = false).size)
        assertEquals(2, ChainFinder.find(b, Pos(0, 0), alchemist = true).size) // C1 + wild D4; S3 matches neither
        // A wild placed diamond takes whichever shape gives the longest chain.
        val w = Board.of(Pos(0, 0) to t(D, 4), Pos(0, 1) to t(S, 1), Pos(0, 2) to t(S, 3), Pos(1, 0) to t(C, 2))
        assertEquals(3, ChainFinder.find(w, Pos(0, 0), alchemist = true).size)
    }
}

class ScoringTest {

    @Test
    fun `single tile scores face value at 1x`() {
        assertEquals(3, GameEngine.preview(state(hand = listOf(t(C, 3))), 0, Pos(2, 2))!!.score)
    }

    @Test
    fun `chain mult is 1 plus 0_5 per extra tile`() {
        val s = state(board = Board.of(Pos(0, 0) to t(T, 2), Pos(0, 1) to t(T, 4)), hand = listOf(t(T, 3)))
        val turn = GameEngine.preview(s, 0, Pos(0, 2))!!
        assertEquals(200, turn.mult)
        assertEquals(18, turn.score) // (2+4+3) x 2.0
    }

    @Test
    fun `4-chain clears, adds 25, spawns max+1 of the placed suit`() {
        val r = GameEngine.place(clearSetup(), 0, Pos(1, 3))
        assertTrue(r.turn.clears)
        assertEquals(80, r.turn.score) // 32 x 2.5
        val b = r.state.board
        assertEquals(1, b.occupiedCount)
        assertEquals(S, b[Pos(1, 3)]!!.suit)
        assertEquals(4, b[Pos(1, 3)]!!.value)
    }

    @Test
    fun `spawned value caps at 9`() {
        val s = state(
            board = Board.of(Pos(0, 0) to t(C, 9), Pos(0, 1) to t(C, 9), Pos(0, 2) to t(C, 9)),
            hand = listOf(t(C, 9)),
        )
        assertEquals(9, GameEngine.place(s, 0, Pos(0, 3)).state.board[Pos(0, 3)]!!.value)
    }

    @Test
    fun `prism echo only doubles what is to its left`() {
        // Oddity: S1, S1, S3 are odd -> +18 base.
        val echoLast = GameEngine.preview(clearSetup(listOf(Modifier.ODDITY, Modifier.PRISM_ECHO)), 0, Pos(1, 3))!!
        val echoFirst = GameEngine.preview(clearSetup(listOf(Modifier.PRISM_ECHO, Modifier.ODDITY)), 0, Pos(1, 3))!!
        assertEquals((32 + 18) * 2, echoLast.base)
        assertEquals(32 * 2 + 18, echoFirst.base)
        assertEquals(250, echoLast.score)  // 100 x 2.5
        assertEquals(205, echoFirst.score) // 82 x 2.5
    }

    @Test
    fun `glass cannon never goes negative`() {
        val turn = GameEngine.preview(state(hand = listOf(t(C, 2)), mods = listOf(Modifier.GLASS_CANNON)), 0, Pos(2, 2))!!
        assertEquals(-13, turn.base)
        assertEquals(0, turn.score)
    }

    @Test
    fun `first strike and clutch move use the move counters`() {
        val first = state(hand = listOf(t(C, 2)), mods = listOf(Modifier.FIRST_STRIKE), movesMade = 0)
        assertEquals(6, GameEngine.preview(first, 0, Pos(2, 2))!!.score) // 2 x 3.0
        val last = state(hand = listOf(t(C, 2)), mods = listOf(Modifier.CLUTCH_MOVE), movesLeft = 1)
        assertEquals(8, GameEngine.preview(last, 0, Pos(2, 2))!!.score) // 2 x 4.0
    }

    @Test
    fun `corner, center, edge and crosshair positions`() {
        val corner = state(hand = listOf(t(C, 1)), mods = listOf(Modifier.CORNERSTONE))
        assertEquals(16, GameEngine.preview(corner, 0, Pos(0, 0))!!.score)
        val center = state(hand = listOf(t(C, 4)), mods = listOf(Modifier.CENTERPIECE))
        assertEquals(8, GameEngine.preview(center, 0, Pos(2, 2))!!.score)
        val edge = state(hand = listOf(t(C, 1)), mods = listOf(Modifier.EDGE_RUNNER))
        assertEquals(1 + 16, GameEngine.preview(edge, 0, Pos(0, 2))!!.score) // (0,1),(0,3) empty border
        val cross = state(hand = listOf(t(C, 1)), mods = listOf(Modifier.CROSSHAIR))
        assertEquals(1 + 8 * 8, GameEngine.preview(cross, 0, Pos(2, 2))!!.score)
    }

    @Test
    fun `singularity triples a 6-chain`() {
        val b = Board.of(*(0..4).map { Pos(0, it) to t(C, 1) }.toTypedArray())
        val s = state(board = b, hand = listOf(t(C, 1)), mods = listOf(Modifier.SINGULARITY))
        val turn = GameEngine.preview(s, 0, Pos(1, 0))!!
        assertEquals(6, turn.chain.size)
        assertEquals(3, turn.finalFactor)
        assertEquals(Math.round((6 + 25) * 3.5 * 3).toInt(), turn.score)
    }
}

class GameEngineTest {

    @Test
    fun `new run deals a full hand and the right moves`() {
        val s = GameEngine.newRun(seed = 7)
        assertEquals(3, s.hand.size)
        assertEquals(6, s.movesLeft)
        assertEquals(30, s.target)
        assertEquals(24, s.deck.size)
    }

    @Test
    fun `same seed and moves give the same game`() {
        fun play(seed: Long): GameState {
            var s = GameEngine.newRun(seed)
            for (p in listOf(Pos(0, 0), Pos(2, 2), Pos(4, 4))) s = GameEngine.place(s, 0, p).state
            return s
        }
        assertEquals(play(99), play(99))
        assertNotEquals(play(99).hand, play(100).hand)
    }

    @Test
    fun `illegal placements are rejected`() {
        val s = state(board = Board.of(Pos(0, 0) to t(C, 1)))
        assertNull(GameEngine.preview(s, 0, Pos(0, 0)))
        assertThrows<IllegalArgumentException> { GameEngine.place(s, 0, Pos(0, 0)) }
        val boss = state(stage = 5)
        assertNull(GameEngine.preview(boss, 0, Pos.CENTER))
    }

    @Test
    fun `seedling upgrades surviving 1s in the chain`() {
        val s = state(board = Board.of(Pos(0, 0) to t(T, 1)), hand = listOf(t(C, 1)), mods = listOf(Modifier.SEEDLING))
        val b = GameEngine.place(s, 0, Pos(0, 1)).state.board
        assertEquals(2, b[Pos(0, 0)]!!.value)
        assertEquals(2, b[Pos(0, 1)]!!.value)
    }

    @Test
    fun `recycler refunds one move on the first clear only`() {
        val r = GameEngine.place(clearSetup(listOf(Modifier.RECYCLER)), 0, Pos(1, 3))
        assertEquals(4, r.state.movesLeft) // 4 - 1 + 1
        val again = GameEngine.place(clearSetup(listOf(Modifier.RECYCLER)).copy(clearedThisStage = true), 0, Pos(1, 3))
        assertEquals(3, again.state.movesLeft)
    }

    @Test
    fun `reaching the target opens the draft, choosing starts the next stage with the board kept`() {
        val s = clearSetup().copy(stageScore = 0, movesLeft = 2) // 80 >= 30
        val drafted = GameEngine.place(s, 0, Pos(1, 3)).state
        assertEquals(Phase.DRAFT, drafted.phase)
        assertEquals(3, drafted.draftOptions.count { it is DraftOption.AddModifier })
        val next = GameEngine.chooseDraft(drafted, 0)
        assertEquals(Phase.PLAYING, next.phase)
        assertEquals(2, next.stage)
        assertEquals(0, next.stageScore)
        assertEquals(6, next.movesLeft)
        assertEquals(1, next.modifiers.size)
        assertEquals(drafted.board, next.board)
    }

    @Test
    fun `clearing stage 3 grows the hand to 4`() {
        val s = clearSetup().copy(stage = 3, stageScore = 50, handSize = GameRules.START_HAND_SIZE)
        val next = GameEngine.chooseDraft(GameEngine.place(s, 0, Pos(1, 3)).state, 0)
        assertEquals(4, next.handSize)
        assertEquals(4, next.hand.size)
    }

    @Test
    fun `full modifier slots need a replace slot`() {
        val five = Modifier.entries.take(5)
        val drafted = GameEngine.place(clearSetup(five).copy(stageScore = 100), 0, Pos(1, 3)).state
        assertEquals(Phase.DRAFT, drafted.phase)
        assertThrows<IllegalArgumentException> { GameEngine.chooseDraft(drafted, 0) }
        val next = GameEngine.chooseDraft(drafted, 0, replaceSlot = 4)
        assertEquals(5, next.modifiers.size)
        assertEquals((drafted.draftOptions[0] as DraftOption.AddModifier).modifier, next.modifiers[4])
    }

    @Test
    fun `running out of moves below target loses`() {
        val s = state(hand = listOf(t(C, 1)), movesLeft = 1)
        val r = GameEngine.place(s, 0, Pos(0, 0)).state
        assertEquals(Phase.LOST, r.phase)
        assertEquals(LossReason.OUT_OF_MOVES, r.lossReason)
    }

    @Test
    fun `filling the board loses`() {
        // Checkerboard of non-matching tiles, one hole left.
        val tiles = Pos.ALL.filter { it != Pos(4, 4) }.map { p ->
            p to if ((p.r + p.c) % 2 == 0) t(C, 1) else t(T, 2)
        }
        val s = state(board = Board.of(*tiles.toTypedArray()), hand = listOf(t(S, 3)))
        val r = GameEngine.place(s, 0, Pos(4, 4)).state
        assertEquals(Phase.LOST, r.phase)
        assertEquals(LossReason.BOARD_FULL, r.lossReason)
    }

    @Test
    fun `compound grows the permanent mult on an early clear`() {
        val s = clearSetup(listOf(Modifier.COMPOUND)).copy(movesLeft = 4)
        assertEquals(25, GameEngine.place(s, 0, Pos(1, 3)).state.permanentMult)
    }

    @Test
    fun `clearing stage 10 wins`() {
        val s = clearSetup().copy(stage = 10, stageScore = 1100)
        assertEquals(Phase.WON, GameEngine.place(s, 0, Pos(1, 3)).state.phase)
    }

    @Test
    fun `ascension targets interpolate between tier 0 and 4`() {
        assertEquals(30, Balance.DEFAULT.target(1, 0))
        assertEquals(35, Balance.DEFAULT.target(1, 4))
        assertEquals(1750, Balance.DEFAULT.target(10, 2)) // halfway between 1150 and 2350
    }

    @Test
    fun `reordering modifiers moves one badge`() {
        val s = state(mods = listOf(Modifier.ODDITY, Modifier.OVERCLOCK, Modifier.PRISM_ECHO))
        assertEquals(
            listOf(Modifier.PRISM_ECHO, Modifier.ODDITY, Modifier.OVERCLOCK),
            GameEngine.moveModifier(s, 2, 0).modifiers,
        )
    }
}
