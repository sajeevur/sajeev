package com.sajeev.mail

import android.app.Activity
import android.app.AlertDialog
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
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/** Palette, view helpers and background work shared by every screen (plain views, no libraries, like Firewall). */
open class BaseActivity : Activity() {
    val dark by lazy { (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES }
    val cBg get() = if (dark) 0xFF101317.toInt() else 0xFFF2F4F8.toInt()
    val cCard get() = if (dark) 0xFF1C2027.toInt() else Color.WHITE
    val cText get() = if (dark) 0xFFE8EAED.toInt() else 0xFF1B1F24.toInt()
    val cSub get() = if (dark) 0xFF9AA0A6.toInt() else 0xFF5F6368.toInt()
    val cLine get() = if (dark) 0xFF2A2F37.toInt() else 0xFFE3E6EB.toInt()
    val cAccent = 0xFF1A56DB.toInt()
    val cRed = 0xFFD93025.toInt()
    val cGreen = 0xFF1E8E3E.toInt()
    val cBlueSoft get() = if (dark) 0xFF16233F.toInt() else 0xFFE8F0FE.toInt()
    val cRedSoft get() = if (dark) 0xFF3A1D1B.toInt() else 0xFFFCE8E6.toInt()

    lateinit var header: LinearLayout
    lateinit var root: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        actionBar?.hide()
        @Suppress("DEPRECATION") run { window.statusBarColor = cAccent }
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(cBg) }
        header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setBackgroundColor(cAccent) }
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

    fun px(dp: Int) = (dp * resources.displayMetrics.density + 0.5f).toInt()

    fun text(s: CharSequence, size: Float = 15f, color: Int = cText, bold: Boolean = false, lines: Int = 0) =
        TextView(this).apply {
            text = s; textSize = size; setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
            if (lines > 0) { maxLines = lines; ellipsize = TextUtils.TruncateAt.END }
        }

    fun round(color: Int, radiusDp: Int = 12, stroke: Int? = null) = GradientDrawable().apply {
        setColor(color); cornerRadius = px(radiusDp).toFloat(); stroke?.let { setStroke(px(1), it) }
    }

    /** Rounded button. */
    fun pill(label: String, bg: Int, fg: Int, onClick: () -> Unit) = text(label, 14f, fg, true).apply {
        gravity = Gravity.CENTER; background = round(bg, 20)
        setPadding(px(14), px(9), px(14), px(9))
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
        setImageResource(res); imageTintList = android.content.res.ColorStateList.valueOf(color)
        layoutParams = LinearLayout.LayoutParams(px(sizeDp), px(sizeDp))
    }

    /** White icon button for the blue header. */
    fun headerIcon(res: Int, onClick: () -> Unit) = icon(res, Color.WHITE).apply {
        layoutParams = LinearLayout.LayoutParams(px(48), px(48))
        setPadding(px(12), px(12), px(12), px(12)); background = ripple(true)
        setOnClickListener { onClick() }
    }

    class Act(val icon: Int, val label: String, val color: Int, val onClick: () -> Unit)

    /** A bar of equal-width buttons, icon above label (like Gmail's bottom actions). */
    fun actionRow(acts: List<Act>) = LinearLayout(this).apply {
        setBackgroundColor(cCard); setPadding(px(4), px(4), px(4), px(4))
        for (a in acts) addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(0, px(8), 0, px(8)); background = ripple(); setOnClickListener { a.onClick() }
            addView(icon(a.icon, a.color, 22))
            addView(text(a.label, 11.5f, a.color, true, 1).apply { gravity = Gravity.CENTER; setPadding(0, px(3), 0, 0) })
        }, LinearLayout.LayoutParams(0, -2, 1f))
    }

    /** White text button for the blue header. */
    fun headerButton(label: String, onClick: () -> Unit) = text(label, 20f, Color.WHITE).apply {
        gravity = Gravity.CENTER; minWidth = px(44); setPadding(px(10), px(4), px(10), px(4))
        setOnClickListener { onClick() }
    }

    fun headerTitle(title: String, sub: String?): Pair<TextView, TextView> {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val t = text(title, 20f, Color.WHITE, true, 1)
        val s = text(sub ?: "", 13f, 0xCCFFFFFF.toInt(), lines = 1)
        col.addView(t); col.addView(s)
        if (sub == null) s.visibility = View.GONE
        header.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
        return t to s
    }

    fun lp(w: Int = -1, h: Int = -2, weight: Float = 0f, l: Int = 0, t: Int = 0, r: Int = 0, b: Int = 0) =
        LinearLayout.LayoutParams(w, h, weight).apply { setMargins(px(l), px(t), px(r), px(b)) }

    fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    fun confirm(title: String, msg: String, ok: String, action: () -> Unit) {
        AlertDialog.Builder(this).setTitle(title).setMessage(msg)
            .setPositiveButton(ok) { _, _ -> action() }.setNegativeButton("Cancel", null).show()
    }

    /** Runs [work] off the main thread, then [done] or an error toast on it (skipped if the screen has closed). */
    fun <T> bg(work: () -> T, fail: ((Throwable) -> Unit)? = null, done: (T) -> Unit) {
        worker.execute {
            val r = runCatching(work)
            main.post {
                if (isDestroyed) return@post
                r.onSuccess(done).onFailure { e ->
                    when {
                        fail != null -> fail(e)
                        e is GoogleAuth.NeedsConsent -> askGoogle(e)
                        else -> toast(Imap.explain(e))
                    }
                }
            }
        }
    }

    /** A small blocking progress dialog for actions (delete, archive…). */
    fun <T> busy(label: String, work: () -> T, done: (T) -> Unit) {
        val dlg = AlertDialog.Builder(this).setMessage(label).setCancelable(false).show()
        bg(work, { e ->
            dlg.dismiss()
            if (e is GoogleAuth.NeedsConsent) askGoogle(e) { busy(label, work, done) } else toast(Imap.explain(e))
        }) { r -> dlg.dismiss(); done(r) }
    }

    // ---- Google's account picker / Allow screen ----
    private var pendingRetry: (() -> Unit)? = null

    /** Shows Google's screen; when the user allows, [onGoogleAllowed] runs (default: [retry]). */
    fun askGoogle(e: GoogleAuth.NeedsConsent, retry: (() -> Unit)? = null) {
        pendingRetry = retry
        try { startIntentSenderForResult(e.intent.intentSender, REQ_GOOGLE, null, 0, 0, 0) }
        catch (x: Exception) { toast("Couldn't open Google sign-in: ${x.message}") }
    }

    @Deprecated("Activity API") override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        @Suppress("DEPRECATION") super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_GOOGLE) return
        if (resultCode != RESULT_OK) { if (this !is LoginActivity) toast("Gmail access wasn't allowed."); return }
        val r = try { com.google.android.gms.auth.api.identity.Identity.getAuthorizationClient(this).getAuthorizationResultFromIntent(data) }
            catch (x: com.google.android.gms.common.api.ApiException) { toast(GoogleAuth.explain(x)); return }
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
        /** One worker thread: IMAP calls run in order and share one connection. */
        val worker = Executors.newSingleThreadExecutor()
        val main = Handler(Looper.getMainLooper())
        const val REQ_GOOGLE = 41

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
