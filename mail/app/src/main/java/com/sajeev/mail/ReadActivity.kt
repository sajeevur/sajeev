package com.sajeev.mail

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.LinearLayout
import android.widget.ProgressBar
import java.text.DateFormat
import java.util.Date

/**
 * Shows one email at a readable size (see [render]). Images are put into the page by the app (see [Images]); any
 * that can't load are left out. Remote images load by themselves per Settings (default: on Wi-Fi only);
 * otherwise they wait for "Show images".
 */
class ReadActivity : BaseActivity() {
    private lateinit var web: WebView
    private var html = ""
    private var body: Imap.Body? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val folder = intent.getStringExtra("folder") ?: "inbox"
        val uid = intent.getLongExtra("uid", -1)
        val m = Mailbox.cache(this, folder).mails[uid]
        if (m == null) { finish(); return }

        header.addView(headerIcon(R.drawable.ic_back) { finish() })
        // In Sent, the header names who it went to.
        headerTitle((if (folder == "sent") "To: " else "") + m.name.ifBlank { m.addr }, m.addr)
        fun msgId() = body?.messageId?.trim()?.ifBlank { null } ?: m.msgId
        fun senderLocked() = Mailbox.isSenderLocked(Mailbox.lockedSenders(this), m.addr)
        fun locked() = Mailbox.isLocked(this, msgId())
        lateinit var lockChip: View
        fun setLock(on: Boolean) {
            val id = msgId()
            if (id.isBlank()) { showError("Can't lock this email. It has no Message-ID."); return }
            val apply = {
                Mailbox.setLocked(this, id, on)
                lockChip.visibility = if (on || senderLocked()) View.VISIBLE else View.GONE
                toast(if (on) "Locked. This email won't be deleted." else "Unlocked")
            }
            if (on) apply() else authenticate("Unlock this email") { apply() }
        }
        header.addView(headerIcon(R.drawable.ic_more) {
            val p = popup(null, "")
            p.item("Mark unread", R.drawable.ic_mail) {
                // Only once loaded: loading marks it read, which would undo this.
                if (body == null) { toast("Still loading the email…"); return@item }
                busy("Updating…", { Imap.markRead(this, folder, listOf(uid), false) }) { toast("Marked as unread"); finish() }
            }
            p.item("Text size", R.drawable.ic_text_size, sub = Mailbox.TEXT_ZOOMS.first { it.first == Mailbox.textZoom(this) }.second) { textSize() }
            if (wideNow) p.item(if (original) "Fit to screen" else "Original layout", R.drawable.ic_image,
                sub = if (original) "Readable text size" else "As the sender designed it") { original = !original; render(shown) }
            p.item("Save as PDF", R.drawable.ic_pdf, sub = "With formatting and images") { exportPdf(m) }
            if (locked()) p.item("Unlock", R.drawable.ic_lock_open, sub = "Allow deleting it again") { setLock(false) }
            else if (!senderLocked()) p.item("Lock", R.drawable.ic_lock, sub = "Protect it from being deleted") { setLock(true) }
            p.show()
        }.apply { contentDescription = "More" })

        // ---- subject / date / small actions ----
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(cCard); setPadding(px(16), px(14), px(16), px(12))
        }
        top.addView(text(m.subject.ifBlank { "(no subject)" }, 19f, cText, true))
        val meta = text(if (m.date > 0) DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(m.date)) else "", 13f, cSub)
        top.addView(meta, lp(t = 4))
        val small = LinearLayout(this).apply { setPadding(0, px(10), 0, 0) }
        top.addView(small)
        root.addView(top)
        root.addView(View(this).apply { setBackgroundColor(cLine) }, lp(h = 1))

        fun chip(label: String, f: () -> Unit) = text(label, 13f, cAccent, true).apply {
            background = round(cBlueSoft, 14); setPadding(px(12), px(6), px(12), px(6)); setOnClickListener { f() }
        }
        if (m.unsub.isNotEmpty()) small.addView(chip("Unsubscribe") {
            val all = Mailbox.cache(this, folder).mails.values.filter { it.addr == m.addr }
            Mailbox.groups(all, false).firstOrNull()?.let { g -> unsubscribeGroups(folder, listOf(g), false) { finish() } }
        }, lp(-2, -2, r = 8))
        lockChip = text("Locked", 13f, cLock, true).apply {
            background = round(cLockSoft, 14); setPadding(px(10), px(6), px(12), px(6))
            setCompoundDrawablesRelativeWithIntrinsicBounds(getDrawable(R.drawable.ic_lock)!!.mutate().apply {
                setTint(cLock); setBounds(0, 0, px(16), px(16)) }, null, null, null)
            compoundDrawablePadding = px(6)
            setOnClickListener {
                if (locked()) confirm("Unlock this email?", "It can be deleted again.", "Unlock") { setLock(false) }
                else toast("The whole sender is locked. Unlock it from the sender's page.")
            }
            visibility = if (locked() || senderLocked()) View.VISIBLE else View.GONE
        }
        small.addView(lockChip, lp(-2, -2, r = 8))
        val images = chip("Show images") {}
        images.visibility = View.GONE
        small.addView(images, lp(-2, -2, r = 8))
        images.setOnClickListener {
            val b = body ?: return@setOnClickListener
            images.visibility = View.GONE
            loadImages(b) { images.visibility = View.VISIBLE }   // none came: the chip comes back to try again
        }

        // ---- body ----
        val progress = ProgressBar(this).apply { isIndeterminate = true }
        root.addView(progress, lp(-2, -2, t = 24).apply { gravity = Gravity.CENTER_HORIZONTAL })
        web = WebView(this).apply {
            setBackgroundColor(if (dark) cCard else Color.WHITE)
            // Dark mode: let the WebView darken the email too, so the whole screen stays dark.
            if (dark) {
                if (android.os.Build.VERSION.SDK_INT >= 33) settings.isAlgorithmicDarkeningAllowed = true
                else if (android.os.Build.VERSION.SDK_INT >= 29) @Suppress("DEPRECATION") run { settings.forceDark = android.webkit.WebSettings.FORCE_DARK_ON }
            }
            settings.javaScriptEnabled = false
            // The page never loads anything itself: images come inlined (data:) from [Images].
            settings.blockNetworkLoads = true
            settings.blockNetworkImage = false
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.domStorageEnabled = false
            settings.setGeolocationEnabled(false)
            if (android.os.Build.VERSION.SDK_INT >= 26) settings.safeBrowsingEnabled = true
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, req: WebResourceRequest): Boolean {
                    openLink(req.url); return true
                }
            }
            visibility = View.GONE
        }
        root.addView(web, lp(h = 0, weight = 1f))

        // ---- bottom actions ----
        val me = Account.email(this)?.lowercase()
        fun re(s: String, p: String) = if (s.startsWith(p, true)) s else "$p $s"
        // Replying to your own email goes to the people you sent it to (like Gmail).
        fun replyTo(b: Imap.Body) = when {
            m.addr == me && b.toList.isNotEmpty() -> b.toList
            else -> b.replyTo.ifEmpty { listOf(m.addr) }
        }
        fun quoteHeader(b: Imap.Body) = "On ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(m.date))}, ${b.from} wrote:"
        fun quoted(b: Imap.Body) = "\n\n" + quoteHeader(b) + "\n" + b.plain.lines().joinToString("\n") { "> $it" }
        fun withBody(f: (Imap.Body) -> Unit) { body?.let(f) ?: toast("Still loading the email…") }
        val acts = mutableListOf(
            Act(R.drawable.ic_reply, "Reply", cAccent) { withBody { b ->
                ComposeActivity.open(this, "Reply", to = replyTo(b).joinToString(", "),
                    subject = re(m.subject, "Re:"), body = quoted(b), inReplyTo = b.messageId, references = b.references)
            } },
            Act(R.drawable.ic_reply_all, "Reply all", cAccent) { withBody { b ->
                val to = replyTo(b)
                val cc = (b.toList + b.ccList).distinct().filter { it != me && it !in to }
                ComposeActivity.open(this, "Reply all", to = to.joinToString(", "), cc = cc.joinToString(", "),
                    subject = re(m.subject, "Re:"), body = quoted(b), inReplyTo = b.messageId, references = b.references)
            } },
            Act(R.drawable.ic_forward, "Forward", cAccent) { withBody { b ->
                val fwd = "\n\n---------- Forwarded message ---------\nFrom: ${b.from}\nDate: " +
                    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(m.date)) +
                    "\nSubject: ${m.subject}\nTo: ${b.to}\n\n" + b.plain +
                    ""
                if (b.attachments.isEmpty()) ComposeActivity.open(this, "Forward", subject = re(m.subject, "Fwd:"), body = fwd)
                else busy("Getting attachments…", {
                    b.attachments.indices.map { i -> fileUri(Imap.attachment(this, folder, uid, i, attDir())) }
                }, pool = reader) { uris -> ComposeActivity.open(this, "Forward", subject = re(m.subject, "Fwd:"), body = fwd, attach = uris) }
            } },
            Act(R.drawable.ic_delete, "Delete", cRed) {
                // A locked email can still be deleted, after confirming it's you.
                fun forceDelete() = confirm("Delete this locked email?", "It goes to Trash.", "Delete") {
                    authenticate("Delete a locked email") {
                        busy("Deleting…", { Imap.delete(this, folder, listOf(uid), force = true) }) {
                            Mailbox.setLocked(this, msgId(), false); toast("Moved to Trash"); finish()
                        }
                    }
                }
                if (locked() || senderLocked()) forceDelete()
                else busy("Deleting…", { Imap.delete(this, folder, listOf(uid)) }) { kept ->
                    if (kept > 0) forceDelete() else { toast("Moved to Trash"); finish() }
                }
            },
        )
        if (folder == "inbox") acts += Act(R.drawable.ic_archive, "Archive", cAccent) {
            busy("Archiving…", { Imap.archive(this, listOf(uid)) }) { toast("Archived"); finish() }
        }
        if (folder == "spam") acts += Act(R.drawable.ic_inbox, "Not spam", cAccent) {
            busy("Moving…", { Imap.notSpam(this, listOf(uid)) }) { toast("Moved to Inbox"); finish() }
        }
        root.addView(View(this).apply { setBackgroundColor(cLine) }, lp(h = 1))
        root.addView(actionRow(acts))

        // Known to be locked already: ask before downloading anything.
        if (Mailbox.isLocked(this, m.msgId) || senderLocked()) {
            authPending = true
            authenticate("Open a locked email", fail = { finish() }) {
                authPending = false; authedOpen = true
                waiting?.let { waiting = null; showBody(it) }
            }
        }
        showBody = { b ->
            progress.visibility = View.GONE
            top.addView(addressBlock(m, b), 2, lp(t = 8))
            if (b.attachments.isNotEmpty()) top.addView(attachmentCards(folder, uid, b.attachments), lp(t = 10))
            // Text first (remote images left out), then again with the images once downloaded.
            render(Images.inline(b.html, b.inline, remote = false))
            val hasRemote = Regex("(?is)<img\\b[^>]*\\bsrc\\s*=\\s*[\"']?https?:").containsMatchIn(b.html)
            if (hasRemote) {
                if (Mailbox.autoImages(this)) loadImages(b)
                else images.visibility = View.VISIBLE
            }
            web.visibility = View.VISIBLE
        }
        bg({ Imap.body(this, folder, uid) }, { e ->
            progress.visibility = View.GONE
            when (e) {
                is GoogleAuth.NeedsConsent -> askGoogle(e) { recreate() }
                // Deleted or moved elsewhere: it leaves the list too, and trying again wouldn't help.
                is Imap.Gone -> {
                    val app = applicationContext
                    worker.execute { runCatching { Mailbox.remove(app, folder, listOf(uid)) } }
                    popup(R.drawable.ic_warning, "This email isn't here anymore", "It may have been deleted or moved on another device.", cRed)
                        .primary("OK") { finish() }.onClosed { finish() }.show()
                }
                else -> showError(Imap.explain(e), "Try again" to { recreate() })
            }
        }, reader) { b ->
            body = b
            lockChip.visibility = if (locked() || senderLocked()) View.VISIBLE else View.GONE
            // A locked email opens only after fingerprint / screen lock.
            if (authPending) waiting = b
            else if ((locked() || senderLocked()) && !authedOpen) authenticate("Open a locked email", fail = { finish() }) { showBody(b) } else showBody(b)
        }
    }

    private lateinit var showBody: (Imap.Body) -> Unit
    private var authedOpen = false
    private var authPending = false
    private var waiting: Imap.Body? = null


    // ---- addresses (tap to copy / write) ----

    /**
     * Who sent it and who got it, one person per line: the name in bold, and under it the full address exactly
     * as in the email (never shortened), your own included. Reply-To shows only when replies would go
     * somewhere other than the sender, a common sign of a fake email. Tap a person to copy or write to them.
     */
    private fun addressBlock(m: Mail, b: Imap.Body): View {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = round(if (dark) 0xFF0E0F11.toInt() else 0xFFF6F8FB.toInt(), 14, cLine)
            setPadding(px(12), px(8), px(12), px(8))
        }
        val from = b.people["From"].orEmpty().ifEmpty { listOf(m.name to m.addr) }
        val replyTo = b.people["Reply-To"].orEmpty().filter { r -> from.none { it.second.equals(r.second, true) } }
        val groups = listOf("From" to from, "To" to b.people["To"].orEmpty(), "Cc" to b.people["Cc"].orEmpty(), "Reply-To" to replyTo)
        val all = groups.flatMap { g -> g.second.map { it.second.lowercase() } }.distinct()
        var first = true
        for ((label, list) in groups) {
            if (list.isEmpty()) continue
            val people = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            fun person(name: String, addr: String) {
                val p = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL; setPadding(px(6), px(4), px(6), px(4)); background = ripple()
                    setOnClickListener { addressMenu(addr.lowercase(), all) }
                }
                val title = name.takeIf { it.isNotBlank() && !it.equals(addr, true) }
                if (title != null) p.addView(text(title, 15.5f, cText, true, 2))
                p.addView(text(addr, if (title == null) 15.5f else 14.5f,
                    if (label == "Reply-To") cRed else if (title == null) cText else cAccent, title == null).apply {
                    setTextIsSelectable(false); breakStrategy = android.text.Layout.BREAK_STRATEGY_SIMPLE
                })
                people.addView(p)
            }
            val shownMax = if (list.size > 4) 3 else list.size
            list.take(shownMax).forEach { (n, a) -> person(n, a) }
            if (list.size > shownMax) {
                val more = text("+ ${list.size - shownMax} more", 14.5f, cAccent, true).apply {
                    setPadding(px(6), px(6), px(6), px(6)); background = ripple()
                }
                more.setOnClickListener { people.removeView(more); list.drop(shownMax).forEach { (n, a) -> person(n, a) } }
                people.addView(more)
            }
            if (!first) col.addView(View(this).apply { setBackgroundColor(cLine) }, lp(h = 1, t = 4, b = 4))
            first = false
            val row = LinearLayout(this)
            row.addView(text(label, 13.5f, if (label == "Reply-To") cRed else cSub, true).apply {
                minWidth = px(70); setPadding(0, px(6), px(4), 0)
            })
            row.addView(people, lp(0, -2, 1f))
            col.addView(row)
        }
        return col
    }

    private fun addressMenu(addr: String, all: List<String>) {
        val p = popup(R.drawable.ic_mail, addr)
            .item("Copy address", R.drawable.ic_copy) { copy(addr, "Copied $addr") }
            .item("Write email", R.drawable.ic_edit, sub = "New email to this address") { ComposeActivity.open(this, to = addr) }
        if (all.size > 1) p.item("Copy all addresses", R.drawable.ic_copy, sub = "${all.size} addresses in this email") {
            copy(all.joinToString(", "), "Copied ${all.size} addresses")
        }
        p.secondary("Close").show()
    }

    // ---- attachments ----

    private fun attDir() = java.io.File(cacheDir, "attachments")
    private fun fileUri(f: java.io.File) = androidx.core.content.FileProvider.getUriForFile(this, "com.sajeev.mail.files", f)

    private fun sizeText(n: Int) = when {
        n < 0 -> ""
        n < 1024 -> "$n B"
        n < 1024 * 1024 -> "${n / 1024} KB"
        else -> "%.1f MB".format(n / 1048576.0)
    }

    private fun typeIcon(mime: String) = when {
        mime.startsWith("image/") -> R.drawable.ic_image
        mime.startsWith("message/") -> R.drawable.ic_mail
        else -> R.drawable.ic_attach
    }

    /** Horizontal row of cards (icon, name, size); tap one for Open / Share / Save. */
    private fun attachmentCards(folder: String, uid: Long, atts: List<Imap.Att>): View {
        val row = LinearLayout(this)
        atts.forEachIndexed { i, att ->
            val card = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL; background = round(cBg, 12, cLine)
                setPadding(px(10), px(8), px(14), px(8)); foreground = ripple()
                addView(icon(typeIcon(att.mime), cAccent, 24))
                addView(LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(text(att.name, 14f, cText, true, 1).apply { maxWidth = px(200) })
                    val ext = att.name.substringAfterLast('.', "").uppercase().take(5)
                    addView(text(listOf(ext, sizeText(att.size)).filter { it.isNotEmpty() }.joinToString(" · "), 12f, cSub, lines = 1))
                }, lp(-2, -2, l = 10))
                setOnClickListener { attachmentMenu(folder, uid, i, att) }
            }
            row.addView(card, lp(-2, -2, r = 8))
        }
        return android.widget.HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(row) }
    }

    private fun attachmentMenu(folder: String, uid: Long, i: Int, att: Imap.Att) {
        fun get(then: (java.io.File) -> Unit) =
            busy("Downloading ${att.name}…", { Imap.attachment(this, folder, uid, i, attDir()) }, pool = reader, done = then)
        popup(typeIcon(att.mime), att.name, sizeText(att.size).ifEmpty { null })
            .item("Open", R.drawable.ic_inbox, sub = "View it in another app") { get { open(it, att.mime) } }
            .item("Share", R.drawable.ic_forward, sub = "Send to WhatsApp, Drive…") { get { share(it, att.mime) } }
            .item("Save to Downloads", R.drawable.ic_archive, sub = "Keep a copy on the phone") { get { save(it, att.mime) } }
            .secondary("Close").show()
    }

    private fun open(f: java.io.File, mime: String) {
        val i = Intent(Intent.ACTION_VIEW).setDataAndType(fileUri(f), mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try { startActivity(Intent.createChooser(i, "Open with")) } catch (e: Exception) { toast("No app on this phone can open this file. Try Share or Save.") }
    }

    private fun share(f: java.io.File, mime: String) {
        val i = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, fileUri(f)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        runCatching { startActivity(Intent.createChooser(i, "Share")) }.onFailure { toast("No app on this phone can share this file.") }
    }

    /** Links in an email: web pages open in the browser, email links in Mail. Anything else is ignored. */
    private fun openLink(u: android.net.Uri) {
        when (u.scheme?.lowercase()) {
            "http", "https" -> runCatching { startActivity(Intent(Intent.ACTION_VIEW, u).addCategory(Intent.CATEGORY_BROWSABLE)) }
                .onFailure { toast("No app on this phone can open this link.") }
            "mailto" -> startActivity(Intent(Intent.ACTION_SENDTO, u, this, ComposeActivity::class.java))
            "tel" -> runCatching { startActivity(Intent(Intent.ACTION_DIAL, u)) }
        }
    }

    private fun save(f: java.io.File, mime: String) {
        if (android.os.Build.VERSION.SDK_INT < 29) { share(f, mime); return }
        bg({
            val v = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Downloads.DISPLAY_NAME, f.name)
                put(android.provider.MediaStore.Downloads.MIME_TYPE, mime)
                put(android.provider.MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, v)
                ?: throw Imap.Problem("Couldn't save ${f.name} to Downloads. Check that the phone has free space, then try again.")
            try {
                (contentResolver.openOutputStream(uri) ?: throw Imap.Problem("Couldn't save ${f.name} to Downloads. Try again."))
                    .use { out -> f.inputStream().use { it.copyTo(out) } }
                v.clear(); v.put(android.provider.MediaStore.Downloads.IS_PENDING, 0)
                contentResolver.update(uri, v, null, null)
            } catch (e: Exception) {
                runCatching { contentResolver.delete(uri, null, null) }   // no empty, half-saved file left in Downloads
                throw e
            }
        }, pool = reader) { toast("Saved ${f.name} to Downloads") }
    }

    /**
     * Downloads the images on their own thread (not the mail worker), then shows the page with them. [failed]: you
     * asked for them and none could be loaded (said, and run so you can try again).
     */
    private fun loadImages(b: Imap.Body, failed: (() -> Unit)? = null) {
        Thread {
            val got = IntArray(2)   // loaded, couldn't load
            val page = runCatching { Images.inline(b.html, b.inline, remote = true, got) }.getOrNull()
            main.post {
                if (isDestroyed) return@post
                if (page != null) render(page)
                if (failed != null && (page == null || got[0] == 0 && got[1] > 0)) {
                    failed()
                    toast("Couldn't load the images. Check the internet connection and try again.")
                }
            }
        }.start()
    }

    /**
     * Shows the email at a readable size. Most emails are designed for a 600–900 px wide column, which a phone
     * would have to shrink until the text is tiny. Instead, only the parts wider than the screen are narrowed
     * to fit ([fitWidths]), so the text keeps its real size and wraps; the reading size from "Text size" (and
     * Android's font size) applies on top. "Original layout" in ⋮ shows the email as designed, zoomed out to
     * fit, with the text boosted where it's in long paragraphs.
     */
    private fun render(h: String) {
        shown = h
        val screen = (resources.displayMetrics.widthPixels / resources.displayMetrics.density).toInt()
        val design = Regex("(?i)(?:\\bwidth\\s*=\\s*[\"']?|[;\"'\\s]width\\s*:\\s*)(\\d{3,4})(?:px)?")
            .findAll(h).map { it.groupValues[1].toInt() }.filter { it in 320..1400 }.maxOrNull()
        val wide = design != null && design + 24 > screen
        wideNow = wide
        val content = if (wide && !original) fitWidths(h, screen - 24) else h
        val viewport = if (wide && original) "width=${design!! + 24}" else "width=device-width, initial-scale=1"
        web.settings.layoutAlgorithm = if (original) WebSettings.LayoutAlgorithm.TEXT_AUTOSIZING else WebSettings.LayoutAlgorithm.NORMAL
        web.settings.textZoom = (Mailbox.textZoom(this) * resources.configuration.fontScale).toInt()
        html = "<html><head><meta name=\"viewport\" content=\"$viewport\"><style>" +
            "html,body{min-width:0!important}body{margin:12px;word-wrap:break-word;overflow-wrap:break-word}" +
            "img{max-width:100% !important;height:auto !important}pre{white-space:pre-wrap}" +
            (if (wide && !original) "table{max-width:100%!important}td,th{min-width:0!important;white-space:normal!important}" else "") +
            "</style></head><body>$content</body></html>"
        web.loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
    }

    /** Any width (attribute or style) larger than [limit] becomes 100%; min-widths that large are dropped. */
    private fun fitWidths(h: String, limit: Int): String {
        var s = Regex("(?i)(\\swidth\\s*=\\s*[\"']?)(\\d{3,4})(?:px)?").replace(h) { m ->
            if (m.groupValues[2].toInt() > limit) m.groupValues[1] + "100%" else m.value
        }
        s = Regex("(?i)([;\"'\\s{])(min-width|width)(\\s*:\\s*)(\\d{3,4})(?:\\.\\d+)?px").replace(s) { m ->
            if (m.groupValues[4].toInt() <= limit) m.value
            else m.groupValues[1] + m.groupValues[2] + m.groupValues[3] + if (m.groupValues[2].lowercase() == "width") "100%" else "0"
        }
        return s
    }

    /** "Original layout" chosen in ⋮ for this email. */
    private var original = false
    /** The email is wider than the screen, so "Original layout" would look different. */
    private var wideNow = false

    private fun textSize() {
        val cur = Mailbox.textZoom(this)
        val p = popup(R.drawable.ic_text_size, "Text size", "For every email. Pinch to zoom works too.")
        for ((z, label) in Mailbox.TEXT_ZOOMS) p.item(label, checked = z == cur) {
            Mailbox.setTextZoom(this, z); if (shown.isNotEmpty()) render(shown)
        }
        p.secondary("Cancel").show()
    }

    /** The email body as shown now (with images once they're loaded), for Save as PDF. */
    private var shown = ""
    private var printWeb: WebView? = null

    /**
     * Save as PDF: the email with a header (subject, from, to, cc, date) goes to Android's print screen, where
     * "Save as PDF" keeps all the formatting and images.
     */
    private fun exportPdf(m: Mail) {
        val b = body ?: run { toast("Still loading the email…"); return }
        fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        val date = if (m.date > 0) DateFormat.getDateTimeInstance(DateFormat.LONG, DateFormat.SHORT).format(Date(m.date)) else ""
        val row = { k: String, v: String -> if (v.isBlank()) "" else "<tr><td style=\"color:#666;padding:2px 12px 2px 0;vertical-align:top\">$k</td><td>${esc(v)}</td></tr>" }
        val head = "<div class=\"mailhead\" style=\"font-family:Arial,sans-serif;font-size:12px;color:#222;border-bottom:1px solid #ccc;padding-bottom:10px;margin-bottom:16px\">" +
            "<div style=\"font-size:18px;font-weight:bold;margin-bottom:8px\">${esc(m.subject.ifBlank { "(no subject)" })}</div><table style=\"border-collapse:collapse;font-size:12px\">" +
            row("From", b.from.ifBlank { m.addr }) + row("To", b.to) + row("Cc", b.ccList.joinToString(", ")) + row("Date", date) + "</table></div>"
        // Emails are often laid out for a wide screen (fixed 800–900 px tables, no-wrap cells): make everything fit
        // the page width, wrapping text instead of cutting off the right side.
        val fit = "@page{size:A4;margin:10mm}" +
            "html,body{margin:0;padding:0;width:auto!important;min-width:0!important}" +
            "body{word-wrap:break-word;overflow-wrap:anywhere}" +
            "*{max-width:100%!important;box-sizing:border-box}" +
            "table{width:100%!important;table-layout:auto!important}" +
            "td,th{white-space:normal!important;word-break:break-word;min-width:0!important}" +
            "img{height:auto!important}pre,code{white-space:pre-wrap!important}" +
            ".mailhead table{width:auto!important}"
        val page = "<html><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width\"><style>$fit</style></head>" +
            "<body>$head${shown.ifEmpty { b.html }}</body></html>"
        val name = m.subject.ifBlank { "Email" }.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), " ").trim().take(80)
        var started = false
        val w = WebView(this).apply {
            settings.javaScriptEnabled = false; settings.blockNetworkLoads = true
            settings.allowFileAccess = false; settings.allowContentAccess = false
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, req: WebResourceRequest) = true
                override fun onPageFinished(view: WebView, url: String?) {
                    if (started || isDestroyed) return
                    started = true
                    runCatching {
                        getSystemService(android.print.PrintManager::class.java).print(name, view.createPrintDocumentAdapter(name),
                            android.print.PrintAttributes.Builder().setMediaSize(android.print.PrintAttributes.MediaSize.ISO_A4).build())
                    }.onFailure { toast("Couldn't open the print screen.") }
                }
            }
        }
        printWeb = w   // keep it alive while printing
        w.loadDataWithBaseURL(null, page, "text/html", "utf-8", null)
    }

    override fun onDestroy() { if (::web.isInitialized) web.destroy(); printWeb?.destroy(); super.onDestroy() }
}
