package com.sajeev.firewall

import android.app.AppOpsManager
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.os.Process
import android.provider.Settings

/** Per-app data usage from Android's own network statistics (needs "Usage access"). */
object DataUsage {
    data class Usage(var wifiRx: Long = 0, var wifiTx: Long = 0, var mobRx: Long = 0, var mobTx: Long = 0) {
        val wifi get() = wifiRx + wifiTx
        val mobile get() = mobRx + mobTx
        val total get() = wifi + mobile
        val rx get() = wifiRx + mobRx
        val tx get() = wifiTx + mobTx
    }

    fun hasAccess(c: Context): Boolean {
        val ops = c.getSystemService(AppOpsManager::class.java)
        @Suppress("DEPRECATION")
        val mode = ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun settingsIntent() = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)

    fun byUid(c: Context, start: Long, end: Long): Map<Int, Usage> {
        if (!hasAccess(c)) return emptyMap()
        val nsm = c.getSystemService(NetworkStatsManager::class.java)
        val byUid = HashMap<Int, Usage>()
        for (type in intArrayOf(ConnectivityManager.TYPE_WIFI, ConnectivityManager.TYPE_MOBILE)) {
            try {
                val st = nsm.querySummary(type, null, start, end)
                val b = NetworkStats.Bucket()
                while (st.hasNextBucket()) {
                    st.getNextBucket(b)
                    val u = byUid.getOrPut(b.uid) { Usage() }
                    if (type == ConnectivityManager.TYPE_WIFI) { u.wifiRx += b.rxBytes; u.wifiTx += b.txBytes }
                    else { u.mobRx += b.rxBytes; u.mobTx += b.txBytes }
                }
                st.close()
            } catch (_: Exception) { }
        }
        return byUid
    }

    /** package → usage between start and end. Shared-UID apps are attributed to their first package. */
    fun query(c: Context, start: Long, end: Long): Map<String, Usage> {
        val pm = c.packageManager
        val out = HashMap<String, Usage>()
        byUid(c, start, end).forEach { (uid, u) ->
            val pkg = when (uid) {
                Process.SYSTEM_UID -> "android"
                -4 -> "(removed apps)"
                -5 -> "(tethering / hotspot)"
                else -> pm.getPackagesForUid(uid)?.firstOrNull() ?: "uid:$uid"
            }
            val o = out.getOrPut(pkg) { Usage() }
            o.wifiRx += u.wifiRx; o.wifiTx += u.wifiTx; o.mobRx += u.mobRx; o.mobTx += u.mobTx
        }
        return out.filterValues { it.total > 0 }
    }

    fun fmt(b: Long): String = when {
        b >= 1L shl 30 -> String.format("%.2f GB", b / 1073741824.0)
        b >= 1L shl 20 -> String.format("%.1f MB", b / 1048576.0)
        b >= 1L shl 10 -> String.format("%.0f KB", b / 1024.0)
        else -> "$b B"
    }
}
