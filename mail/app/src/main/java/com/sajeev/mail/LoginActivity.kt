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
        g.addView(text("Sign in with Google", 18f, cText, true), lp(b = 4))
        g.addView(text("Pick your account on Google's page and tap Allow.", 14f, cSub), lp(b = 16))

        googleBtn = pill("Continue with Google", cAccent, Color.WHITE) { startGoogle() }
        g.addView(googleBtn, lp())
        g.addView(text("If Google says it hasn't verified the app, tap Advanced → Go to Mail.", 12.5f, cSub), lp(t = 12))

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

        pw.addView(text("16 letters from Google's App passwords page, not your normal password.", 13.5f, cSub), lp(b = 12))
        pw.addView(text("Gmail address", 13f, cSub, true), lp(b = 6))
        pw.addView(email, lp(b = 14))
        pw.addView(text("App password", 13f, cSub, true), lp(b = 6))
        pw.addView(pass, lp(b = 16))
        val signIn = pill("Sign in with app password", cBlueSoft, cAccent) {}
        pw.addView(signIn, lp(b = 10))
        pw.addView(pill("Open App passwords page", cBlueSoft, cAccent) {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://myaccount.google.com/apppasswords")))
        }, lp())
        signIn.setOnClickListener {
            val e = email.text.toString().trim().lowercase()
            val p = pass.text.toString().replace(" ", "")
            fun err(s: String) { showError(s) }
            if ('@' !in e || p.isEmpty()) { err("Enter your Gmail address and app password."); return@setOnClickListener }
            // App passwords are exactly 16 letters. Anything else is probably the normal Google password:
            // refuse it here so it is never sent anywhere.
            if (!Regex("[a-zA-Z]{16}").matches(p)) {
                pass.setText("")
                err("That isn't an app password. An app password is exactly 16 letters, like abcd efgh ijkl mnop. " +
                    "Don't use your normal Google password here.")
                return@setOnClickListener
            }
            signIn.isEnabled = false; signIn.text = "Signing in…"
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
        googleBtn.isEnabled = !on; googleBtn.text = if (on) "Signing in…" else "Continue with Google"
    }
    private fun googleError(e: Throwable) {
        googleBusy(false)
        val sha = GoogleAuth.appSha1(this)
        showError(Imap.explain(e) + if (sha != GoogleAuth.EXPECTED_SHA1)
            "\n\nThis copy isn't signed with the registered Mail key, so Google refuses it. Install a build made after the signing secrets were added on GitHub." else "")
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
        bg({ val p = GoogleAuth.profile(token); Imap.test(p.first, token, oauth = true); p }, { googleError(it) }) { (e, name) ->
            if (Account.email(this) != e) Mailbox.clearAll(this)
            Imap.disconnect()
            Account.saveGoogle(this, e, name)
            openMail()
        }
    }

    private fun openMail() {
        // Fresh start, so no screen from the previous sign-in is left underneath.
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        finish()
    }
}
