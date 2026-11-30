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
            Rules.setEnabled(this, false); FirewallService.stop(this)
        } else if (VpnService.prepare(this) == null) {
            Rules.setEnabled(this, true); FirewallService.start(this)
        } else {
            // VPN permission not granted yet: open the app so the user can accept it.
            val i = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (Build.VERSION.SDK_INT >= 34)
                startActivityAndCollapse(PendingIntent.getActivity(this, 0, i, PendingIntent.FLAG_IMMUTABLE))
            else @Suppress("DEPRECATION") startActivityAndCollapse(i)
        }
        refresh()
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
