package com.sajeev.firewall

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import java.net.NetworkInterface

/**
 * "Screen-off internet cut": when the screen has been off for N minutes (and hotspot is off),
 * every app is routed into the dropping tunnel. When the screen comes back on, only this
 * block is undone; if the firewall was off before, it is turned fully off again.
 */
object ScreenOff {
    val CHOICES = intArrayOf(0, 1, 5, 15, 30)   // minutes; 0 = feature off
    private fun p(c: Context) = c.getSharedPreferences(Rules.PREFS, Context.MODE_PRIVATE)

    fun minutes(c: Context) = p(c).getInt("screenoff_min", 0)
    fun setMinutes(c: Context, m: Int) { p(c).edit().putInt("screenoff_min", m).apply(); sync(c) }
    fun active(c: Context) = p(c).getBoolean("screenoff_active", false)
    private fun startedByUs(c: Context) = p(c).getBoolean("screenoff_started", false)
    private fun set(c: Context, active: Boolean, started: Boolean) =
        p(c).edit().putBoolean("screenoff_active", active).putBoolean("screenoff_started", started)
            .putInt("screenoff_boot", bootCount(c)).commit()

    /** Android's boot counter; changes on every reboot (-1 if unavailable). */
    private fun bootCount(c: Context) = try {
        android.provider.Settings.Global.getInt(c.contentResolver, android.provider.Settings.Global.BOOT_COUNT, -1)
    } catch (_: Exception) { -1 }

    /** After a reboot, drop a cut left over from before it. A cut from the current boot is kept. */
    fun clearAfterReboot(c: Context) {
        if (!active(c)) return
        val then = p(c).getInt("screenoff_boot", -1); val now = bootCount(c)
        if (then == -1 || now == -1 || then != now) onScreenOn(c)
    }

    /** Start or stop the watcher service to match the setting. */
    fun sync(c: Context) {
        val i = Intent(c, ScreenWatch::class.java)
        if (minutes(c) > 0) {
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i) else c.startService(i)
        } else {
            c.stopService(i); onScreenOn(c)
        }
    }

    private fun alarm(c: Context) = PendingIntent.getBroadcast(c, 42, Intent(c, ScreenOffAlarm::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    fun onScreenOff(c: Context) {
        val m = minutes(c); if (m <= 0) return
        Alarms.set(c, AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + m * 60_000L, alarm(c))
    }

    /** Timer finished: cut internet if the screen is still off and hotspot is off. */
    fun onTimer(c: Context) {
        if (minutes(c) <= 0 || active(c)) return
        if (c.getSystemService(PowerManager::class.java).isInteractive) return
        if (hotspotOn(c)) return
        if (Rules.isEnabled(c)) {
            set(c, active = true, started = false); FirewallService.start(c)
        } else if (VpnService.prepare(c) == null) {
            set(c, active = true, started = true); FirewallService.start(c)
        }
    }

    fun onScreenOn(c: Context) {
        c.getSystemService(AlarmManager::class.java).cancel(alarm(c))
        if (!active(c)) return
        val started = startedByUs(c)
        set(c, active = false, started = false)
        when {
            started && !Rules.isEnabled(c) -> FirewallService.stop(c)   // we turned it on → turn it off
            Rules.isEnabled(c) -> FirewallService.start(c)              // restore normal per-app rules
            else -> FirewallService.stop(c)                             // user turned it off meanwhile
        }
    }

    /** Best-effort hotspot check (no public API): hidden WifiManager call, then interface names. */
    fun hotspotOn(c: Context): Boolean {
        try {
            val wm = c.applicationContext.getSystemService(WifiManager::class.java)
            val m = wm.javaClass.getMethod("isWifiApEnabled")
            if (m.invoke(wm) == true) return true
        } catch (_: Throwable) { }
        return try {
            NetworkInterface.getNetworkInterfaces()?.toList().orEmpty().any { ni ->
                val n = ni.name.lowercase()
                ni.isUp && ni.inetAddresses.toList().isNotEmpty() &&
                    (n.startsWith("ap") || n.startsWith("swlan") || n.startsWith("softap") ||
                     n.startsWith("rndis") || n.startsWith("wigig") || n == "wlan1")
            }
        } catch (_: Throwable) { false }
    }
}

class ScreenOffAlarm : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) = ScreenOff.onTimer(c)
}

/** Small foreground service that listens for screen on/off (these can't be received from the manifest). */
class ScreenWatch : Service() {
    private val rx = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            when (i.action) {
                Intent.ACTION_SCREEN_OFF -> ScreenOff.onScreenOff(c)
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> ScreenOff.onScreenOn(c)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("screenwatch", "Screen-off internet cut", NotificationManager.IMPORTANCE_MIN))
        val n = Notification.Builder(this, "screenwatch")
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("Screen-off internet cut is on")
            .setContentText("Internet is blocked ${ScreenOff.minutes(this)} min after the screen turns off")
            .setContentIntent(PendingIntent.getActivity(this, 70, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            .build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(7, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(7, n)
        registerReceiver(rx, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF); addAction(Intent.ACTION_SCREEN_ON); addAction(Intent.ACTION_USER_PRESENT)
        })
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (ScreenOff.minutes(this) <= 0) { stopSelf(); return START_NOT_STICKY }
        return START_STICKY
    }

    override fun onDestroy() { try { unregisterReceiver(rx) } catch (_: Exception) { }; super.onDestroy() }
    override fun onBind(i: Intent?): IBinder? = null
}
