package com.sajeev.mail

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.StateListDrawable
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView

/**
 * An email account that doesn't sign in with Google (Yahoo, iCloud, Zoho, AOL, your own domain…), on its own
 * screen: the address and password, with the servers found by themselves ([Setup.auto]) or set by hand: server,
 * port, SSL/TLS or STARTTLS, and usernames, with the outgoing server's own sign-in if it has one.
 * [MODE] [ADD]: a new account. [AGAIN]: the active account's saved password stopped working. [EDIT]: change the
 * active account's server settings.
 */
class AccountSetupActivity : BaseActivity() {
    companion object {
        const val MODE = "mode"
        const val ADD = "add"
        const val AGAIN = "again"
        const val EDIT = "edit"
    }
    private val mode by lazy { intent.getStringExtra(MODE) ?: ADD }
    private val adding get() = mode == ADD

    private lateinit var scroll: ScrollView
    private lateinit var email: EditText
    private lateinit var pass: EditText
    private lateinit var passLabel: TextView
    private lateinit var infoBox: LinearLayout
    private lateinit var infoIcon: ImageView
    private lateinit var infoTitle: TextView
    private lateinit var infoText: TextView
    private lateinit var infoLink: TextView
    private lateinit var signIn: TextView
    private lateinit var progress: LinearLayout
    private lateinit var stepText: TextView
    private lateinit var manualLink: TextView
    private lateinit var autoLink: TextView
    private lateinit var serverCard: LinearLayout
    private lateinit var savedRow: LinearLayout
    private lateinit var savedText: TextView
    private lateinit var imapHost: EditText
    private lateinit var imapPort: EditText
    private lateinit var imapSec: Segmented
    private lateinit var imapUser: EditText
    private lateinit var smtpHost: EditText
    private lateinit var smtpPort: EditText
    private lateinit var smtpSec: Segmented
    private lateinit var same: Switch
    private lateinit var smtpOwn: LinearLayout
    private lateinit var smtpUser: EditText
    private lateinit var smtpPass: EditText

    /** Use the server settings as typed (else find them). */
    private var manual = false
    /** Counts sign-in attempts: an answer for an older one (cancelled) is ignored. */
    private var job = 0
    /** The app is filling in the server fields (not you typing). */
    private var filling = false
    /** You've changed the server fields yourself: a new address won't overwrite them. */
    private var edited = false
    private var filledFor = ""
    /** Settings found (or saved) for the address: its provider name and app-password details carry over. */
    private var found: Server? = null
    /** Password boxes showing what's typed: while any does, the screen can't be captured (screenshots, recent apps). */
    private var shownPasswords = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        header.addView(headerIcon(R.drawable.ic_back) { finish() }.apply { contentDescription = "Back" })
        headerTitle(when (mode) { AGAIN -> "Sign in again"; EDIT -> "Server settings"; else -> "Add email account" },
            if (adding) null else Account.email(this))
        scroll = ScrollView(this).apply { isFillViewport = true; isVerticalScrollBarEnabled = false }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(16), px(18), px(16), px(28)) }
        scroll.addView(col)
        root.addView(scroll, lp(h = 0, weight = 1f))

        col.addView(text(when (mode) {
            AGAIN -> "The saved password for this account stopped working. If you changed it, or made a new app password, enter it here."
            EDIT -> "Change how Mail connects to your mail servers. The new settings are checked before they're saved."
            else -> "Works with Yahoo, iCloud, Zoho, AOL, Fastmail, GMX, Yandex, your own domain and most others. The server settings are found for you."
        }, 14.5f, cSub).apply { setLineSpacing(0f, 1.2f) }, lp(l = 4, r = 4, b = 16))

        // ---- the account: address, provider tips, password ----
        val acct = card()
        col.addView(acct, lp())
        acct.addView(label("Email address"))
        email = input("you@example.com", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, View.AUTOFILL_HINT_EMAIL_ADDRESS).apply {
            imeOptions = EditorInfo.IME_ACTION_NEXT
        }
        acct.addView(email, lp())
        infoBox = LinearLayout(this).apply { setPadding(px(12), px(12), px(14), px(12)); visibility = View.GONE }
        infoIcon = icon(R.drawable.ic_info, cAccent, 20)
        infoBox.addView(infoIcon, LinearLayout.LayoutParams(px(20), px(20)).apply { rightMargin = px(10); topMargin = px(1) })
        val infoCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        infoTitle = text("", 14.5f, cText, true)
        infoText = text("", 13.5f, cSub).apply { setLineSpacing(0f, 1.15f) }
        infoLink = text("", 14f, cAccent, true).apply { setPadding(0, px(8), px(8), px(2)); visibility = View.GONE }
        infoCol.addView(infoTitle); infoCol.addView(infoText, lp(t = 2)); infoCol.addView(infoLink, lp(-2, -2))
        infoBox.addView(infoCol, lp(0, -2, 1f))
        acct.addView(infoBox, lp(t = 10))
        passLabel = label("Password")
        acct.addView(passLabel, lp(t = 16))
        pass = input(if (mode == EDIT) "Leave empty to keep the current one" else "Password",
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD, View.AUTOFILL_HINT_PASSWORD).apply {
            imeOptions = EditorInfo.IME_ACTION_DONE
            setOnEditorActionListener { _, a, _ -> if (a == EditorInfo.IME_ACTION_DONE) { go(); true } else false }
        }
        acct.addView(passwordBox(pass), lp())

        // ---- the saved servers, in one line (signing in again) ----
        savedRow = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; background = round(cCard, 18, cLine); setPadding(px(16), px(14), px(10), px(14))
            visibility = View.GONE
        }
        savedRow.addView(icon(R.drawable.ic_dns, cSub, 22), LinearLayout.LayoutParams(px(22), px(22)).apply { rightMargin = px(14) })
        val savedCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        savedCol.addView(text("Server settings", 15f, cText, true))
        savedText = text("", 13.5f, cSub, lines = 2)
        savedCol.addView(savedText)
        savedRow.addView(savedCol, lp(0, -2, 1f))
        savedRow.addView(text("Change", 14.5f, cAccent, true).apply {
            setPadding(px(12), px(8), px(8), px(8)); background = ripple(); setOnClickListener { setManual(true, open = true) }
        }, lp(-2, -2))
        col.addView(savedRow, lp(t = 12))

        // ---- server settings, by hand ----
        serverCard = serverCard()
        col.addView(serverCard, lp(t = 12))

        // ---- sign in ----
        signIn = pill(if (mode == EDIT) "Save" else "Sign in", cFill, Color.WHITE) { go() }.apply { textSize = 16f }
        col.addView(signIn, lp(h = px(52), t = 18))
        progress = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(px(4), 0, 0, 0); visibility = View.GONE }
        progress.addView(ProgressBar(this).apply {
            isIndeterminate = true; indeterminateTintList = ColorStateList.valueOf(cAccent)
        }, LinearLayout.LayoutParams(px(20), px(20)).apply { rightMargin = px(12) })
        stepText = text("", 14f, cSub, lines = 2)
        progress.addView(stepText, lp(0, -2, 1f))
        progress.addView(text("Cancel", 14.5f, cAccent, true).apply {
            setPadding(px(14), px(10), px(10), px(10)); background = ripple()
            setOnClickListener { job++; working(false) }
        }, lp(-2, -2))
        col.addView(progress, lp(t = 10))
        manualLink = text("Set up manually", 15f, cAccent, true).apply {
            gravity = Gravity.CENTER; setPadding(px(16), px(12), px(16), px(12)); background = ripple()
            setOnClickListener { setManual(true, open = true) }
        }
        col.addView(manualLink, lp(-2, -2, t = 6).apply { gravity = Gravity.CENTER_HORIZONTAL })

        // ---- what happens to the password ----
        val foot = LinearLayout(this).apply { setPadding(px(8), 0, px(8), 0) }
        foot.addView(icon(R.drawable.ic_lock, cSub, 16).apply { imageTintList = ColorStateList.valueOf(cSub) },
            LinearLayout.LayoutParams(px(16), px(16)).apply { rightMargin = px(10); topMargin = px(2) })
        foot.addView(text("Your password is kept only on this phone, encrypted, and goes only to your own mail servers, always over an " +
            "encrypted connection. To find the settings, only the part after @ is looked up online.", 12.5f, cSub).apply {
            setLineSpacing(0f, 1.15f)
        }, lp(0, -2, 1f))
        col.addView(foot, lp(t = 22))

        // The tips under the address follow it once typing pauses (nothing flickers while you type).
        val describeSoon = Runnable { describe() }
        email.addTextChangedListener(watch { email.removeCallbacks(describeSoon); email.postDelayed(describeSoon, 600) })
        email.setOnFocusChangeListener { _, has -> if (!has) { email.removeCallbacks(describeSoon); describe() } }

        // Ready to type: the keyboard opens on the first box that needs filling.
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE or
            android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        if (adding) { setManual(false); email.requestFocus() } else {
            val e = Account.email(this) ?: run { finish(); return }
            email.setText(e); email.isEnabled = false; email.setTextColor(cSub)
            filledFor = Providers.domain(e)
            fill(Account.server(this), Account.smtpPassword(this) != null)
            describe()
            setManual(true, open = mode == EDIT)
            pass.requestFocus()
        }
    }

    // ---- building blocks ----

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; background = round(cCard, 18, cLine); setPadding(px(16), px(16), px(16), px(18))
    }
    private fun label(s: String) = text(s, 13.5f, cSub, true).apply { setPadding(px(2), 0, 0, px(6)) }
    private fun section(s: String) = text(s.uppercase(), 12.5f, cAccent, true).apply { letterSpacing = 0.06f }

    /** Text box: blue outline while typing in it. */
    private fun input(hint: String, type: Int, autofill: String? = null) = EditText(this).apply {
        setSingleLine()   // before inputType: called after it, it drops the password masking
        this.hint = hint; inputType = type; textSize = 16f; setTextColor(cText); setHintTextColor(cSub)
        typeface = Typeface.DEFAULT   // a password box would otherwise use a typewriter font
        background = StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_focused), round(cCard, 12, cAccent, 2f))
            addState(intArrayOf(-android.R.attr.state_enabled), round(cBg, 12, cLine))
            addState(intArrayOf(), round(cCard, 12, cBorder))
        }
        setPadding(px(14), px(13), px(14), px(13))
        if (autofill != null) setAutofillHints(autofill) else importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
    }

    /** A password box with an eye button to show what's typed. */
    private fun passwordBox(f: EditText): FrameLayout {
        val box = FrameLayout(this)
        f.setPadding(px(14), px(13), px(52), px(13))
        box.addView(f, FrameLayout.LayoutParams(-1, -2))
        var shown = false
        box.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_visibility); imageTintList = ColorStateList.valueOf(cSub)
            setPadding(px(12), px(12), px(12), px(12)); background = ripple(true); contentDescription = "Show password"
            setOnClickListener {
                shown = !shown
                shownPasswords += if (shown) 1 else -1
                if (shownPasswords > 0) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                val at = f.selectionEnd
                f.inputType = InputType.TYPE_CLASS_TEXT or
                    if (shown) InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD else InputType.TYPE_TEXT_VARIATION_PASSWORD
                f.typeface = Typeface.DEFAULT
                f.setSelection(at.coerceIn(0, f.text.length))
                setImageResource(if (shown) R.drawable.ic_visibility_off else R.drawable.ic_visibility)
                contentDescription = if (shown) "Hide password" else "Show password"
            }
        }, FrameLayout.LayoutParams(px(48), px(48), Gravity.END or Gravity.CENTER_VERTICAL))
        return box
    }

    private fun watch(f: () -> Unit) = object : TextWatcher {
        override fun afterTextChanged(s: Editable?) { f() }
        override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
    }

    /** Two-way choice (SSL/TLS | STARTTLS). */
    private inner class Segmented(labels: List<String>, onPick: (Int) -> Unit) : LinearLayout(this@AccountSetupActivity) {
        private val views = labels.map { l ->
            text(l, 14f, cSub, true, 1).apply { gravity = Gravity.CENTER; setPadding(px(6), px(11), px(6), px(11)) }
        }
        var selected = 0
            set(v) {
                field = v
                views.forEachIndexed { i, t -> t.background = if (i == v) round(cFill, 10) else null; t.setTextColor(if (i == v) Color.WHITE else cSub) }
            }
        init {
            background = round(cBg, 12, cBorder); setPadding(px(3), px(3), px(3), px(3))
            views.forEachIndexed { i, t ->
                addView(t, LayoutParams(0, -2, 1f))
                t.setOnClickListener { if (selected != i) { selected = i; if (!filling) edited = true; onPick(i) } }
            }
            selected = 0
        }
    }

    /** Port box and security choice side by side; changing one keeps the other sensible. */
    private fun portRow(parent: LinearLayout, incoming: Boolean): Pair<EditText, Segmented> {
        val sslPort = if (incoming) 993 else 465; val tlsPort = if (incoming) 143 else 587
        val port = input(sslPort.toString(), InputType.TYPE_CLASS_NUMBER).apply { filters = arrayOf(InputFilter.LengthFilter(5)) }
        val seg = Segmented(listOf("SSL/TLS", "STARTTLS")) { i ->
            // The other kind's usual port, unless a different port was typed.
            val p = port.text.toString().toIntOrNull()
            if (i == 1 && (p == null || p == sslPort)) port.setText(tlsPort.toString())
            if (i == 0 && (p == null || p == tlsPort || p == 25)) port.setText(sslPort.toString())
        }
        // Typing a usual port picks its kind.
        port.addTextChangedListener(watch {
            when (port.text.toString().toIntOrNull()) {
                sslPort -> seg.selected = 0
                tlsPort, (if (incoming) -1 else 25) -> seg.selected = 1
            }
        })
        val row = LinearLayout(this)
        val left = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        left.addView(label("Port")); left.addView(port, lp())
        val right = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        right.addView(label("Security")); right.addView(seg, lp(h = -2))
        row.addView(left, lp(px(100), -2))
        row.addView(right, lp(0, -2, 1f, l = 12))
        parent.addView(row, lp(t = 12))
        return port to seg
    }

    private fun serverCard(): LinearLayout {
        val c = card().apply { visibility = View.GONE }
        val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(icon(R.drawable.ic_dns, cAccent, 22), LinearLayout.LayoutParams(px(22), px(22)).apply { rightMargin = px(12) })
        head.addView(text("Server settings", 17f, cText, true), lp(0, -2, 1f))
        autoLink = text("Automatic", 14.5f, cAccent, true).apply {
            setPadding(px(12), px(8), px(6), px(8)); background = ripple(); setOnClickListener { setManual(false) }
        }
        head.addView(autoLink, lp(-2, -2))
        c.addView(head)
        c.addView(text("Your provider's help pages list these (search for your provider's \"IMAP settings\"), or ask your email administrator.",
            13.5f, cSub).apply { setLineSpacing(0f, 1.15f) }, lp(t = 6))
        val uri = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        val name = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS

        c.addView(section("Incoming mail · IMAP"), lp(t = 20, b = 10))
        c.addView(label("Server"))
        imapHost = input("imap.example.com", uri); c.addView(imapHost, lp())
        portRow(c, true).let { (p, s) -> imapPort = p; imapSec = s }
        c.addView(label("Username"), lp(t = 12))
        imapUser = input("Your email address", name); c.addView(imapUser, lp())

        c.addView(View(this).apply { setBackgroundColor(cLine) }, lp(h = px(1), t = 22))
        c.addView(section("Outgoing mail · SMTP"), lp(t = 20, b = 10))
        c.addView(label("Server"))
        smtpHost = input("smtp.example.com", uri); c.addView(smtpHost, lp())
        portRow(c, false).let { (p, s) -> smtpPort = p; smtpSec = s }

        val sameRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(px(2), px(8), 0, px(8)); background = ripple() }
        sameRow.addView(text("Same username and password as incoming", 15f, cText), lp(0, -2, 1f))
        same = Switch(this).apply {
            isChecked = true
            val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
            thumbTintList = ColorStateList(states, intArrayOf(cFill, if (dark) 0xFFBDC1C6.toInt() else Color.WHITE))
            trackTintList = ColorStateList(states, intArrayOf((cFill and 0x00FFFFFF) or 0x80000000.toInt(), cBorder))
            setOnCheckedChangeListener { _, on -> smtpOwn.visibility = if (on) View.GONE else View.VISIBLE; if (!filling) edited = true }
        }
        sameRow.addView(same, lp(-2, -2, l = 12))
        sameRow.setOnClickListener { same.toggle() }
        c.addView(sameRow, lp(t = 14))
        smtpOwn = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        smtpOwn.addView(label("Username"), lp(t = 6))
        smtpUser = input("Your email address", name); smtpOwn.addView(smtpUser, lp())
        smtpOwn.addView(label("Password"), lp(t = 12))
        smtpPass = input(if (mode == ADD) "Leave empty to use the incoming one" else "Leave empty to keep it as it is",
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        smtpOwn.addView(passwordBox(smtpPass), lp())
        c.addView(smtpOwn)

        val note = LinearLayout(this).apply { background = round(cBlueSoft, 12); setPadding(px(12), px(12), px(14), px(12)) }
        note.addView(icon(R.drawable.ic_info, cAccent, 18), LinearLayout.LayoutParams(px(18), px(18)).apply { rightMargin = px(10); topMargin = px(1) })
        note.addView(text("Usual ports: incoming 993 (SSL/TLS) or 143 (STARTTLS), outgoing 465 (SSL/TLS) or 587 (STARTTLS). " +
            "Mail always connects encrypted and checks the server's certificate.", 13f, cSub).apply { setLineSpacing(0f, 1.15f) }, lp(0, -2, 1f))
        c.addView(note, lp(t = 20))

        for (f in listOf(imapHost, imapPort, imapUser, smtpHost, smtpPort, smtpUser)) f.addTextChangedListener(watch { if (!filling) edited = true })
        return c
    }

    /** Shows [s] in the server fields; [separate]: the outgoing server has its own password. */
    private fun fill(s: Server, separate: Boolean = false) {
        filling = true
        imapHost.setText(s.imapHost); imapPort.setText(s.imapPort.toString()); imapSec.selected = if (s.imapSsl) 0 else 1
        imapUser.setText(s.imapUser ?: "")
        smtpHost.setText(s.smtpHost); smtpPort.setText(s.smtpPort.toString()); smtpSec.selected = if (s.smtpSsl) 0 else 1
        smtpUser.setText(s.smtpUser ?: "")
        same.isChecked = !separate && s.smtpUser == s.imapUser
        smtpPass.setText("")
        filling = false
        found = s
        savedText.text = "${s.imapHost} · ${s.smtpHost}"
    }

    /** Server settings by hand ([on]), shown ([open]) or summed up in one line. */
    private fun setManual(on: Boolean, open: Boolean = on) {
        manual = on
        serverCard.visibility = if (open) View.VISIBLE else View.GONE
        savedRow.visibility = if (on && !open) View.VISIBLE else View.GONE
        manualLink.visibility = if (!open && adding) View.VISIBLE else View.GONE
        autoLink.visibility = if (adding) View.VISIBLE else View.GONE
        if (open) scroll.post { scroll.smoothScrollTo(0, (serverCard.top - px(12)).coerceAtLeast(0)) }
    }

    private fun showInfo(ic: Int, tone: Int, bg: Int, title: String, body: String) {
        infoIcon.setImageResource(ic); infoIcon.imageTintList = ColorStateList.valueOf(tone)
        infoBox.background = round(bg, 12)
        infoTitle.text = title; infoText.text = body
        infoBox.visibility = View.VISIBLE
    }
    private fun infoAction(label: String, f: () -> Unit) {
        infoLink.text = label; infoLink.visibility = View.VISIBLE; infoLink.setOnClickListener { f() }
    }

    /** Tips for the address typed: its provider and what password it needs, or why it can't be added. */
    private fun describe() {
        val e = email.text.toString().trim().lowercase()
        val d = Providers.domain(e)
        if ('@' !in e || !d.contains('.') || d.substringAfterLast('.').length < 2) { infoBox.visibility = View.GONE; return }
        val known = Providers.known(e)
        val no = Providers.unsupported(e)
        infoLink.visibility = View.GONE
        when {
            no != null -> showInfo(R.drawable.ic_warning, cRed, cRedSoft, "Can't be added", no)
            known?.gmail == true -> {
                showInfo(R.drawable.ic_info, cAccent, cBlueSoft, "Gmail",
                    "Continue with Google is the easiest and safest way in. Or use a 16-letter app password here (needs 2-Step Verification on).")
                infoAction("Continue with Google") { toGoogle() }
            }
            known != null -> {
                showInfo(R.drawable.ic_check_circle, cGreen, (cGreen and 0x00FFFFFF) or 0x1F000000, known.name,
                    known.hint ?: "Use an app password, made in your account's security settings. Your normal password won't work.")
                known.appPasswordUrl?.let { u -> infoAction("Get an app password") { open(u) } }
            }
            adding -> showInfo(R.drawable.ic_search, cAccent, cBlueSoft, d,
                "Mail finds the server settings for $d by itself. Use your email password, or an app password if your provider uses them.")
            else -> { infoBox.visibility = View.GONE; return }
        }
        passLabel.text = if (known?.appPassword == true) "App password" else "Password"
        // A new domain: start the server fields from its known (or likely) servers, unless you've typed your own.
        if (adding && d != filledFor && !edited) { filledFor = d; fill(known ?: Providers.guess(e)) }
    }

    private fun open(url: String) { runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }

    /** Back to the sign-in screen's Google button. */
    private fun toGoogle() {
        startActivity(Intent(this, LoginActivity::class.java).putExtra(LoginActivity.ADD, adding)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        finish()
    }

    private fun hideKeyboard() {
        getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(root.windowToken, 0)
    }

    private fun working(on: Boolean) {
        signIn.isEnabled = !on; signIn.alpha = if (on) 0.6f else 1f
        signIn.text = if (on) (if (mode == EDIT) "Checking…" else "Signing in…") else if (mode == EDIT) "Save" else "Sign in"
        progress.visibility = if (on) View.VISIBLE else View.GONE
        if (on) stepText.text = "Starting…"
        manualLink.isEnabled = !on; autoLink.isEnabled = !on
    }

    private fun problem(f: EditText, msg: String) {
        if (serverCard.visibility != View.VISIBLE && f !== email && f !== pass) setManual(true, open = true)
        f.requestFocus()
        showError(msg)
    }

    /** A server name from a box: "imaps://host/" and "host:port" are understood (the port goes to [port]). */
    private fun host(f: EditText, port: EditText): String? {
        var v = f.text.toString().trim().lowercase().substringAfter("://").substringBefore('/')
        Regex("^(.+):(\\d{1,5})$").find(v)?.let { m -> v = m.groupValues[1]; port.setText(m.groupValues[2]) }
        v = runCatching { java.net.IDN.toASCII(v) }.getOrDefault(v).lowercase()   // "почта.рф" → its DNS form
        if (v != f.text.toString()) f.setText(v)
        return v.takeIf { Setup.validHost(it) }
    }

    /** The server fields as settings, or null (after saying what's wrong). */
    private fun readManual(e: String): Server? {
        val ih = host(imapHost, imapPort) ?: run { problem(imapHost, "Enter the incoming server's name, like imap.example.com."); return null }
        val ip = imapPort.text.toString().toIntOrNull()?.takeIf { it in 1..65535 }
            ?: run { problem(imapPort, "Enter the incoming port: usually 993 for SSL/TLS, or 143 for STARTTLS."); return null }
        val sh = host(smtpHost, smtpPort) ?: run { problem(smtpHost, "Enter the outgoing server's name, like smtp.example.com."); return null }
        val sp = smtpPort.text.toString().toIntOrNull()?.takeIf { it in 1..65535 }
            ?: run { problem(smtpPort, "Enter the outgoing port: usually 465 for SSL/TLS, or 587 for STARTTLS."); return null }
        val iu = imapUser.text.toString().trim().ifEmpty { null }
        val su = if (same.isChecked) iu else smtpUser.text.toString().trim().ifEmpty { null }
        val d = Providers.domain(e)
        val base = Providers.known(e) ?: found?.takeIf { filledFor == d }
        return Server(base?.name ?: d, ih, ip, sh, sp, base?.appPasswordUrl, base?.appPassword ?: false, base?.hint,
            imapSsl = imapSec.selected == 0, smtpSsl = smtpSec.selected == 0,
            imapUser = iu?.takeIf { it != e }, smtpUser = su?.takeIf { it != e })
    }

    // ---- signing in ----

    private fun go() {
        if (!signIn.isEnabled) return
        hideKeyboard()
        describe()
        val e = email.text.toString().trim().lowercase()
        val known = Providers.known(e)
        val raw = pass.text.toString()
        // App passwords are shown in groups with spaces; a normal password is used exactly as typed.
        val bare = raw.replace(" ", "")
        var p = if (known?.appPassword == true || Regex("[a-zA-Z]{4}( [a-zA-Z]{4}){3}").matches(raw)) bare else raw
        if (mode == EDIT && raw.isEmpty()) p = Account.password(this) ?: ""
        if ('@' !in e || !Providers.domain(e).contains('.')) { problem(email, "Enter your full email address, like you@example.com."); return }
        if (p.isEmpty()) { problem(pass, "Enter your password."); return }
        Providers.unsupported(e)?.let { showError(it); return }
        // Gmail: only an app password here, so a normal Google password is never sent anywhere.
        if (known?.gmail == true && !Setup.googleAppPassword(p)) { pass.setText(""); googleNote(true); return }
        val app = applicationContext
        if (!manual) { start({ step, live -> Setup.auto(app, e, p, step, live) }) { handle(it, e, p, null) }; return }
        val s = readManual(e) ?: return
        val sp = if (same.isChecked) null else smtpPass.text.toString().ifEmpty { if (adding) null else Account.smtpPassword(this) }
        start({ step, live -> Setup.manual(app, s, e, p, sp, step, live) }) { handle(it, e, p, sp) }
    }

    /** Runs a sign-in check on its own thread (a slow server mustn't hold up anything else); Cancel drops it. */
    private fun start(work: ((String) -> Unit, () -> Boolean) -> Setup.Result, done: (Setup.Result) -> Unit) {
        val id = ++job
        working(true)
        Thread {
            val r = runCatching {
                work({ s -> main.post { if (id == job && !isDestroyed) stepText.text = s } }, { id == job && !isDestroyed })
            }
            main.post {
                if (id != job || isDestroyed) return@post
                working(false)
                r.onSuccess(done).onFailure { showError(Imap.explain(it, Providers.domain(email.text.toString()), google = false)) }
            }
        }.apply { isDaemon = true; name = "account-setup" }.start()
    }

    private fun handle(r: Setup.Result, e: String, p: String, sp: String?) {
        val d = Providers.domain(e)
        when (r) {
            is Setup.Result.Ok -> save(e, p, r.server, sp)
            is Setup.Result.SendFailed -> {
                val s = r.server
                fill(s, sp != null)
                popup(R.drawable.ic_warning, "Sending won't work yet",
                    "Reading mail works, but the outgoing server didn't: ${s.outgoing()}.\n\n" +
                        Setup.reason(r.error, s.smtpHost, s.smtpPort, s.smtpSsl, false, s.name) +
                        "\n\nCheck the outgoing server, or sign in anyway to read and clean up your mail, and fix sending later in Settings → Server settings.", cRed)
                    .secondary("Check settings") { setManual(true, open = true); smtpHost.requestFocus() }
                    .primary("Sign in anyway") { save(e, p, s, sp) }.show()
            }
            is Setup.Result.BadPassword -> {
                val s = r.server
                if (!manual) fill(s)
                val said = Setup.serverSaid(r.error)
                val msg = (if (s.appPassword) "${s.name} didn't accept the password. It needs an app password, made in your account's security settings, not your normal password."
                    else "${s.name} didn't accept the username or password. Check the password. If you use two-step sign-in, make an app password and use that instead. " +
                        "Also check that IMAP access is on in your email settings.") +
                    (said?.let { "\n\nThe server said: \"$it\"" } ?: "")
                pass.requestFocus()
                showError(msg, s.appPasswordUrl?.let { u -> "Get an app password" to { open(u) } })
            }
            is Setup.Result.NotFound -> {
                if (!edited) fill(r.guess)
                filledFor = d
                setManual(true, open = true)
                val why = r.error?.let { x -> r.where?.let { w -> Setup.reason(x, w.host, w.port, w.ssl, true, r.guess.name) } }
                showError("Couldn't find the settings for $d. " + (why?.let { "$it\n\n" } ?: "") +
                    "Enter the server settings below: your provider's help pages list them (search for \"$d IMAP settings\")." +
                    (r.mx?.let { "\n\nMail for $d is handled by $it, which may help you find them." } ?: ""))
            }
            is Setup.Result.Unsupported -> showError(r.why)
            is Setup.Result.Confirm -> popup(R.drawable.ic_dns, "Sign in with ${r.provider}?",
                "Mail for $d seems to be handled by ${r.provider}. Mail will sign in at ${r.host} with your password.\n\n" +
                    "Continue if ${r.provider} is your email provider. If you're not sure, set up the account with the server " +
                    "settings from your provider instead.")
                .secondary("Set up manually") { setManual(true, open = true) }
                .primary("Continue") {
                    start({ step, live -> Setup.signIn(r.plan, e, p, step, live, confirmed = true) }) { handle(it, e, p, sp) }
                }.show()
            Setup.Result.UseGoogle -> googleNote(false)
            is Setup.Result.Failed -> {
                val s = r.server
                showError("Couldn't connect to the incoming server. " + Setup.reason(r.error, s.imapHost, s.imapPort, s.imapSsl, true, s.name))
            }
            Setup.Result.Offline -> showError("No internet connection. Connect to Wi-Fi or mobile data and try again.")
            Setup.Result.Cancelled -> {}
        }
    }

    /** A Google address: Google sign-in is the way in; a password here must be an app password. */
    private fun googleNote(gmail: Boolean) {
        val d = Providers.domain(email.text.toString())
        popup(R.drawable.ic_info, if (gmail) "Use Google sign-in" else "This is a Google account",
            (if (gmail) "Gmail works best with Continue with Google. "
            else "Mail for $d is handled by Google (Google Workspace), so Continue with Google is the easiest way in. ") +
                "A password here must be a 16-letter app password (needs 2-Step Verification on). Your normal Google password won't work, so Mail doesn't send it.")
            .secondary("Close").primary("Continue with Google") { toGoogle() }.show()
    }

    private fun save(e: String, p: String, s: Server, sp: String?) {
        val app = applicationContext
        switchAccount(Accounts.idFor(this, e), after = { Account.save(app, e, p, s, sp?.takeIf { it != p }) },
            label = if (mode == EDIT) "Saving" else "Signing in")
    }
}
