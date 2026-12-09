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
    private val files = ArrayList<Pair<Uri, String>>()
    private val suggest by lazy { ContactAdapter() }
    private lateinit var toolbarSlot: LinearLayout
    private var sent = false
    private var startFiles = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Opened from another app's Share menu or a mailto: link before signing in.
        if (!Account.signedIn(this)) {
            toast("Sign in to Mail first, then share again.")
            startActivity(Intent(this, LoginActivity::class.java)); finish(); return
        }
        header.addView(headerIcon(R.drawable.ic_back) { leave() })
        headerTitle(intent.getStringExtra("title") ?: "New email", null)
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
            if (field is MultiAutoCompleteTextView) r.addView(icon(R.drawable.ic_copy, cSub, 20).apply {
                layoutParams = LinearLayout.LayoutParams(px(40), px(40)); setPadding(px(10), px(10), px(10), px(10))
                background = ripple(true); setOnClickListener { addressMenu(label, field) }
            })
            col.addView(r); line()
            return r
        }

        row("From", text(Account.email(this) ?: "", 15f, cText).apply { setPadding(0, px(14), 0, px(14)) })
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

        // ---- prefill (reply / forward / write to a sender) ----
        to.setText(intent.getStringExtra("to")?.let { if (it.isBlank()) "" else "$it, " } ?: "")
        val ccPre = intent.getStringExtra("cc").orEmpty()
        cc.setText(if (ccPre.isBlank()) "" else "$ccPre, ")
        showCc(ccPre.isNotBlank()); if (ccPre.isNotBlank()) ccToggle.visibility = View.GONE
        subject.setText(intent.getStringExtra("subject").orEmpty())
        body.setText(intent.getStringExtra("body").orEmpty())
        body.setSelection(0)
        // Forwarded attachments.
        @Suppress("DEPRECATION")
        intent.getParcelableArrayListExtra<Uri>("attach")?.let { list -> for (u in list) files += u to fileName(u); showFiles() }
        fromOtherApp(intent)
        startFiles = files.size
        (if (to.text.isBlank()) to else body).requestFocus()

        // Refresh "people you've written to" from Gmail's Sent folder now and then.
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
        setDropDownBackgroundDrawable(round(cCard, 12, cLine))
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
        fun showCcFields() { for (v in listOf(cc, bcc)) (v.parent as View).visibility = View.VISIBLE }
        when (i.action) {
            Intent.ACTION_SEND, Intent.ACTION_SEND_MULTIPLE -> {
                i.getStringArrayExtra(Intent.EXTRA_EMAIL)?.let { addTo(to, it.toList()) }
                i.getStringArrayExtra(Intent.EXTRA_CC)?.let { addTo(cc, it.toList()); showCcFields() }
                i.getStringArrayExtra(Intent.EXTRA_BCC)?.let { addTo(bcc, it.toList()); showCcFields() }
                i.getStringExtra(Intent.EXTRA_SUBJECT)?.let { if (subject.text.isBlank()) subject.setText(it) }
                (i.getCharSequenceExtra(Intent.EXTRA_TEXT))?.let { t ->
                    body.text.insert(0, if (body.text.isEmpty()) t else "$t\n\n")
                }
                @Suppress("DEPRECATION")
                val uris: List<Uri> = if (i.action == Intent.ACTION_SEND)
                    listOfNotNull(i.getParcelableExtra(Intent.EXTRA_STREAM))
                else i.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
                // Some apps only put the file in clipData.
                val all = uris.ifEmpty { i.clipData?.let { cd -> (0 until cd.itemCount).mapNotNull { cd.getItemAt(it).uri } }.orEmpty() }
                for (u in all) files += u to fileName(u)
                if (all.isNotEmpty()) showFiles()
            }
            Intent.ACTION_SENDTO, Intent.ACTION_VIEW -> i.data?.takeIf { it.scheme.equals("mailto", true) }?.let { u ->
                val raw = u.toString().substringAfter(':')
                val addr = Uri.decode(raw.substringBefore('?'))
                val q = raw.substringAfter('?', "").split('&').filter { '=' in it }
                    .associate { it.substringBefore('=').lowercase() to Uri.decode(it.substringAfter('=')) }
                addTo(to, addr.split(','))
                q["cc"]?.let { addTo(cc, it.split(',')); showCcFields() }
                q["bcc"]?.let { addTo(bcc, it.split(',')); showCcFields() }
                q["subject"]?.let { subject.setText(it) }
                q["body"]?.let { body.setText(it) }
                i.getStringExtra(Intent.EXTRA_SUBJECT)?.let { if (subject.text.isBlank()) subject.setText(it) }
                i.getStringExtra(Intent.EXTRA_TEXT)?.let { if (body.text.isBlank()) body.setText(it) }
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
        for (u in uris) files += u to fileName(u)
        showFiles()
    }

    private fun fileName(u: Uri): String = runCatching {
        contentResolver.query(u, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: u.lastPathSegment ?: "file"

    private fun showFiles() {
        attachRow.removeAllViews()
        for (f in files.toList()) {
            val r = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL; background = round(cBg, 10); setPadding(px(10), px(6), px(4), px(6))
            }
            r.addView(icon(R.drawable.ic_attach, cSub, 18))
            r.addView(text(f.second, 14f, cText, lines = 1), lp(0, -2, 1f, l = 8))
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
        val subj = subject.text.toString().trim(); val text = rich.plain(); val html = rich.html()
        val go = {
            busy("Sending…", {
                val att = files.map { (u, n) ->
                    Imap.Attachment(n, contentResolver.getType(u) ?: "application/octet-stream",
                        contentResolver.openInputStream(u)!!.use { it.readBytes() })
                }
                Imap.send(this, t, c, b, subj, text, html, intent.getStringExtra("inReplyTo"), intent.getStringExtra("references"), att)
            }) { sent = true; toast("Sent"); finish() }
        }
        if (subj.isEmpty()) confirm("Send without a subject?", "", "Send") { go() } else go()
    }

    private fun leave() {
        val typed = body.text.toString() != intent.getStringExtra("body").orEmpty() || files.size != startFiles ||
            (intent.getStringExtra("to").isNullOrBlank() && to.text.isNotBlank())
        if (sent || !typed) finish() else confirm("Discard this email?", "What you wrote will be lost.", "Discard") { finish() }
    }

    @Deprecated("Activity API") override fun onBackPressed() { leave() }

    // ---- address suggestions ----

    private inner class ContactAdapter : BaseAdapter(), Filterable {
        private var all = Contacts.load(this@ComposeActivity)
        private var shown = listOf<Contact>()

        fun reload() { all = Contacts.load(this@ComposeActivity) }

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

        /** Opens the compose screen. */
        fun open(c: Context, title: String = "New email", to: String = "", cc: String = "", subject: String = "",
                 body: String = "", inReplyTo: String? = null, references: String? = null, attach: List<Uri> = emptyList()) {
            c.startActivity(Intent(c, ComposeActivity::class.java).putExtra("title", title).putExtra("to", to)
                .putExtra("cc", cc).putExtra("subject", subject).putExtra("body", body)
                .putExtra("inReplyTo", inReplyTo).putExtra("references", references)
                .putParcelableArrayListExtra("attach", ArrayList(attach)))
        }
    }
}
