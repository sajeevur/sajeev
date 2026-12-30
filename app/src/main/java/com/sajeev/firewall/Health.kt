package com.sajeev.firewall

import android.app.ActivityManager
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.UserManager
import android.provider.Settings

/** Finds system settings and conditions that stop the firewall from protecting properly. */
object Health {
    /** [fix] opens the setting to change; null means the firewall itself has to be restarted. */
    data class Issue(val id: String, val title: String, val detail: String, val fix: Intent?,
                     val urgent: Boolean = false, val canHide: Boolean = false)

    private const val SETTLE_MS = 45_000L

    private fun ui(c: Context) = c.getSharedPreferences("ui", Context.MODE_PRIVATE)
    private fun hidden(c: Context) = ui(c).getStringSet("hidden_issues", emptySet())!!
    fun hide(c: Context, id: String) = ui(c).edit().putStringSet("hidden_issues", hidden(c) + id).apply()

    /** Most serious first. Reads data counters, so call it off the main thread. */
    fun check(c: Context): List<Issue> {
        val vpn = Intent(Settings.ACTION_VPN_SETTINGS)
        val app = Uri.parse("package:" + c.packageName)
        val out = mutableListOf<Issue>()

        if (!Rules.isEnabled(c)) {
            val why = Rules.status(c)
            if (why.startsWith("Off (")) out += Issue("off", "Firewall was turned off",
                why.removePrefix("Off (").removeSuffix(")").replaceFirstChar { it.uppercase() } + ". Nothing is being blocked. Tap to turn it on again.", null, true)
            return out
        }

        if (!FirewallService.running) out += Issue("down", "Firewall isn't running",
            "Every app can connect right now. Tap to restart it.", null, true)
        else if (Rules.status(c).startsWith("Error")) out += Issue("error", "Rules not up to date",
            Rules.status(c).removePrefix("Error: ").replaceFirstChar { it.uppercase() } + ". The previous rules still apply. Tap to try again.", null, true)

        LeakCheck.find(c).takeIf { it.isNotEmpty() }?.let { l ->
            out += Issue("leak", "Blocked app used data: ${l.first().first}" + if (l.size > 1) " +${l.size - 1}" else "",
                l.take(5).joinToString("\n") { "${it.first}: ${DataUsage.fmt(it.second)}" } +
                    "\nCounted by Android while blocked and Firewall was running. It can include data another allowed app, " +
                    "such as Play services, used on its behalf.", Intent(Settings.ACTION_DATA_USAGE_SETTINGS), true)
        }

        if (FirewallService.lockdown()) out += Issue("lockdown", "Allowed apps have no internet",
            "“Block connections without VPN” is on, which also cuts off the apps you allowed. " +
                "Tap, then ⚙ next to Firewall, and turn it off.", vpn, true)
        if (FirewallService.alwaysOn() == false) out += Issue("always_on", "Always-on VPN is off",
            "After a reboot, apps can connect before Firewall starts. Always-on VPN makes Android start Firewall first. " +
                "Tap, then ⚙ next to Firewall, and turn it on. Leave “Block connections without VPN” off.", vpn, true)

        val am = c.getSystemService(ActivityManager::class.java)
        if (Build.VERSION.SDK_INT >= 28 && am.isBackgroundRestricted) out += Issue("background", "Background use is restricted",
            "Android may stop Firewall. Tap, then Battery, and choose Unrestricted.",
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app), true)
        else if (!Extras.batteryFree(c)) out += Issue("battery", "Battery use is optimised",
            "Android may stop Firewall to save battery, and blocked apps could then connect. Tap to allow unrestricted use.",
            Extras.batteryIntent(c))

        privateDns(c)?.let { out += it }

        val timed = Schedules.all(c).any { it.enabled } || Extras.tempAllowed(c).isNotEmpty() || ScreenOff.minutes(c) > 0
        if (Build.VERSION.SDK_INT >= 31 && timed && !c.getSystemService(AlarmManager::class.java).canScheduleExactAlarms())
            out += Issue("alarms", "Timed rules may run late", "Tap and allow “Alarms & reminders”, so schedules and timed allows switch on time.",
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, app))
        if (Security.lockEnabled(c) && !Security.deviceSecure(c)) out += Issue("lock", "App lock has no effect",
            "The phone has no screen lock, so anyone can open Firewall. Tap to set one.", Intent(Settings.ACTION_SECURITY_SETTINGS), canHide = true)
        if (!DataUsage.hasAccess(c)) out += Issue("usage", "Can't check for leaks",
            "Tap and allow Usage access, so Firewall can check that blocked apps really stay offline.", DataUsage.settingsIntent(), canHide = true)
        if (NewApps.enabled(c) && !c.getSystemService(NotificationManager::class.java).areNotificationsEnabled())
            out += Issue("notifications", "Notifications are off", "You won't be told when a new app is installed. Tap to allow notifications.",
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, c.packageName), canHide = true)
        if (c.getSystemService(UserManager::class.java).userProfiles.size > 1) out += Issue("profiles", "Some apps aren't covered",
            "This phone has a second profile (work profile or dual apps). Android doesn't let Firewall block apps there.",
            Intent(Settings.ACTION_SETTINGS), canHide = true)

        val skip = hidden(c)
        return out.filter { !it.canHide || it.id !in skip }.sortedByDescending { it.urgent }
    }

    /** Android tests the chosen Private DNS server inside the tunnel too, where nothing gets out. */
    @Suppress("DEPRECATION")
    private fun privateDns(c: Context): Issue? {
        if (Build.VERSION.SDK_INT < 28 || !FirewallService.running || FirewallService.upFor < SETTLE_MS) return null
        val cm = c.getSystemService(ConnectivityManager::class.java)
        val (vpns, real) = cm.allNetworks.mapNotNull { n -> cm.getNetworkCapabilities(n)?.let { n to it } }
            .filter { it.second.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) }
            .partition { it.second.hasTransport(NetworkCapabilities.TRANSPORT_VPN) }
        val host = real.firstNotNullOfOrNull { cm.getLinkProperties(it.first)?.privateDnsServerName } ?: return null
        fun ok(n: Pair<Network, NetworkCapabilities>) = n.second.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val settings = Intent(Settings.ACTION_WIRELESS_SETTINGS)
        return when {
            real.none(::ok) -> Issue("dns_net", "Private DNS isn't connecting",
                "This network can't reach $host, so apps you allowed may have no internet. Tap, then Private DNS, and choose Automatic.", settings, true)
            vpns.isNotEmpty() && vpns.none(::ok) -> Issue("dns_vpn", "“No internet” warning is harmless",
                "Android also tests $host for blocked apps, which fails because they are blocked. Apps you allowed still use it. " +
                    "To stop the warning, tap, then Private DNS, and choose Automatic; allowed apps then stop using $host.", settings, canHide = true)
            else -> null
        }
    }
}
