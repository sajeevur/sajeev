package com.sajeev.mail

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.google.android.gms.auth.api.identity.AuthorizationResult

/**
 * Sign in with Google (account picker + Allow screen), or any other provider (Yahoo, iCloud, Zoho, your own domain…)
 * with an email address and (app) password over IMAP / SMTP.
 * Opened with [ADD] to add another account next to the ones already signed in.
 */
class LoginActivity : BaseActivity() {
    companion object {
        const val ADD = "add"
        private const val REQ_PICK = 43
    }
    private lateinit var googleBtn: TextView
    private val adding get() = intent.getBooleanExtra(ADD, false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Clean welcome screen: the app icon and name, one big Google button; the app password is tucked away.
        header.setBackgroundColor(cBg)
        @Suppress("DEPRECATION") run {
            window.statusBarColor = cBg
            if (!dark) window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        }
        // Adding an account, or signing in again: a back arrow to return to your mail.
        if (adding || Account.signedIn(this)) header.addView(headerIcon(R.drawable.ic_back) { finish() }.apply {
            imageTintList = android.content.res.ColorStateList.valueOf(cText); contentDescription = "Back"
        })
        val scroll = ScrollView(this).apply { isFillViewport = true }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(px(28), px(8), px(28), px(28))
        }
        scroll.addView(col)
        root.addView(scroll, lp(h = 0, weight = 1f))

        col.addView(View(this), lp(h = 0, weight = 1f))
        val logo = android.widget.FrameLayout(this).apply {
            background = round(Color.WHITE, 30); elevation = px(10).toFloat(); setPadding(px(16), px(16), px(16), px(16))
        }
        logo.addView(android.widget.ImageView(this).apply { setImageResource(R.drawable.ic_logo) },
            android.widget.FrameLayout.LayoutParams(-1, -1))
        col.addView(logo, lp(px(112), px(112)))
        col.addView(text("Mail", 32f, cText, true).apply { gravity = Gravity.CENTER }, lp(-2, -2, t = 24))
        col.addView(text(if (adding) "Add another email account" else "Sign in to your email", 16f, cSub).apply { gravity = Gravity.CENTER }, lp(-2, -2, t = 6))
        col.addView(View(this), lp(h = 0, weight = 1f))

        googleBtn = pill("Continue with Google", cFill, Color.WHITE) { startGoogle() }.apply { textSize = 16.5f }
        col.addView(googleBtn, lp(h = px(54), t = 24))
        col.addView(text("For Gmail and Google Workspace", 13f, cSub).apply { gravity = Gravity.CENTER }, lp(-2, -2, t = 6))

        // ---- Any other provider (or Gmail with an app password), hidden until asked for ----
        val toggle = text("Other email: Yahoo, iCloud, Zoho…", 15f, cAccent, true).apply {
            gravity = Gravity.CENTER; setPadding(px(16), px(14), px(16), px(14)); background = ripple()
        }
        col.addView(toggle, lp(-2, -2, t = 8))
        val pw = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = round(cCard, 20, cLine); setPadding(px(16), px(16), px(16), px(12))
            visibility = View.GONE
        }
        col.addView(pw, lp(t = 4))
        toggle.setOnClickListener {
            val show = pw.visibility != View.VISIBLE
            pw.visibility = if (show) View.VISIBLE else View.GONE
            if (show) scroll.post { scroll.smoothScrollTo(0, pw.bottom) }
        }

        fun field(hint: String, type: Int) = EditText(this).apply {
            // setSingleLine() first: called after inputType it drops the password masking.
            setSingleLine(); this.hint = hint; inputType = type; textSize = 16f; setTextColor(cText); setHintTextColor(cSub)
            background = round(cBg, 14, cLine); setPadding(px(16), px(14), px(16), px(14))
        }
        val email = field("Email address", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        val pass = field("App password", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        // What the address is: the provider found, what kind of password it needs, or why it can't be added.
        val info = text("", 14f, cSub).apply { setLineSpacing(0f, 1.15f); visibility = View.GONE }
        val getPass = text("Get an app password", 14.5f, cAccent, true).apply {
            setPadding(0, px(6), px(12), px(4)); visibility = View.GONE
        }
        // Server settings: shown by themselves for an unknown provider, or on request.
        val uri = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        val imapHost = field("Incoming (IMAP) server", uri)
        val smtpHost = field("Outgoing (SMTP) server", uri)
        val servers = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        servers.addView(text("Server settings (from your provider's help pages). Add :587 to the outgoing server if it uses port 587.",
            13f, cSub), lp(b = 8))
        servers.addView(imapHost, lp(b = 10))
        servers.addView(smtpHost, lp(b = 10))
        val editServers = text("Server settings", 14f, cAccent, true).apply { setPadding(0, px(6), px(12), px(4)); visibility = View.GONE }
        val signIn = pill("Sign in", cFill, Color.WHITE) {}

        pw.addView(email, lp(b = 8))
        pw.addView(info, lp(b = 2))
        pw.addView(getPass, lp(-2, -2, b = 6))
        pw.addView(servers)
        pw.addView(pass, lp(t = 4, b = 14))
        pw.addView(signIn, lp(h = px(50)))
        pw.addView(editServers, lp(-2, -2, t = 8).apply { gravity = Gravity.CENTER_HORIZONTAL })

        /** "host", plus ":port" when it isn't the usual one. */
        fun hp(host: String, port: Int, usual: Int) = host + if (port != usual) ":$port" else ""
        fun showServers(s: Server) { imapHost.setText(hp(s.imapHost, s.imapPort, 993)); smtpHost.setText(hp(s.smtpHost, s.smtpPort, 465)) }

        var shownDomain = ""
        /** Updates the help under the address (run once typing pauses, so nothing flickers while you type). */
        fun describe() {
            val e = email.text.toString().trim()
            val d = Providers.domain(e)
            val ok = '@' in e && '.' in d
            info.visibility = if (ok) View.VISIBLE else View.GONE
            getPass.visibility = View.GONE; editServers.visibility = View.GONE; signIn.isEnabled = true
            if (!ok) { servers.visibility = View.GONE; return }
            val known = Providers.known(e)
            val unsupported = Providers.unsupported(e)
            if (d != shownDomain) {   // a new domain: start from its known (or guessed) servers
                shownDomain = d
                showServers(known ?: Providers.guess(e))
                servers.visibility = if (known == null && unsupported == null) View.VISIBLE else View.GONE
            }
            when {
                unsupported != null -> {
                    info.setTextColor(cRed); servers.visibility = View.GONE; signIn.isEnabled = false
                    info.text = unsupported
                }
                known != null -> {
                    info.setTextColor(cSub)
                    info.text = when {
                        known.gmail -> "Gmail: \"Continue with Google\" above is easiest. Or use a 16-letter app password " +
                            "(needs 2-Step Verification on)."
                        known.hint != null -> known.hint
                        else -> "${known.name}: use an app password, made in your account's security settings. Your normal password won't work."
                    }
                    known.appPasswordUrl?.let { url ->
                        getPass.visibility = View.VISIBLE
                        getPass.setOnClickListener { runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }
                    }
                    if (servers.visibility != View.VISIBLE) editServers.visibility = View.VISIBLE
                }
                else -> {
                    info.setTextColor(cSub)
                    info.text = "Use your email password, or an app password if your provider has them. Check the servers below."
                    servers.visibility = View.VISIBLE
                }
            }
            pass.hint = if (known?.appPassword == true) "App password" else "Password"
        }
        val describeSoon = Runnable { describe() }
        fun describeNow() { email.removeCallbacks(describeSoon); describe() }
        email.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(x: android.text.Editable?) { email.removeCallbacks(describeSoon); email.postDelayed(describeSoon, 700) }
            override fun beforeTextChanged(x: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(x: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        email.setOnFocusChangeListener { _, has -> if (!has) describeNow() }
        editServers.setOnClickListener { servers.visibility = View.VISIBLE; editServers.visibility = View.GONE }
        // Signing in again: the address, and for a password account its own server settings, with the box open.
        if (!adding) Account.email(this)?.let { e ->
            email.setText(e); describeNow()
            if (!Account.google(this)) Account.server(this).let { s ->
                pw.visibility = View.VISIBLE
                showServers(s)
                val usual = Providers.known(e) ?: Providers.guess(e)
                if (hp(s.imapHost, s.imapPort, 0) != hp(usual.imapHost, usual.imapPort, 0) ||
                    hp(s.smtpHost, s.smtpPort, 0) != hp(usual.smtpHost, usual.smtpPort, 0)) {
                    servers.visibility = View.VISIBLE; editServers.visibility = View.GONE
                }
            }
        }

        /** "host" or "host:port" (a leading "imaps://" or similar is ignored); null if it doesn't look like a server. */
        fun hostPort(t: String, port: Int): Pair<String, Int>? {
            val v = t.trim().lowercase().substringAfter("://").removeSuffix("/")
            val h = v.substringBefore(':'); val pn = v.substringAfter(':', "").let { if (it.isEmpty()) port else it.toIntOrNull() }
            return if (pn != null && pn in 1..65535 && Regex("[a-z0-9.-]+\\.[a-z]{2,}").matches(h)) h to pn else null
        }

        signIn.setOnClickListener {
            describeNow()
            val e = email.text.toString().trim().lowercase()
            val known = Providers.known(e)
            // App passwords are shown in groups with spaces (or dashes for iCloud); a normal password is used as typed.
            val p = if (known?.appPassword == true) pass.text.toString().replace(" ", "") else pass.text.toString()
            fun err(s: String) { showError(s) }
            if ('@' !in e || '.' !in Providers.domain(e) || p.isEmpty()) { err("Enter your email address and password."); return@setOnClickListener }
            Providers.unsupported(e)?.let { err(it); return@setOnClickListener }
            // Gmail app passwords are exactly 16 letters. Anything else is probably the normal Google password:
            // refuse it here so it is never sent anywhere.
            if (known?.gmail == true && !Regex("[a-zA-Z]{16}").matches(p)) {
                pass.setText("")
                err("That isn't an app password. A Gmail app password is exactly 16 letters, like abcd efgh ijkl mnop. " +
                    "Don't use your normal Google password here.")
                return@setOnClickListener
            }
            val base = known ?: Providers.guess(e)
            val server = if (servers.visibility != View.VISIBLE) base else {
                val i = hostPort(imapHost.text.toString(), 993); val o = hostPort(smtpHost.text.toString(), 465)
                if (i == null || o == null) { err("Check the server names, like imap.example.com and smtp.example.com."); return@setOnClickListener }
                base.copy(imapHost = i.first, imapPort = i.second, smtpHost = o.first, smtpPort = o.second)
            }
            val app = applicationContext
            fun save() = switchAccount(Accounts.idFor(this, e), after = { Account.save(app, e, p, server) }, label = "Signing in")
            signIn.isEnabled = false; signIn.text = "Signing in…"
            // Not on the mail worker: a long refresh of the current account mustn't keep this waiting.
            bg({ Imap.test(e, p, server = server) }, { x ->
                signIn.isEnabled = true; signIn.text = "Sign in"
                if (x is Imap.OutgoingFailed) {
                    // Reading works; sending doesn't. Show the servers, and let mail be read and cleaned up anyway.
                    servers.visibility = View.VISIBLE; editServers.visibility = View.GONE
                    popup(R.drawable.ic_warning, "Sending won't work yet",
                        "Reading mail works, but the outgoing server ${server.smtpHost} (port ${server.smtpPort}) didn't: " +
                            Imap.explain(x.cause ?: x, server.name, google = false) +
                            "\n\nCheck the outgoing server and port (465 or 587), or sign in anyway to read and clean up your mail.", cRed)
                        .secondary("Check settings").primary("Sign in anyway") { save() }.show()
                    return@bg
                }
                val noHost = generateSequence(x) { it.cause }.any { it is java.net.UnknownHostException }
                err(if (noHost && servers.visibility == View.VISIBLE)
                    "Couldn't find the server ${server.imapHost}. Check the server settings (your provider's help pages list them) and your connection."
                else if (known == null && x is javax.mail.AuthenticationFailedException)
                    "${server.name} refused the sign-in. Check the password and the server settings, and that IMAP access is on in your email settings."
                else Imap.explain(x, server.name, google = false))
            }, reader) { save() }
        }
    }

    private fun googleBusy(on: Boolean) {
        googleBtn.isEnabled = !on; googleBtn.text = if (on) "Signing in…" else "Continue with Google"
    }
    private fun googleError(e: Throwable) {
        googleBusy(false)
        val sha = GoogleAuth.appSha1(this)
        showError(Imap.explain(e, "Gmail", google = true) + if (sha != GoogleAuth.EXPECTED_SHA1)
            "\n\nThis copy isn't signed with the registered Mail key, so Google refuses it. Install a build made after the signing secrets were added on GitHub." else "")
    }

    /** Android's own list of the Google accounts on this phone first, so you choose which one to add. */
    private fun startGoogle() {
        googleBusy(true)
        val pick = android.accounts.AccountManager.newChooseAccountIntent(null, null, arrayOf("com.google"), null, null, null, null)
        try { @Suppress("DEPRECATION") startActivityForResult(pick, REQ_PICK) } catch (e: Exception) { googleFor(null) }
    }

    private fun googleFor(email: String?) {
        googleBusy(true)
        bg({ GoogleAuth.token(this, email) }, { e ->
            if (e is GoogleAuth.NeedsConsent) askGoogle(e) else googleError(e)
        }, reader) { token -> finishGoogle(token) }
    }

    /** Back from Google's account picker / Allow screen. */
    override fun onGoogleAllowed(r: AuthorizationResult) {
        try { finishGoogle(GoogleAuth.fromResult(r)) } catch (e: Exception) { googleError(e) }
    }

    @Deprecated("Activity API") override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION") super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_PICK) {
            val name = data?.getStringExtra(android.accounts.AccountManager.KEY_ACCOUNT_NAME)
            if (resultCode == RESULT_OK && name != null) googleFor(name) else googleBusy(false)
            return
        }
        if (requestCode == REQ_GOOGLE && resultCode != RESULT_OK) {
            googleBusy(false)
            if (GoogleAuth.appSha1(this) != GoogleAuth.EXPECTED_SHA1) {
                showError("Google sign-in didn't finish. This copy isn't signed with the registered Mail key, so Google refuses it. Use an app password for now.")
                return
            }
            // Google often says why in the returned data: show its real reason and code.
            val why = data?.let {
                runCatching { com.google.android.gms.auth.api.identity.Identity.getAuthorizationClient(this).getAuthorizationResultFromIntent(it) }
                    .exceptionOrNull() as? com.google.android.gms.common.api.ApiException
            }
            if (why != null && why.statusCode != 16 && why.statusCode != 12501) { googleError(why); return }
            showError("Google sign-in didn't finish. If Google said \"Access blocked\", add your Gmail as a test user " +
                "in Google Cloud (Google Auth Platform → Audience → Test users), then try again. Or use an app password." +
                (why?.let { " (code ${it.statusCode})" } ?: ""))
        }
    }

    private fun finishGoogle(token: String) {
        googleBusy(true)
        bg({ val p = GoogleAuth.profile(token); Imap.test(p.first, token, oauth = true); p }, { googleError(it) }, reader) { (e, name) ->
            val app = applicationContext
            switchAccount(Accounts.idFor(this, e), after = { Account.saveGoogle(app, e, name) }, label = "Signing in")
        }
    }
}
