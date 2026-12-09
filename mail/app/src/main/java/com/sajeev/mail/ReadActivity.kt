package com.sajeev.mail

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.LinearLayout
import android.widget.ProgressBar
import java.text.DateFormat
import java.util.Date

/** Shows one email. Remote images are blocked until you tap "Show images" (they are often trackers). */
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
        headerTitle(m.name.ifBlank { m.addr }, m.addr)

        // ---- subject / date / small actions ----
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(cCard); setPadding(px(16), px(14), px(16), px(12))
        }
        top.addView(text(m.subject.ifBlank { "(no subject)" }, 19f, cText, true))
        val meta = text(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(m.date)), 13f, cSub)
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
        val images = chip("Show images") {}
        small.addView(images, lp(-2, -2, r = 8))
        images.setOnClickListener {
            web.settings.blockNetworkLoads = false; web.settings.blockNetworkImage = false
            web.loadDataWithBaseURL(null, html, "text/html", "utf-8", null); images.visibility = View.GONE
        }

        // ---- body ----
        val progress = ProgressBar(this).apply { isIndeterminate = true }
        root.addView(progress, lp(-2, -2, t = 24).apply { gravity = Gravity.CENTER_HORIZONTAL })
        web = WebView(this).apply {
            setBackgroundColor(Color.WHITE)
            settings.javaScriptEnabled = false
            settings.blockNetworkLoads = true
            settings.blockNetworkImage = true
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            settings.allowFileAccess = false
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, req: WebResourceRequest): Boolean {
                    runCatching { startActivity(Intent(Intent.ACTION_VIEW, req.url)) }
                    return true
                }
            }
            visibility = View.GONE
        }
        root.addView(web, lp(h = 0, weight = 1f))

        // ---- bottom actions ----
        val me = Account.email(this)
        fun re(s: String, p: String) = if (s.startsWith(p, true)) s else "$p $s"
        fun quoteHeader(b: Imap.Body) = "On ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(m.date))}, ${b.from} wrote:"
        fun quoted(b: Imap.Body) = "\n\n" + quoteHeader(b) + "\n" + b.plain.lines().joinToString("\n") { "> $it" }
        fun withBody(f: (Imap.Body) -> Unit) { body?.let(f) ?: toast("Still loading the email…") }
        val acts = mutableListOf(
            Act(R.drawable.ic_reply, "Reply", cAccent) { withBody { b ->
                ComposeActivity.open(this, "Reply", to = (b.replyTo.ifEmpty { listOf(m.addr) }).joinToString(", "),
                    subject = re(m.subject, "Re:"), body = quoted(b), inReplyTo = b.messageId, references = b.references)
            } },
            Act(R.drawable.ic_reply_all, "Reply all", cAccent) { withBody { b ->
                val to = b.replyTo.ifEmpty { listOf(m.addr) }
                val cc = (b.toList + b.ccList).distinct().filter { it != me && it !in to }
                ComposeActivity.open(this, "Reply all", to = to.joinToString(", "), cc = cc.joinToString(", "),
                    subject = re(m.subject, "Re:"), body = quoted(b), inReplyTo = b.messageId, references = b.references)
            } },
            Act(R.drawable.ic_forward, "Forward", cAccent) { withBody { b ->
                val fwd = "\n\n---------- Forwarded message ---------\nFrom: ${b.from}\nDate: " +
                    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(m.date)) +
                    "\nSubject: ${m.subject}\nTo: ${b.to}\n\n" + b.plain +
                    (if (b.attachments.isNotEmpty()) "\n\n(Attachments not included: ${b.attachments.joinToString(", ")})" else "")
                ComposeActivity.open(this, "Forward", subject = re(m.subject, "Fwd:"), body = fwd)
            } },
            Act(R.drawable.ic_delete, "Delete", cRed) {
                busy("Deleting…", { Imap.delete(this, folder, listOf(uid)) }) { toast("Moved to Trash"); finish() }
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

        bg({ Imap.body(this, folder, uid) }, { e ->
            progress.visibility = View.GONE
            if (e is GoogleAuth.NeedsConsent) askGoogle(e) { recreate() } else meta.text = "⚠ ${Imap.explain(e)}"
        }) { b ->
            body = b
            progress.visibility = View.GONE
            if (b.to.isNotEmpty()) meta.text = "${meta.text} · to ${b.to}"
            if (b.attachments.isNotEmpty()) top.addView(text("📎 " + b.attachments.joinToString(", ") +
                "  (open in Gmail to download)", 13f, cSub, lines = 2), lp(t = 8))
            html = "<html><head><meta name=\"viewport\" content=\"width=device-width, initial-scale=1\"></head>" +
                "<body style=\"margin:12px;word-wrap:break-word\">${b.html}</body></html>"
            web.loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
            web.visibility = View.VISIBLE
        }
    }

    override fun onDestroy() { if (::web.isInitialized) web.destroy(); super.onDestroy() }
}
