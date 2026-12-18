package com.sajeev.firewall

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

/** Notifies when a new app is installed, with Allow / Block buttons. */
object NewApps {
    private const val CHANNEL = "newapps"
    const val EXTRA_PKG = "pkg"
    const val EXTRA_ALLOW = "allow"

    fun enabled(c: Context) = c.getSharedPreferences(Rules.PREFS, Context.MODE_PRIVATE).getBoolean("ask_new", true)
    fun setEnabled(c: Context, on: Boolean) =
        c.getSharedPreferences(Rules.PREFS, Context.MODE_PRIVATE).edit().putBoolean("ask_new", on).apply()

    /** Registered by FirewallService while it runs (PACKAGE_ADDED can't be received from the manifest). */
    val watcher = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            if (i.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return
            val pkg = i.data?.schemeSpecificPart ?: return
            if (pkg == c.packageName || !enabled(c)) return
            notify(c, pkg)
        }
    }

    private fun notify(c: Context, pkg: String) {
        val pm = c.packageManager
        val label = try { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() } catch (_: Exception) { pkg }
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "New app installed", NotificationManager.IMPORTANCE_DEFAULT))
        val id = pkg.hashCode()
        fun action(allow: Boolean): Notification.Action {
            val pi = PendingIntent.getBroadcast(c, id * 2 + if (allow) 1 else 0,
                Intent(c, NewAppAction::class.java).putExtra(EXTRA_PKG, pkg).putExtra(EXTRA_ALLOW, allow),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val b = Notification.Action.Builder(null, if (allow) "Allow" else "Block", pi)
            // Changing rules from the lock screen would skip app lock: make Android unlock first.
            if (Build.VERSION.SDK_INT >= 31) b.setAuthenticationRequired(true)
            return b.build()
        }
        val now = if (Rules.isAllowed(c, true, pkg) || Rules.isAllowed(c, false, pkg)) "allowed" else "blocked"
        val nb = Notification.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("New app: $label")
            .setContentText("Currently $now. Allow internet access?")
            .setAutoCancel(true)
            .setContentIntent(PendingIntent.getActivity(c, id, Intent(c, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE))
        // Before Android 12 the buttons can't require unlocking; with app lock on, leave them out
        // (tapping the notification opens the app, behind the lock).
        val lockOn = Security.lockEnabled(c) && Security.deviceSecure(c)
        if (Build.VERSION.SDK_INT >= 31 || !lockOn) nb.addAction(action(true)).addAction(action(false))
        val n = nb.build()
        try { nm.notify(id, n) } catch (_: SecurityException) { }
    }
}

class NewAppAction : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val pkg = i.getStringExtra(NewApps.EXTRA_PKG) ?: return
        val allow = i.getBooleanExtra(NewApps.EXTRA_ALLOW, false)
        Rules.setAllowed(c, true, pkg, allow); Rules.setAllowed(c, false, pkg, allow)
        if (Rules.isEnabled(c)) FirewallService.start(c)
        c.getSystemService(NotificationManager::class.java).cancel(pkg.hashCode())
        android.widget.Toast.makeText(c, if (allow) "Allowed" else "Blocked", android.widget.Toast.LENGTH_SHORT).show()
    }
}
