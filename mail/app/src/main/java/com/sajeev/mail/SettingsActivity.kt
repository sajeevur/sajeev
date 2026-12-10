package com.sajeev.mail

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView

/**
 * Settings, on a screen of its own: grouped sections, each row showing its current value. Choices open as
 * popups; the screen redraws after each change, and the list picks the changes up when you go back.
 */
class SettingsActivity : BaseActivity() {
    private lateinit var body: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        header.addView(headerIcon(R.drawable.ic_back) { finish() })
        headerTitle("Settings", Account.email(this))
        body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(14), px(4), px(14), px(28)) }
        root.addView(ScrollView(this).apply { addView(body); isFillViewport = true }, lp(h = 0, weight = 1f))
    }

    override fun onResume() {
        super.onResume()
        if (!Account.signedIn(this)) { finish(); return }
        build()
    }

    /** Draws every section with the current values. */
    private fun build() {
        body.removeAllViews()

        section("Checking for mail")
        card {
            row(R.drawable.ic_refresh, "Check for new mail", Mailbox.refreshLabel(Mailbox.refreshMins(this@SettingsActivity)).let {
                if (Mailbox.refreshMins(this@SettingsActivity) == 0) "$it · tap ⟳ or pull the list down" else "$it while Mail is open"
            }) { pickRefresh() }
            row(R.drawable.ic_mail, "Check in the background", Mailbox.backgroundMins(this@SettingsActivity).let { m ->
                when {
                    m == 0 -> "Off · no new mail notifications"
                    !SyncJob.allowed(this@SettingsActivity) -> "${Mailbox.backgroundLabel(m)} · notifications are off in Android"
                    else -> "${Mailbox.backgroundLabel(m)} · notifies you of new mail"
                }
            }) { pickBackground() }
            row(R.drawable.ic_list, "Emails to scan per folder", Mailbox.scanLimit(this@SettingsActivity).let { if (it == 0) "All emails" else "Newest ${n(it)}" }) { pickScan() }
        }

        section("Reading")
        card {
            row(R.drawable.ic_image, "Load images automatically", Mailbox.IMAGE_MODES[Mailbox.imageMode(this@SettingsActivity)].first) { pickImages() }
            row(R.drawable.ic_swap, "Button side", Hand.mode(this@SettingsActivity).let { m ->
                if (m == 0) "Automatic · ${Hand.learnedText(this@SettingsActivity)}" else Hand.MODES[m].first }) { pickHand() }
        }

        section("Writing")
        card {
            row(R.drawable.ic_edit, "Your name", Account.name(this@SettingsActivity).ifBlank { "Not set" }) { editName() }
            row(R.drawable.ic_text_size, "Signature", Account.signature(this@SettingsActivity).lines().firstOrNull()?.ifBlank { null } ?: "None") { editSignature() }
        }

        section("Privacy")
        card {
            val c = this@SettingsActivity
            row(R.drawable.ic_block, "Blocked senders", Mailbox.blocked(c).let { if (it.isEmpty()) "None" else plural(it.size, "sender") }) { blockedList() }
            row(R.drawable.ic_lock, "Locked emails", Mailbox.locked(c).let { if (it.isEmpty()) "None" else plural(it.size, "email") }) { lockedEmails() }
            row(R.drawable.ic_lock, "Locked senders", Mailbox.lockedSenders(c).let { if (it.isEmpty()) "None" else plural(it.size, "sender") }) { lockedList() }
        }

        section("Account")
        card {
            val c = this@SettingsActivity
            // A password account's servers (port, SSL/TLS or STARTTLS, usernames) can be changed here.
            if (!Account.google(c) && !Account.gmail(c)) Account.server(c).let { s ->
                row(R.drawable.ic_dns, "Server settings", "${s.imapHost} · ${s.smtpHost}") {
                    startActivity(Intent(c, AccountSetupActivity::class.java).putExtra(AccountSetupActivity.MODE, AccountSetupActivity.EDIT))
                }
            }
            row(R.drawable.ic_person_add, "Accounts", Accounts.emails(c).size.let { if (it <= 1) "Add another email account" else "$it accounts" }) { accountsPopup() }
            row(R.drawable.ic_logout, "Sign out", Account.email(c), cRed) { signOut() }
        }

        section("About")
        card { row(R.drawable.ic_info, "Mail", "Version ${version()}") { about() } }
    }

    // ---- layout ----

    private fun section(title: String) {
        body.addView(text(title, 13.5f, cAccent, true).apply { setPadding(px(6), 0, 0, 0) }, lp(t = 20, b = 8))
    }

    private fun card(fill: LinearLayout.() -> Unit) {
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = round(if (dark) 0xFF15171B.toInt() else cCard, 16, cLine)
            setPadding(0, px(4), 0, px(4)); clipToOutline = true
        }
        c.fill()
        body.addView(c, lp())
    }

    private fun LinearLayout.row(res: Int, title: String, sub: String?, color: Int = cText, onClick: () -> Unit) {
        if (childCount > 0) addView(View(context).apply { setBackgroundColor(cLine) }, lp(h = 1, l = 58))
        val r = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(px(18), px(14), px(16), px(14))
            background = ripple(); isClickable = true; setOnClickListener { onClick() }
        }
        r.addView(icon(res, if (color == cText) cSub else color, 22), LinearLayout.LayoutParams(px(22), px(22)).apply { rightMargin = px(18) })
        val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        col.addView(text(title, 16f, color))
        if (!sub.isNullOrEmpty()) col.addView(text(sub, 13.5f, cSub, lines = 2), lp(t = 2))
        r.addView(col, lp(0, -2, 1f))
        addView(r, lp())
    }

    // ---- choices ----

    private fun pickRefresh() {
        val cur = Mailbox.refreshMins(this)
        val p = popup(R.drawable.ic_refresh, "Check for new mail",
            "How often Mail looks for new emails while it's open. It waits until you stop scrolling, so the list never jumps. ⟳ and pulling the list down always check at once.")
        for (m in Mailbox.REFRESH_OPTIONS) p.item(Mailbox.refreshLabel(m), sub = when (m) {
            0 -> "Only when you tap ⟳ or pull the list down"
            5 -> "Newest mail soonest; uses more battery and data"
            10 -> "Recommended"
            60 -> "Least battery and data"
            else -> null
        }, checked = m == cur) { Mailbox.setRefreshMins(this, m); build() }
        p.secondary("Cancel").show()
    }

    private fun pickBackground() {
        val cur = Mailbox.backgroundMins(this)
        val p = popup(R.drawable.ic_mail, "Check in the background",
            "While Mail is closed, it checks your Inbox and shows a notification for new emails. Android may run it a little later than set, to save battery.")
        for (m in Mailbox.BACKGROUND_OPTIONS) p.item(Mailbox.backgroundLabel(m), sub = when (m) {
            0 -> "No checks or notifications while Mail is closed"
            15 -> "Quickest notifications; uses the most battery"
            30 -> "Recommended"
            120 -> "Least battery"
            else -> null
        }, checked = m == cur) {
            Mailbox.setBackgroundMins(this, m); SyncJob.schedule(this); build()
            if (m > 0) askNotifications(once = false)
        }
        p.secondary("Cancel").show()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        build()
    }

    private fun pickScan() {
        val lim = Mailbox.scanLimit(this)
        val opts = intArrayOf(2000, 10000, 50000, 0)
        val labels = listOf("Newest 2,000" to "Fastest", "Newest 10,000" to "Recommended",
            "Newest 50,000" to "Slower first load", "All emails" to "Slow the first time")
        val p = popup(R.drawable.ic_list, "Emails to scan per folder", "More emails means a slower first load. Later refreshes stay quick.")
        opts.forEachIndexed { i, o -> p.item(labels[i].first, sub = labels[i].second, checked = o == lim) { Mailbox.setScanLimit(this, o); build() } }
        p.secondary("Cancel").show()
    }

    private fun pickImages() {
        val cur = Mailbox.imageMode(this)
        val p = popup(R.drawable.ic_image, "Load images automatically")
        Mailbox.IMAGE_MODES.forEachIndexed { i, (label, sub) -> p.item(label, sub = sub, checked = i == cur) { Mailbox.setImageMode(this, i); build() } }
        p.secondary("Cancel").show()
    }

    private fun pickHand() {
        val cur = Hand.mode(this)
        val p = popup(R.drawable.ic_swap, "Button side", "Every screen has its buttons in the same order. The main ones (Reply, Read…) sit on your hand's side; Delete is furthest from your thumb.")
        Hand.MODES.forEachIndexed { i, (label, sub) ->
            p.item(label, sub = if (i == 0) "$sub · ${Hand.learnedText(this)}" else sub, checked = i == cur) { Hand.setMode(this, i); build() }
        }
        p.secondary("Cancel").show()
    }

    private fun field(value: String, hint: String, multi: Boolean) = EditText(this).apply {
        setText(value); this.hint = hint; textSize = 16f; setTextColor(cText); setHintTextColor(cSub)
        background = round(cBg, 12, cLine); setPadding(px(14), px(12), px(14), px(12))
        if (multi) { inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or
            android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES; minLines = 3; maxLines = 8; gravity = Gravity.TOP }
        else { setSingleLine(); inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS }
        setSelection(text.length)
    }

    private fun editName() {
        val f = field(Account.name(this), "Your name", false)
        popup(R.drawable.ic_edit, "Your name", "Shown to people you email.").view(f)
            .secondary("Cancel").primary("Save") { Account.setName(this, f.text.toString()); toast("Saved"); build() }.show()
        f.requestFocus()
    }

    private fun editSignature() {
        val f = field(Account.signature(this), "Best regards,\nYour name", true)
        popup(R.drawable.ic_text_size, "Signature", "Added below new emails, replies and forwards.").view(f)
            .secondary("Cancel").primary("Save") { Account.setSignature(this, f.text.toString()); toast("Saved"); build() }.show()
        f.requestFocus()
    }

    /** Every locked email this phone knows about; tap one to open it (after fingerprint / screen lock). */
    private fun lockedEmails() {
        val ids = Mailbox.locked(this)
        if (ids.isEmpty()) { toast("No locked emails. Open an email and use ⋮ → Lock."); return }
        val found = LinkedHashMap<String, Pair<String, Mail>>()
        for (f in Mailbox.folders(this).map { it.first }) for (m in Mailbox.cache(this, f).mails.values)
            if (m.msgId in ids && m.msgId !in found) found[m.msgId] = f to m
        val p = popup(R.drawable.ic_lock, "Locked emails")
        for ((f, m) in found.values.sortedByDescending { it.second.date }) {
            p.item(m.subject.ifBlank { "(no subject)" }, R.drawable.ic_lock, sub = "${m.name.ifBlank { m.addr }} · ${fmtDate(m.date)}") {
                authenticate("Open a locked email") {
                    startActivity(Intent(this, ReadActivity::class.java).putExtra("folder", f).putExtra("uid", m.uid))
                }
            }
        }
        val missing = ids.size - found.size
        if (missing > 0) p.view(text("${plural(missing, "more locked email")} not in the emails loaded on this phone.", 13.5f, cSub)
            .apply { gravity = Gravity.CENTER; setPadding(px(8), px(8), px(8), 0) })
        p.secondary("Close").show()
    }

    private fun lockedList() {
        val b = Mailbox.lockedSenders(this).sorted()
        if (b.isEmpty()) { toast("No locked senders. Open a sender and tap the lock at the top."); return }
        val p = popup(R.drawable.ic_lock, "Locked senders", "Tap one to unlock it.")
        for (k in b) p.item(if ('@' in k) k else "Everyone at $k", R.drawable.ic_lock) {
            confirm("Unlock $k?", "Their emails can be deleted again.", "Unlock") {
                authenticate("Unlock $k") { Mailbox.setSenderLocked(this, k, false); toast("Unlocked $k"); build() }
            }
        }
        p.secondary("Close").show()
    }

    private fun blockedList() {
        val b = Mailbox.blocked(this).sorted()
        if (b.isEmpty()) { toast("No blocked senders. Select a sender and tap Block."); return }
        val p = popup(R.drawable.ic_block, "Blocked senders", "Tap one to unblock it.", cRed)
        for (k in b) p.item(if ('@' in k) k else "Everyone at $k", R.drawable.ic_block) {
            confirm("Unblock $k?", "New emails from them will stay in your Inbox again.", "Unblock") {
                Mailbox.unblock(this, k); toast("Unblocked $k"); build()
            }
        }
        p.secondary("Close").show()
    }

    private fun signOut() {
        val addr = Account.email(this) ?: ""
        val others = Accounts.emails(this).size > 1
        confirm("Sign out of $addr?", "Removes this account's sign-in, cached emails and its blocked and locked lists from this phone." +
            if (others) " Your other accounts stay." else "", "Sign out") {
            val app = applicationContext; val id = Accounts.active(this)
            // Afterwards: the next account if there is one, else the sign-in screen.
            switchAccount(null, before = {
                Account.clear(app); Mailbox.clearAll(app)
                Accounts.remove(app, id)?.let { Accounts.use(app, it) }
            })
        }
    }

    private fun version(): String = runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull() ?: "?"

    private fun about() {
        popup(R.drawable.ic_mail, "Mail", "Version ${version()}\n\nDeveloper: Sajeev Kumar\nsajeevur@gmail.com")
            .primary("Close").show()
    }
}

/** Every account on this phone: tap one to switch to it, or add another. */
fun BaseActivity.accountsPopup() {
    val me = Accounts.active(this)
    val list = Accounts.emails(this)
    val p = popup(R.drawable.ic_mail, "Accounts", if (list.size <= 1) "Add another email account and switch between them here." else "Tap one to switch to it.")
    for ((id, addr) in list) p.item(addr, R.drawable.ic_mail, sub = if (id == me) "Using now" else null, checked = id == me) {
        if (id != me) switchAccount(id)
    }
    p.item("Add another account", R.drawable.ic_person_add, color = cAccent) {
        startActivity(Intent(this, LoginActivity::class.java).putExtra(LoginActivity.ADD, true))
    }
    p.secondary("Close").show()
}
