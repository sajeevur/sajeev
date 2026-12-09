package com.sajeev.mail

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView

/** Sign in with a Gmail address and a Google "app password" (IMAP). */
class LoginActivity : BaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        headerTitle("Mail", "Sign in to Gmail")

        val scroll = ScrollView(this)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(16), px(16), px(16), px(24)) }
        scroll.addView(col)
        root.addView(scroll, lp(h = 0, weight = 1f))

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = round(cCard, 16); setPadding(px(16), px(16), px(16), px(16))
        }
        col.addView(card)

        fun field(hint: String, type: Int) = EditText(this).apply {
            // setSingleLine() first: called after inputType it drops the password masking.
            setSingleLine(); this.hint = hint; inputType = type; textSize = 16f; setTextColor(cText); setHintTextColor(cSub)
            background = round(cBg, 10, cLine); setPadding(px(12), px(12), px(12), px(12))
        }
        val email = field("you@gmail.com", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        val pass = field("16-letter app password", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        Account.email(this)?.let { email.setText(it) }

        card.addView(text("Gmail address", 13f, cSub, true), lp(b = 6))
        card.addView(email, lp(b = 14))
        card.addView(text("App password", 13f, cSub, true), lp(b = 6))
        card.addView(pass, lp(b = 16))
        val status = text("", 14f, cRed).apply { visibility = android.view.View.GONE }
        card.addView(status, lp(b = 10))
        val signIn = pill("Sign in", cAccent, 0xFFFFFFFF.toInt()) {}
        card.addView(signIn, lp())
        signIn.setOnClickListener {
            val e = email.text.toString().trim().lowercase()
            val p = pass.text.toString().replace(" ", "")
            if ('@' !in e || p.isEmpty()) { status.text = "Enter your Gmail address and app password."; status.visibility = android.view.View.VISIBLE; return@setOnClickListener }
            // App passwords are exactly 16 letters. Anything else is probably the normal Google password:
            // refuse it here so it is never sent anywhere.
            if (!Regex("[a-zA-Z]{16}").matches(p)) {
                pass.setText("")
                status.text = "That isn't an app password. Don't use your normal Google password here: " +
                    "an app password is exactly 16 letters (like abcd efgh ijkl mnop). Tap \"Open App passwords\" below to make one."
                status.visibility = android.view.View.VISIBLE; return@setOnClickListener
            }
            signIn.isEnabled = false; signIn.text = "Signing in…"; status.visibility = android.view.View.GONE
            bg({ Imap.test(e, p) }, { err ->
                signIn.isEnabled = true; signIn.text = "Sign in"
                status.text = Imap.explain(err); status.visibility = android.view.View.VISIBLE
            }) {
                if (Account.email(this) != e) Mailbox.clearAll(this)
                Imap.disconnect()
                Account.save(this, e, p)
                startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
                finish()
            }
        }

        // ---- help ----
        val help = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = round(cBlueSoft, 16); setPadding(px(16), px(14), px(16), px(16))
        }
        col.addView(help, lp(t = 14))
        help.addView(text("How to get an app password", 15f, cText, true), lp(b = 8))
        help.addView(text(
            "Google doesn't let apps use your normal password. Make a separate app password instead:\n\n" +
            "1. Turn on 2-Step Verification for your Google account (if it isn't already).\n" +
            "2. Open the App passwords page (button below), name it \"Mail\" and tap Create.\n" +
            "3. Copy the 16 letters here.\n\n" +
            "Also make sure IMAP is on: Gmail → Settings → See all settings → Forwarding and POP/IMAP → Enable IMAP.\n\n" +
            "Your password stays on this phone (encrypted). The app talks only to Gmail's servers. " +
            "You can delete the app password any time to cut off access.", 14f, cSub), lp(b = 12))
        val row = LinearLayout(this).apply { gravity = Gravity.START }
        row.addView(pill("Open App passwords", cAccent, 0xFFFFFFFF.toInt()) {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://myaccount.google.com/apppasswords")))
        })
        help.addView(row)
    }
}
