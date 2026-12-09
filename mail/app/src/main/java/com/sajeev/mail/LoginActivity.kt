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

/** Sign in with Google (account picker + Allow screen), or, as a fallback, a Gmail address and app password. */
class LoginActivity : BaseActivity() {
    private lateinit var googleBtn: TextView
    private lateinit var googleStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        headerTitle("Mail", "Sign in to Gmail")

        val scroll = ScrollView(this)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(16), px(16), px(16), px(24)) }
        scroll.addView(col)
        root.addView(scroll, lp(h = 0, weight = 1f))

        fun card(bg: Int = cCard) = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = round(bg, 16); setPadding(px(16), px(16), px(16), px(16))
        }

        // ---- Sign in with Google ----
        val g = card()
        col.addView(g)
        g.addView(text("Sign in with your Google account", 16f, cText, true), lp(b = 6))
        g.addView(text("Google shows its own sign-in screen: pick your account and tap Allow. " +
            "Your password is never typed into this app.", 14f, cSub), lp(b = 14))
        googleStatus = text("", 14f, cRed).apply { visibility = View.GONE }
        g.addView(googleStatus, lp(b = 10))
        googleBtn = pill("G   Sign in with Google", cAccent, Color.WHITE) { startGoogle() }
        g.addView(googleBtn, lp())
        g.addView(text("If Google says \"Google hasn't verified this app\", tap Advanced → Go to Mail. " +
            "That's normal: Mail is your own private app, not a published one.", 12.5f, cSub), lp(t = 12))
        val sha = GoogleAuth.appSha1(this)
        g.addView(text(if (sha == GoogleAuth.EXPECTED_SHA1) "✓ This copy is signed with the registered Mail key."
            else "⚠ This copy isn't signed with the registered Mail key, so Google will refuse it. " +
                "Install a build made after the MAIL_SIGNING secrets were added on GitHub.\nThis copy's SHA-1: $sha",
            12f, if (sha == GoogleAuth.EXPECTED_SHA1) cGreen else cRed), lp(t = 10))

        // ---- App password (fallback, hidden until asked for) ----
        val toggle = text("Use an app password instead ▾", 14f, cAccent, true).apply {
            gravity = Gravity.CENTER; setPadding(px(8), px(18), px(8), px(10))
        }
        col.addView(toggle)
        val pw = card()
        pw.visibility = View.GONE
        col.addView(pw)
        toggle.setOnClickListener {
            val show = pw.visibility != View.VISIBLE
            pw.visibility = if (show) View.VISIBLE else View.GONE
            toggle.text = if (show) "Use an app password instead ▴" else "Use an app password instead ▾"
        }

        fun field(hint: String, type: Int) = EditText(this).apply {
            // setSingleLine() first: called after inputType it drops the password masking.
            setSingleLine(); this.hint = hint; inputType = type; textSize = 16f; setTextColor(cText); setHintTextColor(cSub)
            background = round(cBg, 10, cLine); setPadding(px(12), px(12), px(12), px(12))
        }
        val email = field("you@gmail.com", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        val pass = field("16-letter app password", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        Account.email(this)?.let { email.setText(it) }

        pw.addView(text("Not your normal Google password: an app password is 16 letters made at the App passwords page " +
            "(needs 2-Step Verification).", 13.5f, cSub), lp(b = 12))
        pw.addView(text("Gmail address", 13f, cSub, true), lp(b = 6))
        pw.addView(email, lp(b = 14))
        pw.addView(text("App password", 13f, cSub, true), lp(b = 6))
        pw.addView(pass, lp(b = 16))
        val status = text("", 14f, cRed).apply { visibility = View.GONE }
        pw.addView(status, lp(b = 10))
        val signIn = pill("Sign in with app password", cBlueSoft, cAccent) {}
        pw.addView(signIn, lp(b = 10))
        pw.addView(pill("Open App passwords page", cBlueSoft, cAccent) {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://myaccount.google.com/apppasswords")))
        }, lp())
        signIn.setOnClickListener {
            val e = email.text.toString().trim().lowercase()
            val p = pass.text.toString().replace(" ", "")
            fun err(s: String) { status.text = s; status.visibility = View.VISIBLE }
            if ('@' !in e || p.isEmpty()) { err("Enter your Gmail address and app password."); return@setOnClickListener }
            // App passwords are exactly 16 letters. Anything else is probably the normal Google password:
            // refuse it here so it is never sent anywhere.
            if (!Regex("[a-zA-Z]{16}").matches(p)) {
                pass.setText("")
                err("That isn't an app password. Don't use your normal Google password here: an app password is " +
                    "exactly 16 letters (like abcd efgh ijkl mnop). Or simply use Sign in with Google above.")
                return@setOnClickListener
            }
            signIn.isEnabled = false; signIn.text = "Signing in…"; status.visibility = View.GONE
            bg({ Imap.test(e, p) }, { x ->
                signIn.isEnabled = true; signIn.text = "Sign in with app password"; err(Imap.explain(x))
            }) {
                if (Account.email(this) != e) Mailbox.clearAll(this)
                Imap.disconnect()
                Account.save(this, e, p)
                openMail()
            }
        }
    }

    private fun googleBusy(on: Boolean) {
        googleBtn.isEnabled = !on; googleBtn.text = if (on) "Signing in…" else "G   Sign in with Google"
        if (on) googleStatus.visibility = View.GONE
    }
    private fun googleError(e: Throwable) {
        googleBusy(false); googleStatus.text = Imap.explain(e); googleStatus.visibility = View.VISIBLE
    }

    private fun startGoogle() {
        googleBusy(true)
        bg({ GoogleAuth.token(this) }, { e ->
            if (e is GoogleAuth.NeedsConsent) askGoogle(e) else googleError(e)
        }) { token -> finishGoogle(token) }
    }

    /** Back from Google's account picker / Allow screen. */
    override fun onGoogleAllowed(r: AuthorizationResult) {
        try { finishGoogle(GoogleAuth.fromResult(r)) } catch (e: Exception) { googleError(e) }
    }

    @Deprecated("Activity API") override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION") super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_GOOGLE && resultCode != RESULT_OK) {
            googleBusy(false)
            googleStatus.text = "Google sign-in didn't finish. If you didn't cancel it, Google doesn't recognise this app yet: " +
                "check the warning below and the Google Cloud setup (package com.sajeev.mail, SHA-1 ${GoogleAuth.EXPECTED_SHA1})."
            googleStatus.visibility = View.VISIBLE
        }
    }

    private fun finishGoogle(token: String) {
        googleBusy(true)
        bg({ val e = GoogleAuth.email(token); Imap.test(e, token, oauth = true); e }, { googleError(it) }) { e ->
            if (Account.email(this) != e) Mailbox.clearAll(this)
            Imap.disconnect()
            Account.saveGoogle(this, e)
            openMail()
        }
    }

    private fun openMail() {
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
        finish()
    }
}
