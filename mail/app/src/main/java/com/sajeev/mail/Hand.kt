package com.sajeev.mail

import android.content.Context

/**
 * Learns which hand you hold the phone with, so the action buttons sit under your thumb.
 *
 * Every touch below the top bar counts: a right thumb mostly lands on the right half of the screen, a left thumb
 * on the left. A slow running average of where touches land (0 = left edge, 1 = right edge) tells the two apart;
 * when it stays near the middle you use both hands (or a finger), and nothing moves. Only that average and a
 * count are kept, on this phone. The app also counts which action buttons you tap, so the ones you use most sit
 * nearest your thumb.
 */
object Hand {
    const val BOTH = 0; const val LEFT = 1; const val RIGHT = 2
    val MODES = listOf("Automatic" to "Learns from how you hold the phone", "Left hand" to "Buttons on the left",
        "Right hand" to "Buttons on the right", "Both hands" to "Buttons spread across")

    private const val NEED = 40          // touches before guessing
    private const val RATE = 0.03f       // how fast the average follows new touches
    private var avg = -1f
    private var count = 0
    private var unsaved = 0
    private var uses: MutableMap<String, Int>? = null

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

    /** What automatic mode has learned so far. */
    fun learned(c: Context): Int {
        load(c)
        return when {
            count < NEED -> BOTH
            avg > 0.57f -> RIGHT
            avg < 0.43f -> LEFT
            else -> BOTH
        }
    }

    /** The side to put buttons on: [LEFT], [RIGHT] or [BOTH]. */
    fun side(c: Context) = when (mode(c)) { 1 -> LEFT; 2 -> RIGHT; 3 -> BOTH; else -> learned(c) }

    fun learnedText(c: Context) = when {
        run { load(c); count < NEED } -> "Still learning"
        else -> when (learned(c)) { LEFT -> "You use your left hand"; RIGHT -> "You use your right hand"; else -> "You use both hands" }
    }

    // ---- which buttons you use ----

    private fun usesMap(c: Context) = uses ?: prefs(c).getStringSet("uses", emptySet())!!.mapNotNull { e ->
        e.substringBeforeLast('=').takeIf { it.isNotEmpty() }?.let { it to (e.substringAfterLast('=').toIntOrNull() ?: 0) }
    }.toMap().toMutableMap().also { uses = it }

    fun used(c: Context, label: String) {
        val m = usesMap(c); m[label] = (m[label] ?: 0) + 1
        prefs(c).edit().putStringSet("uses", m.map { "${it.key}=${it.value}" }.toSet()).apply()
    }

    fun uses(c: Context, label: String) = usesMap(c)[label] ?: 0
}
