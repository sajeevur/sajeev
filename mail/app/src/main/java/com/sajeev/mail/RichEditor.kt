package com.sajeev.mail

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.Spannable
import android.text.Spanned
import android.text.TextWatcher
import android.text.style.*
import android.view.Gravity
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView

/** EditText that reports cursor moves, so the toolbar can show the style at the cursor. */
class RichEditText(c: Context) : EditText(c) {
    var onSelection: ((Int, Int) -> Unit)? = null
    override fun onSelectionChanged(selStart: Int, selEnd: Int) {
        super.onSelectionChanged(selStart, selEnd); onSelection?.invoke(selStart, selEnd)
    }
}

/**
 * Rich text for the compose body: bold, italic, underline, strikethrough, bullets, colour, highlight, size,
 * links. Formats the selection, or (with no selection) what you type next. Sends as HTML plus plain text.
 */
class RichEditor(private val a: BaseActivity, val et: RichEditText) {
    private enum class S { B, I, U, S }
    private val active = HashSet<S>()
    private var applying = false
    private val buttons = HashMap<S, TextView>()
    private lateinit var bulletBtn: TextView

    init {
        et.addTextChangedListener(object : TextWatcher {
            var start = 0; var count = 0
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, before: Int, c: Int) { start = st; count = c }
            override fun afterTextChanged(e: Editable) {
                if (applying || count <= 0) return
                applying = true
                // New typing carries the active styles.
                for (st in active) add(e, st, start, start + count)
                applying = false
            }
        })
        et.onSelection = { s, e ->
            if (!applying) {
                if (s == e) { active.clear(); if (s > 0) for (st in S.values()) if (covered(st, s - 1, s)) active += st }
                else { active.clear(); for (st in S.values()) if (covered(st, s, e)) active += st }
                refreshButtons()
            }
        }
    }

    // ---- toolbar ----

    fun toolbar(): HorizontalScrollView {
        val row = LinearLayout(a).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(a.px(6), a.px(4), a.px(6), a.px(4)) }
        fun btn(label: CharSequence, onClick: () -> Unit) = a.text(label, 17f, a.cText).apply {
            gravity = Gravity.CENTER; minWidth = a.px(42); minHeight = a.px(40)
            setPadding(a.px(8), 0, a.px(8), 0); background = a.ripple(true); setOnClickListener { onClick() }
            row.addView(this, LinearLayout.LayoutParams(-2, a.px(40)).apply { rightMargin = a.px(2) })
        }
        buttons[S.B] = btn("B") { toggle(S.B) }.apply { typeface = Typeface.DEFAULT_BOLD }
        buttons[S.I] = btn("I") { toggle(S.I) }.apply { setTypeface(Typeface.SERIF, Typeface.ITALIC) }
        buttons[S.U] = btn("U") { toggle(S.U) }.apply { paintFlags = paintFlags or android.graphics.Paint.UNDERLINE_TEXT_FLAG }
        buttons[S.S] = btn("S") { toggle(S.S) }.apply { paintFlags = paintFlags or android.graphics.Paint.STRIKE_THRU_TEXT_FLAG }
        bulletBtn = btn("•≡") { toggleBullets() }
        btn(android.text.SpannableString("A").apply { setSpan(ForegroundColorSpan(Color.RED), 0, 1, 0); setSpan(StyleSpan(Typeface.BOLD), 0, 1, 0) }) { pickColor(false) }
        btn(android.text.SpannableString(" A ").apply { setSpan(BackgroundColorSpan(0xFFFFEB3B.toInt()), 0, 3, 0) }) { pickColor(true) }
        btn("aA") { pickSize() }
        btn("🔗") { addLink() }
        btn(android.text.SpannableString("T✕").apply { setSpan(RelativeSizeSpan(0.8f), 1, 2, 0) }) { clear() }
        return HorizontalScrollView(a).apply {
            isHorizontalScrollBarEnabled = false; setBackgroundColor(a.cCard); addView(row)
        }
    }

    private fun refreshButtons() {
        for ((st, b) in buttons) b.background = if (st in active) a.round(a.cBlueSoft, 10) else a.ripple(true)
        if (::bulletBtn.isInitialized) {
            val on = paragraphs().let { (s, e) -> et.text.getSpans(s, e, BulletSpan::class.java).isNotEmpty() }
            bulletBtn.background = if (on) a.round(a.cBlueSoft, 10) else a.ripple(true)
        }
    }

    // ---- inline styles ----

    private fun spanClass(st: S): Class<*> = when (st) {
        S.B, S.I -> StyleSpan::class.java; S.U -> UnderlineSpan::class.java; S.S -> StrikethroughSpan::class.java
    }
    private fun matches(st: S, sp: Any) = when (st) {
        S.B -> sp is StyleSpan && sp.style == Typeface.BOLD
        S.I -> sp is StyleSpan && sp.style == Typeface.ITALIC
        S.U -> sp is UnderlineSpan && sp !is URLSpan
        S.S -> sp is StrikethroughSpan
    }
    private fun newSpan(st: S): Any = when (st) {
        S.B -> StyleSpan(Typeface.BOLD); S.I -> StyleSpan(Typeface.ITALIC); S.U -> UnderlineSpan(); S.S -> StrikethroughSpan()
    }
    private fun composing(sp: Any) = (et.text.getSpanFlags(sp) and Spanned.SPAN_COMPOSING) != 0
    private fun spansOf(st: S, s: Int, e: Int) = et.text.getSpans(s, e, spanClass(st)).filter { matches(st, it) && !composing(it) }

    /** Every character in [s, e) has the style. */
    private fun covered(st: S, s: Int, e: Int): Boolean {
        if (s >= e) return false
        val t = et.text; val spans = spansOf(st, s, e)
        return (s until e).all { i -> spans.any { t.getSpanStart(it) <= i && t.getSpanEnd(it) > i } }
    }

    private fun add(t: Spannable, st: S, s: Int, e: Int) { if (s < e) t.setSpan(newSpan(st), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }

    /** Removes a style from [s, e), keeping it on the parts outside. */
    private fun <T : Any> cut(spans: List<T>, s: Int, e: Int, copy: (T) -> Any) {
        val t = et.text
        for (sp in spans) {
            val ss = t.getSpanStart(sp); val se = t.getSpanEnd(sp)
            t.removeSpan(sp)
            if (ss < s) t.setSpan(copy(sp), ss, s, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (se > e) t.setSpan(copy(sp), e, se, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    private fun toggle(st: S) {
        val s = et.selectionStart; val e = et.selectionEnd
        if (s == e) { if (!active.remove(st)) active += st; refreshButtons(); return }
        applying = true
        if (covered(st, s, e)) { cut(spansOf(st, s, e), s, e) { newSpan(st) }; active -= st }
        else { add(et.text, st, s, e); active += st }
        applying = false
        refreshButtons()
    }

    // ---- colour / highlight / size / link / clear ----

    private fun <T : Any> applyToSelection(cls: Class<T>, make: (() -> T)?) {
        val s = et.selectionStart; val e = et.selectionEnd
        if (s == e) { a.toast("Select some text first"); return }
        cut(et.text.getSpans(s, e, cls).toList(), s, e) { sp ->
            when (sp) {
                is ForegroundColorSpan -> ForegroundColorSpan(sp.foregroundColor)
                is BackgroundColorSpan -> BackgroundColorSpan(sp.backgroundColor)
                is RelativeSizeSpan -> RelativeSizeSpan(sp.sizeChange)
                else -> sp
            }
        }
        make?.let { et.text.setSpan(it(), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
    }

    private fun pickColor(highlight: Boolean) {
        val names = if (highlight) arrayOf("None", "Yellow", "Green", "Blue", "Pink", "Orange")
                    else arrayOf("Default", "Red", "Blue", "Green", "Orange", "Purple", "Grey")
        val colors = if (highlight) intArrayOf(0, 0xFFFFEB3B.toInt(), 0xFFB9F6CA.toInt(), 0xFFBBDEFB.toInt(), 0xFFF8BBD0.toInt(), 0xFFFFE0B2.toInt())
                     else intArrayOf(0, 0xFFD93025.toInt(), 0xFF1A56DB.toInt(), 0xFF188038.toInt(), 0xFFE37400.toInt(), 0xFF9334E6.toInt(), 0xFF5F6368.toInt())
        val p = a.popup(R.drawable.ic_palette, if (highlight) "Highlight" else "Text colour", "For the selected text")
        names.forEachIndexed { i, n ->
            val label = android.text.SpannableString("●   $n").apply {
                setSpan(ForegroundColorSpan(if (colors[i] == 0) a.cSub else colors[i]), 0, 1, 0)
                setSpan(RelativeSizeSpan(1.4f), 0, 1, 0)
            }
            p.item(label) {
                if (highlight) applyToSelection(BackgroundColorSpan::class.java, if (colors[i] == 0) null else ({ BackgroundColorSpan(colors[i]) }))
                else applyToSelection(ForegroundColorSpan::class.java, if (colors[i] == 0) null else ({ ForegroundColorSpan(colors[i]) }))
            }
        }
        p.secondary("Cancel").show()
    }

    private fun pickSize() {
        val names = arrayOf("Small", "Normal", "Large", "Huge"); val sizes = floatArrayOf(0.8f, 1f, 1.3f, 1.7f)
        val p = a.popup(R.drawable.ic_text_size, "Text size", "For the selected text")
        names.forEachIndexed { i, n ->
            p.item(android.text.SpannableString(n).apply { setSpan(RelativeSizeSpan(sizes[i]), 0, n.length, 0) }) {
                applyToSelection(RelativeSizeSpan::class.java, if (sizes[i] == 1f) null else ({ RelativeSizeSpan(sizes[i]) }))
            }
        }
        p.secondary("Cancel").show()
    }

    private fun addLink() {
        val s = et.selectionStart; val e = et.selectionEnd
        val input = EditText(a).apply {
            hint = "https://…"; setSingleLine(); inputType = android.text.InputType.TYPE_TEXT_VARIATION_URI
            textSize = 16f; setTextColor(a.cText); setHintTextColor(a.cSub)
            background = a.round(a.cBg, 12, a.cLine); setPadding(a.px(14), a.px(12), a.px(14), a.px(12))
        }
        a.popup(R.drawable.ic_link, if (s == e) "Insert link" else "Link selected text", "Web address or email address")
            .view(input).secondary("Cancel").primary("Add link") {
                var url = input.text.toString().trim(); if (url.isEmpty()) return@primary
                if (!Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:").containsMatchIn(url)) url = if ('@' in url && '/' !in url) "mailto:$url" else "https://$url"
                val t = et.text
                if (s == e) { t.insert(s, url); t.setSpan(URLSpan(url), s, s + url.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
                else { t.getSpans(s, e, URLSpan::class.java).forEach { t.removeSpan(it) }; t.setSpan(URLSpan(url), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
            }.show()
        input.requestFocus()
    }

    private fun clear() {
        val s = et.selectionStart; val e = et.selectionEnd
        active.clear()
        if (s != e) for (sp in et.text.getSpans(s, e, CharacterStyle::class.java)) {
            if (sp is android.text.style.SuggestionSpan) continue
            cut(listOf(sp), s, e) { it }
        }
        refreshButtons()
    }

    // ---- bullets ----

    /** Start / end of the paragraphs the selection touches. */
    private fun paragraphs(): Pair<Int, Int> {
        val t = et.text; val s = et.selectionStart.coerceAtLeast(0); val e = et.selectionEnd.coerceAtLeast(0)
        val ps = t.lastIndexOf('\n', (s - 1).coerceAtLeast(0)).let { if (it < 0 || s == 0) 0 else it + 1 }
        val pe = t.indexOf('\n', e).let { if (it < 0) t.length else it }
        return ps to pe
    }

    private fun toggleBullets() {
        val t = et.text
        val (ps, pe) = paragraphs()
        val existing = t.getSpans(ps, pe, BulletSpan::class.java)
        if (existing.isNotEmpty()) existing.forEach { t.removeSpan(it) }
        else {
            var i = ps
            while (i <= pe) {
                val end = t.indexOf('\n', i).let { if (it < 0 || it > pe) pe else it }
                t.setSpan(BulletSpan(a.px(10), a.cText), i, if (end < t.length) end + 1 else end,
                    Spanned.SPAN_PARAGRAPH)
                i = end + 1
                if (end >= pe) break
            }
        }
        refreshButtons()
    }

    // ---- output ----

    /** Plain-text version (bullets become "• "). */
    fun plain(): String {
        val t = et.text
        return t.split('\n').let { lines ->
            var pos = 0
            lines.joinToString("\n") { line ->
                val bullet = t.getSpans(pos, pos + line.length, BulletSpan::class.java).isNotEmpty()
                pos += line.length + 1
                if (bullet) "• $line" else line
            }
        }
    }

    /** HTML version: every run of text gets one <span style> with all its styles (no nesting problems). */
    fun html(): String {
        et.clearComposingText()
        val t = et.text
        val out = StringBuilder("<div style=\"font-family:Arial,sans-serif;font-size:14px;line-height:1.45\">")
        var pos = 0; var inList = false
        for (line in t.toString().split('\n')) {
            val ls = pos; val le = pos + line.length; pos = le + 1
            val bullet = t.getSpans(ls, le.coerceAtLeast(ls + 1).coerceAtMost(t.length), BulletSpan::class.java).isNotEmpty() && line.isNotEmpty()
            if (bullet && !inList) { out.append("<ul style=\"margin:0 0 0 20px;padding:0\">"); inList = true }
            if (!bullet && inList) { out.append("</ul>"); inList = false }
            val body = StringBuilder()
            var i = ls
            while (i < le) {
                val next = t.nextSpanTransition(i, le, CharacterStyle::class.java)
                val css = ArrayList<String>(); val deco = ArrayList<String>(); var href: String? = null
                for (sp in t.getSpans(i, next, CharacterStyle::class.java)) {
                    if (t.getSpanStart(sp) > i || t.getSpanEnd(sp) < next || composing(sp)) continue
                    when (sp) {
                        is URLSpan -> href = sp.url
                        is StyleSpan -> when (sp.style) {
                            Typeface.BOLD -> css += "font-weight:bold"; Typeface.ITALIC -> css += "font-style:italic"
                            Typeface.BOLD_ITALIC -> { css += "font-weight:bold"; css += "font-style:italic" }
                        }
                        is UnderlineSpan -> deco += "underline"
                        is StrikethroughSpan -> deco += "line-through"
                        is ForegroundColorSpan -> css += "color:#%06X".format(sp.foregroundColor and 0xFFFFFF)
                        is BackgroundColorSpan -> css += "background-color:#%06X".format(sp.backgroundColor and 0xFFFFFF)
                        is RelativeSizeSpan -> css += "font-size:${sp.sizeChange}em"
                    }
                }
                if (deco.isNotEmpty()) css += "text-decoration:" + deco.distinct().joinToString(" ")
                var piece = esc(t.substring(i, next))
                if (css.isNotEmpty()) piece = "<span style=\"${css.distinct().joinToString(";")}\">$piece</span>"
                if (href != null) piece = "<a href=\"${esc(href)}\">$piece</a>"
                body.append(piece)
                i = next
            }
            if (bullet) out.append("<li>").append(body).append("</li>")
            else out.append(body).append("<br>")
        }
        if (inList) out.append("</ul>")
        return out.append("</div>").toString()
    }

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
        .replace("  ", " &nbsp;")
}
