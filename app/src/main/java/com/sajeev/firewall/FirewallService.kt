package com.sajeev.firewall

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import java.io.FileInputStream
import java.net.InetAddress
import java.net.InetSocketAddress

/**
 * No-root firewall. Blocked apps are routed into a local VPN tunnel whose
 * packets are dropped (and logged); allowed apps bypass the tunnel entirely,
 * so their traffic never passes through this app.
 */
class FirewallService : VpnService() {

    private var tun: ParcelFileDescriptor? = null
    private var drainThread: Thread? = null
    private var onWifi: Boolean? = null
    private lateinit var cm: ConnectivityManager

    // Watch only real (non-VPN) networks; our own tunnel must not count.
    private val netCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(n: Network) = check()
        override fun onLost(n: Network) = check()
        override fun onCapabilitiesChanged(n: Network, caps: NetworkCapabilities) = check()
        private fun check() {
            val wifi = currentIsWifi()
            if (wifi != onWifi && tun != null) { onWifi = wifi; rebuild() }
        }
    }

    override fun onCreate() {
        super.onCreate()
        cm = getSystemService(ConnectivityManager::class.java)
        GeoIp.init(this)
        val req = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            .build()
        cm.registerNetworkCallback(req, netCallback)
        val f = android.content.IntentFilter(Intent.ACTION_PACKAGE_ADDED).apply { addDataScheme("package") }
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(NewApps.watcher, f, RECEIVER_EXPORTED)
        else registerReceiver(NewApps.watcher, f)
        registerReceiver(screenRx, android.content.IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON); addAction(Intent.ACTION_SCREEN_OFF)
        })
    }

    // Re-apply rules when the screen turns on/off, if any app is set to "block when screen off".
    private val screenRx = object : android.content.BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            if (tun != null && Extras.screenOnly(c).isNotEmpty() && !ScreenOff.active(c)) rebuild()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Remember whether Android has us set as Always-on VPN (only knowable from inside the service).
        if (Build.VERSION.SDK_INT >= 29) getSharedPreferences(Rules.PREFS, MODE_PRIVATE).edit()
            .putBoolean("always_on", isAlwaysOn).putBoolean("always_on_known", true).apply()
        try { android.service.quicksettings.TileService.requestListeningState(this,
            android.content.ComponentName(this, FirewallTile::class.java)) } catch (_: Exception) { }
        if (intent?.action == ACTION_STOP) {
            Rules.setStatus(this, "Off"); stopTunnel(); stopSelf(); return START_NOT_STICKY
        }
        rebuild()
        return START_STICKY
    }

    @Synchronized
    private fun rebuild() {
        val wifi = currentIsWifi().also { onWifi = it }
        val strict = Rules.strict(this)
        // Apps blocked by an active schedule: removed from the allow-list (strict) or added to the block-list.
        val sched = Schedules.blockedNow(this)
        val base = Rules.listed(this, wifi)
        // Apps set to "block when screen off", while the screen is off.
        val dark = if (Extras.screenIsOn(this)) emptySet() else Extras.screenOnly(this)
        val temp = Extras.tempAllowed(this)
        val listed = (if (strict) base - sched - dark + temp else base + sched + dark - temp).filter { installed(it) }

        val b = Builder()
            .setSession("Firewall")
            .setBlocking(true)
            .addAddress("10.111.222.1", 32)
            .addAddress("fd00:1:fd00:1::1", 128)
            .addRoute("0.0.0.0", 0)
            .addRoute("::", 0)
            .addDnsServer("10.111.222.2")
        if (Build.VERSION.SDK_INT >= 33) {
            // Allowed IPs bypass the tunnel for every app.
            for (ip in Rules.allowedIps(this)) try {
                val a = InetAddress.getByName(ip)
                b.excludeRoute(android.net.IpPrefix(a, if (a.address.size == 4) 32 else 128))
            } catch (e: Exception) { Log.w(TAG, "bad ip $ip", e) }
        }
        val cut = ScreenOff.active(this)
        if (cut) {
            // Screen-off cut: every app except us goes into the dropping tunnel.
            b.addDisallowedApplication(packageName)
        } else if (strict) {
            // Everything goes into the (dropping) tunnel except allowed apps.
            b.addDisallowedApplication(packageName)
            listed.forEach { b.addDisallowedApplication(it) }
        } else if (listed.isEmpty()) {
            // An empty allow-list would capture EVERY app; capture only ourselves.
            b.addAllowedApplication(packageName)
        } else {
            listed.forEach { b.addAllowedApplication(it) }
        }

        val newTun = try { b.establish() } catch (e: Exception) {
            Log.e(TAG, "establish failed", e); null
        }
        if (newTun == null) {
            Rules.setStatus(this, "Error: VPN permission missing. Turn the firewall off and on.")
            stopSelf(); return
        }

        stopTunnel()
        tun = newTun
        drainThread = Thread {
            val buf = ByteArray(32767)
            try {
                FileInputStream(newTun.fileDescriptor).use { inp ->
                    while (!Thread.interrupted()) {
                        val n = inp.read(buf)
                        if (n < 0) break
                        try { inspect(buf, n) } catch (_: Exception) { }
                    }
                }
            } catch (_: Exception) { }
        }.apply { isDaemon = true; start() }

        val what = (if (sched.isNotEmpty()) "schedule on · " else "") + if (strict) "strict · ${listed.size} app(s) allowed" else "${listed.size} app(s) blocked"
        Rules.setStatus(this, if (cut) "Screen off · all internet blocked" else "${if (wifi) "Wi-Fi" else "Mobile data"} · $what")
    }

    /** Work out which app sent a dropped packet and where it was going. */
    private fun inspect(b: ByteArray, len: Int) {
        if (len < 20) return
        val ver = (b[0].toInt() shr 4) and 0xF
        val proto: Int; val src: InetAddress; val dst: InetAddress; val off: Int
        if (ver == 4) {
            off = (b[0].toInt() and 0xF) * 4
            proto = b[9].toInt() and 0xFF
            src = InetAddress.getByAddress(b.copyOfRange(12, 16))
            dst = InetAddress.getByAddress(b.copyOfRange(16, 20))
        } else if (ver == 6 && len >= 40) {
            off = 40
            proto = b[6].toInt() and 0xFF
            src = InetAddress.getByAddress(b.copyOfRange(8, 24))
            dst = InetAddress.getByAddress(b.copyOfRange(24, 40))
        } else return
        if ((proto != 6 && proto != 17) || len < off + 4) return
        if (proto == 6 && (len < off + 14 || (b[off + 13].toInt() and 0x02) == 0)) return // TCP SYN only
        val sport = ((b[off].toInt() and 0xFF) shl 8) or (b[off + 1].toInt() and 0xFF)
        val dport = ((b[off + 2].toInt() and 0xFF) shl 8) or (b[off + 3].toInt() and 0xFF)

        var host = dst.hostAddress ?: "?"
        if (proto == 17 && dport == 53) dnsName(b, off + 8, len)?.let { host = it }

        val uid = if (Build.VERSION.SDK_INT >= 29) try {
            cm.getConnectionOwnerUid(proto, InetSocketAddress(src, sport), InetSocketAddress(dst, dport))
        } catch (_: Exception) { -1 } else -1
        if (!ScreenOff.active(this)) ActivityLog.add(this, uid, host, dport, proto, GeoIp.country(dst), dst.hostAddress ?: "")
    }

    private fun dnsName(b: ByteArray, start: Int, len: Int): String? {
        var i = start + 12
        val sb = StringBuilder()
        while (i < len) {
            val l = b[i].toInt() and 0xFF
            if (l == 0) return sb.toString().ifEmpty { null }
            if (l > 63 || i + 1 + l > len) return null
            if (sb.isNotEmpty()) sb.append('.')
            sb.append(String(b, i + 1, l, Charsets.US_ASCII))
            i += 1 + l
        }
        return null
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

    override fun onRevoke() {
        Rules.setEnabled(this, false)
        Rules.setStatus(this, "Off (another VPN took over)")
        stopTunnel(); stopSelf()
    }

    override fun onDestroy() {
        try { cm.unregisterNetworkCallback(netCallback) } catch (_: Exception) { }
        try { unregisterReceiver(NewApps.watcher) } catch (_: Exception) { }
        try { unregisterReceiver(screenRx) } catch (_: Exception) { }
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
