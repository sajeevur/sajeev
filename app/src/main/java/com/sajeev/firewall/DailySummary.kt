package com.sajeev.firewall

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.util.Calendar

/** Evening notification summarising today's blocked attempts and data use. */
object DailySummary {
    private fun p(c: Context) = c.getSharedPreferences(Rules.PREFS, Context.MODE_PRIVATE)
    fun enabled(c: Context) = p(c).getBoolean("daily_on", false)
    fun minute(c: Context) = p(c).getInt("daily_min", 21 * 60)
    fun set(c: Context, on: Boolean, minute: Int) {
        p(c).edit().putBoolean("daily_on", on).putInt("daily_min", minute).apply(); schedule(c)
    }

    private fun alarm(c: Context) = PendingIntent.getBroadcast(c, 44, Intent(c, DailySummaryAlarm::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    fun schedule(c: Context) {
        val am = c.getSystemService(AlarmManager::class.java)
        if (!enabled(c)) { am.cancel(alarm(c)); return }
        val m = minute(c)
        val t = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, m / 60); set(Calendar.MINUTE, m % 60); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis() + 1000) add(Calendar.DAY_OF_YEAR, 1)
        }.timeInMillis
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, alarm(c))
    }

    fun post(c: Context) {
        ActivityLog.init(c)
        val midnight = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val today = ActivityLog.snapshot().filter { it.time >= midnight && it.pkg != null }
        val byApp = today.groupBy { it.label }.mapValues { ActivityLog.count(it.value) }.entries.sortedByDescending { it.value }
        val total = byApp.sumOf { it.value }
        val usage = DataUsage.query(c, midnight, System.currentTimeMillis()).values
        val title = "Today: $total blocked attempts · ${byApp.size} app(s)"
        val lines = mutableListOf<String>()
        byApp.firstOrNull()?.let { lines.add("Top: ${it.key} — ${it.value}") }
        if (DataUsage.hasAccess(c)) lines.add("Data used: ${DataUsage.fmt(usage.sumOf { it.total })} " +
            "(Wi-Fi ${DataUsage.fmt(usage.sumOf { it.wifi })}, mobile ${DataUsage.fmt(usage.sumOf { it.mobile })})")
        val style = Notification.InboxStyle().setBigContentTitle(title)
        lines.forEach { style.addLine(it) }
        byApp.drop(1).take(4).forEach { style.addLine("${it.key} — ${it.value}") }
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("daily", "Daily summary", NotificationManager.IMPORTANCE_DEFAULT))
        val n = Notification.Builder(c, "daily")
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(lines.joinToString(" · ").ifEmpty { "Nothing blocked today" })
            .setStyle(style).setAutoCancel(true)
            .setContentIntent(PendingIntent.getActivity(c, 5, Intent(c, MainActivity::class.java).putExtra("tab", "charts"),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            .build()
        try { nm.notify(9, n) } catch (_: SecurityException) { }
    }
}

class DailySummaryAlarm : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) { DailySummary.post(c); DailySummary.schedule(c) }
}
