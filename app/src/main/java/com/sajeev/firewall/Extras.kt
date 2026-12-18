package com.sajeev.firewall

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import org.json.JSONObject

/** Temporary allows, "block when screen off" apps, and battery-optimisation helpers. */
object Extras {
    private fun p(c: Context) = c.getSharedPreferences(Rules.PREFS, Context.MODE_PRIVATE)

    // ---- temporary allow: pkg -> expiry time ----
    private fun tempMap(c: Context): MutableMap<String, Long> {
        val m = mutableMapOf<String, Long>()
        try {
            val o = JSONObject(p(c).getString("temp_allow", "{}")!!)
            o.keys().forEach { m[it] = o.getLong(it) }
        } catch (_: Exception) { }
        return m
    }
    private fun saveTemp(c: Context, m: Map<String, Long>) =
        p(c).edit().putString("temp_allow", JSONObject(m as Map<*, *>).toString()).apply()

    /** Apps currently allowed temporarily (expired entries are dropped). */
    fun tempAllowed(c: Context): Set<String> {
        val now = System.currentTimeMillis()
        val m = tempMap(c); val live = m.filterValues { it > now }
        if (live.size != m.size) saveTemp(c, live)
        return live.keys
    }
    fun tempUntil(c: Context, pkg: String): Long? = tempMap(c)[pkg]?.takeIf { it > System.currentTimeMillis() }

    fun allowFor(c: Context, pkg: String, minutes: Int) {
        val m = tempMap(c); m[pkg] = System.currentTimeMillis() + minutes * 60_000L
        saveTemp(c, m); armTemp(c)
    }
    fun endTemp(c: Context, pkg: String) {
        val m = tempMap(c); m.remove(pkg); saveTemp(c, m); armTemp(c)
    }

    private fun tempAlarm(c: Context) = PendingIntent.getBroadcast(c, 77, Intent(c, TempAllowAlarm::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    /** Arm an alarm for the next expiry so the app is blocked again on time. */
    fun armTemp(c: Context) {
        val am = c.getSystemService(AlarmManager::class.java)
        val next = tempMap(c).values.filter { it > System.currentTimeMillis() }.minOrNull()
        if (next == null) am.cancel(tempAlarm(c))
        else Alarms.set(c, AlarmManager.RTC_WAKEUP, next + 1000, tempAlarm(c))
    }

    // ---- block when screen is off ----
    fun screenOnly(c: Context): Set<String> = p(c).getStringSet("screen_only", emptySet())!!.toSet()
    fun setScreenOnly(c: Context, pkg: String, on: Boolean) {
        val s = screenOnly(c).toMutableSet(); if (on) s.add(pkg) else s.remove(pkg)
        p(c).edit().putStringSet("screen_only", s).apply()
    }
    fun screenIsOn(c: Context) = c.getSystemService(PowerManager::class.java).isInteractive

    // ---- battery optimisation ----
    fun batteryFree(c: Context) =
        c.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(c.packageName)

    @android.annotation.SuppressLint("BatteryLife")
    fun batteryIntent(c: Context): Intent =
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + c.packageName))
}

/**
 * Alarms that change what is blocked must fire on time: an inexact alarm can be deferred by
 * many minutes while the phone is idle, leaving a schedule unapplied or a temporary allow running on.
 * Exact alarms need no permission before Android 12; from 12 on they need "Alarms & reminders".
 */
object Alarms {
    fun set(c: Context, type: Int, at: Long, pi: PendingIntent) {
        val am = c.getSystemService(AlarmManager::class.java)
        val exact = android.os.Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        try {
            if (exact) am.setExactAndAllowWhileIdle(type, at, pi) else am.setAndAllowWhileIdle(type, at, pi)
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(type, at, pi)
        }
    }
}

class TempAllowAlarm : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        Extras.tempAllowed(c); Extras.armTemp(c)
        if (Rules.isEnabled(c)) FirewallService.start(c)
    }
}
