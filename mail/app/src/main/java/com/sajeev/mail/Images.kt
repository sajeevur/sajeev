package com.sajeev.mail

import android.util.Base64
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Puts an email's images into the HTML itself (as data: URIs) so the WebView never touches the network, and
 * leaves out every image that can't be loaded: no broken-image boxes or alt text.
 */
object Images {
    private val imgTag = Regex("(?is)<img\\b[^>]*>")
    private val srcAttr = Regex("(?is)\\bsrc\\s*=\\s*(\"([^\"]*)\"|'([^']*)'|([^\\s>]+))")
    private val srcset = Regex("(?is)\\ssrcset\\s*=\\s*(\"[^\"]*\"|'[^']*')")

    private fun srcOf(tag: String) = srcAttr.find(tag)?.let { m ->
        m.groupValues[2].ifEmpty { m.groupValues[3] }.ifEmpty { m.groupValues[4] }
    }?.trim()?.replace("&amp;", "&")

    /**
     * [cids]: inline images from the email itself (Content-ID -> data URI). [remote]: download http(s) images
     * (background thread only) or drop them. [counts], if given, gets how many web images loaded and how many
     * couldn't.
     */
    fun inline(html: String, cids: Map<String, String>, remote: Boolean, counts: IntArray? = null): String {
        val tags = imgTag.findAll(html).map { it.value }.toList()
        if (tags.isEmpty()) return html
        val got: Map<String, String?> = if (!remote) emptyMap() else {
            val urls = tags.mapNotNull { srcOf(it) }.filter { it.startsWith("http", true) }.distinct().take(60)
            val pool = Executors.newFixedThreadPool(6)
            // At most this much in all, so a heavy email can't use up the phone's memory.
            val budget = java.util.concurrent.atomic.AtomicLong(15_000_000)
            try {
                val jobs = urls.associateWith { u -> pool.submit(Callable { fetch(u, budget) }) }
                jobs.mapValues { (_, f) -> runCatching { f.get(20, TimeUnit.SECONDS) }.getOrNull() }
            } finally { pool.shutdownNow() }
        }
        counts?.let { it[0] = got.values.count { v -> v != null }; it[1] = got.values.count { v -> v == null } }
        return imgTag.replace(html) { m ->
            val src = srcOf(m.value) ?: return@replace ""
            val data = when {
                src.startsWith("cid:", true) -> cids[src.substring(4).trim('<', '>', ' ')]
                src.startsWith("data:image", true) -> src
                src.startsWith("http", true) -> got[src]
                else -> null
            } ?: return@replace ""          // can't load: leave the image out entirely
            srcAttr.replaceFirst(srcset.replace(m.value, ""), Regex.escapeReplacement("src=\"$data\""))
        }
    }

    /**
     * Only public internet servers: an email must not be able to make the phone call into your home network
     * (router, printer…) or the phone itself.
     */
    fun isPublic(u: URL): Boolean = runCatching {
        u.protocol.equals("https", true) || u.protocol.equals("http", true)
    }.getOrDefault(false) && runCatching {
        java.net.InetAddress.getAllByName(u.host).none {
            it.isLoopbackAddress || it.isSiteLocalAddress || it.isLinkLocalAddress || it.isAnyLocalAddress ||
                it.isMulticastAddress || (it is java.net.Inet6Address && (it.address[0].toInt() and 0xFE) == 0xFC)
        }
    }.getOrDefault(false)

    private fun fetch(url: String, budget: java.util.concurrent.atomic.AtomicLong): String? = runCatching {
        // Follow redirects by hand (at most 4), checking every hop.
        var u = URL(url)
        lateinit var con: HttpURLConnection
        var hops = 0
        while (true) {
            if (!isPublic(u)) return@runCatching null
            con = u.openConnection() as HttpURLConnection
            con.connectTimeout = 8000; con.readTimeout = 12000; con.instanceFollowRedirects = false
            con.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) Mail")
            val code = con.responseCode
            if (code !in 300..399) break
            val loc = con.getHeaderField("Location"); con.disconnect()
            if (loc == null || ++hops > 4) return@runCatching null
            u = URL(u, loc)
        }
        try {
            if (con.responseCode !in 200..299) return@runCatching null
            val type = con.contentType?.substringBefore(';')?.trim()?.lowercase() ?: return@runCatching null
            if (!type.startsWith("image/")) return@runCatching null
            if (con.contentLengthLong > 5_000_000) return@runCatching null
            val bytes = con.inputStream.use { inp ->
                val out = java.io.ByteArrayOutputStream(); val buf = ByteArray(16384); var total = 0
                while (true) { val n = inp.read(buf); if (n < 0) break; total += n; if (total > 5_000_000) return@runCatching null; out.write(buf, 0, n) }
                out.toByteArray()
            }
            if (bytes.isEmpty() || budget.addAndGet(-bytes.size.toLong()) < 0) null
            else "data:$type;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
        } finally { con.disconnect() }
    }.getOrNull()
}
