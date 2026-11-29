package com.sajeev.firewall

import android.content.Context

/** Stores which apps are blocked on Wi-Fi and on mobile data. */
object Rules {
    private const val PREFS = "rules"

    private fun p(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isEnabled(c: Context) = p(c).getBoolean("enabled", false)
    fun setEnabled(c: Context, on: Boolean) = p(c).edit().putBoolean("enabled", on).apply()

    fun status(c: Context) = p(c).getString("status", "Off")!!
    fun setStatus(c: Context, s: String) = p(c).edit().putString("status", s).apply()

    fun blocked(c: Context, wifi: Boolean): Set<String> =
        p(c).getStringSet(if (wifi) "wifi" else "mobile", emptySet())!!.toSet()

    fun setBlocked(c: Context, wifi: Boolean, pkg: String, block: Boolean) {
        val s = blocked(c, wifi).toMutableSet()
        if (block) s.add(pkg) else s.remove(pkg)
        p(c).edit().putStringSet(if (wifi) "wifi" else "mobile", s).apply()
    }
}
