package com.sajeev.firewall

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper

/** Record of blocked connection attempts (kept on disk for 7 days) + one summary notification. */
object ActivityLog {
    data class Entry(
        val time: Long, val pkg: String?, val label: String,
        val host: String, val port: Int, val proto: Int, val country: String?,
        val ip: String, val key: String,
        var n: Int = 1,   // attempts folded into this entry (rapid retries)
    )

    private const val CHANNEL = "summary"
    private const val NOTIF_ID = 1
    private val entries = ArrayDeque<Entry>()
    private val lastSeen = HashMap<String, Long>()
    private val counts = LinkedHashMap<String, Int>()
    private val latest = HashMap<String, Entry>()
    const val KEEP_MS = 7 * 24 * 3600 * 1000L
    private const val MAX = 20000
    private const val FILE = "activity.tsv"
    private var loaded = false
    private var appCtx: Context? = null
    @Volatile private var saveQueued = false
    private var startedAt = 0L

    /** Attempts in a list of entries, counting rapid retries. */
    fun count(l: Collection<Entry>) = l.sumOf { it.n }

    /** When data collection began (oldest kept entry, or last clear/first run). */
    fun since(): Long = maxOf(startedAt, System.currentTimeMillis() - KEEP_MS)

    /** Load the saved log once per process. */
    fun init(ctx: Context) {
        synchronized(this) { if (loaded) return; loaded = true; appCtx = ctx.applicationContext }
        val prefs = ctx.getSharedPreferences("activity", Context.MODE_PRIVATE)
        startedAt = prefs.getLong("started", 0L).takeIf { it > 0 }
            ?: System.currentTimeMillis().also { prefs.edit().putLong("started", it).apply() }
        val cutoff = System.currentTimeMillis() - KEEP_MS
        val f = java.io.File(ctx.filesDir, FILE)
        val list = ArrayList<Entry>()
        try {
            if (f.exists()) f.forEachLine { line ->
                val c = line.split('\t')
                if (c.size >= 10) {
                    val t = c[0].toLongOrNull() ?: return@forEachLine
                    if (t >= cutoff) list.add(Entry(t, c[1].ifEmpty { null }, c[2], c[3], c[4].toIntOrNull() ?: 0,
                        c[5].toIntOrNull() ?: 0, c[6].ifEmpty { null }, c[7], c[8], c[9].toIntOrNull() ?: 1))
                }
            }
        } catch (_: Exception) { }
        synchronized(this) {
            // file is newest-first; keep in-memory entries (if any) ahead of it
            list.forEach { e -> entries.addLast(e); if (e.key !in latest) latest[e.key] = e }
            while (entries.size > MAX) entries.removeLast()
        }
    }

    private fun clean(s: String) = s.replace('\t', ' ').replace('\n', ' ')

    private fun queueSave() {
        if (saveQueued) return
        saveQueued = true
        main.postDelayed({ saveQueued = false; saveNow() }, 15_000)
    }

    private fun saveNow() {
        val ctx = appCtx ?: return
        val copy = snapshot()
        Thread {
            // clear() and the delayed save can run at once; two writers on one .tmp file would corrupt it.
            synchronized(fileLock) { try {
                val tmp = java.io.File(ctx.filesDir, "$FILE.tmp")
                tmp.bufferedWriter().use { w ->
                    copy.forEach { e ->
                        w.write("${e.time}\t${e.pkg ?: ""}\t${clean(e.label)}\t${clean(e.host)}\t${e.port}\t${e.proto}\t${e.country ?: ""}\t${e.ip}\t${clean(e.key)}\t${e.n}\n")
                    }
                }
                tmp.renameTo(java.io.File(ctx.filesDir, FILE))
            } catch (_: Exception) { } }
        }.start()
    }
    private val fileLock = Any()
    private var total = 0
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var pending = false
    @Volatile var listener: (() -> Unit)? = null

    fun snapshot(): List<Entry> = synchronized(this) { entries.toList() }

    fun clear(ctx: Context) {
        synchronized(this) { entries.clear(); lastSeen.clear(); counts.clear(); latest.clear(); total = 0 }
        startedAt = System.currentTimeMillis()
        ctx.getSharedPreferences("activity", Context.MODE_PRIVATE).edit().putLong("started", startedAt).apply()
        appCtx = ctx.applicationContext; saveNow()
        ctx.getSystemService(NotificationManager::class.java).cancel(NOTIF_ID)
        listener?.invoke()
    }

    fun add(ctx: Context, uid: Int, host: String, port: Int, proto: Int, country: String?, ip: String) {
        init(ctx)
        val now = System.currentTimeMillis()
        val key = "$uid|$host|$port"
        synchronized(this) {
            if ((lastSeen[key] ?: 0L) > now - 10_000) { // rapid retry: fold into the latest entry
                latest[key]?.let { it.n++ }
                queueSave(); return
            }
            lastSeen[key] = now
            // Only the last 10 s matter for folding retries; without pruning this map grows for
            // as long as the process lives (one entry per app × host × port ever seen).
            if (lastSeen.size > 2000) lastSeen.values.removeAll { it <= now - 10_000 }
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
            val e = Entry(now, pkg, label, host, port, proto, country, ip, key)
            entries.addFirst(e); latest[key] = e
            val cutoff = now - KEEP_MS
            while (entries.size > MAX || (entries.isNotEmpty() && entries.last().time < cutoff)) {
                val old = entries.removeLast(); if (latest[old.key] === old) latest.remove(old.key)
            }
            counts[label] = (counts[label] ?: 0) + 1
            total++
        }
        queueSave()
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
        // One line: which apps were blocked in the last hour (newly installed apps marked "new").
        val hourAgo = System.currentTimeMillis() - 3600_000L
        val recent = synchronized(this) { entries.filter { it.time >= hourAgo && it.pkg != null } }
        if (recent.isEmpty()) { nm.cancel(NOTIF_ID); return }
        val pm = ctx.packageManager
        val dayAgo = System.currentTimeMillis() - 24 * 3600_000L
        val apps = recent.groupBy { it.pkg!! }.entries.sortedByDescending { e -> e.value.maxOf { it.time } }.map { (pkg, v) ->
            val fresh = try { pm.getPackageInfo(pkg, 0).firstInstallTime >= dayAgo } catch (_: Exception) { false }
            v.first().label + if (fresh) " (new)" else ""
        }
        val line = apps.take(4).joinToString(", ") + if (apps.size > 4) " +${apps.size - 4}" else ""
        val open = PendingIntent.getActivity(
            ctx, 0,
            Intent(ctx, MainActivity::class.java).putExtra("tab", "log").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("Blocked in last hour: $line")
            .setOnlyAlertOnce(true)
            .setShowWhen(true)
            .setTimeoutAfter(3600_000L)          // disappears if nothing new is blocked for an hour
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
