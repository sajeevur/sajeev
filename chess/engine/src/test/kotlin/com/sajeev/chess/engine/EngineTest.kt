package com.sajeev.chess.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PerftTest {
    private fun perft(fen: String, vararg expected: Long) {
        val pos = Position.fromFen(fen)
        for ((i, e) in expected.withIndex()) assertEquals("perft ${i + 1} of $fen", e, pos.perft(i + 1))
        assertEquals("position restored", fen.split(' ').take(3), pos.toFen().split(' ').take(3))
    }

    @Test fun startPosition() = perft(START_FEN, 20, 400, 8902, 197281, 4865609)
    @Test fun kiwipete() = perft("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1", 48, 2039, 97862, 4085603)
    @Test fun position3() = perft("8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1", 14, 191, 2812, 43238, 674624)
    @Test fun position4() = perft("r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1", 6, 264, 9467, 422333)
    @Test fun position5() = perft("rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ - 1 8", 44, 1486, 62379, 2103487)
    @Test fun position6() = perft("r4rk1/1pp1qppp/p1np1n2/2b1p1B1/2B1P1b1/P1NP1N2/1PP1QPPP/R4RK1 w - - 0 10", 46, 2079, 89890)

    @Test fun makeUnmakeRestoresHash() {
        val pos = Position.fromFen("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1")
        val h = pos.hash
        val fen = pos.toFen()
        for (m in pos.legalMoves()) {
            assertTrue(pos.make(m))
            // incremental hash must equal a freshly computed one
            assertEquals(Position.fromFen(pos.toFen()).hash, pos.hash)
            pos.unmake(m)
            assertEquals(h, pos.hash)
            assertEquals(fen, pos.toFen())
        }
    }
}

class GameTest {
    private fun play(game: Game, vararg uci: String) { for (u in uci) game.play(requireNotNull(game.findUci(u)) { "illegal $u in ${game.fen()}" }) }

    @Test fun sanBasics() {
        val g = Game()
        play(g, "e2e4", "e7e5", "g1f3", "b8c6", "f1b5", "a7a6", "b5c6", "d7c6", "e1g1")
        assertEquals(listOf("e4", "e5", "Nf3", "Nc6", "Bb5", "a6", "Bxc6", "dxc6", "O-O"), g.moves.map { it.san })
    }

    @Test fun sanDisambiguationAndPromotion() {
        val g = Game("4k3/1P6/8/8/8/8/8/R3K2R w KQ - 0 1")
        assertEquals("Rd1", Game.san(g.position, g.findUci("a1d1")!!))
        assertEquals("b8=Q+", Game.san(g.position, g.findUci("b7b8q")!!))
        assertEquals("O-O-O", Game.san(g.position, g.findUci("e1c1")!!))
        val g2 = Game("4k3/8/8/8/8/8/4K3/R6R w - - 0 1")
        assertEquals("Rad1", Game.san(g2.position, g2.findUci("a1d1")!!))
        val g3 = Game("4k3/8/8/R7/8/8/8/R3K3 w - - 0 1")
        assertEquals("R1a3", Game.san(g3.position, g3.findUci("a1a3")!!))
    }

    @Test fun foolsMate() {
        val g = Game()
        play(g, "f2f3", "e7e5", "g2g4", "d8h4")
        assertEquals("Qh4#", g.moves.last().san)
        assertEquals(Outcome(EndReason.CHECKMATE, BLACK), g.outcome())
    }

    @Test fun stalemate() {
        val g = Game("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1")
        assertEquals(EndReason.STALEMATE, g.outcome()?.reason)
    }

    @Test fun threefoldRepetition() {
        val g = Game()
        repeat(2) { play(g, "g1f3", "g8f6", "f3g1", "f6g8") }
        assertEquals(EndReason.REPETITION, g.outcome()?.reason)
    }

    @Test fun insufficientMaterial() {
        assertEquals(EndReason.INSUFFICIENT, Game("8/8/4k3/8/8/2KN4/8/8 w - - 0 1").outcome()?.reason)
        assertEquals(EndReason.INSUFFICIENT, Game("8/8/4k3/2b5/8/2K1B3/8/8 w - - 0 1").outcome()?.reason) // same colour bishops
        assertNull(Game("8/8/4k3/8/8/2KR4/8/8 w - - 0 1").outcome())
    }

    @Test fun enPassantAndUndo() {
        val g = Game()
        play(g, "e2e4", "a7a6", "e4e5", "d7d5")
        val ep = g.findUci("e5d6")
        assertNotNull(ep)
        val before = g.fen()
        play(g, "e5d6")
        assertEquals("exd6", g.moves.last().san)
        g.undo()
        assertEquals(before, g.fen())
    }

    @Test fun pgnExport() {
        val g = Game()
        play(g, "f2f3", "e7e5", "g2g4", "d8h4")
        val pgn = g.pgn(mapOf("White" to "You", "Black" to "Computer"))
        assertTrue(pgn.contains("[Result \"0-1\"]"))
        assertTrue(pgn.contains("1. f3 e5 2. g4 Qh4# 0-1"))
    }

    @Test fun bookLinesAreLegal() {
        for (line in Book.LINES) {
            val g = Game()
            for (u in line) {
                val m = g.findUci(u)
                assertNotNull("Illegal book move $u in line ${line.joinToString(" ")}", m)
                g.play(m!!)
            }
        }
    }
}

class SearchTest {
    private val ai = Ai(18)

    @Test fun findsMateInOne() {
        val g = Game("6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1")
        val r = Search(18).think(g.position, 2000, 6)
        assertEquals("d1d8", moveToUci(r.move))
        assertEquals(1, mateIn(r.score))
    }

    @Test fun findsMateInTwo() {
        // 1. Ra6! and 2. b7# or 2. Rxa7#
        val g = Game("kbK5/pp6/1P6/8/8/8/8/R7 w - - 0 1")
        val r = Search(18).think(g.position, 3000, 8)
        assertEquals(2, mateIn(r.score))
    }

    @Test fun winsHangingQueen() {
        val g = Game("rnb1kbnr/pppp1ppp/8/4p1q1/3P4/8/PPP1PPPP/RNBQKBNR w KQkq - 0 3")
        val r = Search(18).think(g.position, 1500, 8)
        assertEquals("c1g5", moveToUci(r.move))
    }

    @Test fun everyLevelReturnsLegalMoves() {
        val rnd = Random(7)
        for (level in Level.entries) {
            val g = Game()
            var plies = 0
            while (g.outcome() == null && plies < 16) {
                val m = ai.choose(g, level, rnd, maxTimeMs = 120).move
                assertTrue("${level.name} played illegal move", g.legalMoves().contains(m))
                g.play(m)
                plies++
            }
        }
    }

    @Test fun strongerLevelBeatsEasy() {
        // Hard (White) vs Easy (Black): Hard should be ahead clearly after 40 plies or have won.
        val rnd = Random(11)
        var hardScore = 0
        repeat(2) { game ->
            val g = Game()
            val hardColor = if (game == 0) WHITE else BLACK
            while (g.outcome() == null && g.ply < 80) {
                val lvl = if (g.sideToMove == hardColor) Level.HARD else Level.EASY
                g.play(ai.choose(g, lvl, rnd, maxTimeMs = 150).move)
            }
            val o = g.outcome()
            val material = g.materialBalance() * (if (hardColor == WHITE) 1 else -1)
            if (o?.winner == hardColor || (o == null && material >= 3)) hardScore++
        }
        assertEquals(2, hardScore)
    }

    @Test fun benchmark() {
        val g = Game("r1bqkb1r/pppp1ppp/2n2n2/4p3/2B1P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 4 4")
        val t = System.currentTimeMillis()
        val r = Search(20).think(g.position, 3000) { println("depth ${it.depth} score ${it.score} nodes ${it.nodes} pv ${it.pv.joinToString(" ") { m -> moveToUci(m) }}") }
        val ms = System.currentTimeMillis() - t
        println("Benchmark: depth ${r.depth}, ${r.nodes} nodes in $ms ms = ${r.nodes * 1000 / maxOf(1, ms)} nps, best ${moveToUci(r.move)}")
        assertTrue(r.depth >= 6)
        assertFalse(r.move == NO_MOVE)
    }

    @Test fun analyzerGradesBlunder() {
        val a = Analyzer(18)
        // 2...g5?? allows Qh5 mate: Black's g5 must be graded a blunder
        val res = a.analyze(START_FEN, listOf("e2e4", "f7f6", "d2d4", "g7g5", "d1h5"), 200)!!
        assertEquals(MoveQuality.BLUNDER, res[3].quality)
        assertEquals("Qh5#", res[4].san)
    }
}
