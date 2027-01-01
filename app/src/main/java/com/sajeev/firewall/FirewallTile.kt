package com.sajeev.firewall

import android.app.PendingIntent
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** Quick Settings tile: turn the firewall on/off from the notification shade. */
class FirewallTile : TileService() {
    override fun onStartListening() = refresh()

    override fun onClick() {
        if (Rules.isEnabled(this)) {
            // With app lock on, turning the firewall OFF must go through the lock: open the app
            // (Android asks to unlock the phone first; the app then asks for its own lock).
            // The app also warns first when turning off would leave every app offline.
            if (FirewallService.lockdown() || (Security.lockEnabled(this) && Security.deviceSecure(this))) { openApp(); return }
            if (isLocked) { unlockAndRun { turnOff() }; return }
            turnOff()
        } else if (VpnService.prepare(this) == null) {
            Rules.setEnabled(this, true); FirewallService.start(this)
        } else {
            // VPN permission not granted yet: open the app so the user can accept it.
            openApp()
        }
        refresh()
    }

    private fun turnOff() { Rules.setEnabled(this, false); FirewallService.stop(this); refresh() }

    private fun openApp() {
        val i = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34)
            startActivityAndCollapse(PendingIntent.getActivity(this, 71, i, PendingIntent.FLAG_IMMUTABLE))
        else @Suppress("DEPRECATION") startActivityAndCollapse(i)
    }

    private fun refresh() {
        val t = qsTile ?: return
        val on = Rules.isEnabled(this)
        t.state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        t.label = "Firewall"
        if (Build.VERSION.SDK_INT >= 29) t.subtitle = if (on) "On" else "Off"
        t.updateTile()
    }
}
