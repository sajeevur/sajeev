package com.sajeev.firewall

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.*
import java.net.InetAddress
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Full-screen trace route: live hop table, summary, share as text or screenshot. */
class TraceActivity : Activity() {
    companion object {
        fun open(c: Context, target: String) =
            c.startActivity(Intent(c, TraceActivity::class.java).putExtra("target", target))
    }

    private val dark by lazy {
        (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }
    private val cBg get() = if (dark) 0xFF101317.toInt() else 0xFFF2F4F8.toInt()
    private val cCard get() = if (dark) 0xFF1C2027.toInt() else Color.WHITE
    private val cText get() = if (dark) 0xFFE8EAED.toInt() else 0xFF1B1F24.toInt()
    private val cSub get() = if (dark) 0xFF9AA0A6.toInt() else 0xFF5F6368.toInt()
    private val cLine get() = if (dark) 0xFF2A2F37.toInt() else 0xFFE3E6EB.toInt()
    private val cAccent = 0xFF1A56DB.toInt()
    private val cGreen = 0xFF1E8E3E.toInt()
    private val cAmber = 0xFFE37400.toInt()
    private val cRed = 0xFFD93025.toInt()

    private fun px(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun round(color: Int, r: Int, stroke: Int? = null) = GradientDrawable().apply {
        setColor(color); cornerRadius = px(r).toFloat(); if (stroke != null) setStroke(px(1), stroke)
    }
    private fun text(s: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = s; textSize = size; setTextColor(color)
        if (bold) setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL))
    }
    private fun lp(w: Int, h: Int, weight: Float = 0f) = LinearLayout.LayoutParams(w, h, weight)
    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    private lateinit var target: String
    private var resolved: String? = null
    private val hops = mutableListOf<Trace.Hop>()
    private val names = mutableMapOf<Int, String>()
    private var startedAt = 0L
    private var finishedAt = 0L
    @Volatile private var running = false
    private var runId = 0

    private lateinit var content: LinearLayout
    private lateinit var list: LinearLayout
    private lateinit var progress: ProgressBar
    private lateinit var stStatus: TextView
    private lateinit var stHops: TextView
    private lateinit var stDest: TextView
    private lateinit var stTime: TextView
    private lateinit var subtitle: TextView
    private lateinit var note: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        actionBar?.hide()
        GeoIp.init(this)
        @Suppress("DEPRECATION") run { window.statusBarColor = cAccent }
        target = intent.getStringExtra("target") ?: run { finish(); return }

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(cBg) }

        // ---- top bar ----
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setBackgroundColor(cAccent) }
        bar.addView(text("←", 22f, Color.WHITE, true).apply {
            setPadding(px(16), px(10), px(12), px(10)); setOnClickListener { finish() }
        })
        val titles = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titles.addView(text("Trace route", 20f, Color.WHITE, true))
        subtitle = text(target, 13f, 0xE6FFFFFF.toInt()).apply { isSingleLine = true; ellipsize = TextUtils.TruncateAt.END }
        titles.addView(subtitle)
        bar.addView(titles, lp(0, WRAP, 1f))
        bar.addView(text("⟳", 22f, Color.WHITE, true).apply {
            setPadding(px(12), px(10), px(16), px(10)); setOnClickListener { start() }
        })
        root.addView(bar, lp(MATCH, WRAP))
        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            isIndeterminate = true; visibility = View.GONE
        }
        root.addView(progress, lp(MATCH, px(4)))

        // ---- scrolling content (this is what the screenshot captures) ----
        val scroll = ScrollView(this).apply { isFillViewport = true }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(px(14), px(14), px(14), px(14)); setBackgroundColor(cBg)
        }
        // summary card
        val sum = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = round(cCard, 16, cLine); setPadding(px(16), px(14), px(16), px(14))
        }
        val grid = LinearLayout(this)
        fun stat(label: String): TextView {
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            col.addView(text(label.uppercase(), 10.5f, cSub, true).apply { letterSpacing = 0.06f })
            val v = text("—", 16f, cText, true).apply { setPadding(0, px(3), 0, 0); isSingleLine = true }
            col.addView(v); grid.addView(col, lp(0, WRAP, 1f)); return v
        }
        stStatus = stat("Status"); stHops = stat("Hops"); stDest = stat("Destination"); stTime = stat("Time")
        sum.addView(grid)
        note = text("", 12f, cSub).apply { setPadding(0, px(10), 0, 0); visibility = View.GONE }
        sum.addView(note)
        content.addView(sum, lp(MATCH, WRAP).apply { bottomMargin = px(12) })

        // hop table card
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = round(cCard, 16, cLine); setPadding(px(12), px(8), px(12), px(8))
        }
        val hdr = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, px(6), 0, px(8)) }
        fun h(t: String, w: Int, weight: Float = 0f, end: Boolean = false) = hdr.addView(
            text(t, 10.5f, cSub, true).apply { letterSpacing = 0.06f; if (end) gravity = Gravity.END }, lp(w, WRAP, weight))
        h("HOP", px(40)); h("ADDRESS", 0, 1f); h("COUNTRY", px(62)); h("LATENCY", px(70), end = true)
        card.addView(hdr)
        card.addView(View(this).apply { setBackgroundColor(cLine) }, lp(MATCH, px(1)))
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        card.addView(list)
        content.addView(card, lp(MATCH, WRAP))
        content.addView(text("Tap a hop to copy or look it up. Countries from the offline DB-IP Lite database.", 11.5f, cSub).apply {
            setPadding(px(4), px(10), px(4), 0)
        })
        scroll.addView(content)
        root.addView(scroll, lp(MATCH, 0, 1f))

        // ---- bottom actions ----
        val actions = LinearLayout(this).apply {
            setBackgroundColor(cCard); setPadding(px(12), px(10), px(12), px(10)); gravity = Gravity.CENTER_VERTICAL
        }
        fun btn(label: String, filled: Boolean, onTap: () -> Unit) = actions.addView(
            text(label, 14f, if (filled) Color.WHITE else cAccent, true).apply {
                gravity = Gravity.CENTER; setPadding(px(8), px(12), px(8), px(12))
                background = if (filled) round(cAccent, 22) else round(Color.TRANSPARENT, 22, cAccent)
                setOnClickListener { onTap() }
            }, lp(0, WRAP, 1f).apply { leftMargin = px(5); rightMargin = px(5) })
        btn("Copy", false) { copyText() }
        btn("Share text", false) { shareText() }
        btn("Screenshot", true) { shareImage() }
        root.addView(View(this).apply { setBackgroundColor(cLine) }, lp(MATCH, px(1)))
        root.addView(actions, lp(MATCH, WRAP))

        root.setOnApplyWindowInsetsListener { v, insets ->
            val top: Int; val bottom: Int
            if (Build.VERSION.SDK_INT >= 30) {
                val b = insets.getInsets(WindowInsets.Type.systemBars()); top = b.top; bottom = b.bottom
            } else {
                @Suppress("DEPRECATION") run { top = insets.systemWindowInsetTop; bottom = insets.systemWindowInsetBottom }
            }
            bar.setPadding(0, top + px(6), 0, px(10)); v.setPadding(0, 0, 0, bottom); insets
        }
        setContentView(root)
        start()
    }

    override fun onDestroy() { running = false; super.onDestroy() }

    private fun start() {
        if (running) return
        running = true; val id = ++runId
        hops.clear(); names.clear(); list.removeAllViews(); resolved = null
        startedAt = System.currentTimeMillis(); finishedAt = 0
        progress.visibility = View.VISIBLE; note.visibility = View.GONE
        refreshSummary()
        Thread {
            var error: String? = null
            try {
                resolved = InetAddress.getByName(target).hostAddress
                runOnUiThread { subtitle.text = if (resolved == target) target else "$target  ·  $resolved" }
                Trace.run(target) { h ->
                    if (id != runId) return@run false
                    runOnUiThread { hops.add(h); addRow(h); refreshSummary() }
                    if (h.ip != null && !h.reached) lookupName(h)
                    running
                }
            } catch (e: Exception) { error = e.message ?: "unknown address" }
            runOnUiThread {
                if (id != runId) return@runOnUiThread
                running = false; finishedAt = System.currentTimeMillis(); progress.visibility = View.GONE
                refreshSummary()
                val msg = when {
                    error != null -> "Couldn't trace: $error"
                    hops.none { it.ip != null } -> "No hop answered. If the firewall is on in normal mode with no apps blocked, " +
                        "turn it off and try again. Some networks block trace route."
                    hops.none { it.reached } -> "The destination didn't answer within ${hops.size} hops (it may block ping)."
                    else -> null
                }
                if (msg != null) { note.text = msg; note.visibility = View.VISIBLE }
            }
        }.start()
    }

    /** Reverse-DNS name for a hop, shown under its address when found. */
    private fun lookupName(h: Trace.Hop) = Thread {
        try {
            val n = InetAddress.getByName(h.ip).canonicalHostName
            if (n != h.ip) runOnUiThread { names[h.n] = n; rebuildRows() }
        } catch (_: Exception) { }
    }.start()

    private fun rebuildRows() { list.removeAllViews(); hops.forEach { addRow(it) } }

    private fun latencyColor(ms: Double?) = when {
        ms == null -> cSub; ms < 50 -> cGreen; ms < 150 -> cAmber; else -> cRed
    }

    private fun addRow(h: Trace.Hop) {
        if (list.childCount > 0) list.addView(View(this).apply { setBackgroundColor(cLine) }, lp(MATCH, px(1)))
        val row = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(0, px(10), 0, px(10))
            if (h.ip != null) setOnClickListener { hopMenu(h) }
        }
        // numbered badge
        val badgeColor = when { h.reached -> cGreen; h.ip == null -> cLine; else -> cAccent }
        val badge = text("${h.n}", 12f, if (h.ip == null) cSub else Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(badgeColor) }
        }
        val badgeBox = FrameLayout(this)
        badgeBox.addView(badge, FrameLayout.LayoutParams(px(26), px(26)))
        row.addView(badgeBox, lp(px(40), WRAP))
        // address + name
        val addr = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, px(6), 0) }
        addr.addView(text(h.ip ?: "No response", 14f, if (h.ip == null) cSub else cText, h.ip != null).apply {
            isSingleLine = true; ellipsize = TextUtils.TruncateAt.MIDDLE
            if (h.ip != null) typeface = Typeface.MONOSPACE
        })
        val sub = when { h.reached -> "Destination"; h.ip == null -> "Router didn't reply  * * *"; else -> names[h.n] }
        if (sub != null) addr.addView(text(sub, 11.5f, if (h.reached) cGreen else cSub).apply {
            isSingleLine = true; ellipsize = TextUtils.TruncateAt.MIDDLE
        })
        row.addView(addr, lp(0, WRAP, 1f))
        row.addView(text(if (h.ip == null) "" else "${GeoIp.flag(h.country)} ${h.country ?: "?"}", 13f, cText),
            lp(px(62), WRAP))
        val ms = h.ms?.toDoubleOrNull()
        val pillBox = LinearLayout(this).apply { gravity = Gravity.END }
        if (h.ip != null) pillBox.addView(text(if (ms == null) "?" else "${"%.0f".format(ms)} ms", 12f, latencyColor(ms), true).apply {
            setPadding(px(8), px(3), px(8), px(3))
            background = round((latencyColor(ms) and 0x00FFFFFF) or 0x22000000, 10)
        })
        row.addView(pillBox, lp(px(70), WRAP))
        list.addView(row)
    }

    private fun refreshSummary() {
        val dest = hops.firstOrNull { it.reached }
        stStatus.text = when {
            running -> "Tracing…"; dest != null -> "Complete"; hops.isEmpty() -> "—"; else -> "Incomplete"
        }
        stStatus.setTextColor(when { running -> cAccent; dest != null -> cGreen; hops.isEmpty() -> cText; else -> cAmber })
        stHops.text = "${hops.size}"
        val cc = resolved?.let { try { GeoIp.country(InetAddress.getByName(it)) } catch (_: Exception) { null } }
        stDest.text = if (cc != null) "${GeoIp.flag(cc)} $cc" else "—"
        val end = if (finishedAt > 0) finishedAt else System.currentTimeMillis()
        stTime.text = if (startedAt == 0L) "—" else "${"%.1f".format((end - startedAt) / 1000.0)} s"
    }

    private fun hopMenu(h: Trace.Hop) {
        val ip = h.ip ?: return
        val opts = arrayOf("Copy address", "Owner & network (bgp.he.net)", "Location & company (ipinfo.io)", "Trace route to this hop")
        AlertDialog.Builder(this).setTitle("Hop ${h.n} · $ip").setItems(opts) { _, w ->
            when (w) {
                0 -> copy(ip, "Address copied")
                1 -> browse("https://bgp.he.net/ip/$ip")
                2 -> browse("https://ipinfo.io/$ip")
                3 -> open(this, ip)
            }
        }.setNegativeButton("Cancel", null).show()
    }

    private fun browse(url: String) = try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        catch (_: Exception) { Toast.makeText(this, "No browser found", Toast.LENGTH_SHORT).show() }

    // ---- export ----
    private fun report(): String {
        val sb = StringBuilder()
        sb.append("Trace route to $target").append(if (resolved != null && resolved != target) " ($resolved)" else "").append('\n')
        sb.append(SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(startedAt))).append('\n')
        sb.append("Status: ${stStatus.text} · Hops: ${hops.size} · Time: ${stTime.text}\n\n")
        sb.append(String.format(Locale.US, "%-4s %-40s %-8s %s\n", "Hop", "Address", "Country", "Latency"))
        for (h in hops) {
            val a = (h.ip ?: "*") + (names[h.n]?.let { " ($it)" } ?: "")
            sb.append(String.format(Locale.US, "%-4d %-40s %-8s %s\n", h.n, a,
                if (h.ip == null) "" else h.country ?: "?", if (h.ip == null) "*" else "${h.ms ?: "?"} ms"))
        }
        sb.append("\nGenerated by Firewall")
        return sb.toString()
    }

    private fun copy(s: String, toast: String) {
        getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("trace", s))
        Toast.makeText(this, toast, Toast.LENGTH_SHORT).show()
    }
    private fun copyText() = copy(report(), "Trace copied")

    private fun shareText() = startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
        .putExtra(Intent.EXTRA_SUBJECT, "Trace route to $target").putExtra(Intent.EXTRA_TEXT, report()), "Share trace"))

    private fun shareImage() {
        try {
            val w = content.width; val h = content.height
            if (w == 0 || h == 0) return
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            content.draw(Canvas(bmp))
            val name = "trace-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + ".png"
            val dir = ShareProvider.dir(this); dir.listFiles()?.forEach { it.delete() }
            java.io.File(dir, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bmp.recycle()
            val uri = ShareProvider.uri(name)
            val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
                .putExtra(Intent.EXTRA_SUBJECT, "Trace route to $target")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            send.clipData = ClipData.newRawUri("trace", uri)
            startActivity(Intent.createChooser(send, "Share screenshot"))
        } catch (e: Exception) {
            Toast.makeText(this, "Couldn't create screenshot: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
}
