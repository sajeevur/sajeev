package com.sajeev.firewall

import android.content.Context
import java.net.Inet6Address
import java.net.InetAddress
import java.nio.ByteBuffer

/** Offline IP → country lookup (data: DB-IP Lite, CC BY 4.0). Nothing is sent online. */
object GeoIp {
    private var buf: ByteBuffer? = null
    private var n4 = 0
    private var n6 = 0
    private var off6 = 0
    private var loaded = false

    @Synchronized
    fun init(c: Context) {
        if (loaded) return
        loaded = true
        try {
            val b = ByteBuffer.wrap(c.assets.open("geoip.bin").use { it.readBytes() })
            if (b.getInt(0) != 0x47454F31) return
            n4 = b.getInt(4); n6 = b.getInt(8); off6 = 12 + n4 * 6
            buf = b
        } catch (_: Exception) { }
    }

    /** Two-letter country code, "LAN" for local addresses, or null if unknown. */
    fun country(a: InetAddress): String? {
        if (a.isLoopbackAddress || a.isSiteLocalAddress || a.isLinkLocalAddress ||
            (a is Inet6Address && (a.address[0].toInt() and 0xFE) == 0xFC)) return "LAN"
        val b = buf ?: return null
        val ip = a.address
        var lo = 0; var res = -1
        if (ip.size == 4) {
            val key = ByteBuffer.wrap(ip).int.toLong() and 0xFFFFFFFFL
            var hi = n4 - 1
            while (lo <= hi) {
                val mid = (lo + hi) ushr 1
                if ((b.getInt(12 + mid * 6).toLong() and 0xFFFFFFFFL) <= key) { res = mid; lo = mid + 1 } else hi = mid - 1
            }
            if (res < 0) return null
            return cc(b, 12 + res * 6 + 4)
        } else {
            val key = ByteBuffer.wrap(ip, 0, 8).long
            var hi = n6 - 1
            while (lo <= hi) {
                val mid = (lo + hi) ushr 1
                if (java.lang.Long.compareUnsigned(b.getLong(off6 + mid * 10), key) <= 0) { res = mid; lo = mid + 1 } else hi = mid - 1
            }
            if (res < 0) return null
            return cc(b, off6 + res * 10 + 8)
        }
    }

    private fun cc(b: ByteBuffer, at: Int): String? {
        val s = String(charArrayOf(b.get(at).toInt().toChar(), b.get(at + 1).toInt().toChar()))
        return if (s == "--" || s == "ZZ") null else s
    }

    /** Flag emoji for a country code (e.g. "US" → 🇺🇸). */
    fun flag(cc: String?): String = when {
        cc == null -> "🌐"
        cc == "LAN" -> "🏠"
        cc.length == 2 && cc.all { it in 'A'..'Z' } ->
            String(Character.toChars(0x1F1E6 + (cc[0] - 'A'))) + String(Character.toChars(0x1F1E6 + (cc[1] - 'A')))
        else -> "🌐"
    }
}
