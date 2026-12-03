package com.gridlock.domain

/**
 * Small deterministic RNG (SplitMix64). Same seed gives the same sequence on every device and
 * JVM, which makes daily seeds and replays reproducible. The state is a plain Long so it can be
 * stored inside the immutable [GameState].
 */
class SeededRng(var state: Long) {

    fun nextLong(): Long {
        state += GOLDEN
        var z = state
        z = (z xor (z ushr 30)) * MIX1
        z = (z xor (z ushr 27)) * MIX2
        return z xor (z ushr 31)
    }

    /** Uniform int in [0, bound). */
    fun nextInt(bound: Int): Int {
        require(bound > 0)
        return ((nextLong() ushr 1) % bound).toInt()
    }

    fun <T> shuffled(items: List<T>): List<T> {
        val a = items.toMutableList()
        for (i in a.lastIndex downTo 1) {
            val j = nextInt(i + 1)
            val t = a[i]; a[i] = a[j]; a[j] = t
        }
        return a
    }

    fun <T> pick(items: List<T>): T = items[nextInt(items.size)]

    companion object {
        private val GOLDEN = 0x9E3779B97F4A7C15uL.toLong()
        private val MIX1 = 0xBF58476D1CE4E5B9uL.toLong()
        private val MIX2 = 0x94D049BB133111EBuL.toLong()

        /** Seed for the Daily Seeded Challenge, e.g. dailySeed(2026, 12, 3). */
        fun dailySeed(year: Int, month: Int, day: Int): Long =
            SeededRng(year * 10_000L + month * 100L + day).nextLong()
    }
}
