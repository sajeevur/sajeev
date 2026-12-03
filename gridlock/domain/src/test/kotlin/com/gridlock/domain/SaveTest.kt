package com.gridlock.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import kotlin.random.Random

class SaveTest {

    /** Plays a seeded run with random legal moves and drafts, returning every state seen. */
    private fun playthrough(seed: Long): List<GameState> {
        val rng = Random(seed)
        var s = GameEngine.newRun(seed, ascension = (seed % 5).toInt())
        val seen = mutableListOf(s)
        while (s.phase == Phase.PLAYING || s.phase == Phase.DRAFT) {
            s = if (s.phase == Phase.DRAFT) {
                val i = rng.nextInt(s.draftOptions.size)
                val o = s.draftOptions[i]
                val full = o is DraftOption.AddModifier && s.modifiers.size == GameRules.MAX_MODIFIERS
                GameEngine.chooseDraft(s, i, if (full) rng.nextInt(GameRules.MAX_MODIFIERS) else null)
            } else {
                // Prefer scoring moves so runs reach later stages and drafts.
                val moves = s.hand.indices.flatMap { h -> s.placeableCells().map { h to it } }
                val (h, p) = moves.maxBy { (h, p) -> GameEngine.preview(s, h, p)!!.score + rng.nextInt(3) }
                GameEngine.place(s, h, p).state
            }
            seen += s
        }
        return seen
    }

    @Test
    fun `every state of many runs survives a round trip exactly`() {
        for (seed in 1L..40L) for (s in playthrough(seed)) {
            val d = SaveCodec.decode(SaveCodec.encode(s, mapOf("mode" to "daily")))
            assertNotNull(d, "decode failed at stage ${s.stage} phase ${s.phase}")
            assertEquals(s, d!!.state)
            assertEquals(mapOf("mode" to "daily"), d.extras)
        }
    }

    @Test
    fun `garbage, truncation and tampering are rejected without throwing`() {
        val good = SaveCodec.encode(playthrough(3)[5])
        assertNull(SaveCodec.decode(""))
        assertNull(SaveCodec.decode("hello"))
        assertNull(SaveCodec.decode("\u0000\u0001=\n=="))
        assertNull(SaveCodec.decode("x".repeat(SaveCodec.MAX_BYTES + 1)))
        // Every truncation point of a valid file.
        for (cut in 0 until good.length - 1) {
            val partial = good.substring(0, cut)
            val d = SaveCodec.decode(partial)
            if (d != null) assertEquals(SaveCodec.decode(good)!!.state, d.state) // only if nothing was lost
        }
        assertNull(SaveCodec.decode(good.replace("asc=", "asc=9\nold=")))
        assertNull(SaveCodec.decode(good.replace(Regex("stage=\\d+"), "stage=11")))
        assertNull(SaveCodec.decode(good.replace(Regex("v=1"), "v=2")))
        assertNull(SaveCodec.decode(good.replace(Regex("mods=.*"), "mods=M01,M01")))
        assertNull(SaveCodec.decode(good.replace(Regex("hand=.*"), "hand=1:X:3")))
        assertNull(SaveCodec.decode(good.replace(Regex("hand=.*"), "hand=1:C:99")))
        assertNull(SaveCodec.decode(good + "stage=2\n")) // duplicate key
        // Random byte flips never crash.
        val r = Random(1)
        repeat(2000) {
            val chars = good.toCharArray()
            repeat(3) { chars[r.nextInt(chars.size)] = (r.nextInt(94) + 32).toChar() }
            SaveCodec.decode(String(chars))
        }
    }

    @Test
    fun `extras must be plain tokens`() {
        val s = GameEngine.newRun(1)
        assertThrows<IllegalArgumentException> { SaveCodec.encode(s, mapOf("mode" to "a=b\nstage=3")) }
    }

    @Test
    fun `profile round trips and falls back field by field`() {
        val p = Profile(
            unlockedAscension = 3, bestScore = listOf(1, 2, 3, 4, 5), wins = listOf(5, 4, 3, 2, 1), runs = 77,
            tutorialSeen = true, palette = 2, haptics = false, reduceMotion = true, confirmMoves = true,
            dailyDate = 20261203, dailyBest = 999,
        )
        assertEquals(p, Profile.decode(Profile.encode(p)))
        assertEquals(Profile(), Profile.decode("garbage"))
        val damaged = Profile.encode(p).replace("palette=2", "palette=17").replace(Regex("best=.*"), "best=1,2")
        val d = Profile.decode(damaged)
        assertEquals(0, d.palette)
        assertEquals(Profile().bestScore, d.bestScore)
        assertEquals(3, d.unlockedAscension) // undamaged fields survive
    }
}
