package com.sajeev.firewall

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.VpnService
import android.os.ParcelFileDescriptor
import android.util.Log
import java.io.FileInputStream

/**
 * No-root firewall. Blocked apps are routed into a local VPN tunnel whose
 * packets are silently dropped, so they get no network at all. All other
 * apps bypass the tunnel and use the network normally (no slowdown, no
 * traffic ever leaves the phone through us).
 */
class FirewallService : VpnService() {

    private var tun: ParcelFileDescriptor? = null
    private var drainThread: Thread? = null
    private var onWifi: Boolean? = null
    private lateinit var cm: ConnectivityManager

    // Watch only real (non-VPN) networks. Watching the "default" network was
    // wrong: once our own tunnel is up it IS the default network, so mobile
    // data was mis-detected as Wi-Fi and the Data rules were never applied.
    private val netCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(n: Network) = check()
        override fun onLost(n: Network) = check()
        override fun onCapabilitiesChanged(n: Network, caps: NetworkCapabilities) = check()
        private fun check() {
            val wifi = currentIsWifi()
            if (wifi != onWifi) { onWifi = wifi; rebuild() }
        }
    }

    override fun onCreate() {
        super.onCreate()
        cm = getSystemService(ConnectivityManager::class.java)
        val req = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            .build()
        cm.registerNetworkCallback(req, netCallback)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            Rules.setStatus(this, "Off"); stopTunnel(); stopSelf(); return START_NOT_STICKY
        }
        rebuild()
        return START_STICKY
    }

    @Synchronized
    private fun rebuild() {
        val wifi = onWifi ?: currentIsWifi()
        val blocked = Rules.blocked(this, wifi).filter { installed(it) }

        val b = Builder()
            .setSession("Firewall")
            .setBlocking(true)
            .addAddress("10.111.222.1", 32)
            .addAddress("fd00:1:fd00:1::1", 128)
            .addRoute("0.0.0.0", 0)
            .addRoute("::", 0)
            .addDnsServer("10.111.222.2")
        // A VPN with no allowed apps would capture EVERY app, so when nothing
        // is blocked we put only ourselves in the tunnel (harmless) to stay up.
        if (blocked.isEmpty()) b.addAllowedApplication(packageName)
        else blocked.forEach { b.addAllowedApplication(it) }

        val newTun = try { b.establish() } catch (e: Exception) {
            Log.e(TAG, "establish failed", e); null
        } ?: run { Rules.setStatus(this, "Error: could not start VPN"); stopSelf(); return }

        stopTunnel()
        tun = newTun
        drainThread = Thread {
            val buf = ByteArray(32767)
            try {
                FileInputStream(newTun.fileDescriptor).use { inp ->
                    while (!Thread.interrupted()) { if (inp.read(buf) < 0) break } // drop
                }
            } catch (_: Exception) { }
        }.apply { isDaemon = true; start() }
        Rules.setStatus(this, "ACTIVE on ${if (wifi) "Wi-Fi" else "Mobile data"} — blocking ${blocked.size} app(s)")
        Log.i(TAG, "Active on ${if (wifi) "Wi-Fi" else "mobile"}, blocking ${blocked.size} apps")
    }

    /** True if a real Wi-Fi (or Ethernet) network is connected; VPNs ignored. */
    @Suppress("DEPRECATION")
    private fun currentIsWifi(): Boolean = cm.allNetworks.any { n ->
        val c = cm.getNetworkCapabilities(n) ?: return@any false
        !c.hasTransport(NetworkCapabilities.TRANSPORT_VPN) &&
            c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            (c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                c.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
    }

    private fun installed(pkg: String) = try {
        packageManager.getApplicationInfo(pkg, 0); true
    } catch (_: PackageManager.NameNotFoundException) { false }

    private fun stopTunnel() {
        drainThread?.interrupt(); drainThread = null
        try { tun?.close() } catch (_: Exception) { }
        tun = null
    }

    override fun onRevoke() { Rules.setEnabled(this, false); Rules.setStatus(this, "Stopped (another VPN took over)"); stopTunnel(); stopSelf() }

    override fun onDestroy() {
        try { cm.unregisterNetworkCallback(netCallback) } catch (_: Exception) { }
        stopTunnel(); super.onDestroy()
    }

    companion object {
        private const val TAG = "Firewall"
        private const val ACTION_STOP = "stop"

        fun start(c: Context) { c.startService(Intent(c, FirewallService::class.java)) }
        fun stop(c: Context) {
            c.startService(Intent(c, FirewallService::class.java).setAction(ACTION_STOP))
        }
    }
}
