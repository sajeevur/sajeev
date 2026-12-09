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
 * Sign in with Google (account picker + Allow screen), or, as a fallback, a Gmail address and app password.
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
        col.addView(text(if (adding) "Add another Gmail account" else "Sign in with your Gmail account", 16f, cSub).apply { gravity = Gravity.CENTER }, lp(-2, -2, t = 6))
        col.addView(View(this), lp(h = 0, weight = 1f))

        googleBtn = pill("Continue with Google", cFill, Color.WHITE) { startGoogle() }.apply { textSize = 16.5f }
        col.addView(googleBtn, lp(h = px(54), t = 24))

        // ---- App password (fallback, hidden until asked for) ----
        val toggle = text("Use an app password", 15f, cAccent, true).apply {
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
        val email = field("Gmail address", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        val pass = field("16-letter app password", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        if (!adding) Account.email(this)?.let { email.setText(it) }

        pw.addView(email, lp(b = 10))
        pw.addView(pass, lp(b = 14))
        val signIn = pill("Sign in", cFill, Color.WHITE) {}
        pw.addView(signIn, lp(h = px(50)))
        pw.addView(text("Get an app password", 14.5f, cAccent, true).apply {
            gravity = Gravity.CENTER; setPadding(px(12), px(14), px(12), px(6))
            setOnClickListener { runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://myaccount.google.com/apppasswords"))) } }
        }, lp(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL })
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
                signIn.isEnabled = true; signIn.text = "Sign in"; err(Imap.explain(x))
            }) {
                val app = applicationContext
                switchAccount(Accounts.idFor(this, e), after = { Account.save(app, e, p) }, label = "Signing in")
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
        }) { token -> finishGoogle(token) }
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
        bg({ val p = GoogleAuth.profile(token); Imap.test(p.first, token, oauth = true); p }, { googleError(it) }) { (e, name) ->
            val app = applicationContext
            switchAccount(Accounts.idFor(this, e), after = { Account.saveGoogle(app, e, name) }, label = "Signing in")
        }
    }
}
