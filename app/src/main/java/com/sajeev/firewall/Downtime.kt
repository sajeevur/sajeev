package com.sajeev.firewall

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import android.text.format.DateUtils

object Downtime {
    class Gap(val from: Long, val to: Long, val why: String)

    private const val DAY = 24 * 3600_000L
    private const val MIN_MS = 10_000L
    private const val KEEP = 10
    private val UPDATE = 15..16

    private fun p(c: Context) = c.getSharedPreferences("downtime", Context.MODE_PRIVATE)

    fun off(c: Context) = p(c).edit().putBoolean("up", false).apply()

    fun up(c: Context) {
        val now = System.currentTimeMillis()
        val since = p(c).getLong("since", 0)
        val e = if (Build.VERSION.SDK_INT >= 30 && p(c).getBoolean("up", false) && !Rules.lockdown(c)) lastExit(c) else null
        val edit = p(c).edit().putBoolean("up", true).putLong("since", now)
        if (Build.VERSION.SDK_INT >= 30 && e != null && e.timestamp > since && now - e.timestamp >= MIN_MS)
            edit.putString("gaps", (gaps(c).takeLast(KEEP - 1) + Gap(e.timestamp, now, reason(e))).joinToString("\n") { "${it.from}\t${it.to}\t${it.why}" })
        edit.apply()
    }

    fun recent(c: Context): List<Gap> = gaps(c).filter { it.to > System.currentTimeMillis() - DAY }.reversed()

    fun describe(c: Context, g: Gap): String {
        fun time(t: Long) = DateUtils.formatDateTime(c, t, DateUtils.FORMAT_SHOW_TIME or
            if (DateUtils.isToday(t)) 0 else DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH)
        return "${time(g.from)} – ${time(g.to)}: ${g.why}"
    }

    fun length(g: Gap): String {
        val s = (g.to - g.from) / 1000
        return if (s < 60) "$s s" else if (s < 3600) "${s / 60} min" else "${s / 3600} h ${s / 60 % 60} min"
    }

    private fun gaps(c: Context) = p(c).getString("gaps", "")!!.lines().mapNotNull { l ->
        val f = l.split('\t')
        if (f.size == 3) Gap(f[0].toLong(), f[1].toLong(), f[2]) else null
    }

    private fun lastExit(c: Context): ApplicationExitInfo? = if (Build.VERSION.SDK_INT < 30) null else try {
        c.getSystemService(ActivityManager::class.java).getHistoricalProcessExitReasons(null, 0, 1).firstOrNull()
    } catch (_: Exception) { null }

    private fun reason(e: ApplicationExitInfo): String {
        if (Build.VERSION.SDK_INT < 30) return ""
        val what = when (e.reason) {
            ApplicationExitInfo.REASON_LOW_MEMORY -> "Android needed the memory"
            ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "Android stopped it to save battery"
            ApplicationExitInfo.REASON_CRASH, ApplicationExitInfo.REASON_CRASH_NATIVE, ApplicationExitInfo.REASON_ANR -> "Firewall crashed"
            ApplicationExitInfo.REASON_USER_REQUESTED, ApplicationExitInfo.REASON_USER_STOPPED -> "it was closed"
            in UPDATE -> "it was being updated"
            else -> "Android stopped it"
        }
        val note = e.description?.replace(Regex("\\s+"), " ")?.take(80)
        return if (note.isNullOrEmpty() || e.reason in UPDATE) what else "$what ($note)"
    }
}
