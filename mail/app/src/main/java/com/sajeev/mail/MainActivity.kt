package com.sajeev.mail

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*

/** All emails grouped by sender (or by domain), biggest piles first, with bulk delete / archive / unsubscribe / block. */
class MainActivity : BaseActivity() {
    private var folder = "inbox"
    private var byDomain = false
    private var sort = 0
    private var query = ""
    private val selected = LinkedHashSet<String>()
    private var shown = listOf<Group>()
    private var syncing = false
    private var scrolling = false
    private var syncMsg: String? = null
    private lateinit var loader: Loader
    /** Last refresh error for the current folder, shown in full until the next successful refresh. */
    private var syncError: String? = null

    private lateinit var subTitle: TextView
    private lateinit var list: ListView
    private lateinit var empty: LinearLayout
    private lateinit var emptyIcon: ImageView
    private lateinit var emptyCircle: View
    private lateinit var emptyTitle: TextView
    private lateinit var emptySub: TextView
    private lateinit var swipe: androidx.swiperefreshlayout.widget.SwipeRefreshLayout
    private lateinit var tabs: LinearLayout
    private lateinit var chips: LinearLayout
    private lateinit var selBar: LinearLayout
    private lateinit var selText: TextView
    private lateinit var selActions: LinearLayout
    private lateinit var fab: View
    private val adapter = GroupAdapter()

    private val sorts = listOf("Most emails", "Newest", "Unread", "A–Z")
    private val NEWEST = 1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!Account.signedIn(this)) {
            // A password account whose saved password can't be read anymore: straight to entering it again.
            val again = Account.email(this) != null && !Account.google(this)
            startActivity(if (again) Intent(this, AccountSetupActivity::class.java).putExtra(AccountSetupActivity.MODE, AccountSetupActivity.AGAIN)
                else Intent(this, LoginActivity::class.java))
            finish(); return
        }
        byDomain = Mailbox.byDomain(this); sort = NEWEST   // newest emails on top, always

        headerLogo()
        subTitle = headerTitle("Mail", Account.email(this)).second
        // ⟳ always shows the refreshing popup straight away (even if a refresh is already running).
        header.addView(headerIcon(R.drawable.ic_refresh) {
            if (syncing) { quietRun = false; loader.show("Refreshing", "Checking for new mail", delayMs = 0) } else sync(force = true, now = true)
        })
        header.addView(headerIcon(R.drawable.ic_settings) { startActivity(Intent(this, SettingsActivity::class.java)) })
        // The account you're in; tap to switch to another or add one.
        header.addView(avatar(Account.email(this) ?: "?", 32).apply {
            contentDescription = "Accounts"; setOnClickListener { accounts() }
        }, LinearLayout.LayoutParams(px(32), px(32)).apply { leftMargin = px(6); rightMargin = px(8) })

        // ---- folder tabs ----
        tabs = LinearLayout(this).apply { setBackgroundColor(cCard); setPadding(px(8), px(6), px(8), px(6)) }
        root.addView(tabs)

        // ---- search ----
        val search = EditText(this).apply {
            hint = "Search senders, addresses, subjects"; setSingleLine(); textSize = 15f
            setTextColor(cText); setHintTextColor(cSub); background = round(cCard, 22, cLine)
            setPadding(px(14), px(10), px(16), px(10))
            setCompoundDrawablesRelativeWithIntrinsicBounds(getDrawable(R.drawable.ic_search)!!.mutate().apply { setTint(cSub) }, null, null, null)
            compoundDrawablePadding = px(10)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) { query = s.toString().trim().lowercase(); refresh() }
            })
        }
        root.addView(search, lp(l = 12, t = 10, r = 12))

        // ---- sort / grouping chips ----
        chips = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(px(12), px(8), px(12), px(4)) }
        root.addView(chips)


        // ---- list ----
        val frame = FrameLayout(this)
        list = ListView(this).apply {
            divider = ColorDrawable(cLine); dividerHeight = 1; setBackgroundColor(cCard)
            this.adapter = this@MainActivity.adapter
            setOnItemClickListener { _, _, pos, _ ->
                val g = shown[pos]
                if (selected.isNotEmpty()) toggle(g.key)
                else {
                    val open = { startActivity(Intent(this@MainActivity, SenderActivity::class.java)
                        .putExtra("folder", folder).putExtra("key", g.key).putExtra("byDomain", byDomain)) }
                    // A locked sender opens only after fingerprint / screen lock.
                    if (hasLocks(g)) authenticate("Open ${g.label}") { open() } else open()
                }
            }
            setOnItemLongClickListener { _, _, pos, _ -> toggle(shown[pos].key); true }
            setOnScrollListener(object : AbsListView.OnScrollListener {
                override fun onScrollStateChanged(v: AbsListView?, state: Int) { scrolling = state != AbsListView.OnScrollListener.SCROLL_STATE_IDLE }
                override fun onScroll(v: AbsListView?, a: Int, b: Int, c: Int) {}
            })
        }
        // Empty state: icon in a soft circle, a clear title and one short line.
        empty = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(px(32), px(32), px(32), px(80))
        }
        val circle = FrameLayout(this)
        emptyCircle = View(this)
        circle.addView(emptyCircle, FrameLayout.LayoutParams(-1, -1))
        emptyIcon = icon(R.drawable.ic_inbox, cAccent, 44)
        circle.addView(emptyIcon, FrameLayout.LayoutParams(px(44), px(44), Gravity.CENTER))
        empty.addView(circle, LinearLayout.LayoutParams(px(96), px(96)))
        emptyTitle = text("", 21f, cText, true).apply { gravity = Gravity.CENTER }
        empty.addView(emptyTitle, lp(-2, -2, t = 18))
        emptySub = text("", 15.5f, cSub).apply { gravity = Gravity.CENTER }
        empty.addView(emptySub, lp(-2, -2, t = 6))
        frame.addView(list); frame.addView(empty, FrameLayout.LayoutParams(-1, -1))
        list.emptyView = empty
        empty.setOnClickListener { syncError?.let { showSyncError(it) } }
        // Pull down to refresh.
        swipe = androidx.swiperefreshlayout.widget.SwipeRefreshLayout(this).apply {
            addView(frame)
            setColorSchemeColors(cAccent)
            setProgressBackgroundColorSchemeColor(cCard)
            setOnChildScrollUpCallback { _, _ -> list.canScrollVertically(-1) }
            // Pull down works like ⟳: the loading popup, not the small spinner.
            setOnRefreshListener {
                isRefreshing = false
                if (syncing) { quietRun = false; loader.show("Refreshing", "Checking for new mail", delayMs = 0) } else sync(force = true, now = true)
            }
        }
        // Compose button floating over the list.
        listArea = FrameLayout(this)
        listArea.addView(swipe)
        fab = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; background = round(cFill, 28); elevation = px(6).toFloat()
            setPadding(px(18), px(14), px(22), px(14)); isClickable = true
            foreground = ripple()
            addView(icon(R.drawable.ic_edit, Color.WHITE, 22))
            addView(text("Compose", 15f, Color.WHITE, true), lp(-2, -2, l = 10))
            setOnClickListener { ComposeActivity.open(this@MainActivity) }
        }
        listArea.addView(fab, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.END).apply {
            setMargins(px(16), px(16), px(16), px(20))
        })
        loader = Loader(this, listArea)
        root.addView(listArea, lp(h = 0, weight = 1f))

        // ---- selection bar ----
        selBar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(cCard); visibility = View.GONE
            elevation = px(8).toFloat(); setPadding(px(12), px(10), px(12), px(10))
        }
        val selTop = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        selText = text("", 14f, cText, true)
        selTop.addView(selText, lp(0, -2, 1f))
        selTop.addView(text("Select all", 14f, cAccent, true).apply {
            setPadding(px(10), px(6), px(10), px(6)); setOnClickListener { shown.forEach { selected += it.key }; refresh() }
        })
        selTop.addView(icon(R.drawable.ic_close, cSub).apply {
            layoutParams = LinearLayout.LayoutParams(px(40), px(40)); setPadding(px(8), px(8), px(8), px(8))
            background = ripple(true); setOnClickListener { selected.clear(); refresh() }
        })
        selBar.addView(selTop)
        selActions = LinearLayout(this)
        selBar.addView(selActions, lp(t = 4))
        root.addView(selBar)

        buildTabs(); buildChips(); refresh()
        Thread { Mailbox.trimAttachments(this) }.start()
        // Opening the app: a folder never loaded loads now; otherwise a silent refresh once you're idle.
        autoSync()
    }

    private var firstResume = true
    private var scanSeen = -1

    override fun onResume() {
        super.onResume()
        if (!::list.isInitialized) return
        // Background check: running as set, its notification cleared, and (once) Android's permission asked for.
        SyncJob.clear(this); SyncJob.schedule(this); askNotifications(once = true)
        placeFab()
        refresh()
        // "Emails to scan" changed in Settings: load the folder again with the new limit.
        Mailbox.scanLimit(this).let { if (scanSeen != -1 && it != scanSeen && !syncing) sync(force = true); scanSeen = it }
        // A folder fetched in the background (e.g. Sent after sending): show it straight away.
        Mailbox.onUpdated = { f -> if (f == folder && !isDestroyed) { if (syncing) Unit else whenIdle { refresh(keepPlace = true) } } }
        // Coming back to the app: fetch only if the last fetch was over 10 minutes ago.
        firstResume = false
        main.removeCallbacks(autoTick); main.postDelayed(autoTick, 15_000)
    }

    /** Back first clears a selection. */
    @Deprecated("Activity API") override fun onBackPressed() {
        if (::list.isInitialized && selected.isNotEmpty()) { selected.clear(); refresh(); return }
        @Suppress("DEPRECATION") super.onBackPressed()
    }

    // ---- top controls ----

    private fun buildTabs() {
        tabs.removeAllViews()
        for ((k, label) in Mailbox.folders(this)) {
            val on = k == folder
            tabs.addView(text(label, 14f, if (on) cAccent else cSub, true).apply {
                gravity = Gravity.CENTER; setPadding(px(8), px(8), px(8), px(8))
                background = if (on) round(cBlueSoft, 18) else null
                setOnClickListener { openFolder(k) }
            }, lp(0, -2, 1f, l = 2, r = 2))
        }
    }

    private fun openFolder(k: String) {
        if (folder == k) return
        folder = k; selected.clear(); syncError = null; sort = NEWEST; buildTabs(); buildChips(); refresh()
        autoSync()
    }

    // ---- swipe left / right on the list to move between tabs ----
    // The list follows your finger as soon as the movement is mostly sideways; let go past a quarter of the
    // screen (or with a quick flick) and the next tab slides in, otherwise it springs back. Mostly-up/down
    // movement is left to the list (scrolling, pull to refresh).
    private lateinit var listArea: FrameLayout
    private var tracking = false
    private var dragging = false
    private var downX = 0f
    private var downY = 0f
    private var velocity: android.view.VelocityTracker? = null
    private val slop by lazy { android.view.ViewConfiguration.get(this).scaledTouchSlop }

    private fun neighbour(dx: Float): String? {
        val keys = Mailbox.folders(this).map { it.first }
        return keys.getOrNull(keys.indexOf(folder) + if (dx < 0) 1 else -1)
    }

    /** Passes a cancel to the list (it stops treating the touch as a tap / scroll). */
    private fun cancelChildren(ev: android.view.MotionEvent) {
        val c = android.view.MotionEvent.obtain(ev); c.action = android.view.MotionEvent.ACTION_CANCEL
        super.dispatchTouchEvent(c); c.recycle()
    }

    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean {
        touched()   // a long sideways drag doesn't pass through BaseActivity, but is still using the screen
        if (!::listArea.isInitialized) return super.dispatchTouchEvent(ev)
        when (ev.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> {
                val r = android.graphics.Rect(); listArea.getGlobalVisibleRect(r)
                tracking = selected.isEmpty() && r.contains(ev.rawX.toInt(), ev.rawY.toInt())
                dragging = false; downX = ev.rawX; downY = ev.rawY
                listArea.animate().cancel()
                velocity?.recycle(); velocity = if (tracking) android.view.VelocityTracker.obtain() else null
            }
            android.view.MotionEvent.ACTION_POINTER_DOWN -> if (!dragging) tracking = false
        }
        if (!tracking) return super.dispatchTouchEvent(ev)
        velocity?.addMovement(ev)
        val dx = ev.rawX - downX; val dy = ev.rawY - downY
        when (ev.actionMasked) {
            android.view.MotionEvent.ACTION_MOVE -> {
                if (!dragging) {
                    if (Math.abs(dy) > slop * 1.5f && Math.abs(dy) > Math.abs(dx)) { tracking = false; return super.dispatchTouchEvent(ev) }
                    if (Math.abs(dx) > slop && Math.abs(dx) > Math.abs(dy) * 1.2f) { dragging = true; cancelChildren(ev) }
                    else return super.dispatchTouchEvent(ev)
                }
                // Follows the finger; at the first / last tab it only gives a little (there's nothing further).
                listArea.translationX = if (neighbour(dx) == null) dx * 0.25f else dx
                listArea.alpha = 1f - (Math.abs(listArea.translationX) / listArea.width.coerceAtLeast(1)) * 0.5f
                cancelChildren(ev)
                return true
            }
            android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                tracking = false
                if (!dragging) return super.dispatchTouchEvent(ev)
                dragging = false
                velocity?.computeCurrentVelocity(1000); val vx = velocity?.xVelocity ?: 0f
                velocity?.recycle(); velocity = null
                cancelChildren(ev)
                val w = listArea.width.toFloat()
                val next = neighbour(dx)
                val flick = Math.abs(vx) > px(600) && Math.signum(vx) == Math.signum(dx)
                if (ev.actionMasked == android.view.MotionEvent.ACTION_UP && next != null && (Math.abs(dx) > w * 0.25f || flick)) {
                    val dir = if (dx < 0) -1f else 1f
                    listArea.animate().translationX(dir * w).alpha(0.3f).setDuration(140).withEndAction {
                        openFolder(next)
                        listArea.translationX = -dir * w * 0.35f
                        listArea.animate().translationX(0f).alpha(1f).setDuration(180).start()
                    }.start()
                } else listArea.animate().translationX(0f).alpha(1f).setDuration(180).start()
                return true
            }
        }
        if (dragging) { cancelChildren(ev); return true }
        return super.dispatchTouchEvent(ev)
    }

    private fun chip(label: String, on: Boolean, onClick: () -> Unit) = text(label, 13.5f, if (on) Color.WHITE else cText, on).apply {
        background = if (on) round(cFill, 16) else round(cCard, 16, cLine)
        setPadding(px(12), px(6), px(12), px(6)); setOnClickListener { onClick() }
    }

    private fun buildChips() {
        chips.removeAllViews()
        // Segmented "By sender | By domain".
        val seg = LinearLayout(this).apply { background = round(cCard, 18, cLine); setPadding(px(3), px(3), px(3), px(3)) }
        for ((label, domain) in listOf((if (folder == "sent") "By person" else "By sender") to false, "By domain" to true)) {
            val on = byDomain == domain
            seg.addView(text(label, 13.5f, if (on) Color.WHITE else cText, on).apply {
                background = if (on) round(cFill, 15) else null
                setPadding(px(14), px(6), px(14), px(6)); setOnClickListener { setMode(domain) }
            })
        }
        chips.addView(seg)
        chips.addView(View(this), lp(0, 1, 1f))
        // One "Sort" button instead of four chips.
        chips.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; background = round(cCard, 18, cLine); setPadding(px(10), px(6), px(12), px(6))
            foreground = ripple()
            addView(icon(R.drawable.ic_sort, cSub, 18))
            addView(text(sorts[sort], 13.5f, cText), lp(-2, -2, l = 6))
            setOnClickListener {
                val p = popup(R.drawable.ic_sort, "Sort by")
                sorts.forEachIndexed { i, label ->
                    p.item(label, checked = i == sort) { sort = i; buildChips(); refresh() }   // only until you switch tab or reopen
                }
                p.show()
            }
        })
    }

    private fun setMode(domain: Boolean) {
        if (byDomain == domain) return
        byDomain = domain; Mailbox.setByDomain(this, domain); selected.clear(); buildChips(); refresh()
    }

    // ---- data ----

    /** Grouping is only redone when the emails or the grouping change (not on every key typed in Search). */
    private var groupedFrom: Any? = null
    private var groupedBy = ""
    private var grouped = listOf<Group>()
    private var lockedSenders = emptySet<String>()
    private var lockedIds = emptySet<String>()

    /** The sender / domain is locked, or has a locked email (or, by domain, a locked sender) in it. */
    private fun hasLocks(g: Group) = Mailbox.groupLocked(lockedSenders, g.key) ||
        (lockedSenders.isNotEmpty() || lockedIds.isNotEmpty()) && g.mails.any { it.msgId in lockedIds || Mailbox.isSenderLocked(lockedSenders, it.addr) }

    /** [keepPlace]: after a silent refresh, keep the sender you were looking at in the same spot. */
    private fun refresh(keepPlace: Boolean = false) {
        val anchorPos = list.firstVisiblePosition
        val anchorKey = if (keepPlace) shown.getOrNull(anchorPos)?.key else null
        val anchorTop = list.getChildAt(0)?.top ?: 0
        val cache = Mailbox.cache(this, folder)
        val mailsNow = cache.mails
        if (mailsNow !== groupedFrom || groupedBy != "$folder|$byDomain") {
            grouped = Mailbox.groups(mailsNow.values, byDomain); groupedFrom = mailsNow; groupedBy = "$folder|$byDomain"
        }
        var groups = grouped
        lockedSenders = Mailbox.lockedSenders(this); lockedIds = Mailbox.locked(this)
        if (query.isNotEmpty()) groups = groups.filter { g ->
            g.key.contains(query) || g.label.lowercase().contains(query) || g.sub.lowercase().contains(query) ||
                g.mails.any { it.subject.lowercase().contains(query) || it.name.lowercase().contains(query) }
        }
        shown = when (sort) {
            1 -> groups.sortedByDescending { it.latest.date }
            2 -> groups.sortedWith(compareByDescending<Group> { it.unread }.thenByDescending { it.count })
            3 -> groups.sortedBy { it.label.lowercase() }
            else -> groups.sortedWith(compareByDescending<Group> { it.count }.thenByDescending { it.latest.date })
        }
        val keys = groups.map { it.key }.toHashSet()
        selected.retainAll(keys)
        adapter.notifyDataSetChanged()
        if (anchorKey != null) shown.indexOfFirst { it.key == anchorKey }.takeIf { it >= 0 }?.let { list.setSelectionFromTop(it, anchorTop) }

        val mails = cache.mails.size
        val (ic, tone, t, sub) = when {
            syncError != null && mails == 0 -> Empty(R.drawable.ic_warning, cRed, "Couldn't load emails", "Pull down to try again")
            query.isNotEmpty() -> Empty(R.drawable.ic_search, cAccent, "No matches", "Nothing found for “$query”")
            cache.updated == 0L -> Empty(R.drawable.ic_inbox, cAccent, "No emails yet", "Pull down or tap ⟳ to load")
            folder == "sent" -> Empty(R.drawable.ic_send, cAccent, "No sent emails", "Emails you send show up here")
            folder == "spam" -> Empty(R.drawable.ic_check_circle, cGreen, "No spam", "Your Spam folder is empty")
            folder == "inbox" -> Empty(R.drawable.ic_check_circle, cGreen, "Inbox is clear", "You're all caught up")
            else -> Empty(R.drawable.ic_check_circle, cGreen, "No emails", "Nothing here right now")
        }
        // While the loading popup shows on an empty list, keep the empty state out of the way.
        val hideEmpty = syncing && mails == 0
        for (i in 0 until empty.childCount) empty.getChildAt(i).visibility = if (hideEmpty) View.INVISIBLE else View.VISIBLE
        emptyIcon.setImageResource(ic); emptyIcon.imageTintList = android.content.res.ColorStateList.valueOf(tone)
        emptyCircle.background = round((tone and 0x00FFFFFF) or 0x1F000000, 48)
        emptyTitle.text = t; emptySub.text = sub

        // selection bar
        if (selected.isEmpty()) { selBar.visibility = View.GONE; fab.visibility = View.VISIBLE; return }
        selBar.visibility = View.VISIBLE; fab.visibility = View.GONE
        val sel = selectedGroups()
        selText.text = "${plural(sel.size, if (byDomain) "domain" else if (folder == "sent") "person" else "sender")} · ${plural(sel.sumOf { it.count }, "email")}"
        selActions.removeAllViews()
        val done = { selected.clear(); refresh() }
        val acts = mutableListOf(Act(R.drawable.ic_delete, "Delete", cRed) { deleteGroups(folder, sel, byDomain, done) })
        if (folder == "inbox") acts += Act(R.drawable.ic_archive, "Archive", cAccent) { archiveGroups(sel, byDomain, done) }
        if (folder == "spam") acts += Act(R.drawable.ic_inbox, "Not spam", cAccent) { notSpamGroups(sel, done) }
        // Unsubscribe / Block / Read are about mail you received, so not in Sent.
        if (folder != "sent") {
            acts += Act(R.drawable.ic_unsub, "Unsub", cAccent) { unsubscribeGroups(folder, sel, byDomain, done) }
            acts += Act(R.drawable.ic_block, "Block", cRed) { blockGroups(folder, sel, byDomain, done) }
            acts += Act(R.drawable.ic_done, "Read", cAccent) { readGroups(folder, sel, done) }
        }
        if (folder == "sent" && sel.size == 1 && '@' in sel[0].key) acts += Act(R.drawable.ic_mail, "Email", cAccent) { ComposeActivity.open(this, to = sel[0].key) }
        selActions.addView(actionRow(acts).apply { setPadding(0, 0, 0, 0) }, lp())
    }

    /** Compose sits on the side of the hand you use (right unless you use your left). */
    private fun placeFab() {
        (fab.layoutParams as FrameLayout.LayoutParams).gravity =
            Gravity.BOTTOM or if (Hand.side(this) == Hand.LEFT) Gravity.START else Gravity.END
        fab.requestLayout()
    }

    private fun selectedGroups() = shown.filter { it.key in selected }

    private fun toggle(key: String) { if (!selected.remove(key)) selected += key; refresh() }

    /**
     * Automatic refresh: only when this folder was last fetched longer ago than the interval chosen in Settings (10 minutes unless changed; never for \"Manual only\"), and
     * only while you're not using the screen (no touch or scroll for a few seconds). It runs silently in the
     * background, and the list is updated once you're idle again, keeping your place. A folder that was never
     * loaded loads at once (there is nothing to show yet). Pull-down and ⟳ always fetch, with the popup.
     */
    private fun autoSync() {
        if (syncing || isFinishing || isDestroyed) return
        val cache = Mailbox.cache(this, folder)
        if (cache.updated == 0L && cache.mails.isEmpty()) { sync(); return }
        val every = Mailbox.refreshMs(this)
        if (every == 0L) return   // "Manual only": just ⟳ and pull-down
        if (System.currentTimeMillis() - cache.updated <= every) return
        if (idleFor() < IDLE_MS || scrolling) return
        sync(quiet = true)
    }

    /** Checks every 15 seconds while the screen is open whether a silent refresh is due. */
    private val autoTick = object : Runnable {
        override fun run() { autoSync(); main.postDelayed(this, 15_000) }
    }

    override fun onPause() { super.onPause(); main.removeCallbacks(autoTick); Mailbox.onUpdated = null }
    override fun onStop() { super.onStop(); if (::loader.isInitialized) loader.pause() }
    override fun onStart() { super.onStart(); if (::loader.isInitialized) loader.resume() }

    /** A failed refresh, as a modal. Hidden-folder problems get a button to Gmail's label settings. */
    private fun showSyncError(err: String) {
        showError(err, if ("Show in IMAP" in err) "Open Gmail settings" to {
            // authuser: the right account's settings when the browser is signed in to several.
            val who = android.net.Uri.encode(Account.email(this) ?: "")
            runCatching { startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://mail.google.com/mail/?authuser=$who#settings/labels"))) }
            Unit
        } else null)
    }

    /** The running refresh is a silent background one (no popup, no messages). ⟳ / pull-down make it visible. */
    private var quietRun = false

    private fun sync(force: Boolean = false, now: Boolean = false, quiet: Boolean = false) {
        if (syncing) return
        syncing = true; quietRun = quiet
        val f = folder
        val firstLoad = Mailbox.cache(this, f).mails.isEmpty()
        if (!quiet) {
            refresh()
            loader.show(if (firstLoad) "Connecting to ${Account.label}" else if (now) "Refreshing" else "Checking for new mail",
                if (firstLoad) "The first time can take a minute for a big mailbox." else if (now) "Checking for new mail" else "",
                delayMs = if (now) 0 else 600)
        }
        bg({
            Imap.sync(this, f) { msg -> main.post { if (!isDestroyed && folder == f && !quietRun) loader.progress(msg.trimEnd('…')) } }
        }, { e ->
            val quietNow = quietRun
            syncing = false; quietRun = false; syncMsg = null; swipe.isRefreshing = false; loader.hide()
            if (quietNow) {
                // Silent refresh failed: no popups; the next one (or ⟳) tries again.
                if (folder == f) syncError = Imap.explain(e)
                whenIdle { refresh(keepPlace = true) }
                return@bg
            }
            refresh()
            if (e is GoogleAuth.NeedsConsent) { askGoogle(e) { sync(force = true) }; return@bg }
            // Only show it if you're still on the folder that failed.
            if (folder == f) {
                syncError = Imap.explain(e); refresh()
                if (e !is javax.mail.AuthenticationFailedException) showSyncError(syncError!!)
            }
            if (e is javax.mail.AuthenticationFailedException) {
                popup(R.drawable.ic_warning, "Sign-in failed", Imap.explain(e), cRed)
                    .secondary("Close").primary("Sign in again") { signInAgain() }.show()
            }
        }) { r ->
            val quietNow = quietRun
            syncing = false; quietRun = false; syncMsg = null; if (folder == f) syncError = null
            swipe.isRefreshing = false; loader.hide()
            if (quietNow) { whenIdle { refresh(keepPlace = true) }; return@bg }   // update the list once you're idle
            refresh()
            val bits = mutableListOf<String>()
            if (r.added > 0 && !firstLoad) bits += plural(r.added, "new email")
            if (r.autoDeleted > 0) bits += "${plural(r.autoDeleted, "email")} from blocked senders moved to Trash"
            if (bits.isNotEmpty()) toast(bits.joinToString(" · "))
        }
    }

    // ---- accounts ----

    /** The saved sign-in stopped working: Google's sign-in again, or the password screen with the saved servers. */
    private fun signInAgain() {
        if (Account.google(this)) startActivity(Intent(this, LoginActivity::class.java))
        else startActivity(Intent(this, AccountSetupActivity::class.java).putExtra(AccountSetupActivity.MODE, AccountSetupActivity.AGAIN))
    }

    private fun accounts() = accountsPopup()

    // ---- list rows ----

    private inner class Holder(
        val avatar: TextView, val name: TextView, val date: TextView, val sub: TextView,
        val subject: TextView, val count: TextView, val unread: TextView, val lock: ImageView,
    )

    private inner class GroupAdapter : BaseAdapter() {
        override fun getCount() = shown.size
        override fun getItem(p: Int) = shown[p]
        override fun getItemId(p: Int) = p.toLong()

        override fun getView(p: Int, convert: View?, parent: ViewGroup?): View {
            val v = convert ?: makeRow()
            val h = v.tag as Holder
            val g = shown[p]
            val sel = g.key in selected
            v.setBackgroundColor(if (sel) cBlueSoft else cCard)
            h.avatar.text = if (sel) "✓" else g.label.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?"
            (h.avatar.background as GradientDrawable).setColor(if (sel) cFill else avatarColor(g.key))
            h.avatar.setOnClickListener { toggle(g.key) }
            h.name.text = g.label
            h.name.typeface = if (g.unread > 0) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            h.date.text = fmtDate(g.latest.date)
            h.lock.visibility = if (hasLocks(g)) View.VISIBLE else View.GONE
            h.sub.text = g.sub
            h.subject.text = g.latest.subject.ifBlank { "(no subject)" }
            h.subject.setTextColor(if (g.unread > 0) cText else cSub)
            h.count.text = n(g.count)
            h.unread.text = if (g.unread > 0) "${n(g.unread)} new" else ""
            h.unread.visibility = if (g.unread > 0) View.VISIBLE else View.GONE
            return v
        }

        private fun makeRow(): View {
            val row = LinearLayout(this@MainActivity).apply {
                gravity = Gravity.CENTER_VERTICAL; setPadding(px(14), px(12), px(14), px(12))
            }
            val avatar = text("", 17f, Color.WHITE, true).apply {
                gravity = Gravity.CENTER; background = GradientDrawable().apply { shape = GradientDrawable.OVAL }
            }
            row.addView(avatar, LinearLayout.LayoutParams(px(42), px(42)).apply { rightMargin = px(12) })
            val mid = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
            val line1 = LinearLayout(this@MainActivity).apply { gravity = Gravity.CENTER_VERTICAL }
            val name = text("", 15.5f, cText, lines = 1)
            val date = text("", 12f, cSub)
            val lock = icon(R.drawable.ic_lock, cAccent, 15)
            line1.addView(name, lp(0, -2, 1f, r = 6)); line1.addView(lock, LinearLayout.LayoutParams(px(15), px(15)).apply { rightMargin = px(8) }); line1.addView(date)
            val sub = text("", 12.5f, cSub, lines = 1)
            val subject = text("", 13.5f, cSub, lines = 1)
            mid.addView(line1); mid.addView(sub); mid.addView(subject)
            row.addView(mid, lp(0, -2, 1f))
            val right = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
            val count = text("", 14f, cAccent, true).apply {
                gravity = Gravity.CENTER; minWidth = px(40); background = round(cBlueSoft, 14); setPadding(px(10), px(4), px(10), px(4))
            }
            val unread = text("", 11f, cAccent, true).apply { gravity = Gravity.CENTER; setPadding(0, px(3), 0, 0) }
            right.addView(count); right.addView(unread)
            row.addView(right, lp(-2, -2, l = 10))
            row.tag = Holder(avatar, name, date, sub, subject, count, unread, lock)
            return row
        }
    }
}

private data class Empty(val icon: Int, val tone: Int, val title: String, val sub: String)
