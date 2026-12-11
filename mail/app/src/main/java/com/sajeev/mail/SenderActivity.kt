package com.sajeev.mail

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*

/** Every email from one sender (or domain), with actions for all of them or for single emails. */
class SenderActivity : BaseActivity() {
    private lateinit var folder: String
    private lateinit var key: String
    private var byDomain = false
    private var group: Group? = null
    private var mails = listOf<Mail>()

    private lateinit var title: TextView
    private lateinit var info: TextView
    private lateinit var actions: LinearLayout
    private val adapter = MailAdapter()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        folder = intent.getStringExtra("folder") ?: "inbox"
        key = intent.getStringExtra("key") ?: ""
        byDomain = intent.getBooleanExtra("byDomain", false)

        header.addView(headerIcon(R.drawable.ic_back) { finish() })
        title = headerTitle("", key).first
        // Lock: protect every email from this sender / domain from deleting.
        lockIcon = headerIcon(R.drawable.ic_lock_open) { group?.let { g -> lockGroup(key, g.label, byDomain) { load() } } }
        header.addView(lockIcon)
        // ⟳ shows the refreshing popup straight away.
        header.addView(headerIcon(R.drawable.ic_refresh) {
            loader.show("Refreshing", "Checking for new mail", delayMs = 0)
            refreshSender()
        })

        val top = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(cCard); setPadding(px(16), px(12), px(16), px(12))
        }
        info = text("", 13.5f, cSub)
        top.addView(info)
        root.addView(top)
        actions = LinearLayout(this)
        root.addView(View(this).apply { setBackgroundColor(cLine) }, lp(h = 1))
        root.addView(actions)
        root.addView(View(this).apply { setBackgroundColor(cLine) }, lp(h = 1))

        val list = ListView(this).apply {
            divider = ColorDrawable(cLine); dividerHeight = 1; setBackgroundColor(cCard)
            this.adapter = this@SenderActivity.adapter
            setOnItemClickListener { _, _, pos, _ ->
                startActivity(Intent(this@SenderActivity, ReadActivity::class.java)
                    .putExtra("folder", folder).putExtra("uid", mails[pos].uid))
            }
            setOnItemLongClickListener { _, _, pos, _ -> mailMenu(mails[pos]); true }
        }
        // Pull down: check for new mail, and load this sender's older emails that the scan didn't cover.
        swipe = androidx.swiperefreshlayout.widget.SwipeRefreshLayout(this).apply {
            addView(list)
            setColorSchemeColors(cAccent); setProgressBackgroundColorSchemeColor(cCard)
            setOnRefreshListener {
                isRefreshing = false   // the loading popup shows instead of the small spinner
                loader.show("Refreshing", "Checking for new mail", delayMs = 0); refreshSender()
            }
        }
        val area = FrameLayout(this)
        area.addView(swipe)
        loader = Loader(this, area)
        root.addView(area, lp(h = 0, weight = 1f))
        // Fetch this sender's emails by itself only on the first visit, or if that was over 10 minutes ago.
        // Silently, once you stop touching the screen for a few seconds; the list updates when you're idle.
        if (Mailbox.scanLimit(this) > 0 && Mailbox.refreshMs(this) > 0 &&
            System.currentTimeMillis() - Mailbox.senderFetched(this, folder, key) > maxOf(Mailbox.refreshMs(this), Mailbox.STALE_MS)) {
            whenIdle(IDLE_MS) { refreshSender(quiet = true) }
        }
    }

    private lateinit var swipe: androidx.swiperefreshlayout.widget.SwipeRefreshLayout
    private lateinit var loader: Loader
    private lateinit var lockIcon: ImageView
    private var refreshing = false

    private var quietRun = false

    private fun refreshSender(quiet: Boolean = false) {
        if (refreshing) { if (!quiet) quietRun = false; return }
        refreshing = true; quietRun = quiet
        bg({
            val r = Imap.sync(this, folder) { }
            r.added to Imap.fetchSender(this, folder, key, byDomain)
        }, { e ->
            refreshing = false; swipe.isRefreshing = false; loader.hide()
            if (quietRun) return@bg
            if (e is GoogleAuth.NeedsConsent) askGoogle(e) { refreshSender() } else showError(Imap.explain(e))
        }) { (newMail, older) ->
            refreshing = false; swipe.isRefreshing = false; loader.hide()
            Mailbox.setSenderFetched(this, folder, key)
            if (quietRun) { whenIdle { load() }; return@bg }
            load()
            val bits = listOfNotNull(
                if (newMail > 0) plural(newMail, "new email") else null,
                if (older > 0) "${plural(older, "older email")} from them loaded" else null,
            )
            if (bits.isNotEmpty()) toast(bits.joinToString(" · "))
        }
    }

    override fun onResume() { super.onResume(); load() }
    override fun onStop() { super.onStop(); if (::loader.isInitialized) loader.pause() }
    override fun onStart() { super.onStart(); if (::loader.isInitialized) loader.resume() }

    private fun load() {
        val all = Mailbox.cache(this, folder).mails.values.filter { Mailbox.groupKey(it, byDomain) == key }
        val g = Mailbox.groups(all, byDomain).firstOrNull()
        if (g == null) { finish(); return }
        group = g; mails = g.mails
        title.text = g.label
        // No summary text; only say so when this sender is blocked or locked.
        val blocked = Mailbox.isBlocked(Mailbox.blocked(this), mails[0].addr)
        lockedSenders = Mailbox.lockedSenders(this)
        val senderLocked = Mailbox.groupLocked(lockedSenders, key)
        lockIcon.setImageResource(if (senderLocked) R.drawable.ic_lock else R.drawable.ic_lock_open)
        lockIcon.imageTintList = android.content.res.ColorStateList.valueOf(if (senderLocked) cLock else Color.WHITE)
        lockIcon.contentDescription = if (senderLocked) "Unlock sender" else "Lock sender"
        info.text = listOfNotNull(if (senderLocked) "🔒 Locked" else null, if (blocked) "⛔ Blocked" else null).joinToString("   ")
        (info.parent as View).visibility = if (blocked || senderLocked) View.VISIBLE else View.GONE
        actions.removeAllViews()
        val gs = listOf(g)
        val after = { load() }
        val acts = mutableListOf<Act>()
        if (!senderLocked) acts += Act(R.drawable.ic_delete, "Delete all", cRed) { deleteGroups(folder, gs, byDomain, after) }
        if (folder == "inbox") acts += Act(R.drawable.ic_archive, "Archive", cAccent) { archiveGroups(gs, byDomain, after) }
        if (folder == "spam") acts += Act(R.drawable.ic_inbox, "Not spam", cAccent) { notSpamGroups(gs, after) }
        if (folder != "sent" && mails.any { it.unsub.isNotEmpty() }) acts += Act(R.drawable.ic_unsub, "Unsub", cAccent) { unsubscribeGroups(folder, gs, byDomain, after) }
        if (!senderLocked && folder != "sent") acts += Act(R.drawable.ic_block, "Block", cRed) { blockGroups(folder, gs, byDomain, after) }
        if (g.unread > 0) acts += Act(R.drawable.ic_done, "Read", cAccent) { readGroups(folder, gs, after) }
        val addrs = mails.map { it.addr }.distinct()
        if (addrs.size == 1) acts += Act(R.drawable.ic_mail, "Email", cAccent) { ComposeActivity.open(this, to = addrs[0]) }
        actions.addView(actionRow(acts), lp())
        lockedIds = Mailbox.locked(this)
        adapter.notifyDataSetChanged()
    }
    private var lockedIds = emptySet<String>()
    private var lockedSenders = emptySet<String>()

    private fun mailMenu(m: Mail) {
        val p = popup(R.drawable.ic_mail, m.subject.ifBlank { "(no subject)" }, fmtDate(m.date))
        val bySender = Mailbox.isSenderLocked(lockedSenders, m.addr)
        val locked = Mailbox.isLocked(this, m.msgId)
        // Locked: deleting or unlocking needs fingerprint / screen lock.
        fun forceDelete() = confirm("Delete this locked email?", "It goes to Trash.", "Delete") {
            authenticate("Delete a locked email") {
                busy("Deleting…", { Imap.delete(this, folder, listOf(m.uid), force = true) }) {
                    Mailbox.setLocked(this, m.msgId, false); toast("Moved to Trash"); load()
                }
            }
        }
        if (locked) p.item("Unlock", R.drawable.ic_lock_open, sub = "Allow deleting it again") {
            authenticate("Unlock this email") { Mailbox.setLocked(this, m.msgId, false); toast("Unlocked"); load() }
        }
        if (bySender || locked) p.item("Delete", R.drawable.ic_delete, color = cRed, sub = "Locked · asks to confirm it's you") { forceDelete() }
        else p.item("Delete", R.drawable.ic_delete, color = cRed) {
            busy("Deleting…", { Imap.delete(this, folder, listOf(m.uid)) }) { kept -> if (kept > 0) forceDelete() else { toast("Moved to Trash"); load() } }
        }
        if (!bySender && !locked && m.msgId.isNotBlank()) p.item("Lock", R.drawable.ic_lock, sub = "Protect it from being deleted") {
            Mailbox.setLocked(this, m.msgId, true); toast("Locked. This email won't be deleted."); load()
        }
        if (folder == "inbox") p.item("Archive", R.drawable.ic_archive) { busy("Archiving…", { Imap.archive(this, listOf(m.uid)) }) { toast("Archived"); load() } }
        p.item(if (m.seen) "Mark unread" else "Mark read", R.drawable.ic_done) {
            busy("Updating…", { Imap.markRead(this, folder, listOf(m.uid), !m.seen) }) { toast(if (m.seen) "Marked as unread" else "Marked as read"); load() }
        }
        p.secondary("Close").show()
    }

    private inner class MailAdapter : BaseAdapter() {
        override fun getCount() = mails.size
        override fun getItem(p: Int) = mails[p]
        override fun getItemId(p: Int) = mails[p].uid

        override fun getView(p: Int, convert: View?, parent: ViewGroup?): View {
            val row = (convert as? LinearLayout) ?: LinearLayout(this@SenderActivity).apply {
                gravity = Gravity.CENTER_VERTICAL; setPadding(px(16), px(12), px(16), px(12))
                addView(View(this@SenderActivity).apply { background = GradientDrawable().apply { shape = GradientDrawable.OVAL } },
                    LinearLayout.LayoutParams(px(8), px(8)).apply { rightMargin = px(12) })
                val col = LinearLayout(this@SenderActivity).apply { orientation = LinearLayout.VERTICAL }
                col.addView(text("", 15f, cText, lines = 2)); col.addView(text("", 12.5f, cSub, lines = 1))
                addView(col, lp(0, -2, 1f))
                addView(text("", 12f, cSub), lp(-2, -2, l = 8))
                addView(icon(R.drawable.ic_lock, cAccent, 16), LinearLayout.LayoutParams(px(16), px(16)).apply { leftMargin = px(6) })
            }
            val m = mails[p]
            val dot = row.getChildAt(0); val col = row.getChildAt(1) as LinearLayout
            (dot.background as GradientDrawable).setColor(if (m.seen) Color.TRANSPARENT else cAccent)
            (col.getChildAt(0) as TextView).apply {
                text = m.subject.ifBlank { "(no subject)" }; typeface = if (m.seen) Typeface.DEFAULT else Typeface.DEFAULT_BOLD
            }
            (col.getChildAt(1) as TextView).text = if (m.name.isNotBlank()) "${m.name} · ${m.addr}" else m.addr
            (row.getChildAt(2) as TextView).text = fmtDate(m.date)
            row.getChildAt(3).visibility = if (m.msgId in lockedIds || Mailbox.isSenderLocked(lockedSenders, m.addr)) View.VISIBLE else View.GONE
            return row
        }
    }
}
