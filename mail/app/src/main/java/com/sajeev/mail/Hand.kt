package com.sajeev.mail

import android.content.Context

/**
 * Learns which hand you hold the phone with, so the main action buttons sit under your thumb.
 *
 * Every touch below the top bar counts: a right thumb mostly lands on the right half of the screen, a left thumb
 * on the left. A slow running average of where touches land (0 = left edge, 1 = right edge) tells the two apart.
 * Only that average and a count are kept, on this phone.
 *
 * So that buttons never jump around, the side is worked out once when the app starts and kept for the whole
 * session, and once a hand is known it only changes on clear evidence (never back and forth near the middle).
 */
object Hand {
    const val BOTH = 0; const val LEFT = 1; const val RIGHT = 2
    val MODES = listOf("Automatic" to "Learns from how you hold the phone", "Left hand" to "Main buttons on the left",
        "Right hand" to "Main buttons on the right", "Both hands" to "Main buttons on the left")

    private const val NEED = 40          // touches before guessing
    private const val RATE = 0.03f       // how fast the average follows new touches
    private var avg = -1f
    private var count = 0
    private var unsaved = 0
    /** The learned side for this session (worked out once). */
    private var session = -1

    private fun prefs(c: Context) = c.getSharedPreferences("hand", Context.MODE_PRIVATE)

    private fun load(c: Context) {
        if (avg >= 0) return
        prefs(c).let { avg = it.getFloat("avg", 0.5f); count = it.getInt("count", 0) }
    }

    /** One touch at [x], [y] (fractions of the screen). */
    fun touch(c: Context, x: Float, y: Float) {
        if (y < 0.18f || x !in 0f..1f) return     // the top bar is reached by stretching, not by the thumb
        load(c)
        avg += (x - avg) * RATE; count++
        if (++unsaved >= 20) save(c)
    }

    fun save(c: Context) {
        if (avg < 0 || unsaved == 0) return
        unsaved = 0
        prefs(c).edit().putFloat("avg", avg).putInt("count", count).apply()
    }

    fun mode(c: Context) = prefs(c).getInt("mode", 0)
    fun setMode(c: Context, m: Int) { prefs(c).edit().putInt("mode", m).apply() }

    /** What automatic mode has learned: fixed for the session; a known hand switches only past the other threshold. */
    fun learned(c: Context): Int {
        if (session >= 0) return session
        load(c)
        val prev = prefs(c).getInt("side", BOTH)
        val now = when {
            count < NEED -> BOTH
            prev == RIGHT -> if (avg < 0.43f) LEFT else RIGHT
            prev == LEFT -> if (avg > 0.57f) RIGHT else LEFT
            avg > 0.57f -> RIGHT
            avg < 0.43f -> LEFT
            else -> BOTH
        }
        if (now != prev) prefs(c).edit().putInt("side", now).apply()
        session = now
        return now
    }

    /** The side to put buttons on: [LEFT], [RIGHT] or [BOTH]. */
    fun side(c: Context) = when (mode(c)) { 1 -> LEFT; 2 -> RIGHT; 3 -> BOTH; else -> learned(c) }

    fun learnedText(c: Context) = when {
        learned(c) == BOTH && run { load(c); count < NEED } -> "Still learning"
        else -> when (learned(c)) { LEFT -> "You use your left hand"; RIGHT -> "You use your right hand"; else -> "You use both hands" }
    }
}
