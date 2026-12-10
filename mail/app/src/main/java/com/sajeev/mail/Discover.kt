package com.sajeev.mail

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.os.Build
import org.w3c.dom.Element
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit

/**
 * One way to reach a mail server: host, port, SSL/TLS ([ssl]) or STARTTLS, the sign-in name (null: the email
 * address), and where it was found ([source]).
 */
data class Endpoint(val host: String, val port: Int, val ssl: Boolean, val user: String? = null, val source: Source = Source.GUESS) {
    enum class Source {
        /** A provider Mail knows by the address (Yahoo, iCloud…). */
        KNOWN,
        /** The provider's own settings file, or Mozilla's list for the domain (both over checked HTTPS). */
        CONFIG,
        /**
         * Only the domain's mail server records (MX) point there. DNS can be faked by a hostile network, so
         * a server outside the domain found this way is used only once you've agreed ([Setup.Result.Confirm]).
         */
        MX,
        /** RFC 6186 records naming a server inside the domain. */
        SRV,
        /** The usual names inside the domain. */
        GUESS,
    }
    val key get() = "$host:$port"
    /** Not a guess. */
    val sure get() = source != Source.GUESS
}

/**
 * Reads the settings file that mail providers publish for mail apps (Thunderbird's "autoconfig" format,
 * config-v1.1.xml), which is also what Mozilla's list of providers serves. Only IMAP and SMTP with a password
 * over SSL/TLS or STARTTLS are taken: never an unencrypted connection.
 */
object ConfigXml {
    class Parsed(val name: String?, val imap: List<Endpoint>, val smtp: List<Endpoint>, val unsupported: String?)

    fun parse(xml: String, email: String): Parsed? {
        // No DTDs at all (they could pull in other files): a real settings file never has one.
        if (xml.length > 300_000 || Regex("<!(DOCTYPE|ENTITY)", RegexOption.IGNORE_CASE).containsMatchIn(xml)) return null
        val doc = runCatching {
            val f = javax.xml.parsers.DocumentBuilderFactory.newInstance()
            runCatching { f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            f.isNamespaceAware = false; f.isExpandEntityReferences = false
            f.newDocumentBuilder().apply {
                setErrorHandler(object : org.xml.sax.ErrorHandler {   // quietly: a bad file is just skipped
                    override fun warning(e: org.xml.sax.SAXParseException) {}
                    override fun error(e: org.xml.sax.SAXParseException) { throw e }
                    override fun fatalError(e: org.xml.sax.SAXParseException) { throw e }
                })
            }.parse(org.xml.sax.InputSource(java.io.StringReader(xml)))
        }.getOrNull() ?: return null
        val provider = doc.getElementsByTagName("emailProvider").item(0) as? Element ?: return null
        val local = email.substringBeforeLast('@'); val domain = Providers.domain(email); val ascii = Setup.asciiDomain(email)
        fun fill(v: String, d: String = domain) = v.replace("%EMAILADDRESS%", email).replace("%EMAILLOCALPART%", local).replace("%EMAILDOMAIN%", d)
        fun kids(e: Element, tag: String) = (0 until e.childNodes.length).map { e.childNodes.item(it) }
            .filterIsInstance<Element>().filter { it.tagName.equals(tag, true) }
        fun text(e: Element, tag: String) = kids(e, tag).firstOrNull()?.textContent?.trim()?.takeIf { it.isNotEmpty() }
        var pop = false; var noPassword = false
        fun servers(tag: String, type: String) = kids(provider, tag).mapNotNull { s ->
            val t = s.getAttribute("type").lowercase()
            if (t == "pop3") pop = true
            if (t != type) return@mapNotNull null
            // A server name only (no IP address: a settings file has no business pointing into your own network).
            val host = text(s, "hostname")?.let { fill(it, ascii) }?.lowercase()?.trimEnd('.')?.takeIf { Setup.validName(it) } ?: return@mapNotNull null
            val port = text(s, "port")?.toIntOrNull()?.takeIf { it in 1..65535 } ?: return@mapNotNull null
            val ssl = when (text(s, "socketType")?.uppercase()) { "SSL", "TLS" -> true; "STARTTLS" -> false; else -> return@mapNotNull null }
            val auth = kids(s, "authentication").map { it.textContent.trim().lowercase() }
            if (auth.isNotEmpty() && auth.none { it in setOf("password-cleartext", "password-encrypted", "plain", "secure") }) {
                noPassword = true; return@mapNotNull null   // OAuth only, a client certificate, or no sign-in (an ISP relay)
            }
            Endpoint(host, port, ssl, text(s, "username")?.let(::fill)?.takeIf { it.isNotBlank() && it != email }, Endpoint.Source.CONFIG)
        }
        val imap = servers("incomingServer", "imap")
        val smtp = servers("outgoingServer", "smtp")
        val name = text(provider, "displayName") ?: text(provider, "displayShortName")
        val why = when {
            imap.isNotEmpty() -> null
            noPassword -> "${name ?: domain} only lets mail apps in through its own sign-in page, not with a password, so it can't be added here."
            pop -> "${name ?: domain} only offers POP3, which can't keep folders in step. Mail needs IMAP."
            else -> null
        }
        return Parsed(name, imap, smtp, why)
    }
}

/** Builds DNS queries and reads answers (MX: which servers take a domain's mail; SRV: RFC 6186 mail server records). */
object DnsMessage {
    const val MX = 15
    const val SRV = 33

    class Record(val priority: Int, val weight: Int, val port: Int, val target: String)

    fun query(id: Int, name: String, type: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        fun u16(v: Int) { out.write(v shr 8 and 0xFF); out.write(v and 0xFF) }
        u16(id); u16(0x0100); u16(1); u16(0); u16(0); u16(0)   // recursion desired, one question
        for (label in name.trimEnd('.').split('.')) {
            val b = label.toByteArray(Charsets.US_ASCII)
            require(b.size in 1..63) { "bad name" }
            out.write(b.size); out.write(b)
        }
        out.write(0); u16(type); u16(1)
        return out.toByteArray()
    }

    /** The [type] records in an answer, best first; empty for an error answer or anything malformed. */
    fun parse(msg: ByteArray, type: Int, id: Int? = null): List<Record> = runCatching {
        fun u8(i: Int) = msg[i].toInt() and 0xFF
        fun u16(i: Int) = (u8(i) shl 8) or u8(i + 1)
        if (msg.size < 12 || (id != null && u16(0) != id)) return emptyList()
        val flags = u16(2)
        if (flags and 0x8000 == 0 || flags and 0x000F != 0) return emptyList()   // not an answer, or an error code
        /** A name at [start] (following compression pointers); returns it and where the record goes on. */
        fun name(start: Int): Pair<String, Int> {
            val labels = mutableListOf<String>()
            var i = start; var end = -1; var jumps = 0
            while (true) {
                val len = u8(i)
                when {
                    len == 0 -> { if (end < 0) end = i + 1; break }
                    len and 0xC0 == 0xC0 -> {
                        if (++jumps > 20) error("loop")
                        if (end < 0) end = i + 2
                        i = ((len and 0x3F) shl 8) or u8(i + 1)
                    }
                    len and 0xC0 != 0 -> error("label type")
                    else -> { labels += String(msg, i + 1, len, Charsets.US_ASCII); i += 1 + len }
                }
                if (labels.size > 64) error("long")
            }
            return labels.joinToString(".").lowercase() to end
        }
        var pos = 12
        repeat(u16(4)) { pos = name(pos).second + 4 }
        val out = mutableListOf<Record>()
        repeat(u16(6)) {
            pos = name(pos).second
            val t = u16(pos); val len = u16(pos + 8); val data = pos + 10
            if (data + len > msg.size) error("short")
            if (t == type && type == MX) out += Record(u16(data), 0, 0, name(data + 2).first)
            if (t == type && type == SRV) out += Record(u16(data), u16(data + 2), u16(data + 4), name(data + 6).first)
            pos = data + len
        }
        out.filter { Setup.validName(it.target) }.sortedWith(compareBy<Record> { it.priority }.thenByDescending { it.weight })
    }.getOrDefault(emptyList())
}

/** DNS lookups through the phone's own resolver (no outside service sees them). */
object Dns {
    fun lookup(c: Context, name: String, type: Int, timeoutMs: Long = 5000): List<DnsMessage.Record> = runCatching {
        if (Build.VERSION.SDK_INT >= 29) viaResolver(c, name, type, timeoutMs) else viaUdp(c, name, type, timeoutMs)
    }.getOrDefault(emptyList())

    @SuppressLint("WrongConstant", "NewApi")
    private fun viaResolver(c: Context, name: String, type: Int, timeoutMs: Long): List<DnsMessage.Record> {
        val cm = c.getSystemService(ConnectivityManager::class.java)
        val done = CountDownLatch(1)
        var answer: ByteArray? = null
        val cancel = android.os.CancellationSignal()
        android.net.DnsResolver.getInstance().rawQuery(cm?.activeNetwork, name, android.net.DnsResolver.CLASS_IN, type,
            android.net.DnsResolver.FLAG_EMPTY, { it.run() }, cancel, object : android.net.DnsResolver.Callback<ByteArray> {
                override fun onAnswer(a: ByteArray, rcode: Int) { answer = a; done.countDown() }
                override fun onError(e: android.net.DnsResolver.DnsException) { done.countDown() }
            })
        if (!done.await(timeoutMs, TimeUnit.MILLISECONDS)) { cancel.cancel(); return emptyList() }
        return answer?.let { DnsMessage.parse(it, type) } ?: emptyList()
    }

    /** Android 8 and 9: ask the network's DNS servers directly. */
    private fun viaUdp(c: Context, name: String, type: Int, timeoutMs: Long): List<DnsMessage.Record> {
        val cm = c.getSystemService(ConnectivityManager::class.java)
        val servers = cm?.activeNetwork?.let { cm.getLinkProperties(it)?.dnsServers }.orEmpty()
        for (server in servers.take(2)) {
            val id = kotlin.random.Random.nextInt(0x10000)
            val q = DnsMessage.query(id, name, type)
            val r = runCatching {
                DatagramSocket().use { s ->
                    s.connect(server, 53)   // only answers from the server asked count
                    s.soTimeout = (timeoutMs / 2).toInt()
                    s.send(DatagramPacket(q, q.size, server, 53))
                    val buf = ByteArray(4096); val p = DatagramPacket(buf, buf.size)
                    s.receive(p)
                    DnsMessage.parse(buf.copyOf(p.length), type, id)
                }
            }.getOrNull()
            if (r != null) return r
        }
        return emptyList()
    }
}

/**
 * Finds an address's mail servers, the way good mail apps do, all at once to keep it quick:
 *  1. the provider's own settings file (autoconfig.<domain>, <domain>/.well-known/autoconfig),
 *  2. Mozilla's list of providers (autoconfig.thunderbird.net), for the domain,
 *  3. the domain's mail servers (MX): mail handled by a known host (Zoho, GoDaddy, Hostinger…) or by one that
 *     can't work (Microsoft 365), else Mozilla's list for that host's company,
 *  4. RFC 6186 records (_imaps._tcp…) inside the domain,
 *  5. the usual names: imap. / mail. / smtp. / the domain itself.
 * Only the domain (what's after @) is ever sent anywhere, never the address or the password.
 */
object Discover {
    class Plan(
        val name: String,
        /** Incoming / outgoing servers to try, most likely first. */
        val imap: List<Endpoint>, val smtp: List<Endpoint>,
        /** A known provider's details (app-password page, hint), if it is one. */
        val info: Server? = null,
        /** Why the address can't be added at all, or null. */
        val unsupported: String? = null,
        /** Mail for the domain is handled by Google (Google Workspace). */
        val google: Boolean = false,
        /** The domain's main mail server (MX), for messages. */
        val mx: String? = null,
        /** Who the mail server records say handles the mail ("Zoho Mail"), when servers came from them. */
        val mxName: String? = null,
    )

    private val pool = Executors.newCachedThreadPool { r -> Thread(r, "discover").apply { isDaemon = true } }

    private fun ep(s: Server, imap: Boolean, source: Endpoint.Source) =
        if (imap) Endpoint(s.imapHost, s.imapPort, s.imapSsl, s.imapUser, source) else Endpoint(s.smtpHost, s.smtpPort, s.smtpSsl, s.smtpUser, source)

    /** The other usual outgoing port on the same host (465 SSL/TLS ↔ 587 STARTTLS): some networks block one. */
    fun otherSmtpPort(e: Endpoint) = if (e.ssl) e.copy(port = 587, ssl = false) else e.copy(port = 465, ssl = true)

    /** Fetches a settings file (replaceable for tests). */
    @Volatile var fetcher: (String) -> String? = ::fetch

    /** [dns] looks up records (the phone's resolver: [Dns.lookup]). */
    fun plan(email: String, dns: (String, Int) -> List<DnsMessage.Record>): Plan {
        val domain = Setup.asciiDomain(email)
        Providers.unsupported(email)?.let { return Plan(domain, emptyList(), emptyList(), unsupported = it) }
        Providers.known(email)?.let { k ->
            val smtp = ep(k, false, Endpoint.Source.KNOWN)
            return Plan(k.name, listOf(ep(k, true, Endpoint.Source.KNOWN)), listOf(smtp, otherSmtpPort(smtp)), info = k, google = k.gmail)
        }
        if (!Setup.validName(domain)) return Plan(domain, emptyList(), emptyList())

        fun <T> start(f: () -> T): Future<T?> = pool.submit<T?> { runCatching(f).getOrNull() }
        val get = fetcher
        val own1 = start { get("https://autoconfig.$domain/mail/config-v1.1.xml") }
        val own2 = start { get("https://$domain/.well-known/autoconfig/mail/config-v1.1.xml") }
        val mozilla = start { get(ISPDB + domain) }
        val mxs = start { dns(domain, DnsMessage.MX).map { it.target } }
        val srv = listOf("_imaps", "_imap", "_submissions", "_submission").associateWith { s ->
            start { dns("$s._tcp.$domain", DnsMessage.SRV) }
        }
        val deadline = System.currentTimeMillis() + 12_000
        fun <T> Future<T?>.result(): T? = runCatching { get((deadline - System.currentTimeMillis()).coerceAtLeast(1), TimeUnit.MILLISECONDS) }.getOrNull()

        val imap = mutableListOf<Endpoint>(); val smtp = mutableListOf<Endpoint>()
        var name: String? = null; var info: Server? = null; var why: String? = null; var mxName: String? = null
        fun add(p: ConfigXml.Parsed?, source: Endpoint.Source = Endpoint.Source.CONFIG) {
            if (p == null) return
            if (p.imap.isEmpty()) { if (why == null) why = p.unsupported; return }
            if (name == null) name = p.name
            imap += p.imap.map { it.copy(source = source) }; smtp += p.smtp.map { it.copy(source = source) }
        }

        // The domain's mail servers say the most about where the mailbox really is. The best one (lowest
        // priority number) that means something decides: a backup server mustn't override it.
        val mx = mxs.result().orEmpty().take(3)
        val match = mx.firstNotNullOfOrNull { h -> fromMx(h, domain)?.let { h to it } }
        when (val m = match?.second) {
            is MxMatch.Unsupported -> return Plan(domain, emptyList(), emptyList(), unsupported = m.why, mx = match.first)
            is MxMatch.Google -> return Plan("Gmail", listOf(ep(Providers.GMAIL, true, Endpoint.Source.MX)),
                listOf(ep(Providers.GMAIL, false, Endpoint.Source.MX)), info = Providers.GMAIL, google = true, mx = match.first, mxName = "Google Workspace")
            else -> {}
        }
        listOf(own1, own2, mozilla).forEach { f -> add(f.result()?.let { ConfigXml.parse(it, email) }) }
        (match?.second as? MxMatch.Host)?.let { m ->
            if (name == null) name = m.server.name
            info = info ?: m.server
            mxName = m.server.name
            imap += ep(m.server, true, Endpoint.Source.MX); smtp += ep(m.server, false, Endpoint.Source.MX)
            m.extra?.let { imap += ep(it, true, Endpoint.Source.MX); smtp += ep(it, false, Endpoint.Source.MX) }
        }
        // Mail handled by some other company's servers: Mozilla's list may know that company.
        if (imap.isEmpty()) mx.firstOrNull()?.let { baseDomain(it) }?.takeIf { it != domain }?.let { base ->
            val p = runCatching { get(ISPDB + base) }.getOrNull()?.let { ConfigXml.parse(it, email) }
            if (p != null && p.imap.isNotEmpty()) mxName = p.name ?: base
            add(p, Endpoint.Source.MX)
        }
        // RFC 6186 records, only for servers inside the domain itself: a record pointing anywhere else could be
        // a faked answer meant to collect passwords.
        fun inside(h: String) = h == domain || h.endsWith(".$domain")
        for ((s, f) in srv) for (r in f.result().orEmpty().take(2)) if (inside(r.target) && r.port in 1..65535) {
            val e = Endpoint(r.target, r.port, s == "_imaps" || s == "_submissions", source = Endpoint.Source.SRV)
            if (s.startsWith("_imap")) imap += e else smtp += e
        }
        if (imap.isEmpty() && why != null) return Plan(name ?: domain, emptyList(), emptyList(), unsupported = why, mx = mx.firstOrNull())
        // The usual names last.
        for (h in listOf("imap.$domain", "mail.$domain", domain)) imap += Endpoint(h, 993, true)
        for (h in listOf("imap.$domain", "mail.$domain", domain)) imap += Endpoint(h, 143, false)
        for (h in listOf("smtp.$domain", "mail.$domain", domain)) smtp += Endpoint(h, 465, true)
        for (h in listOf("smtp.$domain", "mail.$domain", domain)) smtp += Endpoint(h, 587, false)
        return Plan(name ?: domain, imap.distinctBy { it.key }, smtp.distinctBy { it.key }, info, mx = mx.firstOrNull(), mxName = mxName)
    }

    /**
     * Which of [eps] answer at all (a plain connection, nothing sent), all at once within [ms]: the value is null
     * for a server that answered, else why it didn't.
     */
    fun reachable(eps: List<Endpoint>, ms: Int = 6000): Map<String, Throwable?> {
        val jobs = eps.distinctBy { it.key }.associate { e ->
            e.key to pool.submit<Throwable?> {
                try { Socket().use { it.connect(InetSocketAddress(e.host, e.port), ms) }; null } catch (x: Exception) { x }
            }
        }
        val deadline = System.currentTimeMillis() + ms + 2000
        return jobs.mapValues { (_, f) ->
            runCatching { f.get((deadline - System.currentTimeMillis()).coerceAtLeast(1), TimeUnit.MILLISECONDS) }
                .getOrElse { java.net.SocketTimeoutException("No answer") }
        }
    }

    private const val ISPDB = "https://autoconfig.thunderbird.net/v1.1/"

    /** An HTTPS page's text (at most 300 KB), or null. Sent with a plain app name, nothing about the phone. */
    private fun fetch(url: String): String? = runCatching {
        val conn = URL(url).openConnection() as? javax.net.ssl.HttpsURLConnection ?: return null
        conn.connectTimeout = 6000; conn.readTimeout = 6000
        conn.setRequestProperty("User-Agent", "Mail")
        conn.setRequestProperty("Accept", "application/xml, text/xml")
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK || conn.url.protocol != "https") return null
            val until = System.currentTimeMillis() + 15_000   // a server sending a byte at a time can't hold this up
            conn.inputStream.use { s ->
                val out = java.io.ByteArrayOutputStream(); val buf = ByteArray(8192)
                while (true) {
                    val n = s.read(buf); if (n < 0) break
                    out.write(buf, 0, n)
                    if (out.size() > 300_000 || System.currentTimeMillis() > until) return null
                }
                out.toString("UTF-8")
            }
        } finally { conn.disconnect() }
    }.getOrNull()

    /** "mx1.mail.example.co.uk" → "example.co.uk" (good enough for mail hosts' names). */
    fun baseDomain(h: String): String? {
        val p = h.trimEnd('.').lowercase().split('.').filter { it.isNotEmpty() }
        if (p.size < 2) return null
        val short = p.size >= 3 && p.last().length == 2 && p[p.size - 2].length <= 3
        return p.takeLast(if (short) 3 else 2).joinToString(".")
    }

    sealed class MxMatch {
        class Host(val server: Server, val extra: Server? = null) : MxMatch()
        class Unsupported(val why: String) : MxMatch()
        object Google : MxMatch()
    }

    /** What a domain's mail server (MX) [h] says about where its mailboxes are. */
    fun fromMx(h: String, domain: String): MxMatch? {
        val host = h.trimEnd('.').lowercase()
        fun ends(s: String) = host == s || host.endsWith(".$s")
        fun srv(name: String, imap: String, smtp: String = imap.replaceFirst("imap", "smtp"), smtpPort: Int = 465, url: String? = null, hint: String? = null) =
            MxMatch.Host(Server(name, imap, 993, smtp, smtpPort, url, false, hint))
        fun forwarded(by: String) = MxMatch.Unsupported("Mail for $domain is only forwarded by $by to another mailbox; there's no mailbox here to sign in to. " +
            "Add the account it's forwarded to instead.")
        val zoho = Regex("(?:^|\\.)zoho\\.(com|eu|in|com\\.au|jp|com\\.cn|sa)$").find(host)?.groupValues?.get(1)
        val ionos = Regex("(?:^|\\.)ionos\\.(de|com|co\\.uk|es|fr|it|mx)$").find(host)?.groupValues?.get(1)
        return when {
            ends("google.com") || ends("googlemail.com") -> MxMatch.Google
            ends("outlook.com") || ends("hotmail.com") || ends("outlook.de") || ends("office365.us") ->
                MxMatch.Unsupported("Mail for $domain is handled by Microsoft 365 (Outlook). Microsoft only lets mail apps in through its own sign-in, " +
                    "not with a password, so this account can't be added. You can forward its mail to a Gmail account and add that here.")
            ends("protonmail.ch") || ends("proton.me") ->
                MxMatch.Unsupported("Mail for $domain is handled by Proton Mail, which only lets mail apps in through its Bridge program on a computer.")
            ends("tutanota.de") || ends("tuta.com") -> MxMatch.Unsupported("Mail for $domain is handled by Tuta, which doesn't let other mail apps in.")
            ends("hey.com") -> MxMatch.Unsupported("Mail for $domain is handled by HEY, which doesn't let other mail apps in.")
            ends("mx.cloudflare.net") -> forwarded("Cloudflare")
            ends("improvmx.com") -> forwarded("ImprovMX")
            ends("registrar-servers.com") && host.startsWith("eforward") -> forwarded("Namecheap")
            zoho != null -> MxMatch.Host(
                Server("Zoho Mail", "imappro.zoho.$zoho", 993, "smtppro.zoho.$zoho", 465, "https://accounts.zoho.$zoho/home#security/app_password", false, Providers.ZOHO_HINT),
                Server("Zoho Mail", "imap.zoho.$zoho", 993, "smtp.zoho.$zoho", 465))
            ends("messagingengine.com") -> MxMatch.Host(Providers.FASTMAIL)
            ends("yandex.net") || ends("yandex.ru") -> MxMatch.Host(Providers.YANDEX)
            ends("icloud.com") || ends("me.com") -> MxMatch.Host(Providers.ICLOUD)
            ends("yahoodns.net") -> MxMatch.Host(Providers.YAHOO)
            ends("mail.ru") -> MxMatch.Host(Providers.MAILRU)
            ends("secureserver.net") -> when {
                "europe" in host -> srv("GoDaddy Email", "imap.europe.secureserver.net", "smtpout.europe.secureserver.net")
                "asia" in host -> srv("GoDaddy Email", "imap.asia.secureserver.net", "smtpout.asia.secureserver.net")
                else -> srv("GoDaddy Email", "imap.secureserver.net", "smtpout.secureserver.net")
            }
            ends("hostinger.com") || ends("hostinger.in") || ends("hostinger.co.uk") -> srv("Hostinger Email", "imap.hostinger.com")
            ends("titan.email") -> srv("Titan Mail", "imap.titan.email")
            ends("privateemail.com") -> srv("Namecheap Private Email", "mail.privateemail.com", "mail.privateemail.com")
            ionos != null -> srv("IONOS", "imap.ionos.$ionos")
            ends("emailsrvr.com") -> srv("Rackspace Email", "secure.emailsrvr.com", "secure.emailsrvr.com")
            ends("migadu.com") -> srv("Migadu", "imap.migadu.com")
            ends("mailbox.org") -> srv("mailbox.org", "imap.mailbox.org")
            ends("purelymail.com") -> srv("Purelymail", "imap.purelymail.com")
            ends("one.com") -> srv("one.com", "imap.one.com", "send.one.com")
            ends("mail.ovh.net") -> srv("OVHcloud", "ssl0.ovh.net", "ssl0.ovh.net")
            ends("rzone.de") -> srv("STRATO", "imap.strato.de")
            ends("dreamhost.com") -> srv("DreamHost", "imap.dreamhost.com")
            else -> null
        }
    }
}
