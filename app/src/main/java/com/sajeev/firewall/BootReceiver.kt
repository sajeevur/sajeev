package com.sajeev.firewall

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        // The receiver is exported (it has to be, to get BOOT_COMPLETED), so any app can send it an
        // explicit broadcast. Act only on the system's own broadcasts, which other apps cannot send.
        if (i.action != Intent.ACTION_BOOT_COMPLETED && i.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        // Only restart if the user enabled it and VPN permission is still granted.
        if (Rules.isEnabled(c) && VpnService.prepare(c) == null) FirewallService.start(c, foreground = true)
        try { Schedules.apply(c, restart = false); DailySummary.schedule(c) } catch (_: Exception) { }
        ScreenOff.clearAfterReboot(c)   // clear a cut left over from before a reboot (not one from this boot)
        if (ScreenOff.minutes(c) > 0) try { ScreenOff.sync(c) } catch (_: Exception) { }
    }
}
