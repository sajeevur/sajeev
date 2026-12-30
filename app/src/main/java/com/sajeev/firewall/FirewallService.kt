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
import java.io.FileOutputStream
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
        override fun onLinkPropertiesChanged(n: Network, lp: android.net.LinkProperties) = refreshPrivateDns()
        private fun check() {
            val wifi = currentIsWifi()
            if (wifi != onWifi && tun != null) { onWifi = wifi; rebuild() }
            refreshPrivateDns()
        }
    }

    @Volatile private var dotHost: String? = null
    @Volatile private var dotIps: Set<String> = emptySet()
    private val resolver = java.util.concurrent.Executors.newSingleThreadExecutor()

    private fun refreshPrivateDns() = try { resolver.execute {
        val net = underlying()
        val host = net?.let { cm.getLinkProperties(it)?.privateDnsServerName }?.lowercase()?.trimEnd('.')
        val ips = if (net == null || host == null) emptySet() else try {
            net.getAllByName(host).mapNotNull { it.hostAddress }.toSet()
        } catch (_: Exception) { if (host == dotHost) dotIps else emptySet() }
        val changed = host != dotHost || ips != dotIps
        dotHost = host; dotIps = ips
        if (changed && tun != null) rebuild()
    } } catch (_: java.util.concurrent.RejectedExecutionException) { }

    @Suppress("DEPRECATION")
    private fun underlying(): Network? = cm.allNetworks.filter { n ->
        cm.getNetworkCapabilities(n)?.let {
            !it.hasTransport(NetworkCapabilities.TRANSPORT_VPN) && it.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } == true
    }.let { ns -> ns.firstOrNull { cm.getLinkProperties(it)?.privateDnsServerName != null } ?: ns.firstOrNull() }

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

    // Re-check the rules when the screen turns on/off: "block when screen off" apps, and schedules or
    // temporary allows whose alarm Android may have deferred while the phone was idle.
    private val screenRx = object : android.content.BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            if (tun != null && !ScreenOff.active(c) && desired() != applied) rebuild()
        }
    }

    /** What the tunnel should look like right now; rebuilt only when this changes. */
    private data class Config(val wifi: Boolean, val strict: Boolean, val cut: Boolean,
                              val listed: Set<String>, val ips: Set<String>, val sched: Boolean)
    @Volatile private var applied: Config? = null

    private fun desired(): Config {
        val wifi = currentIsWifi()
        val strict = Rules.strict(this)
        // Apps blocked by an active schedule: removed from the allow-list (strict) or added to the block-list.
        val sched = Schedules.blockedNow(this)
        val base = Rules.listed(this, wifi)
        // Apps set to "block when screen off", while the screen is off.
        val dark = if (Extras.screenIsOn(this)) emptySet() else Extras.screenOnly(this)
        val temp = Extras.tempAllowed(this)
        val listed = (if (strict) base - sched - dark + temp else base + sched + dark - temp).filter { installed(it) }.toSet()
        return Config(wifi, strict, ScreenOff.active(this), listed,
            if (Build.VERSION.SDK_INT >= 33) Rules.allowedIps(this) + dotIps else emptySet(), sched.isNotEmpty())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Started with startForegroundService (e.g. at boot): Android requires startForeground promptly.
        val fg = intent?.getBooleanExtra(EXTRA_FG, false) == true
        if (fg) goForeground()
        // Remember whether Android has us set as Always-on VPN (only knowable from inside the service).
        if (Build.VERSION.SDK_INT >= 29) getSharedPreferences(Rules.PREFS, MODE_PRIVATE).edit()
            .putBoolean("always_on", isAlwaysOn).putBoolean("always_on_known", true).apply()
        try { android.service.quicksettings.TileService.requestListeningState(this,
            android.content.ComponentName(this, FirewallTile::class.java)) } catch (_: Exception) { }
        if (intent?.action == ACTION_STOP) {
            Rules.setStatus(this, "Off"); stopTunnel(); dropForeground(); stopSelf(); return START_NOT_STICKY
        }
        rebuild()
        refreshPrivateDns()
        // Once the VPN is up Android binds to this service as a foreground service, so the
        // temporary notification is no longer needed.
        if (fg) dropForeground()
        return START_STICKY
    }

    private fun goForeground() {
        try {
            val nm = getSystemService(android.app.NotificationManager::class.java)
            nm.createNotificationChannel(android.app.NotificationChannel("starting", "Starting firewall",
                android.app.NotificationManager.IMPORTANCE_MIN))
            val n = android.app.Notification.Builder(this, "starting")
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setContentTitle("Starting firewall…")
                .build()
            if (Build.VERSION.SDK_INT >= 34)
                startForeground(FG_ID, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            else startForeground(FG_ID, n)
        } catch (e: Exception) { Log.w(TAG, "startForeground failed", e) }
    }

    private fun dropForeground() {
        try { stopForeground(STOP_FOREGROUND_REMOVE) } catch (_: Exception) { }
    }

    @Synchronized
    private fun rebuild() {
        val cfg = desired()
        val wifi = cfg.wifi.also { onWifi = it }
        val strict = cfg.strict
        val sched = cfg.sched
        val listed = cfg.listed

        val b = Builder()
            .setSession("Firewall")
            .setBlocking(true)
            .addAddress("10.111.222.1", 32)
            .addAddress("fd00:1:fd00:1::1", 128)
            .addRoute("0.0.0.0", 0)
            .addRoute("::", 0)
            .addDnsServer("10.111.222.2")
        if (Build.VERSION.SDK_INT >= 33) {
            // Allowed IPs bypass the tunnel for every app. Only literal addresses are accepted:
            // a hostname here would trigger a DNS lookup.
            for (ip in cfg.ips) try {
                if (!Rules.isIpLiteral(ip)) { Log.w(TAG, "not an IP address: $ip"); continue }
                val a = InetAddress.getByName(ip)
                b.excludeRoute(android.net.IpPrefix(a, if (a.address.size == 4) 32 else 128))
            } catch (e: Exception) { Log.w(TAG, "bad ip $ip", e) }
        }
        // An app uninstalled since desired() ran would throw and crash the service: skip it instead.
        fun add(pkg: String, allowed: Boolean) = try {
            if (allowed) b.addAllowedApplication(pkg) else b.addDisallowedApplication(pkg); true
        } catch (_: PackageManager.NameNotFoundException) { false }
        val cut = cfg.cut
        if (cut) {
            // Screen-off cut: every app except us goes into the dropping tunnel.
            b.addDisallowedApplication(packageName)
        } else if (strict) {
            // Everything goes into the (dropping) tunnel except allowed apps.
            b.addDisallowedApplication(packageName)
            listed.forEach { add(it, false) }
        } else {
            // An empty allow-list would capture EVERY app, so if none could be added capture only ourselves.
            if (listed.count { add(it, true) } == 0) b.addAllowedApplication(packageName)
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
        applied = cfg
        synchronized(flows) { flows.clear() }
        drainThread = Thread {
            val buf = ByteArray(32767)
            try {
                val out = FileOutputStream(newTun.fileDescriptor)
                FileInputStream(newTun.fileDescriptor).use { inp ->
                    while (!Thread.interrupted()) {
                        val n = inp.read(buf)
                        if (n < 0) break
                        try { inspect(buf, n, out) } catch (_: Exception) { }
                    }
                }
            } catch (_: Exception) { }
        }.apply { isDaemon = true; start() }

        val what = (if (sched) "schedule on · " else "") + if (strict) "strict · ${listed.size} app(s) allowed" else "${listed.size} app(s) blocked"
        Rules.setStatus(this, if (cut) "Screen off · all internet blocked" else "${if (wifi) "Wi-Fi" else "Mobile data"} · $what")
    }

    /** Work out which app sent a dropped packet and where it was going. */
    private fun inspect(b: ByteArray, len: Int, out: FileOutputStream) {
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

        if (proto == 17 && dport == 53) dotHost?.let { if (answerPrivateDns(b, len, ver, off, it, out)) return }

        // A blocked app streaming over UDP (e.g. QUIC) sends a packet after packet on one flow.
        // Count the flow, not each packet, so we don't do an owner lookup (a system call) per packet.
        if (proto == 17 && dport != 53) {
            val now = System.currentTimeMillis()
            val k = "${dst.hostAddress}|$dport|$sport"
            val seen = synchronized(flows) {
                val last = flows[k]
                if (last != null && now - last < 10_000) true else { flows[k] = now; false }
            }
            if (seen) return
        }

        var host = dst.hostAddress ?: "?"
        if (proto == 17 && dport == 53) dnsName(b, off + 8, len)?.let { host = it }

        val uid = if (Build.VERSION.SDK_INT >= 29) try {
            cm.getConnectionOwnerUid(proto, InetSocketAddress(src, sport), InetSocketAddress(dst, dport))
        } catch (_: Exception) { -1 } else -1
        if (!ScreenOff.active(this)) ActivityLog.add(this, uid, host, dport, proto, GeoIp.country(dst), dst.hostAddress ?: "")
    }

    /** Recently seen UDP flows; oldest dropped past 512. Guarded by its own lock. */
    private val flows = object : LinkedHashMap<String, Long>(64, 0.75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<String, Long>?) = size > 512
    }

    private fun answerPrivateDns(b: ByteArray, len: Int, ver: Int, off: Int, host: String, out: FileOutputStream): Boolean {
        val d = off + 8
        if (len < d + 12) return false
        var i = d + 12
        val sb = StringBuilder()
        while (true) {
            if (i >= len) return false
            val l = b[i].toInt() and 0xFF
            if (l == 0) { i++; break }
            if (l > 63 || i + 1 + l > len) return false
            if (sb.isNotEmpty()) sb.append('.')
            sb.append(String(b, i + 1, l, Charsets.US_ASCII)); i += 1 + l
        }
        if (i + 4 > len) return false
        val name = sb.toString().lowercase()
        if (name != host && !name.endsWith(".$host")) return false
        val ips = dotIps
        if (name == host && ips.isEmpty()) return false
        val qtype = ((b[i].toInt() and 0xFF) shl 8) or (b[i + 1].toInt() and 0xFF)
        val qEnd = i + 4
        val answers = if (name != host) emptyList() else ips.mapNotNull { runCatching { InetAddress.getByName(it) }.getOrNull() }
            .filter { (qtype == 1 && it.address.size == 4) || (qtype == 28 && it.address.size == 16) }.take(16)

        val dns = java.io.ByteArrayOutputStream()
        dns.write(b, d, 2)
        dns.write(byteArrayOf(0x81.toByte(), 0x80.toByte(), 0, 1, 0, answers.size.toByte(), 0, 0, 0, 0))
        dns.write(b, d + 12, qEnd - d - 12)
        for (a in answers) {
            dns.write(byteArrayOf(0xC0.toByte(), 0x0C, 0, qtype.toByte(), 0, 1, 0, 0, 0x01, 0x2C, 0, a.address.size.toByte()))
            dns.write(a.address)
        }
        val payload = dns.toByteArray()
        val udpLen = 8 + payload.size
        val u = if (ver == 4) 20 else 40
        val p = ByteArray(u + udpLen)
        if (ver == 4) {
            p[0] = 0x45; put16(p, 2, p.size); p[8] = 64; p[9] = 17
            System.arraycopy(b, 16, p, 12, 4); System.arraycopy(b, 12, p, 16, 4)
            put16(p, 10, fold(sum(p, 0, 20, 0)))
        } else {
            p[0] = 0x60; put16(p, 4, udpLen); p[6] = 17; p[7] = 64
            System.arraycopy(b, 24, p, 8, 16); System.arraycopy(b, 8, p, 24, 16)
        }
        System.arraycopy(b, off + 2, p, u, 2); System.arraycopy(b, off, p, u + 2, 2)
        put16(p, u + 4, udpLen)
        System.arraycopy(payload, 0, p, u + 8, payload.size)
        val pseudo = if (ver == 4) sum(p, 12, 8, 17L + udpLen) else sum(p, 8, 32, 17L + udpLen)
        put16(p, u + 6, fold(sum(p, u, udpLen, pseudo)).let { if (it == 0) 0xFFFF else it })
        out.write(p)
        return true
    }

    private fun put16(p: ByteArray, at: Int, v: Int) { p[at] = (v shr 8).toByte(); p[at + 1] = v.toByte() }

    private fun sum(p: ByteArray, from: Int, n: Int, init: Long): Long {
        var s = init; var i = from
        while (i + 1 < from + n) { s += ((p[i].toInt() and 0xFF) shl 8) or (p[i + 1].toInt() and 0xFF); i += 2 }
        if (i < from + n) s += (p[i].toInt() and 0xFF) shl 8
        return s
    }

    private fun fold(s0: Long): Int {
        var s = s0
        while (s shr 16 != 0L) s = (s and 0xFFFF) + (s shr 16)
        return s.inv().toInt() and 0xFFFF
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
        tun = null; applied = null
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
        resolver.shutdownNow()
        stopTunnel(); super.onDestroy()
    }

    companion object {
        private const val TAG = "Firewall"
        private const val ACTION_STOP = "stop"
        private const val EXTRA_FG = "fg"
        private const val FG_ID = 3

        /**
         * Start or re-apply rules. While the VPN is up Android binds to this service as a foreground
         * service, so startService works. When it isn't (e.g. at boot), Android 8+ refuses
         * startService from the background, so fall back to startForegroundService.
         */
        fun start(c: Context, foreground: Boolean = false) {
            val i = Intent(c, FirewallService::class.java)
            if (!foreground) try { c.startService(i); return } catch (e: IllegalStateException) {
                Log.w(TAG, "startService refused, retrying as foreground", e)
            }
            try { c.startForegroundService(i.putExtra(EXTRA_FG, true)) }
            catch (e: Exception) { Log.e(TAG, "could not start firewall", e) }
        }

        fun stop(c: Context) {
            // If Android refuses, the service isn't running anyway (a running VPN keeps it foreground).
            try { c.startService(Intent(c, FirewallService::class.java).setAction(ACTION_STOP)) }
            catch (e: IllegalStateException) { Log.w(TAG, "stop: service not running", e) }
        }
    }
}
