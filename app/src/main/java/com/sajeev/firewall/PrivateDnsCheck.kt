package com.sajeev.firewall

import java.io.ByteArrayOutputStream
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.locks.Condition
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.random.Random

/**
 * Android tests the phone's Private DNS server from inside every VPN and shows "no internet" when that
 * fails. This passes that one test: the server's name resolves to [SERVER], and connections made to it
 * right after such a lookup are relayed, still encrypted, to the real server. Apps are always refused.
 */
class PrivateDnsCheck(
    val host: String,
    private val isApp: (proto: Int, srcPort: Int, dst: String, dstPort: Int) -> Boolean,
    private val dial: (host: String) -> Socket,
    private val send: (ByteArray) -> Unit,
) {
    private class Conn(val port: Int, @Volatile var rcv: Int) {
        @Volatile var snd = Random.nextInt()
        @Volatile var up: Socket? = null
        @Volatile var ready = false
        @Volatile var done = false
        var uploaded = 0
        var acked = snd
        var window = 0
        val lock = ReentrantLock()
        val changed: Condition = lock.newCondition()
    }

    private val conns = ConcurrentHashMap<Int, Conn>()
    @Volatile var windowMs = 10_000L
    @Volatile private var openUntil = now() - 1
    private val openings = ArrayDeque<Long>()
    @Volatile private var closed = false

    /** Handles an IPv4 packet if it belongs to the test; false means treat it as blocked traffic. */
    fun handle(b: ByteArray, len: Int, proto: Int, off: Int): Boolean = when {
        proto == UDP && len >= off + 8 && get16(b, off + 2) == 53 -> lookup(b, len, off)
        proto == TCP && len >= off + 20 && get16(b, off + 2) == PORT && isServer(b) -> { segment(b, len, off); true }
        else -> false
    }

    fun close() { closed = true; conns.values.forEach { drop(it) } }

    private fun lookup(b: ByteArray, len: Int, off: Int): Boolean {
        val dns = off + 8
        if (len < dns + 12) return false
        var i = dns + 12
        val labels = ArrayList<String>()
        while (true) {
            if (i >= len) return false
            val n = b[i].toInt() and 0xFF
            if (n == 0) { i++; break }
            if (n > 63 || i + 1 + n > len) return false
            labels.add(String(b, i + 1, n, Charsets.US_ASCII)); i += 1 + n
        }
        if (i + 4 > len) return false
        val name = labels.joinToString(".").lowercase()
        if (name != host && !name.endsWith(".$host")) return false
        if (isApp(UDP, get16(b, off), RESOLVER, 53)) return false
        val answer = name == host && get16(b, i) == 1
        if (name == host) openWindow()

        val r = ByteArrayOutputStream()
        r.write(b, dns, 2)
        r.write(byteArrayOf(0x81.toByte(), 0x80.toByte(), 0, 1, 0, if (answer) 1 else 0, 0, 0, 0, 0))
        r.write(b, dns + 12, i + 4 - dns - 12)
        if (answer) { r.write(byteArrayOf(0xC0.toByte(), 12, 0, 1, 0, 1, 0, 0, 0, 0, 0, 4)); r.write(SERVER_BYTES) }
        val payload = r.toByteArray()
        val p = ip(b, UDP, 8 + payload.size)
        System.arraycopy(b, off + 2, p, 20, 2); System.arraycopy(b, off, p, 22, 2)
        put16(p, 24, 8 + payload.size)
        System.arraycopy(payload, 0, p, 28, payload.size)
        val sum = checksum(p, 12, p.size - 12, UDP.toLong() + p.size - 20)
        put16(p, 26, if (sum == 0) 0xFFFF else sum)
        send(p)
        return true
    }

    private fun openWindow() {
        val now = now()
        if (openUntil - now > windowMs / 2) return
        while (openings.isNotEmpty() && now - openings.first() > HOUR_MS) openings.removeFirst()
        if (openings.size >= MAX_PER_HOUR) return
        openings.addLast(now)
        openUntil = now + windowMs
    }

    private fun segment(b: ByteArray, len: Int, off: Int) {
        val port = get16(b, off)
        val seq = get32(b, off + 4)
        val data = off + ((b[off + 12].toInt() and 0xF0) shr 2)
        val flags = b[off + 13].toInt()
        val n = len - data
        val c = conns[port]
        if (flags and RST != 0) { c?.let { drop(it) }; return }
        if (flags and SYN != 0) {
            if (c != null && c.rcv == seq + 1) return
            c?.let { drop(it) }
            open(port, seq)
            return
        }
        if (c == null || !c.ready) { if (n > 0 || flags and FIN != 0) reset(port, get32(b, off + 8), seq + n); return }
        c.lock.withLock {
            if (get32(b, off + 8) - c.acked > 0) c.acked = get32(b, off + 8)
            c.window = get16(b, off + 14)
            c.changed.signalAll()
        }
        if (n > 0) {
            if (seq == c.rcv) {
                c.uploaded += n
                spent.addAndGet(n + PER_PACKET)
                if (c.uploaded > MAX_UPLOAD) { reset(port, c.snd, c.rcv); drop(c); return }
                try { c.up!!.getOutputStream().write(b, data, n) } catch (_: Exception) { reset(port, c.snd, c.rcv); drop(c); return }
                c.rcv += n
            }
            tcp(port, c.snd, c.rcv, ACK)
        }
        if (flags and FIN != 0 && seq + n == c.rcv) {
            c.rcv++
            tcp(port, c.snd, c.rcv, FIN or ACK)
            drop(c)
        }
    }

    private fun open(port: Int, seq: Int) {
        val until = openUntil
        if (closed || now() > until || conns.size >= MAX_CONNS || isApp(TCP, port, SERVER, PORT)) { reset(port, 0, seq + 1); return }
        val c = Conn(port, seq + 1)
        conns[port] = c
        Thread({ relay(c, until) }, "private-dns-check").apply { isDaemon = true; start() }
    }

    private fun relay(c: Conn, deadline: Long) {
        try {
            val up = dial(host)
            c.up = up
            spent.addAndGet(PER_CONN)
            if (c.done) return
            c.ready = true
            tcp(c.port, c.snd++, c.rcv, SYN or ACK)
            val buf = ByteArray(MSS)
            while (true) {
                up.soTimeout = (deadline - now()).toInt().coerceAtLeast(1)
                val n = up.getInputStream().read(buf)
                if (n < 0) break
                spent.addAndGet(PER_PACKET)
                c.lock.withLock {
                    while (c.snd + n - c.acked > c.window && !c.done) {
                        if (now() > deadline) return
                        c.changed.await(500, TimeUnit.MILLISECONDS)
                    }
                    if (c.done) return
                    c.snd += n
                }
                tcp(c.port, c.snd - n, c.rcv, PSH or ACK, buf, n)
            }
            if (!c.done) tcp(c.port, c.snd++, c.rcv, FIN or ACK)
        } catch (_: Exception) {
            if (!c.done) reset(c.port, c.snd, c.rcv)
        } finally { drop(c) }
    }

    private fun drop(c: Conn) {
        c.lock.withLock { c.done = true; c.changed.signalAll() }
        conns.remove(c.port, c)
        try { c.up?.close() } catch (_: Exception) { }
    }

    private fun reset(port: Int, seq: Int, ack: Int) = tcp(port, seq, ack, RST or ACK)

    private fun tcp(port: Int, seq: Int, ack: Int, flags: Int, data: ByteArray? = null, n: Int = 0) {
        val head = if (flags and SYN != 0) 24 else 20
        val p = ip(null, TCP, head + n)
        put16(p, 20, PORT); put16(p, 22, port)
        put16(p, 24, seq ushr 16); put16(p, 26, seq); put16(p, 28, ack ushr 16); put16(p, 30, ack)
        p[32] = (head shl 2).toByte(); p[33] = flags.toByte(); put16(p, 34, 0xFFFF)
        if (head == 24) { p[40] = 2; p[41] = 4; put16(p, 42, MSS) }
        if (data != null) System.arraycopy(data, 0, p, 20 + head, n)
        put16(p, 36, checksum(p, 12, p.size - 12, TCP.toLong() + p.size - 20))
        try { send(p) } catch (_: Exception) { }
    }

    /** An IPv4 packet from the server to the phone, or a reply to [query] if given. */
    private fun ip(query: ByteArray?, proto: Int, size: Int): ByteArray {
        val p = ByteArray(20 + size)
        p[0] = 0x45; put16(p, 2, p.size); p[8] = 64; p[9] = proto.toByte()
        if (query != null) { System.arraycopy(query, 16, p, 12, 4); System.arraycopy(query, 12, p, 16, 4) }
        else { System.arraycopy(SERVER_BYTES, 0, p, 12, 4); System.arraycopy(PHONE_BYTES, 0, p, 16, 4) }
        put16(p, 10, checksum(p, 0, 20, 0))
        return p
    }

    private fun now() = System.nanoTime() / 1_000_000
    private fun isServer(b: ByteArray) = (0..3).all { b[16 + it] == SERVER_BYTES[it] }
    private fun get16(p: ByteArray, at: Int) = ((p[at].toInt() and 0xFF) shl 8) or (p[at + 1].toInt() and 0xFF)
    private fun get32(p: ByteArray, at: Int) = (get16(p, at) shl 16) or get16(p, at + 2)
    private fun put16(p: ByteArray, at: Int, v: Int) { p[at] = (v shr 8).toByte(); p[at + 1] = v.toByte() }
    private fun checksum(p: ByteArray, from: Int, n: Int, init: Long): Int {
        var s = init
        for (k in 0 until n) s += (p[from + k].toLong() and 0xFF) shl (if (k % 2 == 0) 8 else 0)
        while (s shr 16 != 0L) s = (s and 0xFFFF) + (s shr 16)
        return s.inv().toInt() and 0xFFFF
    }

    companion object {
        const val PHONE = "10.111.222.1"
        const val RESOLVER = "10.111.222.2"
        const val SERVER = "10.111.222.3"
        const val PORT = 853
        private val PHONE_BYTES = byteArrayOf(10, 111, 222.toByte(), 1)
        private val SERVER_BYTES = byteArrayOf(10, 111, 222.toByte(), 3)
        private const val TCP = 6
        private const val UDP = 17
        private const val FIN = 1
        private const val SYN = 2
        private const val RST = 4
        private const val PSH = 8
        private const val ACK = 16
        private const val MSS = 1300
        private const val MAX_CONNS = 6
        private const val MAX_UPLOAD = 32 * 1024
        const val SLOW_WINDOW_MS = 25_000L
        private const val HOUR_MS = 3600_000L
        private const val MAX_PER_HOUR = 30
        private const val PER_CONN = 800L
        private const val PER_PACKET = 100L

        /** At most how many bytes this app has uploaded; Android may bill them to apps using the VPN. */
        val spent = AtomicLong()
    }
}
