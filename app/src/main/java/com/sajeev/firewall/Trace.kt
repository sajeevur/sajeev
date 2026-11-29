package com.sajeev.firewall

import java.net.InetAddress

/**
 * Trace route without root: Android's ping with an increasing TTL. Each router that drops the
 * packet answers "Time to live exceeded" and so reveals its address.
 */
object Trace {
    data class Hop(val n: Int, val ip: String?, val ms: String?, val country: String?, val reached: Boolean)

    private val fromRe = Regex("""[Ff]rom ([0-9a-fA-F:.]+)""")
    private val timeRe = Regex("""time=([0-9.]+) ?ms""")

    /** Runs on a background thread. Calls [onHop] for each hop; stop by returning false. */
    fun run(target: String, maxHops: Int = 30, onHop: (Hop) -> Boolean) {
        val addr = InetAddress.getByName(target)
        val ip = addr.hostAddress!!
        val v6 = addr.address.size == 16
        for (ttl in 1..maxHops) {
            val t0 = System.nanoTime()
            val cmd = if (v6) arrayOf("ping6", "-c", "1", "-W", "2", "-t", "$ttl", ip)
                      else arrayOf("ping", "-c", "1", "-W", "2", "-t", "$ttl", ip)
            val out = try {
                val p = ProcessBuilder(*cmd).redirectErrorStream(true).start()
                val s = p.inputStream.bufferedReader().readText(); p.waitFor(); s
            } catch (e: Exception) { "" }
            val ms = (System.nanoTime() - t0) / 1_000_000
            val reached = out.contains("bytes from")
            val hopIp = if (reached) ip else fromRe.find(out)?.groupValues?.get(1)?.trimEnd(':')
            val time = timeRe.find(out)?.groupValues?.get(1) ?: if (hopIp != null) "$ms" else null
            val cc = hopIp?.let { try { GeoIp.country(InetAddress.getByName(it)) } catch (_: Exception) { null } }
            if (!onHop(Hop(ttl, hopIp, time, cc, reached)) || reached) return
        }
    }
}
