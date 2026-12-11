package com.sajeev.mail

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import javax.mail.internet.InternetAddress

/** Write a new email, a reply or a forward. To / Cc / Bcc suggest addresses as you type. */
class ComposeActivity : BaseActivity() {
    private lateinit var to: MultiAutoCompleteTextView
    private lateinit var cc: MultiAutoCompleteTextView
    private lateinit var bcc: MultiAutoCompleteTextView
    private lateinit var subject: EditText
    private lateinit var body: RichEditText
    private lateinit var rich: RichEditor
    private lateinit var attachRow: LinearLayout
    private class Att(val uri: Uri, val name: String, val size: Long)
    private val files = ArrayList<Att>()
    private val suggest by lazy { ContactAdapter() }
    private lateinit var toolbarSlot: LinearLayout
    private var sent = false
    private var discarded = false
    /** The saved draft is this email (restored from it, or saved from here): clear it once sent / discarded. */
    private var ownsDraft = false
    private var initial = ""
    private var titleText = "New email"
    private var inReplyTo: String? = null
    private var references: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Opened from another app's Share menu or a mailto: link before signing in.
        if (!Account.signedIn(this)) {
            toast("Sign in to Mail first, then share again.")
            startActivity(Intent(this, LoginActivity::class.java)); finish(); return
        }
        // Only this app's own screens may prefill (another app could otherwise slip in files or reply headers).
        val internal = intent.getStringExtra("k") == TOKEN
        fun extra(n: String) = if (internal) intent.getStringExtra(n) else null
        val draft = if (internal && intent.getBooleanExtra("blank", false)) Drafts.load(this) else null
        titleText = draft?.title ?: extra("title") ?: "New email"
        inReplyTo = draft?.inReplyTo ?: extra("inReplyTo")
        references = draft?.references ?: extra("references")

        header.addView(headerIcon(R.drawable.ic_back) { leave() })
        headerTitle(titleText, null)
        header.addView(headerIcon(R.drawable.ic_attach) { pickFile() })
        header.addView(headerIcon(R.drawable.ic_send) { send() })

        val scroll = ScrollView(this).apply { isFillViewport = true; setBackgroundColor(cCard) }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(col)
        root.addView(scroll, lp(h = 0, weight = 1f))
        toolbarSlot = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(toolbarSlot)

        fun line() = col.addView(View(this).apply { setBackgroundColor(cLine) }, lp(h = 1, l = 16))
        fun row(label: String, field: View, extra: View? = null): LinearLayout {
            val r = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(px(16), px(2), px(8), px(2)) }
            r.addView(text(label, 15f, cSub).apply { minWidth = px(52) })
            r.addView(field, lp(0, -2, 1f))
            extra?.let { r.addView(it) }
            if (field is MultiAutoCompleteTextView) r.getChildAt(0).apply {
                // Long-press the label for Copy all / Paste / Clear.
                setOnLongClickListener { addressMenu(label, field); true }
                setOnClickListener { field.requestFocus(); field.setSelection(field.text.length) }
            }
            col.addView(r); line()
            return r
        }

        val me = Account.email(this) ?: ""; val myName = Account.name(this)
        // The account it's sent from: name, and the full address under it (never shortened).
        row("From", LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(0, px(10), 0, px(10))
            if (myName.isNotBlank()) addView(text(myName, 15f, cText, true))
            addView(text(me, 15f, if (myName.isBlank()) cText else cSub).apply { breakStrategy = android.text.Layout.BREAK_STRATEGY_SIMPLE })
        })
        to = addressField()
        cc = addressField()
        bcc = addressField()
        val ccToggle = text("Cc/Bcc", 14f, cAccent, true).apply { setPadding(px(10), px(10), px(10), px(10)) }
        row("To", to, ccToggle)
        val ccRow = row("Cc", cc); val ccLine = col.getChildAt(col.childCount - 1)
        val bccRow = row("Bcc", bcc); val bccLine = col.getChildAt(col.childCount - 1)
        fun showCc(on: Boolean) { for (v in listOf(ccRow, ccLine, bccRow, bccLine)) v.visibility = if (on) View.VISIBLE else View.GONE }
        ccToggle.setOnClickListener { showCc(true); ccToggle.visibility = View.GONE; cc.requestFocus() }

        subject = plainField("Subject").apply { setSingleLine(); textSize = 16f }
        col.addView(subject, lp(l = 16, r = 16)); line()

        attachRow = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(16), 0, px(16), 0) }
        col.addView(attachRow)

        body = RichEditText(this).apply {
            hint = "Write your email"; setTextColor(cText); setHintTextColor(cSub); background = null
            setPadding(0, px(14), 0, px(14))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            isSingleLine = false; gravity = Gravity.TOP; minLines = 10; textSize = 16f
        }
        col.addView(body, lp(l = 16, r = 16, b = 24))

        // Formatting toolbar, docked above the keyboard.
        rich = RichEditor(this, body)
        toolbarSlot.addView(View(this).apply { setBackgroundColor(cLine) }, lp(h = 1))
        toolbarSlot.addView(rich.toolbar())

        // ---- prefill: an unsent draft, or a reply / forward / email to a sender ----
        fun addrs(s: String?) = s?.trim()?.trimEnd(',')?.let { if (it.isBlank()) "" else "$it, " } ?: ""
        if (draft != null) {
            ownsDraft = true
            to.setText(addrs(draft.to)); cc.setText(addrs(draft.cc)); bcc.setText(addrs(draft.bcc))
            subject.setText(draft.subject); body.setText(draft.body)
            val note = if (draft.attachments > 0) "Draft restored. Add the attachments again." else "Draft restored"
            main.post { toast(note) }
        } else {
            to.setText(addrs(extra("to"))); cc.setText(addrs(extra("cc")))
            subject.setText(extra("subject").orEmpty())
            val sig = Account.signature(this)
            body.setText((if (sig.isBlank()) "" else "\n\n-- \n$sig") + extra("body").orEmpty())
            // Forwarded attachments.
            @Suppress("DEPRECATION")
            if (internal) intent.getParcelableArrayListExtra<Uri>("attach")?.forEach { addFile(it, external = false) }
            fromOtherApp(intent)
        }
        val moreFields = cc.text.isNotBlank() || bcc.text.isNotBlank()
        showCc(moreFields); if (moreFields) ccToggle.visibility = View.GONE
        body.setSelection(0)
        showFiles()
        initial = state()
        (if (to.text.isBlank()) to else body).requestFocus()

        // Refresh "people you've written to" from the Sent folder now and then.
        if (Contacts.sentAge(this) > 6 * 3600_000L) bg({ Contacts.saveSent(this, Imap.sentContacts(this)) }, { }) { suggest.reload() }
    }

    private fun plainField(hint: String) = EditText(this).apply {
        this.hint = hint; setTextColor(cText); setHintTextColor(cSub); background = null
        setPadding(0, px(14), 0, px(14))
    }

    private fun addressField() = MultiAutoCompleteTextView(this).apply {
        setSingleLine(false); maxLines = 4
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        textSize = 15f; setTextColor(cText); background = null; setPadding(0, px(14), 0, px(14))
        setTokenizer(MultiAutoCompleteTextView.CommaTokenizer())
        threshold = 1
        setAdapter(suggest)
        setDropDownBackgroundDrawable(round(cPopup, 12, cBorder, 1.5f))
        Chips(this)
    }

    // ---- address chips (like the Gmail app) ----

    /** One finished address drawn as a rounded chip: coloured initial + name (or address). */
    private inner class ChipSpan(val addr: String, val name: String) : android.text.style.ReplacementSpan() {
        private val label = name.ifBlank { addr }
        private val tp = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { textSize = px(14).toFloat() }
        private val h = px(30).toFloat(); private val pad = px(10).toFloat(); private val gap = px(4).toFloat()
        private var w = 0f
        private var shown = label

        override fun getSize(paint: android.graphics.Paint, t: CharSequence?, start: Int, end: Int, fm: android.graphics.Paint.FontMetricsInt?): Int {
            val max = (resources.displayMetrics.widthPixels - px(150)).toFloat()
            shown = android.text.TextUtils.ellipsize(label, tp, max - h - pad - px(6), android.text.TextUtils.TruncateAt.END).toString()
            w = h + px(6) + tp.measureText(shown) + pad
            if (fm != null) {
                val pfm = paint.fontMetricsInt
                val extra = ((h + gap * 2) - (pfm.descent - pfm.ascent)).toInt().coerceAtLeast(0)
                fm.ascent = pfm.ascent - extra / 2; fm.top = fm.ascent
                fm.descent = pfm.descent + extra - extra / 2; fm.bottom = fm.descent
            }
            return (w + gap).toInt()
        }

        override fun draw(c: android.graphics.Canvas, t: CharSequence?, start: Int, end: Int, x: Float, top: Int, y: Int, bottom: Int, paint: android.graphics.Paint) {
            val cy = (top + bottom) / 2f
            val r = android.graphics.RectF(x, cy - h / 2, x + w, cy + h / 2)
            val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            p.color = if (dark) 0xFF1E2126.toInt() else 0xFFEEF0F4.toInt(); c.drawRoundRect(r, h / 2, h / 2, p)
            p.style = android.graphics.Paint.Style.STROKE; p.strokeWidth = px(1).toFloat(); p.color = cLine
            c.drawRoundRect(r, h / 2, h / 2, p); p.style = android.graphics.Paint.Style.FILL
            // initial in a coloured circle
            p.color = avatarColor(addr); c.drawCircle(x + h / 2, cy, h / 2 - px(2), p)
            val ini = label.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?"
            val ip = android.text.TextPaint(tp).apply { color = Color.WHITE; textSize = px(13).toFloat(); isFakeBoldText = true; textAlign = android.graphics.Paint.Align.CENTER }
            c.drawText(ini, x + h / 2, cy - (ip.descent() + ip.ascent()) / 2, ip)
            tp.color = cText
            c.drawText(shown, x + h + px(6), cy - (tp.descent() + tp.ascent()) / 2, tp)
        }
    }

    /**
     * Turns every finished address ("someone@x.com, ") in a To/Cc/Bcc box into a chip. The text underneath stays
     * plain addresses, so sending is unchanged. Tap a chip for Copy / Edit / Remove; backspace removes a whole chip.
     */
    private inner class Chips(val f: MultiAutoCompleteTextView) : android.text.TextWatcher {
        private var busy = false
        private var cutFrom = -1; private var cutTo = -1

        init {
            f.addTextChangedListener(this)
            f.setOnTouchListener { _, e -> chipAt(e)?.let { if (e.action == android.view.MotionEvent.ACTION_UP) chipMenu(f, it); true } ?: false }
            // Leaving the box turns the last typed address into a chip too.
            f.setOnFocusChangeListener { _, has ->
                if (!has) {
                    val txt = f.text.toString(); val last = txt.substringAfterLast(',').trim()
                    if ('@' in last) f.setText(txt.trimEnd() + ", ")
                }
            }
        }

        private fun chipAt(e: android.view.MotionEvent): ChipSpan? {
            val l = f.layout ?: return null
            val x = e.x - f.totalPaddingLeft + f.scrollX; val y = e.y - f.totalPaddingTop + f.scrollY
            val line = l.getLineForVertical(y.toInt())
            val t = f.text
            for (c in t.getSpans(l.getLineStart(line), l.getLineEnd(line), ChipSpan::class.java)) {
                val st = t.getSpanStart(c); if (l.getLineForOffset(st) != line) continue
                val left = l.getPrimaryHorizontal(st)
                val right = left + c.getSize(f.paint, t, st, t.getSpanEnd(c), null)
                if (x in left..right) return c
            }
            return null
        }

        override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) {
            cutFrom = -1
            if (busy || count != 1 || after != 0 || s !is android.text.Spanned) return
            s.getSpans(start, start + 1, ChipSpan::class.java).firstOrNull()?.let { c ->
                val a = s.getSpanStart(c); val b = s.getSpanEnd(c)
                if (start in a until b) { cutFrom = a; cutTo = b - 1 }
            }
        }

        override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) {}

        override fun afterTextChanged(e: android.text.Editable) {
            if (busy) return
            busy = true
            try {
                if (cutFrom >= 0 && cutTo <= e.length && cutFrom < cutTo) { e.delete(cutFrom, cutTo); cutFrom = -1 }
                for (c in e.getSpans(0, e.length, ChipSpan::class.java)) e.removeSpan(c)
                // Addresses already in the other boxes, and in this one so far: no duplicates anywhere.
                val seen = HashSet<String>()
                for (o in listOf(if (this@ComposeActivity::to.isInitialized) to else null, if (this@ComposeActivity::cc.isInitialized) cc else null,
                        if (this@ComposeActivity::bcc.isInitialized) bcc else null)) {
                    if (o == null || o === f) continue
                    for (part in o.text.split(',', ';')) runCatching { InternetAddress(part.trim(), true).address.lowercase() }
                        .getOrNull()?.let { seen += it }
                }
                var dup: String? = null
                var i = 0
                while (true) {
                    val comma = e.indexOf(',', i).takeIf { it >= 0 } ?: break
                    var end = comma + 1; if (end < e.length && e[end] == ' ') end++
                    val token = e.substring(i, comma).trim()
                    val a = runCatching { InternetAddress(token, true) }.getOrNull()
                    if (a != null && '@' in a.address && !seen.add(a.address.lowercase())) {
                        // Already added: drop this copy.
                        dup = a.address; e.delete(i, end); continue
                    }
                    if (a != null && '@' in a.address) {
                        val from = i + (e.substring(i, comma).length - e.substring(i, comma).trimStart().length)
                        val name = a.personal?.takeIf { it.isNotBlank() } ?: suggest.nameOf(a.address)
                        e.setSpan(ChipSpan(a.address, name), from, end, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                    i = end
                }
                if (dup != null && f.hasFocus()) { val d = dup; main.post { toast("$d is already added") } }
            } finally { busy = false }
        }
    }

    /** What you can do with one address chip. */
    private fun chipMenu(f: MultiAutoCompleteTextView, c: ChipSpan) {
        val t = f.text; val st = t.getSpanStart(c); val en = t.getSpanEnd(c)
        if (st < 0) return
        val p = popup(R.drawable.ic_mail, c.name.ifBlank { c.addr }, if (c.name.isBlank()) null else c.addr)
        p.item("Copy address", R.drawable.ic_copy, sub = c.addr) { copy(c.addr, "Copied ${c.addr}") }
        if (c.name.isNotBlank()) p.item("Copy name and address", R.drawable.ic_copy, sub = "${c.name} <${c.addr}>") {
            copy("${c.name} <${c.addr}>", "Copied ${c.name}")
        }
        p.item("Edit", R.drawable.ic_edit) {
            val s0 = t.getSpanStart(c); val e0 = t.getSpanEnd(c); if (s0 < 0) return@item
            t.delete(s0, e0)
            val cur = t.toString().trimEnd()
            f.setText(if (cur.isEmpty()) c.addr else "$cur ${c.addr}".replace(",  ", ", "))
            f.requestFocus(); f.setSelection(f.text.length)
        }
        p.item("Remove", R.drawable.ic_close, color = cRed) {
            val s0 = t.getSpanStart(c); val e0 = t.getSpanEnd(c); if (s0 >= 0) t.delete(s0, e0)
        }
        p.secondary("Close").show()
    }

    /** Copy / paste / clear for the To, Cc or Bcc field. */
    private fun addressMenu(label: String, f: MultiAutoCompleteTextView) {
        val list = f.text.split(',', ';').map { it.trim() }.filter { it.isNotEmpty() }
        val clip = getSystemService(android.content.ClipboardManager::class.java).primaryClip
            ?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString()?.trim().orEmpty()
        val p = popup(R.drawable.ic_copy, "$label addresses")
        if (list.isNotEmpty()) p.item("Copy addresses", R.drawable.ic_copy, sub = list.joinToString(", ")) {
            copy(list.joinToString(", "), if (list.size == 1) "Copied ${list[0]}" else "Copied ${list.size} addresses")
        }
        if ('@' in clip) p.item("Paste", R.drawable.ic_inbox, sub = clip.take(80)) {
            val cur = f.text.toString().trimEnd(' ', ',')
            f.setText((if (cur.isEmpty()) "" else "$cur, ") + clip.trimEnd(' ', ',') + ", "); f.setSelection(f.text.length)
        }
        if (list.isNotEmpty()) p.item("Clear", R.drawable.ic_close, color = cRed) { f.setText("") }
        if (list.isEmpty() && '@' !in clip) { toast("No addresses here yet, and nothing to paste."); return }
        p.secondary("Close").show()
    }

    // ---- shared from another app / mailto: link ----

    private fun fromOtherApp(i: Intent) {
        fun addTo(f: EditText, list: Collection<String>) {
            val clean = list.map { it.trim() }.filter { '@' in it }
            if (clean.isNotEmpty()) f.setText(f.text.toString().trimEnd(' ', ',').let { if (it.isEmpty()) "" else "$it, " } + clean.joinToString(", ") + ", ")
        }
        /** Shared text goes on top, above the signature. */
        fun putText(t: CharSequence) {
            val e = body.text
            e.insert(0, if (e.isEmpty() || e.startsWith("\n")) t else "$t\n\n")
        }
        when (i.action) {
            Intent.ACTION_SEND, Intent.ACTION_SEND_MULTIPLE -> {
                i.getStringArrayExtra(Intent.EXTRA_EMAIL)?.let { addTo(to, it.toList()) }
                i.getStringArrayExtra(Intent.EXTRA_CC)?.let { addTo(cc, it.toList()) }
                i.getStringArrayExtra(Intent.EXTRA_BCC)?.let { addTo(bcc, it.toList()) }
                i.getStringExtra(Intent.EXTRA_SUBJECT)?.let { if (subject.text.isBlank()) subject.setText(it) }
                i.getCharSequenceExtra(Intent.EXTRA_TEXT)?.let { putText(it) }
                @Suppress("DEPRECATION")
                val uris: List<Uri> = if (i.action == Intent.ACTION_SEND)
                    listOfNotNull(i.getParcelableExtra(Intent.EXTRA_STREAM))
                else i.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
                // Some apps only put the file in clipData.
                val all = uris.ifEmpty { i.clipData?.let { cd -> (0 until cd.itemCount).mapNotNull { cd.getItemAt(it).uri } }.orEmpty() }
                val refused = all.count { !addFile(it, external = true) }
                if (refused > 0) main.post { toast("Couldn't attach ${plural(refused, "file")} from the other app.") }
            }
            Intent.ACTION_SENDTO, Intent.ACTION_VIEW -> i.data?.takeIf { it.scheme.equals("mailto", true) }?.let { u ->
                val raw = u.toString().substringAfter(':')
                val addr = Uri.decode(raw.substringBefore('?'))
                val q = raw.substringAfter('?', "").split('&').filter { '=' in it }
                    .associate { it.substringBefore('=').lowercase() to Uri.decode(it.substringAfter('=')) }
                addTo(to, addr.split(','))
                q["cc"]?.let { addTo(cc, it.split(',')) }
                q["bcc"]?.let { addTo(bcc, it.split(',')) }
                q["subject"]?.let { subject.setText(it) }
                (q["body"] ?: i.getStringExtra(Intent.EXTRA_TEXT))?.let { putText(it) }
                i.getStringExtra(Intent.EXTRA_SUBJECT)?.let { if (subject.text.isBlank()) subject.setText(it) }
            }
        }
        if (i.action != null && i.action != Intent.ACTION_MAIN) (if (to.text.isBlank()) to else body).requestFocus()
    }

    // ---- attachments ----

    private fun pickFile() {
        @Suppress("DEPRECATION")
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
            .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true), REQ_FILE)
    }

    @Deprecated("Activity API") override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION") super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_FILE || resultCode != RESULT_OK || data == null) return
        val uris = data.clipData?.let { cd -> (0 until cd.itemCount).map { cd.getItemAt(it).uri } } ?: listOfNotNull(data.data)
        for (u in uris) addFile(u, external = false)
        showFiles()
    }

    /**
     * Adds a file to the email. Only content:// files are taken, and never this app's own files when another app
     * asks (a file:// or own-provider link could otherwise trick you into mailing out the app's private data).
     */
    private fun addFile(u: Uri, external: Boolean): Boolean {
        if (!"content".equals(u.scheme, true)) return false
        if (external && u.authority == FILES_AUTHORITY) return false
        if (files.any { it.uri == u }) return true
        var name: String? = null; var size = -1L
        runCatching {
            contentResolver.query(u, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    name = c.getString(0)
                    if (!c.isNull(1)) size = c.getLong(1)
                }
            }
        }
        files += Att(u, name?.ifBlank { null } ?: u.lastPathSegment ?: "file", size)
        return true
    }

    private fun sizeText(n: Long) = when {
        n < 0 -> ""
        n < 1024 -> "$n B"
        n < 1024 * 1024 -> "${n / 1024} KB"
        else -> "%.1f MB".format(n / 1048576.0)
    }

    private fun showFiles() {
        attachRow.removeAllViews()
        for (f in files.toList()) {
            val r = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL; background = round(cBg, 10); setPadding(px(10), px(6), px(4), px(6))
            }
            r.addView(icon(R.drawable.ic_attach, cSub, 18))
            r.addView(text(f.name, 14f, cText, lines = 1), lp(0, -2, 1f, l = 8))
            if (f.size >= 0) r.addView(text(sizeText(f.size), 12.5f, cSub), lp(-2, -2, l = 8))
            r.addView(icon(R.drawable.ic_close, cSub, 20).apply {
                layoutParams = LinearLayout.LayoutParams(px(36), px(36)); setPadding(px(8), px(8), px(8), px(8))
                background = ripple(true); setOnClickListener { files.remove(f); showFiles() }
            })
            attachRow.addView(r, lp(t = 8))
        }
    }

    // ---- sending ----

    /** "a@b.com, Name <c@d.com>," -> valid addresses, or null (with a message) if one is wrong. */
    private fun parse(field: EditText): List<String>? {
        val out = ArrayList<String>()
        for (part in field.text.split(',', ';').map { it.trim() }.filter { it.isNotEmpty() }) {
            val a = runCatching { InternetAddress(part, true).address }.getOrNull()
            if (a == null || '@' !in a || '.' !in a.substringAfter('@')) {
                toast("Check this address: $part"); field.requestFocus(); return null
            }
            out += a
        }
        return out
    }

    private fun send() {
        val t = parse(to) ?: return; val c = parse(cc) ?: return; val b = parse(bcc) ?: return
        if (t.isEmpty() && c.isEmpty() && b.isEmpty()) { toast("Add at least one recipient"); to.requestFocus(); return }
        if (files.sumOf { it.size.coerceAtLeast(0) } > MAX_ATTACH) { tooBig(); return }
        val subj = subject.text.toString().trim(); val text = rich.plain(); val html = rich.html()
        val go = {
            busy("Sending…", {
                var total = 0L
                val att = files.map { f ->
                    val bytes = try {
                        (contentResolver.openInputStream(f.uri) ?: throw java.io.FileNotFoundException()).use { it.readBytes() }
                    } catch (e: Exception) {
                        // Moved or deleted since, or the app it came from no longer lets Mail read it.
                        throw Imap.Problem("Couldn't read the attachment “${f.name}”. It may have been moved or deleted. Remove it and attach it again.")
                    }
                    total += bytes.size
                    if (total > MAX_ATTACH) throw TooBig()
                    Imap.Attachment(f.name, contentResolver.getType(f.uri) ?: "application/octet-stream", bytes)
                }
                Imap.send(this, t, c, b, subj, text, html, inReplyTo, references, att)
            }, { e -> if (e is TooBig) tooBig() else showError(Imap.explain(e)) }, pool = reader) {   // not behind a long refresh
                sent = true
                if (ownsDraft) Drafts.clear(this)
                Mailbox.refreshSoon(applicationContext, "sent")   // the Sent tab shows it without a manual refresh
                toast("Sent"); finish()
            }
        }
        if (subj.isEmpty()) confirm("Send without a subject?", "", "Send") { go() } else go()
    }

    private class TooBig : Exception()
    private fun tooBig() = showError("Attachments are too big. Most email services take up to 25 MB in total. Remove some and try again.")

    /** Everything you typed, to tell whether anything changed. */
    private fun state(): String {
        fun list(f: EditText) = f.text.split(',', ';').map { it.trim() }.filter { it.isNotEmpty() }.joinToString(",")
        return listOf(list(to), list(cc), list(bcc), subject.text.toString().trim(), body.text.toString().trimEnd(),
            files.joinToString(",") { it.uri.toString() }).joinToString("\u0001")
    }

    /** Nothing but the signature left. */
    private fun blank(): Boolean {
        val sig = Account.signature(this)
        val b = body.text.toString().trim()
        return to.text.isBlank() && cc.text.isBlank() && bcc.text.isBlank() && subject.text.isBlank() && files.isEmpty() &&
            (b.isEmpty() || b == "-- \n$sig".trim())
    }

    private fun saveDraft() {
        Drafts.save(this, Drafts.Draft(titleText, to.text.toString(), cc.text.toString(), bcc.text.toString(),
            subject.text.toString(), body.text.toString(), inReplyTo, references, files.size))
        ownsDraft = true
    }

    private fun leave() {
        if (sent || state() == initial) { finish(); return }
        if (blank()) { if (ownsDraft) Drafts.clear(this); discarded = true; finish(); return }
        popup(R.drawable.ic_edit, "Save as draft?", "It opens again next time you tap Compose.")
            .secondary("Discard") { discarded = true; if (ownsDraft) Drafts.clear(this); finish() }
            .primary("Save draft") { saveDraft(); discarded = true; toast("Draft saved"); finish() }
            .show()
    }

    /** Leaving the app (or Android closing it) never loses what you typed. */
    override fun onStop() {
        super.onStop()
        if (::body.isInitialized && !sent && !discarded && !isChangingConfigurations && state() != initial && !blank()) saveDraft()
    }

    @Deprecated("Activity API") override fun onBackPressed() { leave() }

    // ---- address suggestions ----

    private inner class ContactAdapter : BaseAdapter(), Filterable {
        private var all = Contacts.load(this@ComposeActivity)
        private var shown = listOf<Contact>()

        fun reload() { all = Contacts.load(this@ComposeActivity) }
        fun nameOf(addr: String) = all.firstOrNull { it.addr.equals(addr, true) }?.name.orEmpty()

        override fun getCount() = shown.size
        override fun getItem(p: Int) = shown[p]
        override fun getItemId(p: Int) = p.toLong()

        override fun getView(p: Int, convert: View?, parent: ViewGroup?): View {
            val row = (convert as? LinearLayout) ?: LinearLayout(this@ComposeActivity).apply {
                gravity = Gravity.CENTER_VERTICAL; setPadding(px(14), px(10), px(14), px(10))
                addView(text("", 15f, Color.WHITE, true).apply {
                    gravity = Gravity.CENTER
                    background = android.graphics.drawable.GradientDrawable().apply { shape = android.graphics.drawable.GradientDrawable.OVAL }
                }, LinearLayout.LayoutParams(px(34), px(34)).apply { rightMargin = px(12) })
                addView(LinearLayout(this@ComposeActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(text("", 15f, cText, lines = 1)); addView(text("", 13f, cSub, lines = 1))
                })
            }
            val x = shown[p]
            val av = row.getChildAt(0) as TextView
            av.text = (x.name.ifBlank { x.addr }).firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?"
            (av.background as android.graphics.drawable.GradientDrawable).setColor(avatarColor(x.addr))
            val col = row.getChildAt(1) as LinearLayout
            (col.getChildAt(0) as TextView).text = x.name.ifBlank { x.addr }
            (col.getChildAt(1) as TextView).apply { text = x.addr; visibility = if (x.name.isBlank()) View.GONE else View.VISIBLE }
            return row
        }

        override fun getFilter() = object : Filter() {
            override fun performFiltering(q: CharSequence?): FilterResults {
                val s = q?.toString()?.trim()?.lowercase().orEmpty()
                val list = if (s.isEmpty()) emptyList() else all.asSequence().filter { c ->
                    c.addr.contains(s) || c.name.lowercase().split(' ').any { it.startsWith(s) } || c.name.lowercase().startsWith(s)
                }.take(8).toList()
                return FilterResults().apply { values = list; count = list.size }
            }
            @Suppress("UNCHECKED_CAST")
            override fun publishResults(q: CharSequence?, r: FilterResults?) {
                shown = (r?.values as? List<Contact>) ?: emptyList()
                notifyDataSetChanged()
            }
            override fun convertResultToString(v: Any?) = (v as? Contact)?.addr ?: ""
        }
    }

    companion object {
        const val REQ_FILE = 51
        const val FILES_AUTHORITY = "com.sajeev.mail.files"
        private const val MAX_ATTACH = 25L * 1024 * 1024
        /** Secret for this run of the app: proves an Intent came from one of its own screens. */
        private val TOKEN = java.util.UUID.randomUUID().toString()

        /** Opens the compose screen. */
        fun open(c: Context, title: String = "New email", to: String = "", cc: String = "", subject: String = "",
                 body: String = "", inReplyTo: String? = null, references: String? = null, attach: List<Uri> = emptyList()) {
            val blank = to.isBlank() && cc.isBlank() && subject.isBlank() && body.isBlank() && attach.isEmpty() && inReplyTo == null
            c.startActivity(Intent(c, ComposeActivity::class.java).putExtra("k", TOKEN).putExtra("blank", blank)
                .putExtra("title", title).putExtra("to", to)
                .putExtra("cc", cc).putExtra("subject", subject).putExtra("body", body)
                .putExtra("inReplyTo", inReplyTo).putExtra("references", references)
                .putParcelableArrayListExtra("attach", ArrayList(attach)))
        }
    }
}
