package com.sajeev.firewall

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        // Only restart if the user enabled it and VPN permission is still granted.
        if (Rules.isEnabled(c) && VpnService.prepare(c) == null) FirewallService.start(c)
        try { Schedules.apply(c, restart = false); DailySummary.schedule(c) } catch (_: Exception) { }
        ScreenOff.onScreenOn(c)   // clear any cut left over from before the reboot
        if (ScreenOff.minutes(c) > 0) try { ScreenOff.sync(c) } catch (_: Exception) { }
    }
}
