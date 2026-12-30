package com.sajeev.firewall

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.Log
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * No-root firewall. Blocked apps are routed into a local VPN tunnel whose
 * packets are dropped (and logged); allowed apps bypass the tunnel entirely,
 * so their traffic never passes through this app.
 */
class FirewallService : VpnService() {

    @Volatile private var tun: ParcelFileDescriptor? = null
    @Volatile private var upAt = 0L
    @Volatile private var closed = false
    private var drainThread: Thread? = null
    private lateinit var cm: ConnectivityManager

    private val worker = Executors.newSingleThreadExecutor()
    private val background = Executors.newSingleThreadScheduledExecutor()
    private val checkQueued = AtomicBoolean(false)

    private fun post(task: () -> Unit) = try {
        worker.execute { try { task() } catch (e: Exception) { Log.e(TAG, "task failed", e) } }
    } catch (_: RejectedExecutionException) { }

    private fun later(seconds: Long, task: () -> Unit): ScheduledFuture<*>? = try {
        background.schedule({ try { task() } catch (e: Exception) { Log.e(TAG, "task failed", e) } }, seconds, TimeUnit.SECONDS)
    } catch (_: RejectedExecutionException) { null }

    private fun queueCheck() {
        if (checkQueued.compareAndSet(false, true)) post {
            checkQueued.set(false)
            val t = tun ?: return@post
            if (desired() != applied) rebuild()
            else if (privateDnsHost() != dnsCheck?.host) { passPrivateDnsCheck(t); watchPrivateDns(RETRY_S) }
        }
    }

    // Watch only real (non-VPN) networks; our own tunnel must not count.
    private inner class NetWatch : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(n: Network) { queueCheck(); watchPrivateDns(RETRY_S) }
        override fun onLost(n: Network) = queueCheck()
        override fun onCapabilitiesChanged(n: Network, caps: NetworkCapabilities) = queueCheck()
        override fun onLinkPropertiesChanged(n: Network, lp: LinkProperties) = queueCheck()
    }
    private val netCallback = NetWatch()
    private val defaultCallback = NetWatch()

    @Suppress("DEPRECATION")
    private fun underlying(): Network? {
        fun real(n: Network) = cm.getNetworkCapabilities(n)?.let {
            !it.hasTransport(NetworkCapabilities.TRANSPORT_VPN) && it.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } == true
        return cm.activeNetwork?.takeIf { real(it) } ?: cm.allNetworks.firstOrNull { real(it) }
    }

    @Volatile private var dnsCheck: PrivateDnsCheck? = null
    private var dnsWatch: ScheduledFuture<*>? = null

    private fun privateDnsHost(): String? = if (Build.VERSION.SDK_INT < 29) null
        else underlying()?.let { cm.getLinkProperties(it)?.privateDnsServerName }?.lowercase()?.trimEnd('.')

    private fun passPrivateDnsCheck(t: ParcelFileDescriptor) {
        dnsCheck?.close()
        val out = FileOutputStream(t.fileDescriptor)
        dnsCheck = privateDnsHost()?.let { PrivateDnsCheck(it, ::isApp, ::dialPrivateDns) { p -> out.write(p) } }
    }

    /** Asks Android to test again while it still reports the VPN as having no internet. */
    @Synchronized
    private fun watchPrivateDns(seconds: Long) {
        dnsWatch?.cancel(false)
        dnsWatch = later(seconds) {
            val failing = if (dnsCheck == null) emptyList() else failingVpns()
            val testing = SystemClock.elapsedRealtime() - upAt < SETTLE_S * 1000
            if (!testing && failing.isNotEmpty()) {
                dnsCheck?.windowMs = PrivateDnsCheck.SLOW_WINDOW_MS
                failing.forEach { cm.reportNetworkConnectivity(it, true) }
            }
            watchPrivateDns(if (failing.isEmpty()) IDLE_S else if (testing) SETTLE_S else minOf(seconds * 3, IDLE_S))
        }
    }

    @Suppress("DEPRECATION")
    private fun failingVpns(): List<Network> {
        fun ok(n: Network) = cm.getNetworkCapabilities(n)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        if (underlying()?.let { ok(it) } != true) return emptyList()
        return cm.allNetworks.filter { cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true && !ok(it) }
    }

    private fun isApp(proto: Int, port: Int, dst: String, dstPort: Int): Boolean = try {
        cm.getConnectionOwnerUid(proto, InetSocketAddress(PrivateDnsCheck.PHONE, port), InetSocketAddress(dst, dstPort)) >=
            android.os.Process.FIRST_APPLICATION_UID
    } catch (_: Exception) { true }

    private fun dialPrivateDns(host: String): Socket {
        val net = underlying() ?: throw IOException("no network")
        var error: Exception = IOException("no address for $host")
        for (ip in net.getAllByName(host).take(4)) {
            val s = net.socketFactory.createSocket()
            try {
                protect(s)
                s.connect(InetSocketAddress(ip, PrivateDnsCheck.PORT), 4000)
                return s
            } catch (e: Exception) { s.close(); error = e }
        }
        throw error
    }

    override fun onCreate() {
        super.onCreate()
        cm = getSystemService(ConnectivityManager::class.java)
        live = this
        GeoIp.init(this)
        val req = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            .build()
        cm.registerNetworkCallback(req, netCallback)
        cm.registerDefaultNetworkCallback(defaultCallback)
        val f = android.content.IntentFilter(Intent.ACTION_PACKAGE_ADDED).apply { addDataScheme("package") }
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(pkgRx, f, RECEIVER_EXPORTED)
        else registerReceiver(pkgRx, f)
        registerReceiver(screenRx, android.content.IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON); addAction(Intent.ACTION_SCREEN_OFF)
        })
    }

    // Re-check the rules when the screen turns on/off: "block when screen off" apps, and schedules or
    // temporary allows whose alarm Android may have deferred while the phone was idle.
    private val screenRx = object : android.content.BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = queueCheck()
    }

    private val pkgRx = object : android.content.BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            NewApps.watcher.onReceive(c, i)
            queueCheck()
            post { applied?.let { watchLeaks(it) } }
        }
    }

    /** What the tunnel should look like right now; rebuilt only when this changes. */
    private data class Config(val wifi: Boolean, val strict: Boolean, val cut: Boolean,
                              val listed: Map<String, Int>, val ips: Set<String>, val sched: Boolean)
    @Volatile private var applied: Config? = null
    private var lastListed = emptyMap<String, Int>()
    private var repeatEntry = false

    private fun desired(): Config {
        val wifi = currentIsWifi()
        val strict = Rules.strict(this)
        val ips = if (Build.VERSION.SDK_INT >= 33) Rules.allowedIps(this) else emptySet()
        if (ScreenOff.active(this)) return Config(wifi, strict, true, emptyMap(), ips, false)
        // Apps blocked by an active schedule: removed from the allow-list (strict) or added to the block-list.
        val sched = Schedules.blockedNow(this)
        val base = Rules.listed(this, wifi)
        // Apps set to "block when screen off", while the screen is off.
        val dark = if (Extras.screenIsOn(this)) emptySet() else Extras.screenOnly(this)
        val temp = Extras.tempAllowed(this)
        val listed = (if (strict) base - sched - dark + temp else base + sched + dark - temp).mapNotNull { p -> uidOf(p)?.let { p to it } }.toMap()
        return Config(wifi, strict, false, listed, ips, sched.isNotEmpty())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Started with startForegroundService (e.g. at boot): Android requires startForeground promptly.
        val fg = intent?.getBooleanExtra(EXTRA_FG, false) == true
        if (fg) goForeground()
        if (intent?.action == SERVICE_INTERFACE) Rules.setEnabled(this, true)
        try { android.service.quicksettings.TileService.requestListeningState(this,
            android.content.ComponentName(this, FirewallTile::class.java)) } catch (_: Exception) { }
        if (intent?.action == ACTION_STOP) {
            Guard.off(this)
            post { shutTunnel(); Rules.setStatus(this, "Off"); dropForeground(); stopSelf(startId) }
            return START_NOT_STICKY
        }
        post {
            if (tun == null || desired() != applied) rebuild()
            // Once the VPN is up Android binds to this service as a foreground service, so the
            // temporary notification is no longer needed.
            if (fg) dropForeground()
        }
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
        if (closed) return
        val cfg = desired()
        val wifi = cfg.wifi
        val strict = cfg.strict
        val sched = cfg.sched
        val listed = cfg.listed.keys

        val b = Builder()
            .setSession("Firewall")
            .setBlocking(true)
            .addAddress(PrivateDnsCheck.PHONE, 32)
            .addAddress("fd00:1:fd00:1::1", 128)
            .addRoute("0.0.0.0", 0)
            .addRoute("::", 0)
            .addDnsServer(PrivateDnsCheck.RESOLVER)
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

        // Android keeps the old UIDs when the package list is unchanged, which misses a reinstalled app.
        // Repeating one entry makes the list differ, so the UIDs are worked out again.
        val moved = cfg.listed != lastListed && listed == lastListed.keys
        val repeat = repeatEntry != moved
        if (repeat) {
            if (cut || strict) b.addDisallowedApplication(packageName) else listed.firstOrNull()?.let { add(it, true) }
        }

        val newTun = try { b.establish() } catch (e: Exception) {
            Log.e(TAG, "establish failed", e); null
        }
        if (newTun == null) {
            applied = null
            if (tun != null) Rules.setStatus(this, "Error: the latest change could not be applied")
            else { Rules.setStatus(this, "Error: Android refused to start the firewall VPN"); stopSelf() }
            return
        }

        val first = tun == null
        stopTunnel()
        tun = newTun
        applied = cfg
        lastListed = cfg.listed; repeatEntry = repeat
        upAt = SystemClock.elapsedRealtime()
        synchronized(flows) { flows.clear() }
        passPrivateDnsCheck(newTun)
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

        val what = (if (sched) "schedule on · " else "") + if (strict) "strict · ${listed.size} app(s) allowed" else "${listed.size} app(s) blocked"
        Rules.setStatus(this, if (cut) "Screen off · all internet blocked" else "${if (wifi) "Wi-Fi" else "Mobile data"} · $what")
        onChange?.invoke()
        if (first && Rules.isEnabled(this)) Guard.on(this)
        watchLeaks(cfg)
        watchPrivateDns(40)
    }

    private var leakTask: ScheduledFuture<*>? = null

    private fun watchLeaks(cfg: Config) {
        leakTask?.cancel(false)
        val blocked = LeakCheck.blockedUids(this, cfg.strict || cfg.cut, cfg.listed.keys)
        LeakCheck.keep(blocked)
        leakTask = later(60) { LeakCheck.track(this, blocked) }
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
        if (ver == 4 && dnsCheck?.handle(b, len, proto, off) == true) return
        if ((proto != 6 && proto != 17) || len < off + 4) return
        if (proto == 6 && (len < off + 14 || (b[off + 13].toInt() and 0x02) == 0)) return // TCP SYN only
        val sport = ((b[off].toInt() and 0xFF) shl 8) or (b[off + 1].toInt() and 0xFF)
        val dport = ((b[off + 2].toInt() and 0xFF) shl 8) or (b[off + 3].toInt() and 0xFF)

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

    /** True if the network carrying traffic right now is Wi-Fi (or Ethernet); VPNs ignored. */
    private fun currentIsWifi(): Boolean = underlying()?.let { cm.getNetworkCapabilities(it) }?.let {
        it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || it.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    } == true

    private fun uidOf(pkg: String): Int? = try {
        packageManager.getApplicationInfo(pkg, 0).uid
    } catch (_: PackageManager.NameNotFoundException) { null }

    @Synchronized
    private fun stopTunnel() {
        drainThread?.interrupt(); drainThread = null
        dnsCheck?.close(); dnsCheck = null
        try { tun?.close() } catch (_: Exception) { }
        tun = null; applied = null
    }

    private fun shutTunnel() { stopTunnel(); LeakCheck.keep(emptySet()); onChange?.invoke() }

    override fun onRevoke() {
        Rules.setEnabled(this, false)
        Rules.setStatus(this, "Off (another VPN took over)")
        Guard.off(this)
        closed = true
        shutTunnel(); stopSelf()
    }

    override fun onDestroy() {
        closed = true
        worker.shutdownNow(); background.shutdownNow()
        try { cm.unregisterNetworkCallback(netCallback) } catch (_: Exception) { }
        try { cm.unregisterNetworkCallback(defaultCallback) } catch (_: Exception) { }
        try { unregisterReceiver(pkgRx) } catch (_: Exception) { }
        try { unregisterReceiver(screenRx) } catch (_: Exception) { }
        if (live === this) live = null
        shutTunnel(); super.onDestroy()
    }

    companion object {
        private const val TAG = "Firewall"
        private const val ACTION_STOP = "stop"
        private const val EXTRA_FG = "fg"
        private const val FG_ID = 3
        private const val RETRY_S = 4L
        private const val SETTLE_S = 15L
        private const val IDLE_S = 900L

        @Volatile private var live: FirewallService? = null
        @Volatile var onChange: (() -> Unit)? = null

        val running get() = live?.tun != null
        /** Milliseconds since the VPN was last (re)established. */
        val upFor get() = live?.let { SystemClock.elapsedRealtime() - it.upAt } ?: 0L
        /** Null when it can't be known: before Android 10, or while the service isn't running. */
        fun alwaysOn(): Boolean? = if (Build.VERSION.SDK_INT >= 29) try { live?.isAlwaysOn } catch (_: Exception) { null } else null
        fun lockdown(): Boolean = Build.VERSION.SDK_INT >= 29 && try { live?.isLockdownEnabled == true } catch (_: Exception) { false }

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
