package com.sajeev.firewall

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper

/** In-memory record of blocked connection attempts + one summary notification. */
object ActivityLog {
    data class Entry(
        val time: Long, val pkg: String?, val label: String,
        val host: String, val port: Int, val proto: Int, val country: String?,
        val ip: String, val key: String,
    )

    private const val CHANNEL = "summary"
    private const val NOTIF_ID = 1
    private val entries = ArrayDeque<Entry>()
    private val lastSeen = HashMap<String, Long>()
    private val counts = LinkedHashMap<String, Int>()
    private val hits = HashMap<String, Int>()

    /** Total packets-level attempts (including rapid retries) for a destination key. */
    fun hits(key: String): Int = synchronized(this) { hits[key] ?: 1 }
    private var total = 0
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var pending = false
    @Volatile var listener: (() -> Unit)? = null

    fun snapshot(): List<Entry> = synchronized(this) { entries.toList() }

    fun clear(ctx: Context) {
        synchronized(this) { entries.clear(); lastSeen.clear(); counts.clear(); hits.clear(); total = 0 }
        ctx.getSystemService(NotificationManager::class.java).cancel(NOTIF_ID)
        listener?.invoke()
    }

    fun add(ctx: Context, uid: Int, host: String, port: Int, proto: Int, country: String?, ip: String) {
        val now = System.currentTimeMillis()
        val key = "$uid|$host|$port"
        synchronized(this) {
            hits[key] = (hits[key] ?: 0) + 1
            if ((lastSeen[key] ?: 0L) > now - 10_000) return // ignore rapid retries
            lastSeen[key] = now
        }
        val pm = ctx.packageManager
        val pkg = if (uid >= 0) pm.getPackagesForUid(uid)?.firstOrNull() else null
        if (pkg != null) Recent.touch(ctx, pkg, now)
        val label = when {
            pkg != null -> try {
                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
            } catch (_: Exception) { pkg }
            port == 53 -> "DNS lookups (by blocked apps)"
            else -> "Unidentified"
        }
        synchronized(this) {
            entries.addFirst(Entry(now, pkg, label, host, port, proto, country, ip, key))
            while (entries.size > 500) entries.removeLast()
            counts[label] = (counts[label] ?: 0) + 1
            total++
        }
        listener?.invoke()
        if (!pending) {
            pending = true
            val app = ctx.applicationContext
            main.postDelayed({ pending = false; postSummary(app) }, 3000)
        }
    }

    private fun postSummary(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        try { nm.deleteNotificationChannel("blocked") } catch (_: Exception) { } // old per-app channel
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Blocked activity summary", NotificationManager.IMPORTANCE_LOW)
        )
        val top: List<Pair<String, Int>>
        val t: Int
        synchronized(this) {
            top = counts.entries.sortedByDescending { it.value }.map { it.key to it.value }
            t = total
        }
        if (top.isEmpty()) return
        val names = top.take(3).joinToString(", ") { it.first } +
            if (top.size > 3) " +${top.size - 3} more" else ""
        val style = Notification.InboxStyle()
            .setBigContentTitle("$t blocked attempts · ${top.size} app(s)")
        top.take(6).forEach { (n, c) -> style.addLine("$n — $c") }
        if (top.size > 6) style.setSummaryText("+${top.size - 6} more apps")
        val open = PendingIntent.getActivity(
            ctx, 0,
            Intent(ctx, MainActivity::class.java).putExtra("tab", "log").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle("Firewall blocked $t attempts")
            .setContentText(names)
            .setStyle(style)
            .setNumber(t)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .build()
        try { nm.notify(NOTIF_ID, n) } catch (_: SecurityException) { }
    }
}

/** Remembers when each app last tried to connect (survives restarts). */
object Recent {
    private const val PREFS = "recent"
    private const val DAY = 24 * 3600 * 1000L
    private val mem = HashMap<String, Long>()

    fun touch(c: Context, pkg: String, t: Long) {
        synchronized(mem) {
            if (t - (mem[pkg] ?: 0L) < 60_000) return // write at most once a minute per app
            mem[pkg] = t
        }
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong(pkg, t).apply()
    }

    /** package → last attempt time, only for the last 24 hours. */
    fun last24h(c: Context): Map<String, Long> {
        val cutoff = System.currentTimeMillis() - DAY
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).all
            .mapNotNull { (k, v) -> (v as? Long)?.takeIf { it >= cutoff }?.let { k to it } }.toMap()
    }
}
