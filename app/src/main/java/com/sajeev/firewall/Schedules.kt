package com.sajeev.firewall

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

/**
 * Time-based blocking: each schedule blocks a set of apps (Wi-Fi and mobile data)
 * on chosen weekdays between a start and end time. Overnight ranges (e.g. 23:00–07:00) work.
 */
object Schedules {
    data class Schedule(
        val id: Long, var name: String, var days: Int,       // bit 0 = Monday … bit 6 = Sunday
        var start: Int, var end: Int,                         // minutes since midnight
        var pkgs: MutableSet<String>, var enabled: Boolean,
    )

    private const val KEY = "schedules"
    private fun p(c: Context) = c.getSharedPreferences(Rules.PREFS, Context.MODE_PRIVATE)

    fun all(c: Context): MutableList<Schedule> = try {
        val a = JSONArray(p(c).getString(KEY, "[]"))
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i); val ps = o.getJSONArray("pkgs")
            Schedule(o.getLong("id"), o.getString("name"), o.getInt("days"), o.getInt("start"), o.getInt("end"),
                (0 until ps.length()).map { ps.getString(it) }.toMutableSet(), o.optBoolean("enabled", true))
        }.toMutableList()
    } catch (_: Exception) { mutableListOf() }

    fun save(c: Context, list: List<Schedule>) {
        val a = JSONArray()
        list.forEach { s ->
            a.put(JSONObject().put("id", s.id).put("name", s.name).put("days", s.days).put("start", s.start)
                .put("end", s.end).put("pkgs", JSONArray(s.pkgs.toList())).put("enabled", s.enabled))
        }
        p(c).edit().putString(KEY, a.toString()).apply()
        apply(c)
    }

    /** Monday = 0 … Sunday = 6 */
    private fun dayIndex(cal: Calendar) = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7

    fun isActive(s: Schedule, now: Calendar = Calendar.getInstance()): Boolean {
        if (!s.enabled || s.days == 0 || s.start == s.end) return false
        val m = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val d = dayIndex(now); val yesterday = (d + 6) % 7
        fun on(day: Int) = s.days and (1 shl day) != 0
        return if (s.start < s.end) on(d) && m >= s.start && m < s.end
        else (on(d) && m >= s.start) || (on(yesterday) && m < s.end)   // overnight
    }

    /** Packages blocked right now by any schedule. */
    fun blockedNow(c: Context): Set<String> = all(c).filter { isActive(it) }.flatMap { it.pkgs }.toSet()

    fun fmt(min: Int) = String.format("%02d:%02d", min / 60, min % 60)
    val DAY_NAMES = arrayOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    fun daysText(days: Int) = when (days) {
        0x7F -> "Every day"; 0x1F -> "Mon–Fri"; 0x60 -> "Sat, Sun"; 0 -> "No days"
        else -> DAY_NAMES.filterIndexed { i, _ -> days and (1 shl i) != 0 }.joinToString(", ")
    }

    private fun alarm(c: Context) = PendingIntent.getBroadcast(c, 43, Intent(c, ScheduleAlarm::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    /** Re-apply rules now and set an alarm for the next start/end boundary. */
    fun apply(c: Context, restart: Boolean = true) {
        if (restart && Rules.isEnabled(c)) FirewallService.start(c)
        val am = c.getSystemService(AlarmManager::class.java)
        val list = all(c).filter { it.enabled && it.days != 0 && it.start != it.end }
        if (list.isEmpty()) { am.cancel(alarm(c)); return }
        val now = System.currentTimeMillis()
        var next = Long.MAX_VALUE
        for (dayOffset in 0..7) for (s in list) for (min in intArrayOf(s.start, s.end)) {
            val t = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, dayOffset)
                set(Calendar.HOUR_OF_DAY, min / 60); set(Calendar.MINUTE, min % 60)
                set(Calendar.SECOND, 5); set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            if (t > now + 1000 && t < next) next = t
        }
        if (next != Long.MAX_VALUE) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, alarm(c))
    }
}

class ScheduleAlarm : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) = Schedules.apply(c)
}
