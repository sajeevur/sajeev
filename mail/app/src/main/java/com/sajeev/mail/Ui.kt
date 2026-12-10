package com.sajeev.mail

import android.app.Activity
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.LinearLayout
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/** Palette, view helpers and background work shared by every screen (plain views, no libraries, like Firewall). */
open class BaseActivity : Activity() {
    val dark by lazy { (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES }
    // Dark mode is true black (OLED screens switch those pixels off); lines and borders keep things apart.
    val cBg get() = if (dark) Color.BLACK else 0xFFF2F4F8.toInt()
    val cCard get() = if (dark) Color.BLACK else Color.WHITE
    /** Popups and dropdowns: a hair above black in dark mode, always with a [cBorder] border. */
    val cPopup get() = if (dark) 0xFF111215.toInt() else Color.WHITE
    val cBorder get() = if (dark) 0xFF3C4048.toInt() else 0xFFCDD3DC.toInt()
    val cText get() = if (dark) 0xFFE8EAED.toInt() else 0xFF1B1F24.toInt()
    val cSub get() = if (dark) 0xFF9AA0A6.toInt() else 0xFF5F6368.toInt()
    val cLine get() = if (dark) 0xFF25282D.toInt() else 0xFFE3E6EB.toInt()
    /** Accent for text and icons: a lighter blue in dark mode so it reads well on dark backgrounds. */
    val cAccent get() = if (dark) 0xFF8AB4F8.toInt() else 0xFF1A56DB.toInt()
    /** Accent for filled buttons and chips (white text on top). */
    val cFill get() = if (dark) 0xFF2F64E0.toInt() else 0xFF1A56DB.toInt()
    /** Top bar: blue in light mode, dark grey in dark mode (the whole screen stays dark). */
    val cHeader get() = if (dark) Color.BLACK else 0xFF1A56DB.toInt()
    val cRed = 0xFFD93025.toInt()
    /** The lock's own gold colour (like 🔒), used for every lock icon. */
    val cLock get() = if (dark) 0xFFFBBF24.toInt() else 0xFFE8A200.toInt()
    val cLockSoft get() = if (dark) 0xFF3A2E0F.toInt() else 0xFFFFF4D6.toInt()
    val cGreen = 0xFF1E8E3E.toInt()
    val cBlueSoft get() = if (dark) 0xFF1F3354.toInt() else 0xFFE8F0FE.toInt()
    val cRedSoft get() = if (dark) 0xFF3A1D1B.toInt() else 0xFFFCE8E6.toInt()

    lateinit var header: LinearLayout
    lateinit var root: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Crash.install(this)
        actionBar?.hide()
        @Suppress("DEPRECATION") run { window.statusBarColor = cHeader }
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(cBg) }
        header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setBackgroundColor(cHeader) }
        root.addView(header)
        // Keep content clear of the status / navigation bars (Android 15 draws edge-to-edge).
        root.setOnApplyWindowInsetsListener { v, insets ->
            val top: Int; val bottom: Int
            if (Build.VERSION.SDK_INT >= 30) {
                val b = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime()); top = b.top; bottom = b.bottom
            } else {
                @Suppress("DEPRECATION") run { top = insets.systemWindowInsetTop; bottom = insets.systemWindowInsetBottom }
            }
            v.setPadding(0, 0, 0, bottom)
            header.setPadding(px(16), top + px(10), px(8), px(12))
            insets
        }
        setContentView(root)
    }

    /** Every touch counts as using the app: automatic refreshes wait until you've been idle a while. */
    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean {
        touched()
        if (ev.actionMasked == android.view.MotionEvent.ACTION_DOWN) resources.displayMetrics.let { dm ->
            if (dm.heightPixels > dm.widthPixels) Hand.touch(this, ev.rawX / dm.widthPixels, ev.rawY / dm.heightPixels)
        }
        return super.dispatchTouchEvent(ev)
    }
    fun idleFor() = System.currentTimeMillis() - lastTouch
    /** Counts as using the screen (for touches a screen handles itself, e.g. a sideways swipe). */
    fun touched() { lastTouch = System.currentTimeMillis() }

    /** Runs [block] once you haven't touched the screen for [ms] (checks every second; dropped if the screen closes). */
    fun whenIdle(ms: Long = 1500, block: () -> Unit) {
        if (isDestroyed) return
        if (idleFor() >= ms) block() else main.postDelayed({ whenIdle(ms, block) }, 1000)
    }

    fun px(dp: Int) = (dp * resources.displayMetrics.density + 0.5f).toInt()

    fun text(s: CharSequence, size: Float = 15f, color: Int = cText, bold: Boolean = false, lines: Int = 0) =
        TextView(this).apply {
            text = s; textSize = size; setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
            if (lines > 0) { maxLines = lines; ellipsize = TextUtils.TruncateAt.END }
        }

    fun round(color: Int, radiusDp: Int = 12, stroke: Int? = null, strokeDp: Float = 1f) = GradientDrawable().apply {
        setColor(color); cornerRadius = px(radiusDp).toFloat()
        stroke?.let { setStroke((strokeDp * resources.displayMetrics.density + 0.5f).toInt().coerceAtLeast(1), it) }
    }

    /** Rounded button. */
    fun pill(label: String, bg: Int, fg: Int, onClick: () -> Unit) = text(label, 15f, fg, true, lines = 1).apply {
        gravity = Gravity.CENTER; background = round(bg, 23); includeFontPadding = false
        minHeight = px(46); setPadding(px(18), px(12), px(18), px(12))
        foreground = android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(0x22000000), null, round(Color.WHITE, 23))
        setOnClickListener { onClick() }
    }

    /** Touch ripple for custom buttons. */
    fun ripple(borderless: Boolean = false): android.graphics.drawable.Drawable? {
        val tv = android.util.TypedValue()
        theme.resolveAttribute(if (borderless) android.R.attr.selectableItemBackgroundBorderless
            else android.R.attr.selectableItemBackground, tv, true)
        return getDrawable(tv.resourceId)
    }

    fun icon(res: Int, color: Int, sizeDp: Int = 24) = android.widget.ImageView(this).apply {
        setImageResource(res); imageTintList = android.content.res.ColorStateList.valueOf(if (res == R.drawable.ic_lock) cLock else color)
        layoutParams = LinearLayout.LayoutParams(px(sizeDp), px(sizeDp))
    }

    /** White icon button for the blue header. */
    fun headerIcon(res: Int, onClick: () -> Unit) = icon(res, Color.WHITE).apply {
        layoutParams = LinearLayout.LayoutParams(px(48), px(48))
        setPadding(px(12), px(12), px(12), px(12)); background = ripple(true)
        setOnClickListener { onClick() }
    }

    class Act(val icon: Int, val label: String, val color: Int, val onClick: () -> Unit)

    /**
     * The bottom row of action buttons, the same on every screen: tiles of one fixed size (icon above label), in
     * a fixed order (main actions first, Archive, Block and Delete last; see [ORDER]). If they don't all fit, the
     * row scrolls sideways (with a fade at the edge that has more). Used with the right hand (see [Hand]) the row
     * is mirrored and sits on the right, so the main actions are under your thumb and Delete is furthest from it.
     */
    fun actionRow(acts: List<Act>): View {
        val side = Hand.side(this)
        val sorted = acts.sortedBy { a -> ORDER.indexOf(a.label).let { if (it < 0) ORDER.size else it } }
        val order = if (side == Hand.RIGHT) sorted.reversed() else sorted
        val row = LinearLayout(this).apply { setPadding(px(4), px(6), px(4), px(8)) }
        for (a in order) row.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setOnClickListener { a.onClick() }
            setPadding(px(2), px(12), px(2), px(10))
            background = round((a.color and 0x00FFFFFF) or 0x1F000000, 16); foreground = ripple()
            addView(icon(a.icon, a.color, 26))
            addView(text(a.label, 12.5f, a.color, true, 1).apply { gravity = Gravity.CENTER; setPadding(0, px(4), 0, 0) })
        }, LinearLayout.LayoutParams(px(TILE_DP), -2).apply { setMargins(px(3), 0, px(3), 0) })
        return android.widget.HorizontalScrollView(this).apply {
            setBackgroundColor(cCard); isHorizontalScrollBarEnabled = false; isFillViewport = true
            isHorizontalFadingEdgeEnabled = true; setFadingEdgeLength(px(28))
            addView(LinearLayout(context).apply {
                gravity = when (side) { Hand.RIGHT -> Gravity.END; Hand.LEFT -> Gravity.START; else -> Gravity.CENTER_HORIZONTAL }
                addView(row)
            }, android.widget.FrameLayout.LayoutParams(-1, -2))
            if (side == Hand.RIGHT) post { fullScroll(View.FOCUS_RIGHT) }
        }
    }

    /** White text button for the blue header. */
    fun headerButton(label: String, onClick: () -> Unit) = text(label, 20f, Color.WHITE).apply {
        gravity = Gravity.CENTER; minWidth = px(44); setPadding(px(10), px(4), px(10), px(4))
        setOnClickListener { onClick() }
    }

    /** The app's logo for the top bar, with no tile behind it: as it is on the dark bar, with a white front envelope on the blue one. */
    fun headerLogo() = android.widget.FrameLayout(this).apply {
        addView(android.widget.ImageView(context).apply { setImageResource(if (dark) R.drawable.ic_logo else R.drawable.ic_logo_on_blue) },
            android.widget.FrameLayout.LayoutParams(-1, -1))
        header.addView(this, LinearLayout.LayoutParams(px(36), px(36)).apply { leftMargin = px(6); rightMargin = px(14) })
    }

    fun headerTitle(title: String, sub: String?): Pair<TextView, TextView> {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val t = text(title, 20f, Color.WHITE, true, 1)
        val s = text(sub ?: "", 13f, 0xCCFFFFFF.toInt(), lines = 1)
        col.addView(t); col.addView(s)
        if (sub == null) s.visibility = View.GONE
        // Tap the title or the email address under it to copy the address.
        col.setOnClickListener { val v = s.text.toString(); if ('@' in v && s.visibility == View.VISIBLE) copy(v, "Copied $v") }
        header.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
        return t to s
    }

    fun lp(w: Int = -1, h: Int = -2, weight: Float = 0f, l: Int = 0, t: Int = 0, r: Int = 0, b: Int = 0) =
        LinearLayout.LayoutParams(w, h, weight).apply { setMargins(px(l), px(t), px(r), px(b)) }

    fun popup(icon: Int?, title: String, message: CharSequence? = null, tone: Int = cAccent) =
        Popup(this, icon, title, message, if (icon == R.drawable.ic_lock && tone == cAccent) cLock else tone)

    /** Copies [text] to the clipboard. */
    fun copy(text: String, what: String = "Copied") {
        val cm = getSystemService(android.content.ClipboardManager::class.java)
        cm.setPrimaryClip(android.content.ClipData.newPlainText("Mail", text))
        toast(what)
    }

    /** Yes / Cancel question. The icon and colour follow the action (red for Delete, Block, Sign out…). */
    fun confirm(title: String, msg: String, ok: String, action: () -> Unit) {
        val (ic, danger) = when {
            ok.startsWith("Delete") || ok == "Discard" -> R.drawable.ic_delete to true
            ok == "Block" -> R.drawable.ic_block to true
            ok == "Sign out" -> R.drawable.ic_logout to true
            ok == "Archive" -> R.drawable.ic_archive to false
            ok == "Unsubscribe" -> R.drawable.ic_unsub to false
            ok == "Unblock" -> R.drawable.ic_block to false
            ok == "Unlock" -> R.drawable.ic_lock_open to false
            ok == "Lock" -> R.drawable.ic_lock to false
            ok == "Send" -> R.drawable.ic_send to false
            else -> R.drawable.ic_help to false
        }
        popup(ic, title, msg, if (danger) cRed else cAccent).secondary("Cancel").primary(ok, danger) { action() }.show()
    }

    // ---- short messages: a small popup in the middle of the screen (replaces Android's plain toast) ----
    private var note: Popup? = null

    /**
     * Short status message ("Moved 34 emails to Trash", errors…) shown as a small popup in the middle of the
     * screen, in the same style as every other popup. Closes by itself, or with a tap. If the screen closes
     * first (e.g. "Sent"), the message carries over to the screen you land on.
     */
    fun toast(s: String) {
        val msg = s.removePrefix("⚠").trim()
        val bad = s.startsWith("⚠") || Regex("(?i)couldn'?t|can'?t|didn'?t|failed|refused|error|no internet|not found|check this|isn'?t|wasn'?t|denied|invalid|dropped|too big|not enough|hiding|went wrong|no app on").containsMatchIn(s)
        if (bad) { showError(msg); return }
        val good = Regex("(?i)^(moved|sent|archived|marked|blocked|unblocked|locked|unlocked|unsubscribed|deleted|saved|copied|images load|access allowed|\\d)").containsMatchIn(s)
        if (isFinishing || isDestroyed) { pendingNote = msg; return }
        note?.dismiss()
        val (title, body) = split(msg)
        val p = Popup(this, if (good) R.drawable.ic_check_circle else R.drawable.ic_info, title, body,
            if (good) cGreen else cAccent, compact = true)
        p.dim = 0.3f
        p.onTap { p.dismiss() }
        note = p; pendingNote = msg
        p.onClosed { if (note === p) { note = null; pendingNote = null } }
        p.show()
        main.postDelayed({ p.dismiss() }, (1500L + msg.length * 40L).coerceAtMost(5000L))
    }

    /**
     * A problem, shown as a modal in plain words that stays until you tap OK. [action] adds a second button
     * (e.g. "Open Gmail settings").
     */
    fun showError(msg: String, action: Pair<String, () -> Unit>? = null) {
        if (isFinishing || isDestroyed) return
        val (title, body) = split(msg.removePrefix("⚠").trim(), "Something went wrong")
        val p = Popup(this, R.drawable.ic_warning, title, body, cRed)
        if (action != null) p.secondary("Close").primary(action.first) { action.second() } else p.primary("OK")
        p.show()
    }

    /** Short first sentence → title; the rest → message. Long single sentences get [fallback] as the title. */
    private fun split(msg: String, fallback: String? = null): Pair<String, String?> {
        val cut = Regex("(?<=[.!?])\\s+|\\n").find(msg)
        val first = (if (cut != null) msg.substring(0, cut.range.first) else msg).trim().removeSuffix(".")
        val rest = if (cut != null) msg.substring(cut.range.last + 1).trim().ifEmpty { null } else null
        return when {
            first.length <= 60 -> first to rest
            fallback != null -> fallback to msg
            else -> msg to null
        }
    }

    /**
     * Asks Android (13 and later) to allow new-mail notifications, if the background check is on. [once]: only the
     * first time (on opening Mail); from Settings it asks again, or points to Android's settings if refused for good.
     */
    fun askNotifications(once: Boolean) {
        if (SyncJob.allowed(this) || Mailbox.backgroundMins(this) == 0 || Build.VERSION.SDK_INT < 33) return
        val p = getSharedPreferences("sync", MODE_PRIVATE)
        if (once && p.getBoolean("asked", false)) return
        if (!once && p.getBoolean("asked", false) && !shouldShowRequestPermissionRationale(android.Manifest.permission.POST_NOTIFICATIONS)) {
            popup(R.drawable.ic_info, "Notifications are off", "Android is set not to show Mail's notifications. Turn them on in Android's settings to hear about new mail.")
                .secondary("Not now").primary("Open settings") {
                    runCatching { startActivity(android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, packageName)) }
                }.show()
            return
        }
        p.edit().putBoolean("asked", true).apply()
        requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 77)
    }

    override fun onPause() { super.onPause(); Hand.save(this) }

    // Mail off the screen for a minute: close the connection to the mail server, so nothing stays open in the
    // background. Queued behind any work still running, so a refresh in progress finishes first.
    override fun onStart() { super.onStart(); visible++; main.removeCallbacks(closeIdle) }
    override fun onStop() { super.onStop(); visible--; if (visible <= 0) { main.removeCallbacks(closeIdle); main.postDelayed(closeIdle, 60_000) } }

    override fun onResume() {
        super.onResume()
        pendingNote?.let { if (note == null) { pendingNote = null; toast(it) } }
        // Mail crashed last time: say so once, and offer the details for the developer.
        Crash.take(this)?.let { details ->
            popup(R.drawable.ic_warning, "Mail closed unexpectedly",
                "Sorry about that. To help fix it, copy the details and send them to the developer. They show where in the app it went wrong (email addresses are left out).", cRed)
                .secondary("Close").primary("Copy details") { copy(details, "Copied the details") }.show()
        }
    }

    override fun onDestroy() {
        // Keep an unread message for the next screen; close the popup so it doesn't leak.
        note?.let { val keep = pendingNote; it.dismiss(); pendingNote = keep; note = null }
        super.onDestroy()
    }

    /** Runs [work] off the main thread, then [done] or an error toast on it (skipped if the screen has closed). */
    fun <T> bg(work: () -> T, fail: ((Throwable) -> Unit)? = null, pool: java.util.concurrent.Executor = worker, done: (T) -> Unit) {
        pool.execute {
            val r = runCatching(work)
            main.post {
                if (isDestroyed || switching) return@post
                r.onSuccess(done).onFailure { e ->
                    when {
                        fail != null -> fail(e)
                        e is GoogleAuth.NeedsConsent -> askGoogle(e)
                        else -> showError(Imap.explain(e))
                    }
                }
            }
        }
    }

    /**
     * Moves to account [id] (null: no account left, so the sign-in screen): stops the current account's mail work,
     * runs [prepare] once it has stopped (on the worker thread, before the switch for sign-out, after it for
     * sign-in), then reopens the app fresh.
     */
    fun switchAccount(id: String?, before: () -> Unit = {}, after: () -> Unit = {}, label: String = "Switching account") {
        switching = true
        val spin = Popup(this, null, label, null, cAccent, spinner = true).apply { cancelable = false }.show()
        val app = applicationContext
        Imap.disconnect()   // a long refresh of the old account stops at its next step
        worker.execute {
            runCatching { before() }
            var failed: Throwable? = null
            if (id != null) {
                val was = Accounts.active(app); val known = id in Accounts.ids(app)
                Accounts.use(app, id)
                runCatching { after() }.onFailure { e ->
                    // Saving the sign-in failed (the phone's key store refused to encrypt the password, say): back to
                    // the account in use before, with no half-made account left behind.
                    failed = e
                    runCatching {
                        if (!known) Accounts.remove(app, id)
                        if (was != id && was in Accounts.ids(app)) Accounts.use(app, was)
                    }
                }
            }
            main.post {
                switching = false
                failed?.let { e ->
                    if (isDestroyed) return@let
                    spin.dismiss()
                    showError("Couldn't save the account on this phone. Try again. If it keeps happening, restart the phone." +
                        "\n\nDetails: ${e.javaClass.simpleName}${e.message?.let { ": " + it.take(200) } ?: ""}")
                    return@post
                }
                val to = if (Account.signedIn(app)) MainActivity::class.java else LoginActivity::class.java
                startActivity(android.content.Intent(app, to).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK))
                finish()
            }
        }
    }

    /** Round badge with the first letter of an address, in its own colour. */
    fun avatar(addr: String, sizeDp: Int) = TextView(this).apply {
        text = addr.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?"
        setTextColor(Color.WHITE); textSize = sizeDp * 0.45f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(avatarColor(addr)); setStroke(px(2), 0x66FFFFFF) }
    }

    /** A small blocking progress dialog for actions (delete, archive…). */
    fun <T> busy(label: String, work: () -> T, fail: ((Throwable) -> Unit)? = null,
                 pool: java.util.concurrent.Executor = worker, done: (T) -> Unit) {
        val dlg = Popup(this, null, label, null, cAccent, spinner = true).apply { cancelable = false }.show()
        bg(work, { e ->
            dlg.dismiss()
            when {
                e is GoogleAuth.NeedsConsent -> askGoogle(e) { busy(label, work, fail, pool, done) }
                fail != null -> fail(e)
                else -> showError(Imap.explain(e))
            }
        }, pool) { r -> dlg.dismiss(); done(r) }
    }

    // ---- fingerprint / face / screen lock, for locked emails ----
    private var pendingAuth: Pair<() -> Unit, () -> Unit>? = null

    /**
     * Asks for the phone's fingerprint, face or screen lock (PIN / pattern / password) before [ok]. A success
     * covers only the next few seconds (so one tap doesn't ask twice, e.g. list → email); every new open,
     * unlock or delete asks again. Phones with no screen lock have nothing to check against: say so, then [ok].
     */
    fun authenticate(reason: String, fail: () -> Unit = {}, ok: () -> Unit) {
        if (System.currentTimeMillis() < authUntil) { ok(); return }
        val km = getSystemService(android.app.KeyguardManager::class.java)
        if (km == null || !km.isDeviceSecure) {
            // Say it once, before going on (so the message isn't hidden behind the screen that opens next).
            if (noLockWarned) { ok(); return }
            noLockWarned = true
            popup(R.drawable.ic_lock, "No screen lock on this phone",
                "Locked emails open without asking until you set a PIN, pattern or fingerprint in Android Settings → Security.")
                .primary("OK") { ok() }.show()
            return
        }
        val passed = { authUntil = System.currentTimeMillis() + 15_000; ok() }
        if (Build.VERSION.SDK_INT >= 29) {
            val b = android.hardware.biometrics.BiometricPrompt.Builder(this).setTitle("Confirm it's you").setSubtitle(reason)
            if (Build.VERSION.SDK_INT >= 30) b.setAllowedAuthenticators(
                android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL)
            else @Suppress("DEPRECATION") b.setDeviceCredentialAllowed(true)
            runCatching {
                b.build().authenticate(android.os.CancellationSignal(), mainExecutor,
                    object : android.hardware.biometrics.BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(r: android.hardware.biometrics.BiometricPrompt.AuthenticationResult?) { passed() }
                        override fun onAuthenticationError(code: Int, msg: CharSequence?) { fail() }
                    })
            }.onFailure { fail() }
        } else {
            @Suppress("DEPRECATION") val i = km.createConfirmDeviceCredentialIntent("Confirm it's you", reason)
            if (i == null) { passed(); return }
            pendingAuth = passed to fail
            @Suppress("DEPRECATION") startActivityForResult(i, REQ_AUTH)
        }
    }

    // ---- Google's account picker / Allow screen ----
    private var pendingRetry: (() -> Unit)? = null

    /** Shows Google's screen; when the user allows, [onGoogleAllowed] runs (default: [retry]). */
    fun askGoogle(e: GoogleAuth.NeedsConsent, retry: (() -> Unit)? = null) {
        pendingRetry = retry
        try { startIntentSenderForResult(e.intent.intentSender, REQ_GOOGLE, null, 0, 0, 0) }
        catch (x: Exception) { showError("Couldn't open Google sign-in. Try again.") }
    }

    @Deprecated("Activity API") override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        @Suppress("DEPRECATION") super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_AUTH) {
            val p = pendingAuth; pendingAuth = null
            if (resultCode == RESULT_OK) p?.first?.invoke() else p?.second?.invoke()
            return
        }
        if (requestCode != REQ_GOOGLE) return
        if (resultCode != RESULT_OK) { if (this !is LoginActivity) toast("Google access wasn't allowed."); return }
        val r = try { com.google.android.gms.auth.api.identity.Identity.getAuthorizationClient(this).getAuthorizationResultFromIntent(data) }
            catch (x: com.google.android.gms.common.api.ApiException) { showError(GoogleAuth.explain(x)); return }
        onGoogleAllowed(r)
    }

    open fun onGoogleAllowed(r: com.google.android.gms.auth.api.identity.AuthorizationResult) {
        val retry = pendingRetry; pendingRetry = null
        if (retry != null) retry() else toast("Access allowed. Try again.")
    }

    fun avatarColor(key: String): Int {
        val colors = intArrayOf(0xFF1A73E8.toInt(), 0xFFD93025.toInt(), 0xFF188038.toInt(), 0xFFE37400.toInt(),
            0xFF9334E6.toInt(), 0xFF00796B.toInt(), 0xFFC2185B.toInt(), 0xFF5F6368.toInt(), 0xFF3949AB.toInt())
        return colors[(key.hashCode() and 0x7fffffff) % colors.size]
    }

    companion object {
        /** A status message whose screen closed before it was seen. */
        private var pendingNote: String? = null

        /** One worker thread: IMAP calls run in order and share one connection. */
        val worker = Executors.newSingleThreadExecutor()
        @Volatile private var visible = 0
        /** Some Mail screen is showing. */
        fun onScreen() = visible > 0
        private val closeIdle = Runnable { worker.execute { if (visible <= 0) Imap.disconnect() } }
        /** Opening an email / attachment runs here, so it doesn't wait behind a long refresh on [worker]. */
        val reader = Executors.newSingleThreadExecutor()
        val main = Handler(Looper.getMainLooper())
        /** Width of every action button, on every screen. */
        const val TILE_DP = 74
        /** Where each action sits in every button row (left to right; mirrored for the right hand). */
        val ORDER = listOf("Reply", "Reply all", "Forward", "Email", "Read", "Unsub", "Not spam", "Archive", "Block", "Delete", "Delete all")
        const val REQ_GOOGLE = 41
        const val REQ_AUTH = 42
        /** Automatic (silent) refreshes start only after this long without a touch. */
        const val IDLE_MS = 8_000L
        @Volatile private var lastTouch = 0L
        /** An account switch is under way: results of the old account's work are dropped. */
        @Volatile var switching = false
        /** Until when the last fingerprint / screen-lock check counts. */
        private var authUntil = 0L
        private var noLockWarned = false

        fun fmtDate(t: Long): String {
            if (t <= 0) return ""
            val now = Calendar.getInstance(); val d = Calendar.getInstance().apply { timeInMillis = t }
            val p = when {
                now.get(Calendar.YEAR) == d.get(Calendar.YEAR) && now.get(Calendar.DAY_OF_YEAR) == d.get(Calendar.DAY_OF_YEAR) -> "HH:mm"
                now.get(Calendar.YEAR) == d.get(Calendar.YEAR) -> "d MMM"
                else -> "d MMM yyyy"
            }
            return SimpleDateFormat(p, Locale.getDefault()).format(Date(t))
        }
        fun n(i: Int) = "%,d".format(i)
        fun plural(i: Int, word: String) = "${n(i)} $word${if (i == 1) "" else "s"}"
    }
}
