package com.sajeev.mail

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.google.android.gms.auth.api.identity.AuthorizationResult

/**
 * The welcome screen: sign in with Google (account picker + Allow screen), or open [AccountSetupActivity] for any
 * other provider (Yahoo, iCloud, Zoho, your own domain…), which signs in with a password over IMAP / SMTP.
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
        // Clean welcome screen: the app icon and name, a big Google button, and other accounts on their own screen.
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

        // ---- any other provider: its own screen ----
        val or = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        or.addView(View(this).apply { setBackgroundColor(cLine) }, lp(0, px(1), 1f))
        or.addView(text("or", 13.5f, cSub).apply { setPadding(px(14), 0, px(14), 0) }, lp(-2, -2))
        or.addView(View(this).apply { setBackgroundColor(cLine) }, lp(0, px(1), 1f))
        col.addView(or, lp(t = 22))
        val other = pill("Other email account", cCard, cAccent) {
            startActivity(Intent(this, AccountSetupActivity::class.java)
                .putExtra(AccountSetupActivity.MODE, AccountSetupActivity.ADD))
        }.apply { textSize = 16.5f; background = round(cCard, 23, cBorder, 1.5f) }
        col.addView(other, lp(h = px(54), t = 22))
        col.addView(text("Yahoo, iCloud, Zoho, AOL, your own domain…", 13f, cSub).apply { gravity = Gravity.CENTER }, lp(-2, -2, t = 6))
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
                showError("Google sign-in didn't finish. This copy isn't signed with the registered Mail key, so Google refuses it. Use Other email account with an app password for now.")
                return
            }
            // Google often says why in the returned data: show its real reason and code.
            val why = data?.let {
                runCatching { com.google.android.gms.auth.api.identity.Identity.getAuthorizationClient(this).getAuthorizationResultFromIntent(it) }
                    .exceptionOrNull() as? com.google.android.gms.common.api.ApiException
            }
            if (why != null && why.statusCode != 16 && why.statusCode != 12501) { googleError(why); return }
            showError("Google sign-in didn't finish. If Google said \"Access blocked\", add your Gmail as a test user " +
                "in Google Cloud (Google Auth Platform → Audience → Test users), then try again. Or use Other email account with an app password." +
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
