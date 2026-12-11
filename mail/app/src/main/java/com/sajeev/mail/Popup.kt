package com.sajeev.mail

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView

/**
 * The app's one popup style: rounded card with a border and shadow over a dimmed screen, an icon in a tinted
 * circle, a clear title and message, optional list items / custom view, and buttons. Pops in with a short zoom.
 */
class Popup(
    private val a: BaseActivity, icon: Int?, title: String, message: CharSequence? = null,
    private val tone: Int = a.cAccent, spinner: Boolean = false, compact: Boolean = false,
) {
    private val dialog = Dialog(a)
    private val card: LinearLayout
    private val items: LinearLayout
    private val buttons: LinearLayout
    private var hasItems = false
    var cancelable = true
    var dim = 0.5f
    private var closed: (() -> Unit)? = null

    init {
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        card = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            background = a.round(a.cPopup, 22, a.cBorder, 1.5f); elevation = a.px(18).toFloat()
            if (compact) setPadding(a.px(22), a.px(20), a.px(22), a.px(18))
            else setPadding(a.px(22), a.px(24), a.px(22), a.px(20))
        }
        // Icon (or spinner) in a soft tinted circle.
        if (icon != null || spinner) {
            val circle = FrameLayout(a).apply {
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor((tone and 0x00FFFFFF) or 0x24000000) }
            }
            if (spinner) circle.addView(ProgressBar(a).apply {
                isIndeterminate = true; indeterminateTintList = android.content.res.ColorStateList.valueOf(tone)
            }, FrameLayout.LayoutParams(a.px(34), a.px(34), Gravity.CENTER))
            else circle.addView(a.icon(icon!!, tone, 28), FrameLayout.LayoutParams(a.px(28), a.px(28), Gravity.CENTER))
            val d = if (compact) 48 else 56
            card.addView(circle, LinearLayout.LayoutParams(a.px(d), a.px(d)).apply { bottomMargin = a.px(if (compact) 10 else 14) })
        }
        if (title.isNotEmpty()) card.addView(a.text(title, if (compact) 17f else 19f, a.cText, true).apply { gravity = Gravity.CENTER },
            LinearLayout.LayoutParams(-2, -2))
        if (!message.isNullOrEmpty()) card.addView(a.text(message, 15.5f, a.cSub).apply {
            gravity = Gravity.CENTER; setLineSpacing(0f, 1.2f)
        }, LinearLayout.LayoutParams(-2, -2).apply { topMargin = a.px(8) })
        items = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
        card.addView(MaxScroll(a, (a.resources.displayMetrics.heightPixels * 0.55).toInt()).apply {
            isVerticalScrollBarEnabled = false; addView(items)
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = a.px(10) })
        // Buttons have no top margin (centred children with one get pushed down and cut off at the bottom).
        buttons = LinearLayout(a).apply { gravity = Gravity.END or Gravity.CENTER_VERTICAL; isBaselineAligned = false }
        card.addView(buttons, LinearLayout.LayoutParams(-1, -2).apply { topMargin = a.px(14) })
    }

    /** A tappable row: icon, label, optional second line, optional tick. Closes the popup, then runs [onClick]. */
    fun item(label: CharSequence, icon: Int? = null, color: Int = a.cText, sub: String? = null,
             checked: Boolean = false, onClick: () -> Unit): Popup {
        hasItems = true
        val row = LinearLayout(a).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(a.px(12), a.px(12), a.px(12), a.px(12))
            background = if (checked) a.round(a.cBlueSoft, 14) else a.ripple()
            setOnClickListener { dismiss(); onClick() }
        }
        if (icon != null) row.addView(a.icon(icon, if (color == a.cText) a.cSub else color, 22),
            LinearLayout.LayoutParams(a.px(22), a.px(22)).apply { rightMargin = a.px(16) })
        val col = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
        col.addView(a.text(label, 16f, color, checked))
        if (!sub.isNullOrEmpty()) col.addView(a.text(sub, 13.5f, a.cSub, lines = 2))
        row.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
        if (checked) row.addView(a.icon(R.drawable.ic_done, a.cAccent, 22))
        items.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = a.px(2) })
        return this
    }

    /** Any custom content (e.g. a text field). */
    fun view(v: View): Popup {
        if (v is android.widget.EditText) typing = true
        items.addView(v, LinearLayout.LayoutParams(-1, -2).apply { topMargin = a.px(6) }); return this
    }
    private var typing = false

    /** Filled main button; red when [danger]. */
    fun primary(label: String, danger: Boolean = false, onClick: (() -> Unit)? = null): Popup {
        buttons.addView(button(label, Color.WHITE, a.round(if (danger) a.cRed else a.cFill, BTN_H / 2)) { dismiss(); onClick?.invoke() },
            LinearLayout.LayoutParams(-2, a.px(BTN_H)).apply { leftMargin = a.px(8) })
        return this
    }

    /** Plain text button (Cancel, Close…). */
    fun secondary(label: String, onClick: (() -> Unit)? = null): Popup {
        buttons.addView(button(label, a.cAccent, null) { dismiss(); onClick?.invoke() },
            LinearLayout.LayoutParams(-2, a.px(BTN_H)).apply { leftMargin = a.px(4) })
        return this
    }

    /** Every popup button: same fixed height, text centred, rounded ripple. */
    private fun button(label: String, fg: Int, bg: android.graphics.drawable.Drawable?, onClick: () -> Unit) =
        a.text(label, 15.5f, fg, true, lines = 1).apply {
            gravity = Gravity.CENTER; includeFontPadding = false
            minWidth = a.px(88); setPadding(a.px(20), 0, a.px(20), 0)
            background = bg
            foreground = android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(if (bg == null) (a.cAccent and 0x00FFFFFF) or 0x22000000 else 0x33FFFFFF),
                null, a.round(Color.WHITE, BTN_H / 2))
            setOnClickListener { onClick() }
        }

    /** Tapping anywhere on the card. */
    fun onTap(f: () -> Unit): Popup { card.setOnClickListener { f() }; return this }

    /** Runs when the popup goes away, however it was closed. */
    fun onClosed(f: () -> Unit): Popup { closed = f; return this }

    fun show(): Popup {
        if (!hasItems) (items.parent as View).visibility = if (items.childCount > 0) View.VISIBLE else View.GONE
        if (buttons.childCount == 0) buttons.visibility = View.GONE
        // Room around the card so its shadow shows.
        val outer = FrameLayout(a).apply { setPadding(a.px(22), a.px(22), a.px(22), a.px(22)); addView(card) }
        dialog.setContentView(outer)
        dialog.setCancelable(cancelable); dialog.setCanceledOnTouchOutside(cancelable)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setDimAmount(dim)
            // A text box in the popup: open the keyboard and keep the popup above it.
            if (typing) setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE or
                android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        dialog.setOnDismissListener { closed?.invoke() }
        if (!a.isFinishing && !a.isDestroyed) dialog.show()
        card.alpha = 0f; card.scaleX = 0.88f; card.scaleY = 0.88f
        card.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(220).setInterpolator(OvershootInterpolator(1.3f)).start()
        return this
    }

    fun dismiss() { runCatching { if (dialog.isShowing) dialog.dismiss() } }

    private companion object { const val BTN_H = 46 }

    /** ScrollView that never grows taller than [max] px (long lists scroll inside the popup). */
    private class MaxScroll(c: android.content.Context, private val max: Int) : ScrollView(c) {
        override fun onMeasure(w: Int, h: Int) = super.onMeasure(w, MeasureSpec.makeMeasureSpec(max, MeasureSpec.AT_MOST))
    }
}
