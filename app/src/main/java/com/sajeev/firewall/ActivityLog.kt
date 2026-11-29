package com.sajeev.firewall

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

/** In-memory list of connection attempts the firewall stopped. */
object ActivityLog {
    data class Entry(
        val time: Long, val pkg: String?, val label: String,
        val host: String, val port: Int, val proto: Int,
    )

    private val entries = ArrayDeque<Entry>()
    private val lastSeen = HashMap<String, Long>()
    private val notified = HashSet<String>()
    @Volatile var listener: (() -> Unit)? = null

    fun snapshot(): List<Entry> = synchronized(this) { entries.toList() }
    fun clear() { synchronized(this) { entries.clear(); lastSeen.clear() }; listener?.invoke() }

    fun add(ctx: Context, uid: Int, host: String, port: Int, proto: Int) {
        val now = System.currentTimeMillis()
        val key = "$uid|$host|$port"
        synchronized(this) {
            if ((lastSeen[key] ?: 0L) > now - 10_000) return // de-duplicate retries
            lastSeen[key] = now
        }
        val pm = ctx.packageManager
        val pkg = if (uid >= 0) pm.getPackagesForUid(uid)?.firstOrNull() else null
        val label = when {
            pkg != null -> try {
                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
            } catch (_: Exception) { pkg }
            port == 53 -> "DNS lookup"
            else -> "Unknown app"
        }
        val e = Entry(now, pkg, label, host, port, proto)
        synchronized(this) {
            entries.addFirst(e)
            while (entries.size > 300) entries.removeLast()
        }
        listener?.invoke()
        if (pkg != null && synchronized(this) { notified.add(pkg) }) notify(ctx, e)
    }

    private fun notify(ctx: Context, e: Entry) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel("blocked", "Blocked apps", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val open = PendingIntent.getActivity(
            ctx, 0,
            Intent(ctx, MainActivity::class.java).putExtra("tab", "log")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = Notification.Builder(ctx, "blocked")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle("Blocked: ${e.label}")
            .setContentText("Tried to connect to ${e.host}:${e.port}. Tap to review.")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try { nm.notify(e.pkg.hashCode(), n) } catch (_: SecurityException) { }
    }
}
