package com.sajeev.firewall

import android.content.Context

/**
 * Normal mode: apps in the list are BLOCKED, everything else is allowed.
 * Strict mode: apps in the list are ALLOWED, everything else is blocked.
 */
object Rules {
    const val PREFS = "rules"
    private fun p(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isEnabled(c: Context) = p(c).getBoolean("enabled", false)
    fun setEnabled(c: Context, on: Boolean) = p(c).edit().putBoolean("enabled", on).apply()

    fun strict(c: Context) = p(c).getBoolean("strict", false)
    fun setStrict(c: Context, on: Boolean) = p(c).edit().putBoolean("strict", on).apply()

    fun status(c: Context) = p(c).getString("status", "Off")!!
    fun setStatus(c: Context, s: String) = p(c).edit().putString("status", s).apply()

    private fun key(c: Context, wifi: Boolean) =
        (if (strict(c)) "allow_" else "") + (if (wifi) "wifi" else "mobile")

    /** Packages in the list for the current mode. */
    fun listed(c: Context, wifi: Boolean): Set<String> =
        p(c).getStringSet(key(c, wifi), emptySet())!!.toSet()

    fun setListed(c: Context, wifi: Boolean, pkg: String, on: Boolean) {
        val s = listed(c, wifi).toMutableSet()
        if (on) s.add(pkg) else s.remove(pkg)
        p(c).edit().putStringSet(key(c, wifi), s).apply()
    }

    /** IPs allowed for every app (works on Android 13+ via route exclusion). */
    fun allowedIps(c: Context): Set<String> = p(c).getStringSet("allow_ips", emptySet())!!.toSet()
    fun setIpAllowed(c: Context, ip: String, on: Boolean) {
        val s = allowedIps(c).toMutableSet(); if (on) s.add(ip) else s.remove(ip)
        p(c).edit().putStringSet("allow_ips", s).apply()
    }

    fun isAllowed(c: Context, wifi: Boolean, pkg: String) =
        (pkg in listed(c, wifi)) == strict(c)

    /** Allow (or block) an app regardless of which mode is active. */
    fun setAllowed(c: Context, wifi: Boolean, pkg: String, allow: Boolean) =
        setListed(c, wifi, pkg, if (strict(c)) allow else !allow)
}
