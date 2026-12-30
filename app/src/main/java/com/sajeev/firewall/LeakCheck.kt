package com.sajeev.firewall

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.SystemClock

/** Compares Android's own data counters with the rules: a blocked app's counter must not grow. */
object LeakCheck {
    private const val MIN_BYTES = 100 * 1024L
    private const val HOUR = 3600_000L
    private class Start(val rx: Long, val tx: Long, val spent: Long)
    private val base = HashMap<Int, Start>()
    private var from = 0L

    // Android refreshes its counters only when at least 15 s have passed since anyone's previous read,
    // so reading more often than that returns the same old numbers forever.
    private const val READ_EVERY_MS = 30_000L
    private var readAt = 0L
    private var found = listOf<Pair<String, Long>>()

    /** User-installed apps that the given rules block. Apps sharing a UID are allowed together. */
    fun blockedUids(c: Context, strict: Boolean, listed: Set<String>): Set<Int> {
        val apps = c.packageManager.getInstalledApplications(0)
        val listedUids = apps.filter { it.packageName in listed }.map { it.uid }.toSet()
        val own = c.applicationInfo.uid
        return apps.filter { it.flags and ApplicationInfo.FLAG_SYSTEM == 0 && it.uid != own && (it.uid in listedUids) != strict }
            .map { it.uid }.toSet()
    }

    @Synchronized
    fun keep(blocked: Set<Int>) {
        if (base.keys.retainAll(blocked)) { found = emptyList(); readAt = 0L }
    }

    @Synchronized
    fun track(c: Context, blocked: Set<Int>) {
        if (!DataUsage.hasAccess(c)) return
        val now = System.currentTimeMillis()
        if (base.isEmpty()) from = now - 24 * HOUR
        val used = DataUsage.byUid(c, from, now + HOUR)
        blocked.forEach { base.getOrPut(it) { Start(used[it]?.rx ?: 0L, used[it]?.tx ?: 0L, PrivateDnsCheck.spent.get()) } }
    }

    /** App name → bytes counted for it while it was blocked, largest first. */
    @Synchronized
    fun find(c: Context): List<Pair<String, Long>> {
        if (base.isEmpty() || !DataUsage.hasAccess(c)) return emptyList()
        val now = SystemClock.elapsedRealtime()
        if (readAt != 0L && now - readAt < READ_EVERY_MS) return found
        readAt = now
        val used = DataUsage.byUid(c, from, System.currentTimeMillis() + HOUR)
        val pm = c.packageManager
        found = base.mapNotNull { (uid, before) ->
            val u = used[uid] ?: return@mapNotNull null
            val grown = u.rx - before.rx + maxOf(0, u.tx - before.tx - (PrivateDnsCheck.spent.get() - before.spent))
            val pkg = if (grown < MIN_BYTES) null else pm.getPackagesForUid(uid)?.firstOrNull()
            pkg?.let { p -> (try { pm.getApplicationLabel(pm.getApplicationInfo(p, 0)).toString() } catch (_: Exception) { p }) to grown }
        }.sortedByDescending { it.second }
        return found
    }
}
