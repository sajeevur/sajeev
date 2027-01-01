package com.sajeev.firewall

import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.StandardSocketOptions
import java.nio.ByteBuffer
import java.nio.channels.DatagramChannel
import java.nio.channels.SelectableChannel
import java.nio.channels.SelectionKey
import java.nio.channels.Selector
import java.nio.channels.SocketChannel
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.TimeUnit
import kotlin.random.Random

class Forwarder(
    private val write: (ByteArray, Int) -> Unit,
    private val destination: (InetAddress, Int) -> InetSocketAddress?,
) {
    private class Packet { val b = ByteArray(MAX_PACKET); var len = 0; var owner = 0 }
    private class Early(val seq: Int, val b: ByteArray, val fin: Boolean)
    private data class Key(val proto: Int, val port: Int, val peerPort: Int, val hi: Long, val lo: Long)

    private val selector = Selector.open()
    private val free = ArrayBlockingQueue<Packet>(BUFFERS).apply { repeat(BUFFERS) { add(Packet()) } }
    private val inbox = ConcurrentLinkedQueue<Packet>()
    private val tasks = ConcurrentLinkedQueue<() -> Unit>()
    private val flows = HashMap<Key, Flow>()
    private var allowed: (owner: Int) -> Boolean = { false }
    private val unacked = LinkedHashSet<Tcp>()
    private val ackDue = ArrayList<Tcp>()
    private val out = ByteArray(MAX_PACKET)
    private val datagram = ByteBuffer.allocate(65536)
    private var sweepAt = 0L
    @Volatile private var closed = false
    private val thread = Thread({ run() }, "forwarder").apply { isDaemon = true; start() }

    val alive get() = thread.isAlive
    @Volatile var open = 0; private set

    fun packet(b: ByteArray, len: Int, owner: Int) {
        if (closed || len > MAX_PACKET) return
        val p = free.poll() ?: free.poll(200, TimeUnit.MILLISECONDS) ?: return
        System.arraycopy(b, 0, p.b, 0, len); p.len = len; p.owner = owner
        inbox.add(p)
        selector.wakeup()
    }

    fun keep(rule: (owner: Int) -> Boolean) {
        tasks.add { allowed = rule; flows.values.filter { !rule(it.owner) }.forEach { it.abort() } }
        selector.wakeup()
    }

    fun close() { closed = true; selector.wakeup() }

    private fun run() {
        while (!closed) try { turn() }
            catch (_: Exception) { Thread.sleep(20) }
            catch (_: OutOfMemoryError) { dropAll() }
        dropAll()
        try { selector.close() } catch (_: Exception) { }
    }

    private fun dropAll() = flows.values.toList().forEach { it.drop() }

    private fun turn() {
        if (inbox.isEmpty() && tasks.isEmpty()) selector.select(wait()) else selector.selectNow()
        while (true) (tasks.poll() ?: break)()
        for (i in 0 until BUFFERS) {
            val p = inbox.poll() ?: break
            try { accept(p) } catch (_: Exception) { } finally { free.add(p) }
        }
        if (ackDue.isNotEmpty()) { ackDue.forEach { it.sendDueAck() }; ackDue.clear() }
        val it = selector.selectedKeys().iterator()
        while (it.hasNext()) {
            val k = it.next(); it.remove()
            val f = k.attachment() as Flow
            try { if (k.isValid) f.ready(k) } catch (_: Exception) { f.abort() }
        }
        if (ackDue.isNotEmpty()) { ackDue.forEach { it.sendDueAck() }; ackDue.clear() }
        val now = now()
        if (unacked.isNotEmpty()) unacked.filter { now >= it.resendAt }.forEach { it.resend() }
        if (now >= sweepAt) { sweepAt = now + SWEEP_MS; flows.values.toList().forEach { it.sweep(now) } }
        open = flows.size
    }

    private fun wait(): Long {
        val now = now()
        val next = unacked.minOfOrNull { it.resendAt } ?: if (flows.isEmpty()) return 0 else sweepAt
        return (next - now).coerceIn(1, SWEEP_MS)
    }

    private fun accept(p: Packet) {
        val b = p.b
        val v6 = (b[0].toInt() shr 4) and 0xF == 6
        if (!v6 && get16(b, 6) and 0x3FFF != 0) return
        val off = if (v6) 40 else (b[0].toInt() and 0xF) * 4
        val proto = b[if (v6) 6 else 9].toInt() and 0xFF
        val len = minOf(p.len, if (v6) 40 + get16(b, 4) else get16(b, 2))
        if (proto == TCP && len >= off + 20) tcp(b, len, off, v6, p.owner)
        else if (proto == UDP && len >= off + 8) udp(b, len, off, v6, p.owner)
    }

    private fun peer(b: ByteArray, v6: Boolean): InetAddress =
        InetAddress.getByAddress(if (v6) b.copyOfRange(24, 40) else b.copyOfRange(16, 20))

    private fun tcp(b: ByteArray, len: Int, off: Int, v6: Boolean, owner: Int) {
        val key = if (v6) Key(6, get16(b, off), get16(b, off + 2), get64(b, 24), get64(b, 32))
            else Key(4, get16(b, off), get16(b, off + 2), 0, get32(b, 16).toLong())
        val flags = b[off + 13].toInt()
        val data = off + ((b[off + 12].toInt() and 0xF0) shr 2)
        val n = len - data
        if (n < 0) return
        val c = flows[key] as Tcp?
        if (flags and SYN != 0) {
            if (flags and ACK != 0) return
            if (c != null && c.first == get32(b, off + 4)) { c.repeatedSyn(); return }
            c?.drop()
            if (allowed(owner)) Tcp(key, owner, b, data, off, v6).connect(peer(b, v6), get16(b, off + 2))
        } else if (c == null) {
            if (flags and RST == 0 && (n > 0 || flags and FIN != 0)) refuse(b, off, v6, get32(b, off + 4) + n + (flags and FIN))
        } else try { c.segment(b, data, n, flags, get32(b, off + 4), get32(b, off + 8), get16(b, off + 14)) }
            catch (_: Exception) { c.abort() }
    }

    private fun refuse(b: ByteArray, off: Int, v6: Boolean, ack: Int) =
        Tcp(Key(0, 0, 0, 0, 0), 0, b, off + 20, off, v6).send(RST or ACK, get32(b, off + 8), ack, 0)

    private abstract inner class Flow(val key: Key, val owner: Int) {
        var used = now()
        protected var sk: SelectionKey? = null
        private var ops = 0

        abstract fun ready(k: SelectionKey)
        abstract fun sweep(now: Long)
        abstract fun abort()
        open fun drop() { if (flows[key] === this) flows.remove(key); sk?.cancel() }

        protected fun wants(op: Int) = ops and op != 0
        protected fun want(op: Int, on: Boolean) {
            val o = if (on) ops or op else ops and op.inv()
            if (o != ops) { ops = o; sk?.interestOps(o) }
        }
        protected fun register(ch: SelectableChannel, op: Int) { ops = op; sk = ch.register(selector, op, this) }
    }

    private inner class Tcp(key: Key, owner: Int, b: ByteArray, options: Int, off: Int, private val v6: Boolean) : Flow(key, owner) {
        private val head = if (v6) 40 else 20
        private val addresses = if (v6) b.copyOfRange(24, 40) + b.copyOfRange(8, 24) else b.copyOfRange(16, 20) + b.copyOfRange(12, 16)
        private val ports = byteArrayOf(b[off + 2], b[off + 3], b[off], b[off + 1])
        private val pseudo = sum(addresses, 0, addresses.size) + TCP
        private var ch: SocketChannel? = null

        val first = get32(b, off + 4)
        private var next = first + 1
        private val upload = Ring()
        private val early = ArrayList<Early>(0)
        private var appDone = false
        private var offered = 0

        private var sent = Random.nextInt()
        private var acked = sent
        private val download = Ring()
        private var window = get16(b, off + 14)
        private val mss = minOf(mss(b, off + 20, options), MAX_PACKET - head - 20)
        private var started = false
        private var greeted = false
        private var serverDone = false
        private var finAcked = false
        private var repeats = 0
        private var recovering = false
        private var recoverTo = 0
        private var due = false

        var resendAt = 0L
        private var resends = 0

        fun connect(ip: InetAddress, port: Int) {
            val to = destination(ip, port)
            if (to == null || flows.size >= MAX_FLOWS) { send(RST or ACK, 0, next, 0); return }
            flows[key] = this
            try {
                val c = SocketChannel.open().also { ch = it }
                c.configureBlocking(false)
                c.setOption(StandardSocketOptions.TCP_NODELAY, true)
                c.setOption(StandardSocketOptions.SO_KEEPALIVE, true)
                register(c, SelectionKey.OP_CONNECT)
                if (c.connect(to)) connected()
            } catch (_: Exception) { abort() }
        }

        private fun connected() {
            want(SelectionKey.OP_CONNECT, false)
            started = true
            send(SYN or ACK, sent, next, room())
            sent++
            arm()
        }

        fun repeatedSyn() { if (started && !greeted) send(SYN or ACK, acked, next, room()) }

        override fun ready(k: SelectionKey) {
            used = now()
            if (k.isConnectable) { if (ch!!.finishConnect()) connected(); return }
            if (k.isWritable) flush()
            if (k.isValid && k.isReadable) pump()
        }

        fun segment(b: ByteArray, data: Int, n: Int, flags: Int, seq: Int, ack: Int, win: Int) {
            used = now()
            if (flags and RST != 0) { if (seq - next in 0..0xFFFF) drop(true); return }
            if (!started) return
            if (flags and ACK != 0) acknowledge(ack, win, n)
            if (flows[key] !== this) return
            val fin = flags and FIN != 0
            if (n > 0 || fin) receive(b, data, n, fin, seq) else if (seq != next) oweAck()
        }

        private fun acknowledge(ack: Int, win: Int, n: Int) {
            val news = ack - acked
            if (news > 0 && ack - sent <= 0) {
                var bytes = news
                if (!greeted) { greeted = true; bytes-- }
                if (serverDone && ack == sent) { finAcked = true; bytes-- }
                download.drop(bytes)
                acked = ack; repeats = 0; resends = 0
                recovering = recovering && ack - recoverTo < 0
                if (recovering) resendFirst()
                arm()
            } else if (news == 0 && n == 0 && win == window && acked != sent && ++repeats == 3) recover()
            if (news >= 0) window = win
            if (finished()) drop(false) else if (paused()) pump()
        }

        private fun receive(b: ByteArray, data: Int, n: Int, fin: Boolean, seq: Int) {
            if (seq - next > 0) {
                if (early.size < MAX_EARLY && early.none { it.seq == seq }) early.add(Early(seq, b.copyOfRange(data, data + n), fin))
                send(ACK, sent, next, room())
                return
            }
            oweAck()
            take(b, data, n, fin, seq)
            while (early.isNotEmpty() && flows[key] === this) {
                val e = early.firstOrNull { it.seq - next <= 0 } ?: break
                early.remove(e)
                take(e.b, 0, e.b.size, e.fin, e.seq)
            }
        }

        private fun take(b: ByteArray, data: Int, n: Int, fin: Boolean, seq: Int) {
            val old = next - seq
            if (appDone || old > n) return
            val take = minOf(n - old, upload.room())
            if (take > 0) {
                var at = data + old; var left = take
                if (upload.size == 0) { val w = deliver(ByteBuffer.wrap(b, at, left)); at += w; left -= w }
                if (left > 0) { upload.add(b, at, left); want(SelectionKey.OP_WRITE, true) }
                next += take
            }
            if (fin && old + maxOf(take, 0) == n) {
                next++; appDone = true
                if (upload.size == 0) endUpload()
                if (finished()) { sendDueAck(); drop(false) }
            }
        }

        private fun deliver(from: ByteBuffer) = try { ch!!.write(from) } catch (_: IOException) { from.remaining() }
        private fun endUpload() { try { ch!!.shutdownOutput() } catch (_: IOException) { } }

        private fun flush() {
            while (upload.size > 0) {
                val w = deliver(upload.front())
                if (w == 0) break
                upload.drop(w)
            }
            if (upload.size == 0) { want(SelectionKey.OP_WRITE, false); if (appDone) endUpload() }
            if (offered < mss && room() >= 2 * mss) oweAck()
            if (finished()) drop(false)
        }

        private fun pump() {
            if (serverDone) return
            var budget = TURN_BYTES
            while (budget > 0) {
                val space = minOf(window, WINDOW) - download.size
                if (space <= 0 || (space < mss && download.size > 0)) { want(SelectionKey.OP_READ, false); if (resendAt == 0L) arm(); return }
                val idle = acked == sent
                val n = ch!!.read(download.back(space))
                if (n < 0) {
                    serverDone = true
                    want(SelectionKey.OP_READ, false)
                    send(FIN or ACK, sent++, next, room())
                    if (idle) { resends = 0; arm() }
                    return
                }
                if (n == 0) break
                var at = download.size
                download.added(n)
                while (at < download.size) {
                    val m = minOf(mss, download.size - at)
                    send(PSH or ACK, sent, next, room(), at, m)
                    sent += m; at += m
                }
                if (idle) { resends = 0; arm() }
                budget -= n
            }
            want(SelectionKey.OP_READ, true)
        }

        private fun finished() = finAcked && appDone && upload.size == 0
        private fun paused() = greeted && !serverDone && !wants(SelectionKey.OP_READ)
        private fun room() = upload.room()
        private fun oweAck() { if (!due) { due = true; ackDue.add(this) } }
        fun sendDueAck() { if (due && flows[key] === this) send(ACK, sent, next, room()); due = false }

        private fun arm() {
            resendAt = if (acked != sent) now() + (RESEND_MS shl minOf(resends, 4))
                else if (paused()) now() + (RESEND_MS shl minOf(resends, 7)) else 0
            if (resendAt == 0L) unacked.remove(this) else unacked.add(this)
        }

        fun resend() {
            if (acked == sent) { if (paused()) send(ACK, acked - 1, next, room()) }
            else if (resends >= MAX_RESENDS) { abort(); return }
            else recover()
            resends++
            arm()
        }

        private fun recover() { recovering = true; recoverTo = sent; resendFirst() }

        private fun resendFirst() {
            if (!greeted) send(SYN or ACK, acked, next, room())
            else if (download.size > 0) send(PSH or ACK, acked, next, room(), 0, minOf(mss, download.size))
            else if (serverDone) send(FIN or ACK, sent - 1, next, room())
        }

        override fun sweep(now: Long) {
            upload.trim(); download.trim()
            if (!started) { if (now - used > CONNECT_MS) abort() }
            else if ((appDone || serverDone) && now - used > HALF_CLOSED_MS) { if (finAcked) drop() else abort() }
        }

        override fun abort() {
            if (flows[key] === this) send(RST or ACK, if (started) sent else 0, next, 0)
            drop(true)
        }

        override fun drop() = drop(true)

        private fun drop(hard: Boolean) {
            super.drop()
            unacked.remove(this)
            val c = ch ?: return
            try { if (hard) c.setOption(StandardSocketOptions.SO_LINGER, 0) } catch (_: Exception) { }
            try { c.close() } catch (_: Exception) { }
        }

        fun send(flags: Int, seq: Int, ack: Int, win: Int, from: Int = 0, n: Int = 0) {
            val t = head + 20 + if (flags and SYN != 0) 4 else 0
            val size = t + n
            out.fill(0, 0, t)
            ipHeader(out, v6, TCP, size, addresses)
            System.arraycopy(ports, 0, out, head, 4)
            put32(out, head + 4, seq); put32(out, head + 8, ack)
            out[head + 12] = ((t - head) shl 2).toByte(); out[head + 13] = flags.toByte()
            put16(out, head + 14, win)
            if (t - head == 24) { out[head + 20] = 2; out[head + 21] = 4; put16(out, head + 22, MAX_PACKET - head - 20) }
            if (n > 0) download.copy(from, out, t, n)
            put16(out, head + 16, fold(pseudo + (size - head) + sum(out, head, size - head)))
            if (flags and ACK != 0) { due = false; offered = win }
            write(out, size)
        }
    }

    private fun udp(b: ByteArray, len: Int, off: Int, v6: Boolean, owner: Int) {
        val key = Key(if (v6) 60 else 40, get16(b, off), 0, 0, 0)
        val ip = peer(b, v6)
        val to = destination(ip, get16(b, off + 2)) ?: return
        var f = flows[key] as Udp?
        if (f != null && f.owner != owner) { f.drop(); f = null }
        if (f == null) {
            if (flows.size >= MAX_FLOWS || !allowed(owner)) return
            f = Udp(key, owner, v6, if (v6) b.copyOfRange(8, 24) else b.copyOfRange(12, 16))
        }
        f.send(ip, get16(b, off + 2), to, ByteBuffer.wrap(b, off + 8, len - off - 8))
    }

    private inner class Udp(key: Key, owner: Int, private val v6: Boolean, private val phone: ByteArray) : Flow(key, owner) {
        private val ch = DatagramChannel.open()
        private val aliases = HashMap<InetSocketAddress, InetSocketAddress>(2)
        private var lookup = true

        init {
            ch.configureBlocking(false)
            try { ch.setOption(StandardSocketOptions.SO_RCVBUF, 1 shl 20) } catch (_: Exception) { }
            register(ch, SelectionKey.OP_READ)
            flows[key] = this
        }

        fun send(ip: InetAddress, port: Int, to: InetSocketAddress, data: ByteBuffer) {
            used = now()
            if (to.port != port || to.address != ip) aliases[to] = InetSocketAddress(ip, port)
            if (port != 53) lookup = false
            try { ch.send(data, to) } catch (_: IOException) { }
        }

        override fun ready(k: SelectionKey) {
            used = now()
            for (i in 0 until 64) {
                datagram.clear()
                val real = ch.receive(datagram) as InetSocketAddress? ?: return
                val from = aliases[real] ?: real
                val source = from.address.address
                val head = if (v6) 40 else 20
                val n = datagram.position(); val size = head + 8 + n
                if ((source.size == 16) != v6 || size > MAX_PACKET) continue
                out.fill(0, 0, head + 8)
                val addresses = source + phone
                ipHeader(out, v6, UDP, size, addresses)
                put16(out, head, from.port); put16(out, head + 2, key.port); put16(out, head + 4, 8 + n)
                System.arraycopy(datagram.array(), 0, out, head + 8, n)
                val s = fold(sum(addresses, 0, addresses.size) + UDP + (8 + n) + sum(out, head, 8 + n))
                put16(out, head + 6, if (s == 0) 0xFFFF else s)
                write(out, size)
            }
        }

        override fun sweep(now: Long) { if (now - used > if (lookup) LOOKUP_MS else UDP_MS) drop() }
        override fun abort() = drop()
        override fun drop() { super.drop(); try { ch.close() } catch (_: Exception) { } }
    }

    private class Ring {
        private var a = EMPTY
        private var at = 0
        var size = 0; private set

        fun room() = WINDOW - size
        fun trim() { if (size == 0) { a = EMPTY; at = 0 } }
        private fun fit(n: Int) {
            if (n <= a.size) return
            var s = maxOf(a.size, 4096); while (s < n) s *= 2
            val g = ByteArray(minOf(s, WINDOW))
            copy(0, g, 0, size); a = g; at = 0
        }
        fun add(src: ByteArray, from: Int, n: Int) {
            fit(size + n)
            val tail = (at + size) % a.size; val m = minOf(n, a.size - tail)
            System.arraycopy(src, from, a, tail, m); System.arraycopy(src, from + m, a, 0, n - m)
            size += n
        }
        fun copy(from: Int, dst: ByteArray, to: Int, n: Int) {
            if (n == 0) return
            val s = (at + from) % a.size; val m = minOf(n, a.size - s)
            System.arraycopy(a, s, dst, to, m); System.arraycopy(a, 0, dst, to + m, n - m)
        }
        fun front(): ByteBuffer = ByteBuffer.wrap(a, at, minOf(size, a.size - at))
        fun back(n: Int): ByteBuffer {
            fit(minOf(WINDOW, if (size + n <= a.size) a.size else maxOf(size + 1, a.size * 2, 16384)))
            val tail = (at + size) % a.size
            return ByteBuffer.wrap(a, tail, minOf(n, a.size - size, a.size - tail))
        }
        fun added(n: Int) { size += n }
        fun drop(n: Int) { size -= n; at = if (size == 0) 0 else (at + n) % a.size }
    }

    companion object {
        const val MTU = 9000
        private const val MAX_PACKET = MTU
        private const val TCP = 6
        private const val UDP = 17
        private const val FIN = 1
        private const val SYN = 2
        private const val RST = 4
        private const val PSH = 8
        private const val ACK = 16
        private const val WINDOW = 65535
        private const val BUFFERS = 256
        private const val MAX_FLOWS = 4000
        private const val TURN_BYTES = 512 * 1024
        private const val RESEND_MS = 300L
        private const val MAX_RESENDS = 12
        private const val MAX_EARLY = 16
        private const val SWEEP_MS = 30_000L
        private const val CONNECT_MS = 75_000L
        private const val HALF_CLOSED_MS = 120_000L
        private const val UDP_MS = 180_000L
        private const val LOOKUP_MS = 15_000L
        private val EMPTY = ByteArray(0)

        private fun now() = System.nanoTime() / 1_000_000
        private fun get16(p: ByteArray, i: Int) = ((p[i].toInt() and 0xFF) shl 8) or (p[i + 1].toInt() and 0xFF)
        private fun get32(p: ByteArray, i: Int) = (get16(p, i) shl 16) or get16(p, i + 2)
        private fun get64(p: ByteArray, i: Int) = (get32(p, i).toLong() shl 32) or (get32(p, i + 4).toLong() and 0xFFFFFFFFL)
        private fun put16(p: ByteArray, i: Int, v: Int) { p[i] = (v shr 8).toByte(); p[i + 1] = v.toByte() }
        private fun put32(p: ByteArray, i: Int, v: Int) { put16(p, i, v ushr 16); put16(p, i + 2, v) }

        private fun sum(p: ByteArray, from: Int, n: Int): Long {
            var s = 0L; var i = from; val end = from + n - 1
            while (i < end) { s += ((p[i].toInt() and 0xFF) shl 8) or (p[i + 1].toInt() and 0xFF); i += 2 }
            return if (n and 1 == 1) s + ((p[end].toInt() and 0xFF) shl 8) else s
        }
        private fun fold(v: Long): Int {
            var s = v; while (s ushr 16 != 0L) s = (s and 0xFFFF) + (s ushr 16)
            return s.inv().toInt() and 0xFFFF
        }

        private fun ipHeader(p: ByteArray, v6: Boolean, proto: Int, size: Int, addresses: ByteArray) {
            if (v6) {
                p[0] = 0x60; put16(p, 4, size - 40); p[6] = proto.toByte(); p[7] = 64
                System.arraycopy(addresses, 0, p, 8, 32)
            } else {
                p[0] = 0x45; put16(p, 2, size); p[8] = 64; p[9] = proto.toByte()
                System.arraycopy(addresses, 0, p, 12, 8)
                put16(p, 10, fold(sum(p, 0, 20)))
            }
        }

        private fun mss(p: ByteArray, from: Int, to: Int): Int {
            var i = from
            while (i + 3 < to) {
                val kind = p[i].toInt()
                if (kind == 0) break
                if (kind == 1) { i++; continue }
                if (kind == 2) return get16(p, i + 2).coerceIn(216, 65535)
                i += maxOf(2, p[i + 1].toInt() and 0xFF)
            }
            return 536
        }
    }
}
