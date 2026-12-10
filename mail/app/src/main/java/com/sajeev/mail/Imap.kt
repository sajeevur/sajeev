package com.sajeev.mail

import android.content.Context
import com.sun.mail.imap.IMAPFolder
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.util.Properties
import javax.mail.*
import javax.mail.internet.InternetAddress
import javax.mail.internet.MimeMessage
import javax.mail.search.FromStringTerm
import javax.mail.search.OrTerm
import javax.mail.search.SearchTerm

/** Talks to the mail server (Gmail or another provider) over IMAP / SMTP for the active account (Google sign-in or app password). Call only from a background thread. */
object Imap {
    @Volatile private var store: Store? = null
    @Volatile private var storeUser: String? = null
    /**
     * Guards [store], [storeUser] and the folder names in [special] for a moment only. It is never held during a
     * network call: switching account (on the main thread) must never wait for a slow server.
     */
    private val lock = Any()
    private val special = HashMap<String, String>()
    /** The connection [special]'s folder names were looked up on. */
    private var specialFor: Store? = null

    /**
     * Connection settings for [s]. A STARTTLS server ([Server.imapSsl] / [Server.smtpSsl] false) must switch to TLS
     * before signing in, or the connection is dropped; the others use TLS from the start. The server's certificate
     * must be valid and name the host. A password is never sent unencrypted. [connectMs]: how long to wait for the
     * server to answer at all (shorter while setting up an account, so a wrong guess fails fast).
     */
    private fun props(s: Server = Providers.GMAIL, oauth: Boolean = false, connectMs: Int = 20000, readMs: Int? = null) = Properties().apply {
        if (oauth) for (p in listOf("imaps", "imap", "smtps", "smtp")) put("mail.$p.auth.mechanisms", "XOAUTH2")
        for (p in listOf("imaps", "imap")) {
            put("mail.$p.host", s.imapHost); put("mail.$p.port", s.imapPort.toString())
            put("mail.$p.connectiontimeout", connectMs.toString()); put("mail.$p.timeout", (readMs ?: 120000).toString())
            put("mail.$p.ssl.checkserveridentity", "true")
        }
        for (p in listOf("smtps", "smtp")) {
            put("mail.$p.host", s.smtpHost); put("mail.$p.port", s.smtpPort.toString()); put("mail.$p.auth", "true")
            put("mail.$p.connectiontimeout", connectMs.toString()); put("mail.$p.timeout", (readMs ?: 60000).toString())
            put("mail.$p.ssl.checkserveridentity", "true")
        }
        for (p in listOf("imap", "smtp")) { put("mail.$p.starttls.enable", "true"); put("mail.$p.starttls.required", "true") }
    }
    private fun imapProtocol(s: Server) = if (s.imapSsl) "imaps" else "imap"
    private fun smtpProtocol(s: Server) = if (s.smtpSsl) "smtps" else "smtp"

    /** An outgoing server that doesn't take sign-ins on that port (one that only receives mail, say). */
    class NoSignIn(host: String, port: Int) : MessagingException("$host doesn't let mail apps sign in to send on port $port")

    /** Signing in worked for reading (IMAP) but not for sending (SMTP): the outgoing server or its port is wrong. */
    class OutgoingFailed(cause: Exception) : MessagingException(cause.message ?: "Outgoing server failed", cause)

    /** Signs in to [server]'s incoming (IMAP) server once, to check it and the sign-in. */
    fun testImap(server: Server, user: String, pass: String, oauth: Boolean = false, connectMs: Int = 20000) {
        Session.getInstance(props(server, oauth, connectMs, 20000)).getStore(imapProtocol(server))
            .apply { connect(server.imapHost, server.imapPort, user, pass); close() }
    }

    /**
     * Signs in to [server]'s outgoing (SMTP) server once, without sending anything. A server that doesn't take
     * sign-ins at all (a server that only receives mail) doesn't count: it would refuse to send later.
     */
    fun testSmtp(server: Server, user: String, pass: String, connectMs: Int = 20000) {
        val t = Session.getInstance(props(server, false, connectMs, 20000)).getTransport(smtpProtocol(server)) as com.sun.mail.smtp.SMTPTransport
        t.connect(server.smtpHost, server.smtpPort, user, pass)
        try {
            if (!t.supportsExtension("AUTH") && !t.supportsExtension("AUTH=LOGIN")) throw NoSignIn(server.smtpHost, server.smtpPort)
        } finally { runCatching { t.close() } }
    }

    /**
     * Signs in once to check the address and password (or Google access token) on [server]. With a password, the
     * outgoing (SMTP) server is checked too, so a wrong one shows up now rather than at the first send.
     */
    fun test(email: String, pass: String, oauth: Boolean = false, server: Server = Providers.GMAIL) {
        testImap(server, email, pass, oauth)
        if (oauth) return
        try { testSmtp(server, email, pass) } catch (e: MessagingException) { throw OutgoingFailed(e) }
    }

    /**
     * Opens an authenticated IMAP store ([imap]) or SMTP transport on the account's servers: with a Google token
     * (retrying once with a new one) or the account's password (the outgoing server's own sign-in, if it has one).
     */
    private fun <T : Service> login(c: Context, imap: Boolean, make: (Session, Server) -> T): T {
        val email = Account.email(c) ?: throw MessagingException("Not signed in")
        val s = Account.server(c)
        val host = if (imap) s.imapHost else s.smtpHost; val port = if (imap) s.imapPort else s.smtpPort
        if (!Account.google(c)) {
            val pass = Account.password(c) ?: throw MessagingException("Not signed in")
            val user = (if (imap) s.imapUser else s.smtpUser)?.ifBlank { null } ?: email
            val p = if (imap) pass else Account.smtpPassword(c) ?: pass
            return make(Session.getInstance(props(s)), s).also { it.connect(host, port, user, p) }
        }
        val token = GoogleAuth.token(c)
        try {
            return make(Session.getInstance(props(s, true)), s).also { it.connect(host, port, email, token) }
        } catch (e: AuthenticationFailedException) {
            GoogleAuth.invalidate(c, token)
            return make(Session.getInstance(props(s, true)), s).also { it.connect(host, port, email, GoogleAuth.token(c)) }
        }
    }

    private fun store(c: Context): Store {
        val email = Account.email(c) ?: throw MessagingException("Not signed in")
        val seen = synchronized(lock) { store.takeIf { storeUser == email } }
        // isConnected asks the server (NOOP), so it runs outside the lock.
        if (seen != null && seen.isConnected) return seen
        val fresh = login(c, true) { ss, s -> ss.getStore(imapProtocol(s)) }
        var drop: Store? = null
        val use = synchronized(lock) {
            val now = store
            if (now != null && now !== seen && storeUser == email) { drop = fresh; now }   // another thread connected meanwhile
            else { drop = now; store = fresh; storeUser = email; fresh }
        }
        drop?.let { closeLater(it) }
        return use
    }

    /** Drops the connection (signing out / switching account): work still using it stops at its next step. */
    fun disconnect() {
        val old = synchronized(lock) { store.also { store = null; storeUser = null } }
        old?.let { closeLater(it) }
    }

    /** Closing says goodbye to the server, which can take a while on a bad connection: done on its own thread. */
    private fun closeLater(s: Store) { Thread { runCatching { s.close() } }.start() }

    /**
     * Usual folder names, for servers that don't mark their special folders (Gmail names them per language, so it
     * is looked up by IMAP attribute first). Each name also counts directly inside INBOX ("INBOX.Sent Items"),
     * where some servers keep every folder.
     */
    private val knownNames = mapOf(
        "trash" to listOf("[Gmail]/Trash", "[Gmail]/Bin", "[Google Mail]/Trash", "[Google Mail]/Bin",
            "Trash", "Deleted Messages", "Deleted Items", "Deleted", "Bin"),
        "spam" to listOf("[Gmail]/Spam", "[Google Mail]/Spam", "Spam", "Junk", "Bulk", "Bulk Mail", "Junk E-mail", "Junk Email"),
        "all" to listOf("[Gmail]/All Mail", "[Google Mail]/All Mail"),
        "sent" to listOf("[Gmail]/Sent Mail", "[Google Mail]/Sent Mail", "Sent", "Sent Messages", "Sent Items", "Sent Mail"),
        "archive" to listOf("Archive", "Archives"),
    ).mapValues { (_, names) -> names + names.flatMap { listOf("INBOX.$it", "INBOX/$it") } }

    /** Real folder name, found by IMAP attribute or by the usual names; null if the account doesn't show it over IMAP. */
    private fun findFolder(s: Store, key: String): String? {
        if (key == "inbox") return "INBOX"
        synchronized(lock) { if (specialFor === s) special[key]?.let { return it } }
        val attr = when (key) { "spam" -> "\\Junk"; "all" -> "\\All"; "trash" -> "\\Trash"; "sent" -> "\\Sent"; "archive" -> "\\Archive"; else -> return null }
        val all = s.defaultFolder.list("*").mapNotNull { it as? IMAPFolder }
        val hit = all.firstOrNull { f -> runCatching { f.attributes }.getOrNull()?.any { it.equals(attr, true) } == true }
            ?: all.firstOrNull { f -> knownNames[key].orEmpty().any { it.equals(f.fullName, true) } }
        return hit?.fullName?.also { n ->
            synchronized(lock) { if (specialFor !== s) { special.clear(); specialFor = s }; special[key] = n }
        }
    }

    private fun folderName(c: Context, s: Store, key: String): String = findFolder(s, key) ?: run {
        val label = when (key) { "spam" -> "Spam"; "sent" -> "Sent Mail"; "trash" -> "Trash"; "archive" -> "Archive"; else -> "All Mail" }
        if (!Account.gmail(c)) throw MessagingException("Couldn't find the $label folder in this account.")
        throw MessagingException("Gmail is hiding $label from this app. In Gmail on the web: Settings → " +
            "See all settings → Labels → tick \"Show in IMAP\" for $label.")
    }

    /**
     * Makes a folder (Archive, Trash) for an account that has none, where the server keeps your folders (some
     * servers only allow them inside INBOX). Returns its real name.
     */
    private fun makeFolder(s: Store, name: String): String {
        val ns = runCatching { s.personalNamespaces.firstOrNull() }.getOrNull()
        val f = if (ns == null || ns.fullName.isEmpty()) s.getFolder(name) else ns.getFolder(name)
        if (!f.exists()) f.create(Folder.HOLDS_MESSAGES)
        return f.fullName
    }

    private fun folder(c: Context, key: String): IMAPFolder { val s = store(c); return s.getFolder(folderName(c, s, key)) as IMAPFolder }

    /** Runs [block] on the open folder; reconnects once if the connection had dropped. */
    private fun <T> withFolder(c: Context, key: String, mode: Int, block: (IMAPFolder) -> T): T =
        withFolder(c, key, mode, false) { f, _ -> block(f) }

    /**
     * Same, optionally opening with CONDSTORE so Gmail reports its change counter (HIGHESTMODSEQ, passed to
     * [block]; -1 if not available).
     */
    private fun <T> withFolder(c: Context, key: String, mode: Int, condstore: Boolean, block: (IMAPFolder, Long) -> T): T {
        fun open(): IMAPFolder = folder(c, key).also { f ->
            val cs = condstore && (f.store as com.sun.mail.imap.IMAPStore).hasCapability("CONDSTORE")
            if (cs) f.open(mode, com.sun.mail.imap.ResyncData.CONDSTORE) else f.open(mode)
        }
        val f = try { open() } catch (e: Exception) {
            if (e is AuthenticationFailedException || e is GoogleAuth.NeedsConsent ||
                e is com.google.android.gms.common.api.ApiException) throw e
            disconnect(); open()
        }
        try {
            val ms = if (condstore) runCatching { f.highestModSeq }.getOrDefault(-1L) else -1L
            return block(f, if (ms > 0 && ms != Long.MAX_VALUE) ms else -1L)
        } finally { runCatching { if (f.isOpen) f.close(false) } }
    }

    /** Who an email is grouped under: the sender, or in Sent the (first) person it went to. */
    private fun who(m: Message, sent: Boolean): Address? = runCatching {
        if (!sent) m.from?.firstOrNull()
        else (m.getRecipients(Message.RecipientType.TO) ?: m.getRecipients(Message.RecipientType.CC)
            ?: m.getRecipients(Message.RecipientType.BCC))?.firstOrNull()
    }.getOrNull()

    private fun toMail(f: IMAPFolder, m: Message, sent: Boolean): Mail {
        val a = who(m, sent)
        val ia = a as? InternetAddress
        val addr = (ia?.address ?: a?.toString() ?: "unknown").trim().lowercase()
        val name = (ia?.personal ?: "").trim().trim('"')
        val subject = runCatching { m.subject }.getOrNull()?.replace(Regex("\\s+"), " ")?.trim() ?: ""
        val date = runCatching { (m.receivedDate ?: m.sentDate)?.time }.getOrNull() ?: 0L
        val unsub = runCatching { m.getHeader("List-Unsubscribe")?.firstOrNull() }.getOrNull()
            ?.replace(Regex("\\s+"), "") ?: ""
        val oneClick = runCatching { m.getHeader("List-Unsubscribe-Post")?.any { it.contains("One-Click", true) } }
            .getOrNull() == true
        val msgId = runCatching { (m as MimeMessage).messageID }.getOrNull()?.trim() ?: ""
        return Mail(f.getUID(m), addr, name, subject, date, m.isSet(Flags.Flag.SEEN), unsub, oneClick, msgId)
    }

    class SyncResult(val total: Int, val added: Int, val autoDeleted: Int)

    private val headerProfile = FetchProfile().apply {
        add(UIDFolder.FetchProfileItem.UID); add(FetchProfile.Item.FLAGS)
        add(FetchProfile.Item.ENVELOPE); add("List-Unsubscribe"); add("List-Unsubscribe-Post")
    }

    /** Downloads headers of [msgs] in chunks of 300, reporting progress. */
    private fun download(f: IMAPFolder, msgs: List<Message>, into: MutableMap<Long, Mail>, sent: Boolean, progress: (String) -> Unit) {
        var done = 0
        for (chunk in msgs.chunked(300)) {
            if (msgs.size > 300) progress("Downloading ${"%,d".format(done)} of ${"%,d".format(msgs.size)} emails…")
            val arr = chunk.toTypedArray()
            f.fetch(arr, headerProfile)
            for (m in arr) runCatching { toMail(f, m, sent) }.getOrNull()?.let { into[it.uid] = it }
            done += chunk.size
        }
    }

    /** UIDs on the server from [from] upwards (one short command, used to spot deleted / new emails). */
    private fun uidsFrom(f: IMAPFolder, from: Long): List<Long> {
        @Suppress("UNCHECKED_CAST")
        return f.doCommand(IMAPFolder.ProtocolCommand { p ->
            val r = p.command("UID SEARCH UID ${from.coerceAtLeast(1)}:*", null)
            val out = ArrayList<Long>()
            if (r.last().isOK) for (x in r) {
                val ir = x as? com.sun.mail.imap.protocol.IMAPResponse ?: continue
                if (ir.keyEquals("SEARCH")) while (true) { val n = ir.readLong(); if (n < 0) break; out += n }
            }
            p.notifyResponseHandlers(r); p.handleResult(r.last())
            out
        }) as List<Long>
    }

    /**
     * Brings the folder's cache up to date. The first time (or after the scan size changes) it scans the newest
     * emails fully; after that it only asks Gmail what changed since the last check: new emails, read/unread
     * changes (CONDSTORE) and deletions. That's what makes later refreshes take a second or two.
     */
    fun sync(c: Context, key: String, progress: (String) -> Unit): SyncResult {
        val cache = Mailbox.cache(c, key)
        val limit = Mailbox.scanLimit(c)
        var added = 0
        withFolder(c, key, Folder.READ_ONLY, condstore = true) { f, modseq ->
            val uv = f.uidValidity
            val incremental = cache.uidValidity == uv && cache.limit == limit && cache.modseq > 0 && modseq > 0 &&
                cache.mails.isNotEmpty()
            val next = HashMap<Long, Mail>()
            if (incremental) {
                progress("Checking for new mail…")
                val minUid = cache.mails.keys.min()
                val maxUid = cache.mails.keys.max()
                val server = uidsFrom(f, minUid)
                val onServer = server.toHashSet()
                for ((u, m) in cache.mails) if (u in onServer) next[u] = m        // drop deleted / moved
                // read / unread changes since the last check
                if (modseq != cache.modseq) for (m in f.getMessagesByUIDChangedSince(minUid, UIDFolder.LASTUID, cache.modseq)) {
                    val u = runCatching { f.getUID(m) }.getOrNull() ?: continue
                    val o = next[u] ?: continue
                    val seen = m.isSet(Flags.Flag.SEEN)
                    if (o.seen != seen) next[u] = o.copy(seen = seen)
                }
                // new emails
                val fresh = server.filter { it > maxUid }
                if (fresh.isNotEmpty()) {
                    progress("Downloading ${plural(fresh.size)}…")
                    val msgs = fresh.chunked(1000).flatMap { ch -> f.getMessagesByUID(ch.toLongArray()).filterNotNull() }
                    download(f, msgs, next, key == "sent", progress)
                }
                added = fresh.size
                // keep roughly the newest [limit]
                if (limit > 0 && next.size > limit + limit / 5) next.keys.sorted().take(next.size - limit).forEach { next.remove(it) }
            } else {
                progress("Checking ${Mailbox.FOLDERS.first { it.first == key }.second}…")
                val old = if (cache.uidValidity == uv) cache.mails else emptyMap()
                val all = f.messages
                val recent = if (limit > 0 && all.size > limit) all.copyOfRange(all.size - limit, all.size) else all
                f.fetch(recent, FetchProfile().apply { add(UIDFolder.FetchProfileItem.UID); add(FetchProfile.Item.FLAGS) })
                val todo = ArrayList<Message>()
                for (m in recent) {
                    val o = old[f.getUID(m)]
                    if (o == null) todo += m
                    else { val seen = m.isSet(Flags.Flag.SEEN); next[o.uid] = if (o.seen == seen) o else o.copy(seen = seen) }
                }
                download(f, todo, next, key == "sent", progress)
                added = todo.size
            }
            cache.uidValidity = uv
            cache.limit = limit
            cache.modseq = modseq
            cache.mails = next
            cache.updated = System.currentTimeMillis()
            Mailbox.save(c, key)
        }
        // Blocked senders: move whatever arrived from them to Trash.
        var auto = 0
        if (key == "inbox") {
            val blocked = Mailbox.blocked(c)
            if (blocked.isNotEmpty()) {
                val locked = Mailbox.locked(c); val lockedSenders = Mailbox.lockedSenders(c)
                val hit = cache.mails.values.filter {
                    Mailbox.isBlocked(blocked, it.addr) && it.msgId !in locked && !Mailbox.isSenderLocked(lockedSenders, it.addr)
                }.map { it.uid }
                // A failure here doesn't fail the refresh (the emails are already up to date); the next one tries again.
                if (hit.isNotEmpty()) { progress("Removing mail from blocked senders…"); auto = runCatching { hit.size - delete(c, key, hit) }.getOrDefault(0) }
            }
        }
        return SyncResult(cache.mails.size, added, auto)
    }

    private fun plural(n: Int) = if (n == 1) "1 new email" else "${"%,d".format(n)} new emails"

    /**
     * Loads every email from these senders that the scan didn't cover (older than the newest N), so a sender's
     * page shows all of them. Returns how many were added.
     */
    fun fetchSender(c: Context, key: String, groupKey: String, byDomain: Boolean): Int {
        if (Mailbox.scanLimit(c) == 0) return 0
        val cache = Mailbox.cache(c, key)
        var added = 0
        withFolder(c, key, Folder.READ_ONLY) { f ->
            val found = f.search(term(key, groupKey))
            if (found.isEmpty()) return@withFolder
            f.fetch(found, FetchProfile().apply { add(UIDFolder.FetchProfileItem.UID) })
            val have = cache.mails
            val missing = found.filter { f.getUID(it) !in have }
            if (missing.isEmpty()) return@withFolder
            val got = HashMap<Long, Mail>()
            download(f, missing, got, key == "sent") { }
            val match = got.filterValues { Mailbox.groupKey(it, byDomain) == groupKey }
            cache.mails = have + match
            added = match.size
            Mailbox.save(c, key)
        }
        return added
    }

    /**
     * UIDs of every email in the folder from these senders / domains: the cached ones plus, when only part of the
     * folder is scanned, a server search so older emails from them are included too.
     */
    fun uidsFor(c: Context, key: String, groupKeys: Collection<String>, byDomain: Boolean): List<Long> {
        val set = groupKeys.toHashSet()
        val out = Mailbox.cache(c, key).mails.values.filter { Mailbox.groupKey(it, byDomain) in set }.map { it.uid }.toHashSet()
        if (Mailbox.scanLimit(c) == 0) return out.toList()
        withFolder(c, key, Folder.READ_ONLY) { f ->
            for (chunk in set.toList().chunked(20)) {
                val terms: Array<SearchTerm> = chunk.map { term(key, it) }.toTypedArray()
                val found = f.search(if (terms.size == 1) terms[0] else OrTerm(terms))
                if (found.isEmpty()) continue
                f.fetch(found, FetchProfile().apply { add(UIDFolder.FetchProfileItem.UID); add(FetchProfile.Item.ENVELOPE) })
                for (m in found) {
                    val addr = ((who(m, key == "sent") as? InternetAddress)?.address ?: continue).lowercase()
                    if ((if (byDomain) Mailbox.domain(addr) else addr) in set) out += f.getUID(m)
                }
            }
        }
        return out.toList()
    }

    /** Server search for one sender (or, in Sent, recipient) / domain. */
    private fun term(key: String, who: String): SearchTerm =
        if (key == "sent") javax.mail.search.RecipientStringTerm(Message.RecipientType.TO, who) else FromStringTerm(who)

    private fun messages(f: IMAPFolder, uids: List<Long>) = f.getMessagesByUID(uids.toLongArray()).filterNotNull().toTypedArray()

    /**
     * Moves to Trash (Gmail empties it after 30 days). Locked emails and emails from locked senders / domains are
     * checked on the server and left alone. Returns how many were kept because they are locked.
     */
    fun delete(c: Context, key: String, uids: Collection<Long>, force: Boolean = false): Int {
        // [force]: you confirmed it's you and chose to delete a locked email anyway.
        val locked = if (force) emptySet() else Mailbox.locked(c)
        val lockedSenders = if (force) emptySet() else Mailbox.lockedSenders(c)
        val gmail = Account.gmail(c)
        // An account with no Trash folder gets one (Gmail's may only be hidden from IMAP: see gmailTrash).
        val trash = store(c).let { s -> findFolder(s, "trash") ?: if (gmail) null else makeFolder(s, "Trash") }
        val kept = HashSet<Long>()
        withFolder(c, key, Folder.READ_WRITE) { f ->
            for (chunk in uids.toList().chunked(500)) {
                var m = messages(f, chunk)
                if (m.isEmpty()) continue
                if (locked.isNotEmpty() || lockedSenders.isNotEmpty()) {
                    f.fetch(m, FetchProfile().apply { add(UIDFolder.FetchProfileItem.UID); add(FetchProfile.Item.ENVELOPE) })
                    val keep = m.filter {
                        val id = runCatching { (it as MimeMessage).messageID }.getOrNull()?.trim() ?: ""
                        val from = (who(it, key == "sent") as? InternetAddress)?.address?.lowercase() ?: ""
                        id in locked || Mailbox.isSenderLocked(lockedSenders, from)
                    }
                    keep.forEach { kept += f.getUID(it) }
                    m = m.filter { it !in keep }.toTypedArray()
                    if (m.isEmpty()) continue
                }
                if (trash != null) move(f, m, f.store.getFolder(trash))
                else gmailTrash(f, m.map { f.getUID(it) })   // Trash hidden from IMAP: label the emails \Trash instead
            }
        }
        Mailbox.remove(c, key, uids.filter { it !in kept })
        return kept.size
    }

    /** Moves emails to [to]: with IMAP MOVE where the server has it, else copy, mark deleted and expunge. */
    private fun move(f: IMAPFolder, m: Array<Message>, to: Folder) {
        if ((f.store as com.sun.mail.imap.IMAPStore).hasCapability("MOVE")) { f.moveMessages(m, to); return }
        f.copyMessages(m, to)
        f.setFlags(m, Flags(Flags.Flag.DELETED), true)
        expunge(f, m)
    }

    /**
     * Removes emails already marked deleted. Only these ones where the server can (UIDPLUS: Gmail and most
     * others); otherwise the folder's standard expunge, which removes every email marked deleted.
     */
    private fun expunge(f: IMAPFolder, m: Array<Message>) {
        if ((f.store as com.sun.mail.imap.IMAPStore).hasCapability("UIDPLUS")) f.expunge(m) else f.expunge()
    }

    /** Gmail's own way to bin emails (works even when Trash isn't shown in IMAP): add the \Trash label. */
    private fun gmailTrash(f: IMAPFolder, uids: List<Long>) {
        if (uids.isEmpty()) return
        f.doCommand(IMAPFolder.ProtocolCommand { p ->
            val r = p.command("UID STORE ${uids.joinToString(",")} +X-GM-LABELS (\\Trash)", null)
            p.notifyResponseHandlers(r)
            p.handleResult(r.last())
            null
        })
    }

    /**
     * Takes emails out of the Inbox. Gmail: they stay in All mail. Others: they move to the Archive folder
     * (made if the account has none).
     */
    fun archive(c: Context, uids: Collection<Long>) {
        val gmail = Account.gmail(c)
        val target = if (gmail) null else store(c).let { s -> findFolder(s, "archive") ?: makeFolder(s, "Archive") }
        withFolder(c, "inbox", Folder.READ_WRITE) { f ->
            for (chunk in uids.toList().chunked(500)) {
                val m = messages(f, chunk); if (m.isEmpty()) continue
                if (target != null) { move(f, m, f.store.getFolder(target)); continue }
                f.setFlags(m, Flags(Flags.Flag.DELETED), true)
                expunge(f, m)
            }
        }
        Mailbox.remove(c, "inbox", uids)
    }

    /** Spam -> Inbox. */
    fun notSpam(c: Context, uids: Collection<Long>) {
        withFolder(c, "spam", Folder.READ_WRITE) { f ->
            val inbox = f.store.getFolder("INBOX")
            for (chunk in uids.toList().chunked(500)) { val m = messages(f, chunk); if (m.isNotEmpty()) move(f, m, inbox) }
        }
        Mailbox.remove(c, "spam", uids)
    }

    fun markRead(c: Context, key: String, uids: Collection<Long>, read: Boolean = true) {
        withFolder(c, key, Folder.READ_WRITE) { f ->
            for (chunk in uids.toList().chunked(500)) { val m = messages(f, chunk); if (m.isNotEmpty()) f.setFlags(m, Flags(Flags.Flag.SEEN), read) }
        }
        Mailbox.setSeen(c, key, uids, read)
    }

    // ---- reading ----

    /** An attachment as listed in the reader. */
    class Att(val name: String, val mime: String, val size: Int)

    class Body(
        val html: String, val attachments: List<Att>, val to: String,
        /** Plain text of the email, for quoting in a reply / forward. */
        val plain: String,
        val messageId: String?, val references: String?,
        val replyTo: List<String>, val toList: List<String>, val ccList: List<String>, val from: String,
        /** Images inside the email (Content-ID -> data URI), for <img src="cid:…">. */
        val inline: Map<String, String> = emptyMap(),
        /** Exactly as in the email's headers: (name, address) for the sender, To, Cc and Reply-To. */
        val people: Map<String, List<Pair<String, String>>> = emptyMap(),
    )

    /** What's inside an email: its text, its attachments (in a fixed order) and inline images. */
    private class Scan {
        var html: String? = null; var plain: String? = null
        val atts = ArrayList<Part>()
        val inline = HashMap<String, String>()
    }

    private fun scan(m: Message, readInline: Boolean): Scan {
        val r = Scan()
        fun text(p: Part): String = runCatching {
            when (val c = p.content) {
                is String -> c
                is java.io.InputStream -> c.use { it.readBytes().toString(Charsets.UTF_8) }
                else -> c.toString()
            }
        }.getOrElse { runCatching { p.inputStream.use { it.readBytes().toString(Charsets.UTF_8) } }.getOrDefault("") }
        fun walk(p: Part) {
            val disp = runCatching { p.disposition }.getOrNull()
            val name = runCatching { p.fileName }.getOrNull()
            when {
                p.isMimeType("multipart/*") -> runCatching {
                    val mp = p.content as Multipart
                    for (i in 0 until mp.count) walk(mp.getBodyPart(i))
                }
                // Logo etc. referenced from the HTML (cid:): keep it for display rather than listing it.
                p.isMimeType("image/*") && (p as? javax.mail.internet.MimePart)?.contentID != null &&
                    !Part.ATTACHMENT.equals(disp, true) -> {
                    if (readInline) runCatching {
                        val cid = (p as javax.mail.internet.MimePart).contentID.trim('<', '>', ' ')
                        val bytes = p.inputStream.use { it.readBytes() }
                        if (bytes.size < 4_000_000) r.inline[cid] = "data:" +
                            p.contentType.substringBefore(';').trim().lowercase() + ";base64," +
                            android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
                    }
                }
                Part.ATTACHMENT.equals(disp, true) || (name != null && !p.isMimeType("text/*")) -> r.atts += p
                p.isMimeType("text/html") -> if (r.html == null) r.html = text(p)
                p.isMimeType("text/plain") -> if (r.plain == null) r.plain = text(p)
                p.isMimeType("message/rfc822") -> r.atts += p
            }
        }
        walk(m)
        return r
    }

    private fun attName(p: Part, i: Int): String {
        val n = runCatching { p.fileName }.getOrNull()?.let { runCatching { javax.mail.internet.MimeUtility.decodeText(it) }.getOrDefault(it) }
        return n?.ifBlank { null } ?: if (p.isMimeType("message/rfc822")) "attached-email-${i + 1}.eml" else "attachment-${i + 1}"
    }
    private fun attMime(p: Part) = runCatching { p.contentType.substringBefore(';').trim().lowercase() }.getOrDefault("application/octet-stream")

    /** Downloads attachment number [index] of an email into [dir]; returns the file. */
    fun attachment(c: Context, key: String, uid: Long, index: Int, dir: java.io.File): java.io.File =
        withFolder(c, key, Folder.READ_ONLY) { f ->
            val m = f.getMessageByUID(uid) ?: throw MessagingException("This email is no longer in the folder.")
            val p = scan(m, false).atts.getOrNull(index) ?: throw MessagingException("Attachment not found.")
            val safe = attName(p, index).replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").trim().take(120)
                .let { if (it.isEmpty() || it.all { ch -> ch == '.' }) "attachment-${index + 1}" else it }
            // Per account too: two accounts can have an email with the same folder and number.
            val folder = java.io.File(dir, "$key${Accounts.sfx(c)}-$uid-$index").apply { mkdirs() }
            val out = java.io.File(folder, safe)
            if (!out.exists() || out.length() == 0L) {
                val tmp = java.io.File(folder, "$safe.part")
                (if (p.isMimeType("message/rfc822")) java.io.ByteArrayInputStream(
                    java.io.ByteArrayOutputStream().also { (p.content as Message).writeTo(it) }.toByteArray())
                 else p.inputStream).use { inp -> tmp.outputStream().use { inp.copyTo(it) } }
                tmp.renameTo(out)
            }
            out
        }

    /** Downloads one email's text and marks it read. */
    fun body(c: Context, key: String, uid: Long): Body {
        val account = Accounts.active(c)
        return readBody(c, key, uid).also {
            // Switched account while it loaded: these numbers belong to the other account's cache.
            if (Accounts.active(c) == account) {
                Mailbox.setSeen(c, key, listOf(uid), true); it.messageId?.let { id -> Mailbox.setMsgId(c, key, uid, id.trim()) }
            }
        }
    }

    private fun readBody(c: Context, key: String, uid: Long): Body = withFolder(c, key, Folder.READ_WRITE) { f ->
        val m = f.getMessageByUID(uid) ?: throw MessagingException("This email is no longer in the folder.")
        val sc = scan(m, true)
        val html = sc.html; val plain = sc.plain; val inline = sc.inline
        val atts = sc.atts.mapIndexed { i, p -> Att(attName(p, i), attMime(p), runCatching { p.size }.getOrDefault(-1)) }
        if (!m.isSet(Flags.Flag.SEEN)) m.setFlag(Flags.Flag.SEEN, true)
        val to = runCatching { m.getRecipients(Message.RecipientType.TO)?.joinToString(", ") { (it as? InternetAddress)?.toUnicodeString() ?: it.toString() } }.getOrNull() ?: ""
        fun addrs(a: Array<Address>?) = a.orEmpty().mapNotNull { (it as? InternetAddress)?.address?.lowercase() }
        fun named(a: () -> Array<Address>?) = runCatching { a() }.getOrNull().orEmpty().mapNotNull { x ->
            (x as? InternetAddress)?.let { ia -> (ia.personal?.trim().orEmpty()) to ia.toUnicodeString().substringAfterLast('<').removeSuffix(">").trim() }
                ?.takeIf { it.second.isNotEmpty() }
        }
        val people = mapOf("From" to named { m.from }, "To" to named { m.getRecipients(Message.RecipientType.TO) },
            "Cc" to named { m.getRecipients(Message.RecipientType.CC) }, "Reply-To" to named { m.replyTo })
        fun header(n: String) = runCatching { m.getHeader(n)?.firstOrNull() }.getOrNull()
        val quote = (plain ?: html?.let {
            android.text.Html.fromHtml(it.replace(Regex("(?is)<(style|script|head)[^>]*>.*?</\\1>"), ""),
                android.text.Html.FROM_HTML_MODE_COMPACT).toString().replace('\uFFFC', ' ')
        } ?: "").trim().take(20000)
        val fromAddr = (m.from?.firstOrNull() as? InternetAddress)
        val page = html ?: plain?.let {
            "<pre style=\"white-space:pre-wrap;word-wrap:break-word;font-family:sans-serif;font-size:15px\">" +
                it.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;") + "</pre>"
        } ?: "<p style=\"color:#888\">(no text)</p>"
        Body(page, atts, to, quote, header("Message-ID"), header("References"),
            runCatching { addrs(m.replyTo) }.getOrDefault(emptyList()),
            runCatching { addrs(m.getRecipients(Message.RecipientType.TO)) }.getOrDefault(emptyList()),
            runCatching { addrs(m.getRecipients(Message.RecipientType.CC)) }.getOrDefault(emptyList()),
            fromAddr?.toUnicodeString() ?: "", inline, people)
    }

    // ---- writing ----

    class Attachment(val name: String, val mime: String, val bytes: ByteArray)

    /**
     * A session for building an email from you: its Message-ID ends in your own domain (without this it would be
     * "@localhost", which spam filters dislike).
     */
    private fun mailSession(c: Context) = Session.getInstance(props().apply {
        put("mail.from", Account.email(c) ?: throw MessagingException("Not signed in"))
    })

    /** Sends through the account's outgoing server (Gmail keeps a copy in Sent by itself; see [saveToSent]). */
    fun send(
        c: Context, to: List<String>, cc: List<String>, bcc: List<String>, subject: String, text: String, html: String?,
        inReplyTo: String?, references: String?, files: List<Attachment>,
    ) {
        val msg = MimeMessage(mailSession(c)).apply {
            setFrom(me(c))
            if (to.isNotEmpty()) setRecipients(Message.RecipientType.TO, to.map { InternetAddress(it) }.toTypedArray())
            if (cc.isNotEmpty()) setRecipients(Message.RecipientType.CC, cc.map { InternetAddress(it) }.toTypedArray())
            if (bcc.isNotEmpty()) setRecipients(Message.RecipientType.BCC, bcc.map { InternetAddress(it) }.toTypedArray())
            setSubject(subject, "UTF-8")
            inReplyTo?.let { setHeader("In-Reply-To", it) }
            (listOfNotNull(references, inReplyTo).joinToString(" ").ifBlank { null })?.let { setHeader("References", it) }
            sentDate = java.util.Date()
            // Rich text: multipart/alternative with a plain copy for old mail apps.
            fun alternative() = javax.mail.internet.MimeMultipart("alternative").apply {
                addBodyPart(javax.mail.internet.MimeBodyPart().apply { setText(text, "UTF-8") })
                addBodyPart(javax.mail.internet.MimeBodyPart().apply { setContent(html, "text/html; charset=UTF-8") })
            }
            if (files.isEmpty()) { if (html == null) setText(text, "UTF-8") else setContent(alternative()) }
            else setContent(javax.mail.internet.MimeMultipart().apply {
                addBodyPart(javax.mail.internet.MimeBodyPart().apply { if (html == null) setText(text, "UTF-8") else setContent(alternative()) })
                for (f in files) addBodyPart(javax.mail.internet.MimeBodyPart().apply {
                    dataHandler = javax.activation.DataHandler(javax.mail.util.ByteArrayDataSource(f.bytes, f.mime))
                    fileName = javax.mail.internet.MimeUtility.encodeText(f.name, "UTF-8", null)
                    disposition = Part.ATTACHMENT
                })
            })
        }
        login(c, false) { ss, s -> ss.getTransport(smtpProtocol(s)) }.use { t -> t.sendMessage(msg, msg.allRecipients) }
        // Gmail files sent mail in Sent by itself; many others don't. A moment later (so a provider that does has
        // done it), a copy goes there unless it's already there: in the background, so sending doesn't wait. Not
        // if you've switched account by then (it would land in the other account's Sent).
        if (!Account.gmail(c)) {
            val app = c.applicationContext; val account = Accounts.active(app)
            BaseActivity.main.postDelayed({
                BaseActivity.worker.execute { if (Accounts.active(app) == account) runCatching { saveToSent(app, msg) } }
            }, 2500)
        }
    }

    /** Adds a just-sent email to the Sent folder, unless the provider already filed it there. */
    private fun saveToSent(c: Context, msg: MimeMessage) {
        val id = msg.messageID ?: return
        withFolder(c, "sent", Folder.READ_WRITE) { f ->
            if (f.search(javax.mail.search.HeaderTerm("Message-ID", id)).isEmpty()) {
                msg.setFlag(Flags.Flag.SEEN, true)
                f.appendMessages(arrayOf(msg))
            }
        }
    }

    /** Your address, with your name (Settings → Your name) when set. */
    private fun me(c: Context): InternetAddress {
        val email = Account.email(c) ?: throw MessagingException("Not signed in")
        val name = Account.name(c)
        return if (name.isBlank()) InternetAddress(email) else InternetAddress(email, name, "UTF-8")
    }

    /** People you've written to, from the newest 1,500 emails in Sent (for address suggestions). */
    fun sentContacts(c: Context): List<Contact> = withFolder(c, "sent", Folder.READ_ONLY) { f ->
        val all = f.messages
        val recent = if (all.size > 1500) all.copyOfRange(all.size - 1500, all.size) else all
        f.fetch(recent, FetchProfile().apply { add(FetchProfile.Item.ENVELOPE) })
        val count = HashMap<String, Int>(); val names = HashMap<String, String>()
        for (m in recent) for (t in arrayOf(Message.RecipientType.TO, Message.RecipientType.CC, Message.RecipientType.BCC)) {
            for (a in runCatching { m.getRecipients(t) }.getOrNull().orEmpty()) {
                val ia = a as? InternetAddress ?: continue
                val addr = ia.address?.lowercase() ?: continue
                count[addr] = (count[addr] ?: 0) + 1
                ia.personal?.takeIf { it.isNotBlank() }?.let { names[addr] = it }
            }
        }
        count.map { (a, n) -> Contact(a, names[a] ?: "", n) }
    }

    // ---- unsubscribe ----

    sealed class Unsub {
        object Done : Unsub()
        class OpenPage(val url: String) : Unsub()
        object NotOffered : Unsub()
    }

    /**
     * Uses the email's List-Unsubscribe header: one-click (RFC 8058) web request if offered, else an unsubscribe
     * email sent from your account, else the sender's unsubscribe web page to open.
     */
    fun unsubscribe(c: Context, m: Mail): Unsub {
        val links = Regex("<([^>]+)>").findAll(m.unsub).map { it.groupValues[1].trim() }.toList()
        val web = links.firstOrNull { it.startsWith("https://", true) || it.startsWith("http://", true) }
        val mailto = links.firstOrNull { it.startsWith("mailto:", true) }
        // One-click (RFC 8058) is HTTPS only.
        if (web != null && m.oneClick && web.startsWith("https://", true)) {
            runCatching {
                // The link comes from the sender: only public servers (never your router / home network), and a
                // redirect isn't followed anywhere (it already means the request was taken).
                val u = URL(web)
                if (!Images.isPublic(u)) return@runCatching
                val con = u.openConnection() as HttpURLConnection
                con.requestMethod = "POST"; con.doOutput = true; con.connectTimeout = 15000; con.readTimeout = 20000
                con.instanceFollowRedirects = false
                con.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                con.outputStream.use { it.write("List-Unsubscribe=One-Click".toByteArray()) }
                val code = con.responseCode; con.disconnect()
                if (code in 200..399) return Unsub.Done
            }
        }
        if (mailto != null) {
            runCatching { sendMailto(c, mailto); return Unsub.Done }
        }
        if (web != null) return Unsub.OpenPage(web)
        return Unsub.NotOffered
    }

    /**
     * Sends the unsubscribe email a mailto: link asks for. The link comes from the sender, so it is treated as
     * untrusted: one recipient only, no line breaks in the subject (no extra headers), short text.
     */
    private fun sendMailto(c: Context, mailto: String) {
        val rest = mailto.substring(7)
        fun dec(s: String) = runCatching { URLDecoder.decode(s.replace("+", "%2B"), "UTF-8") }.getOrDefault(s)
        val to = InternetAddress(dec(rest.substringBefore('?')).split(',').first().trim(), true)
        if (to.address.count { it == '@' } != 1) throw MessagingException("Bad unsubscribe address")
        val q = rest.substringAfter('?', "").split('&').filter { '=' in it }
            .associate { it.substringBefore('=').lowercase() to dec(it.substringAfter('=')) }
        val subj = q["subject"]?.replace(Regex("[\\p{Cntrl}]"), " ")?.trim()?.take(200)?.ifBlank { null } ?: "unsubscribe"
        val body = q["body"]?.replace(Regex("[\\p{Cntrl}&&[^\\n]]"), " ")?.trim()?.take(2000)?.ifBlank { null } ?: "unsubscribe"
        val msg = MimeMessage(mailSession(c)).apply {
            setFrom(me(c))
            setRecipient(Message.RecipientType.TO, to)
            setSubject(subj, "UTF-8")
            setText(body, "UTF-8")
        }
        login(c, false) { ss, s -> ss.getTransport(smtpProtocol(s)) }.use { t -> t.sendMessage(msg, arrayOf(to)) }
    }

    /**
     * What's wrong with a server's security certificate, in plain words; null if the error isn't about one. Mail
     * only talks to servers whose certificate is valid and made for that server name, so nobody in between (on
     * public Wi-Fi, say) can pretend to be your mail server and catch your password.
     */
    fun certProblem(e: Throwable): String? {
        val chain = generateSequence(e) { x -> x.cause?.takeIf { it !== x } }.take(10).toList()
        val msg = chain.mapNotNull { it.message }.joinToString(" ")
        Regex("Can't verify identity of server: ?(\\S*)").find(msg)?.let { m ->
            val host = m.groupValues[1].ifEmpty { "the server" }
            return "The security certificate of $host is made out to a different name, so it might not be your mail server. " +
                "Use the exact server name your provider gives (for your own domain this is often the hosting company's server name)."
        }
        return when {
            chain.any { it is java.security.cert.CertificateExpiredException } || msg.contains("expired", true) && msg.contains("cert", true) ->
                "The mail server's security certificate has expired (or the phone's date is wrong). Check the date and time; otherwise your provider needs to renew it."
            chain.any { it is java.security.cert.CertPathValidatorException || it is java.security.cert.CertPathBuilderException } ||
                msg.contains("Trust anchor", true) || msg.contains("certification path", true) ->
                "The mail server's security certificate isn't trusted by this phone (it may be self-signed). For your safety Mail only connects to servers with a valid certificate. Ask your provider for the right server name."
            else -> null
        }
    }

    /** JavaMail's "STARTTLS required but not supported…": the server won't encrypt on that port (not a failed attempt). */
    fun noStartTls(e: Throwable) = e.message?.let { Regex("(?i)STARTTLS (is )?required but").containsMatchIn(it) } == true

    /**
     * Short human message for an exception. [provider] and [google] describe the account it happened on: by default
     * the active one (the sign-in screen passes the account it's trying).
     */
    fun explain(e: Throwable, provider: String = Account.label, google: Boolean = Account.googleMode): String {
        // The real reason is often wrapped (MessagingException → IOException → …): look through the chain.
        val chain = generateSequence(e) { x -> x.cause?.takeIf { it !== x } }.take(8).toList()
        fun has(k: Class<*>) = chain.any { k.isInstance(it) }
        return when {
            e is com.google.android.gms.common.api.ApiException -> GoogleAuth.explain(e)
            e is GoogleAuth.NeedsConsent -> "Google needs you to allow access again."
            e is AuthenticationFailedException && google ->
                "Gmail refused the Google sign-in. Sign in with Google again (your emails stay on the phone)."
            e is AuthenticationFailedException ->
                if (provider == "Gmail") "Gmail refused the sign-in. Check the address and app password, and that IMAP is on in Gmail settings."
                else "$provider refused the sign-in. Check the address and the password (most providers need an app password, made in your account's security settings), and that IMAP access is on."
            has(java.net.UnknownHostException::class.java) ->
                if (provider == "Gmail") "No internet connection. Check Wi-Fi or mobile data and try again."
                else "Couldn't reach $provider. Check Wi-Fi or mobile data. If the internet works, the server name may be wrong: check it in Settings → Server settings."
            has(java.net.SocketTimeoutException::class.java) || has(java.net.ConnectException::class.java) ->
                "$provider didn't respond. Check your connection and try again."
            certProblem(e) != null -> certProblem(e)!!
            chain.any { noStartTls(it) } ->
                "$provider's server doesn't offer an encrypted connection (STARTTLS) on this port, so Mail won't send your password to it. Use SSL/TLS (port 993 for incoming, 465 for outgoing) in Server settings."
            has(javax.net.ssl.SSLException::class.java) ->
                "Couldn't make a secure connection to $provider. Check the phone's date and time, or try another network."
            e is FolderClosedException || e is StoreClosedException -> "The connection to $provider dropped. Try again."
            e is OutOfMemoryError -> "Not enough memory for this. Try a smaller attachment."
            else -> e.message?.takeIf { it.isNotBlank() } ?: "Something went wrong (${e.javaClass.simpleName})."
        }
    }
}
