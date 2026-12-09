package com.sajeev.mail

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ProgressBar
import java.text.DateFormat
import java.util.Date

/** Shows one email. Remote images are blocked until you tap "Show images" (they are often trackers). */
class ReadActivity : BaseActivity() {
    private lateinit var web: WebView
    private var html = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val folder = intent.getStringExtra("folder") ?: "inbox"
        val uid = intent.getLongExtra("uid", -1)
        val m = Mailbox.cache(this, folder).mails[uid]
        if (m == null) { finish(); return }

        header.addView(headerButton("←") { finish() })
        headerTitle(m.name.ifBlank { m.addr }, m.addr)

        val top = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(cCard); setPadding(px(16), px(12), px(16), px(12))
        }
        top.addView(text(m.subject.ifBlank { "(no subject)" }, 18f, cText, true))
        val meta = text(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(m.date)), 13f, cSub)
        top.addView(meta, lp(t = 4))
        val actions = LinearLayout(this).apply { setPadding(0, px(10), 0, 0) }
        top.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(actions) })
        root.addView(top)
        root.addView(View(this).apply { setBackgroundColor(cLine) }, lp(h = 1))

        fun act(label: String, bg: Int, fg: Int, f: () -> Unit) = actions.addView(pill(label, bg, fg, f), lp(-2, -2, r = 8))
        act("🗑 Delete", cRed, Color.WHITE) {
            busy("Deleting…", { Imap.delete(this, folder, listOf(uid)) }) { toast("Moved to Trash"); finish() }
        }
        if (folder == "inbox") act("Archive", cBlueSoft, cAccent) {
            busy("Archiving…", { Imap.archive(this, listOf(uid)) }) { toast("Archived"); finish() }
        }
        if (folder == "spam") act("Not spam", cBlueSoft, cAccent) {
            busy("Moving…", { Imap.notSpam(this, listOf(uid)) }) { toast("Moved to Inbox"); finish() }
        }
        if (m.unsub.isNotEmpty()) act("Unsubscribe", cBlueSoft, cAccent) {
            val all = Mailbox.cache(this, folder).mails.values.filter { it.addr == m.addr }
            Mailbox.groups(all, false).firstOrNull()?.let { g -> unsubscribeGroups(folder, listOf(g), false) { finish() } }
        }
        val images = pill("Show images", cBlueSoft, cAccent) {}
        actions.addView(images, lp(-2, -2, r = 8))
        images.setOnClickListener {
            web.settings.blockNetworkLoads = false; web.settings.blockNetworkImage = false
            web.loadDataWithBaseURL(null, html, "text/html", "utf-8", null); images.visibility = View.GONE
        }

        val progress = ProgressBar(this).apply { isIndeterminate = true }
        root.addView(progress, lp(-2, -2, l = 24, t = 24).apply { gravity = android.view.Gravity.CENTER_HORIZONTAL })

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

        bg({ Imap.body(this, folder, uid) }, { e ->
            progress.visibility = View.GONE
            if (e is GoogleAuth.NeedsConsent) askGoogle(e) { recreate() } else meta.text = "⚠ ${Imap.explain(e)}"
        }) { b ->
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
