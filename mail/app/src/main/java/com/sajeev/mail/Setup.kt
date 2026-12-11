package com.sajeev.mail

import android.content.Context
import android.net.ConnectivityManager
import javax.mail.AuthenticationFailedException
import javax.mail.MessagingException

/**
 * Adding an account with a password: finds the servers ([Discover]) and checks the sign-in on them, or checks
 * settings typed in by hand. Runs on a background thread; [step] reports progress for the screen.
 */
object Setup {
    sealed class Result {
        /** Reading and sending both work with [server]. */
        class Ok(val server: Server) : Result()
        /** Reading works; the outgoing server didn't (wrong server or port, or sending is switched off). */
        class SendFailed(val server: Server, val error: Throwable) : Result()
        /** The incoming server was found and refused the sign-in. */
        class BadPassword(val server: Server, val error: Throwable) : Result()
        /**
         * No server worked: settings must be typed in. [guess] fills the form; [error] is worth showing when set
         * (a certificate problem, or the provider's own server not answering at [where]); [mx] is the domain's
         * mail server.
         */
        class NotFound(val guess: Server, val error: Throwable?, val where: Endpoint?, val mx: String?) : Result()
        class Unsupported(val why: String) : Result()
        /**
         * The next server to try was found only through the domain's mail server records (MX), and belongs to
         * another company: [provider], at [host]. A hostile network can fake those records, so the password goes
         * there only once the user agrees ([signIn] again with confirmed).
         */
        class Confirm(val plan: Discover.Plan, val provider: String, val host: String) : Result()
        /** Mail for the domain is at Google, and the password isn't an app password. */
        object UseGoogle : Result()
        /** Settings typed in by hand didn't work on the incoming server. */
        class Failed(val error: Throwable, val server: Server) : Result()
        object Offline : Result()
        object Cancelled : Result()
    }

    /** Gmail / Google app passwords are exactly 16 letters (shown in groups of four). */
    fun googleAppPassword(p: String) = Regex("[a-zA-Z]{16}").matches(p)

    private fun online(c: Context) = runCatching { c.getSystemService(ConnectivityManager::class.java)?.activeNetwork != null }.getOrDefault(true)

    /** A server name (letters, digits and hyphens, with dots), not an IP address. */
    fun validName(h: String) = h.length <= 253 && Regex("([a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z][a-z0-9-]*[a-z0-9]").matches(h)

    /** A server name, or an IPv4 address (settings typed in by hand). */
    fun validHost(h: String) = validName(h) || Regex("(\\d{1,3}\\.){3}\\d{1,3}").matches(h)

    /** The domain of [email] the way DNS and servers write it ("почта.рф" → "xn--80a1acny.xn--p1ai"). */
    fun asciiDomain(email: String) = Providers.domain(email).let { d -> runCatching { java.net.IDN.toASCII(d).lowercase() }.getOrDefault(d) }

    /** Finds the servers for [email] and signs in to them. */
    fun auto(c: Context, email: String, pass: String, step: (String) -> Unit, live: () -> Boolean): Result {
        if (!online(c)) return Result.Offline
        step(Providers.known(email)?.let { "Connecting to ${it.name}…" } ?: "Looking up settings for ${Providers.domain(email)}…")
        val plan = Discover.plan(email) { name, type -> Dns.lookup(c, name, type) }
        if (!live()) return Result.Cancelled
        return signIn(plan, email, pass, step, live)
    }

    /**
     * Signs in on the servers [plan] lists, best first (testable without a phone). [confirmed]: the user agreed to
     * the servers the domain's mail records point to ([Result.Confirm]).
     */
    fun signIn(plan: Discover.Plan, email: String, pass: String, step: (String) -> Unit, live: () -> Boolean, confirmed: Boolean = false): Result {
        val domain = Providers.domain(email); val ascii = asciiDomain(email); val local = email.substringBeforeLast('@')
        plan.unsupported?.let { return Result.Unsupported(it) }
        if (plan.google && !googleAppPassword(pass)) return Result.UseGoogle
        // Found only through DNS (which a hostile network can fake) and outside the domain: not without a yes.
        fun needsYes(e: Endpoint) = !confirmed && e.source == Endpoint.Source.MX && e.host != ascii && !e.host.endsWith(".$ascii")

        // Which servers answer at all, all at once (a few seconds): the others are skipped, not waited on.
        step("Checking servers for $domain…")
        val reach = Discover.reachable(plan.imap + plan.smtp).toMutableMap()
        fun down(e: Endpoint) = reach[e.key] != null
        // The most useful error to show if nothing works: a certificate problem, else the first trusted server's.
        var shown: Pair<Endpoint, Throwable>? = plan.imap.firstOrNull { it.sure && down(it) }?.let { it to reach[it.key]!! }
        fun failed(e: Endpoint, x: Throwable) {
            if (Imap.certProblem(x) != null && (shown == null || Imap.certProblem(shown!!.second) == null)) shown = e to x
            else if (shown == null && e.sure) shown = e to x
        }

        // Incoming: the first server that accepts the sign-in. One that answers and refuses it is the right
        // server with the wrong password: the search stops there, so the password goes to no more servers.
        var inOk: Endpoint? = null; var inUser = email; var refused: Pair<Endpoint, Throwable>? = null
        for (e in plan.imap) {
            if (down(e)) continue
            if (!live()) return Result.Cancelled
            if (needsYes(e)) return Result.Confirm(plan, plan.mxName ?: plan.name, e.host)
            step("Signing in to ${e.host}…")
            // A guessed server may want just the name before @ as the username.
            val users = listOfNotNull(e.user ?: email, if (e.user == null && !e.sure && local != email) local else null).distinct()
            for (u in users) {
                if (!live()) return Result.Cancelled
                try { Imap.testImap(server(plan, e, u, e, u, email), u, pass, connectMs = 12000); inOk = e; inUser = u; break }
                catch (x: AuthenticationFailedException) { if (refused == null) refused = e to x }
                catch (x: Exception) { failed(e, x); break }
            }
            if (inOk != null || refused != null) break
        }
        val found = inOk
        if (found == null) {
            refused?.let { (e, x) -> return Result.BadPassword(server(plan, e, e.user ?: email, plan.smtp.firstOrNull() ?: e, null, email), x) }
            val guess = Providers.guess(email).let { g ->
                val i = plan.imap.firstOrNull { it.sure }; val o = plan.smtp.firstOrNull { it.sure }
                if (i == null) g else server(plan, i, i.user, o ?: Endpoint(g.smtpHost, 465, true), o?.user, email)
            }
            return Result.NotFound(guess, shown?.second, shown?.first, plan.mx)
        }

        // Outgoing: the provider's, then the same host as incoming and the usual names, on both usual ports.
        // Servers named after the incoming one count as found the same way.
        val smtp = (plan.smtp.flatMap { listOf(it, Discover.otherSmtpPort(it)) } +
            listOf(Endpoint(found.host, 465, true, source = found.source), Endpoint(found.host, 587, false, source = found.source)) +
            found.host.takeIf { it.startsWith("imap.") }?.let { h -> h.replaceFirst("imap.", "smtp.").let {
                listOf(Endpoint(it, 465, true, source = found.source), Endpoint(it, 587, false, source = found.source)) } }.orEmpty()
            ).filterNot { needsYes(it) }.distinctBy { it.key }
        reach += Discover.reachable(smtp.filter { it.key !in reach })
        var outOk: Endpoint? = null; var outUser = inUser
        // If none works, the most telling failure is shown with its own server: a refused sign-in beats the rest.
        var outFail: Pair<Endpoint, Throwable>? = null
        for (e in smtp) {
            if (down(e)) continue
            if (!live()) return Result.Cancelled
            step("Checking outgoing server ${e.host}…")
            for (u in listOf(e.user ?: inUser, email).distinct()) {
                if (!live()) return Result.Cancelled
                try { Imap.testSmtp(server(plan, found, inUser, e, u, email), u, pass, connectMs = 12000); outOk = e; outUser = u; break }
                catch (x: AuthenticationFailedException) { if (outFail?.second !is AuthenticationFailedException) outFail = e to x }
                catch (x: Exception) { if (outFail == null) outFail = e to x; break }
            }
            if (outOk != null) break
        }
        val out = outOk ?: outFail?.first ?: smtp.firstOrNull { it.sure } ?: smtp.firstOrNull() ?: Endpoint(found.host, 465, true, source = found.source)
        val s = server(plan, found, inUser, out, if (outOk != null) outUser else inUser, email)
        if (outOk == null) return Result.SendFailed(s, outFail?.second ?: reach[out.key] ?: MessagingException("No outgoing server answered"))
        return Result.Ok(s)
    }

    /** Checks settings typed in by hand: exactly these, nothing else is tried. */
    fun manual(c: Context, s: Server, email: String, pass: String, smtpPass: String?, step: (String) -> Unit, live: () -> Boolean): Result =
        if (!online(c)) Result.Offline else check(s, email, pass, smtpPass, step, live)

    fun check(s: Server, email: String, pass: String, smtpPass: String?, step: (String) -> Unit, live: () -> Boolean): Result {
        step("Signing in to ${s.imapHost}…")
        try { Imap.testImap(s, s.imapUser ?: email, pass) }
        catch (x: AuthenticationFailedException) { return Result.BadPassword(s, x) }
        catch (x: Exception) { return Result.Failed(x, s) }
        if (!live()) return Result.Cancelled
        step("Checking outgoing server ${s.smtpHost}…")
        try { Imap.testSmtp(s, s.smtpUser ?: email, smtpPass ?: pass) }
        catch (x: Exception) { return Result.SendFailed(s, x) }
        return Result.Ok(s)
    }

    private fun server(p: Discover.Plan, i: Endpoint, iUser: String?, o: Endpoint, oUser: String?, email: String) = Server(
        p.name, i.host, i.port, o.host, o.port, p.info?.appPasswordUrl, p.info?.appPassword ?: false, p.info?.hint,
        imapSsl = i.ssl, smtpSsl = o.ssl, imapUser = iUser?.takeIf { it != email }, smtpUser = oUser?.takeIf { it != email })

    /**
     * Why a connection to [host]:[port] ([ssl]: SSL/TLS, else STARTTLS) failed, in plain words with what to
     * change. [incoming]: the IMAP server (else SMTP).
     */
    fun reason(e: Throwable, host: String, port: Int, ssl: Boolean, incoming: Boolean, provider: String): String {
        val chain = generateSequence(e) { x -> x.cause?.takeIf { it !== x } }.take(10).toList()
        fun has(k: Class<*>) = chain.any { k.isInstance(it) }
        val msg = chain.mapNotNull { it.message }.joinToString(" ")
        val sslPort = if (incoming) 993 else 465; val tlsPort = if (incoming) 143 else 587
        Imap.certProblem(e)?.let { return it }
        return when {
            e is AuthenticationFailedException -> "The server refused the username or password."
            e is Imap.NoSignIn -> "$host doesn't let mail apps sign in to send mail on port $port. Check the outgoing server's name and port (usually 465 or 587)."
            has(java.net.UnknownHostException::class.java) -> "There's no server called $host. Check the name (your provider's help pages list it)."
            has(java.net.ConnectException::class.java) -> "Nothing answered on port $port of $host. Check the port number."
            has(java.net.SocketTimeoutException::class.java) && !ssl && port == sslPort ->
                "$host didn't answer on port $port with STARTTLS. Port $sslPort normally uses SSL/TLS: choose SSL/TLS."
            has(java.net.SocketTimeoutException::class.java) ->
                "$host didn't answer on port $port. Check the port, or try another network (some Wi-Fi networks block mail ports)."
            chain.any { Imap.noStartTls(it) } ->
                "$host doesn't offer an encrypted connection (STARTTLS) on port $port, so Mail won't send your password to it. Try SSL/TLS on port $sslPort."
            has(javax.net.ssl.SSLException::class.java) && ssl && port == tlsPort ->
                "Port $port normally uses STARTTLS, not SSL/TLS: choose STARTTLS."
            has(javax.net.ssl.SSLException::class.java) && ssl ->
                "$host didn't start an SSL/TLS connection on port $port. If it uses STARTTLS, choose STARTTLS (usually port $tlsPort)."
            has(javax.net.ssl.SSLException::class.java) ->
                "Couldn't switch to an encrypted connection with $host. Check the phone's date and time, or try SSL/TLS on port $sslPort."
            else -> Imap.explain(e, provider, google = false)
        }
    }

    /** What the server itself said when it refused a sign-in (often says why: IMAP switched off, web sign-in needed…). */
    fun serverSaid(e: Throwable): String? =
        e.message?.trim()?.removePrefix("[AUTHENTICATIONFAILED]")?.trim()?.takeIf { it.length in 4..200 && !it.equals("failed", true) }
}
