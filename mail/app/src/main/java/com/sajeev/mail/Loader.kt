package com.sajeev.mail

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.res.ColorStateList
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView

/**
 * Animated "Connecting to Gmail…" popup: a card that pops in over the list with an envelope bobbing inside a
 * spinning ring, the message with animated dots, and a progress line. Appears only if the work takes longer
 * than a moment, so quick refreshes don't flash it.
 */
class Loader(private val a: BaseActivity, parent: FrameLayout) {
    private val card: LinearLayout
    /** Dims the area behind the card and blocks taps, so it works like a popup. */
    private val veil: FrameLayout
    private val title: TextView
    private val detail: TextView
    private val envelope: ImageView
    private var bob: ObjectAnimator? = null
    private var dots: ValueAnimator? = null
    private var baseTitle = ""
    private var showing = false
    private val showLater = Runnable { reveal() }

    init {
        card = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            background = a.round(a.cPopup, 24, a.cBorder, 1.5f); elevation = a.px(12).toFloat()
            setPadding(a.px(28), a.px(26), a.px(28), a.px(22))
            isClickable = true
        }
        veil = FrameLayout(a).apply {
            setBackgroundColor(if (a.dark) 0x99000000.toInt() else 0x66000000)
            visibility = View.GONE; isClickable = true; isFocusable = true   // taps don't reach the list
            elevation = a.px(16).toFloat()   // above the Compose button
        }
        // Animated image: spinning ring + bobbing envelope in a soft circle.
        val art = FrameLayout(a)
        art.addView(View(a).apply { background = a.round(a.cBlueSoft, 40) },
            FrameLayout.LayoutParams(a.px(80), a.px(80), Gravity.CENTER))
        art.addView(ProgressBar(a).apply {
            isIndeterminate = true; indeterminateTintList = ColorStateList.valueOf(a.cAccent)
        }, FrameLayout.LayoutParams(a.px(92), a.px(92), Gravity.CENTER))
        envelope = ImageView(a).apply {
            setImageResource(R.drawable.ic_mail); imageTintList = ColorStateList.valueOf(a.cAccent)
        }
        art.addView(envelope, FrameLayout.LayoutParams(a.px(38), a.px(38), Gravity.CENTER))
        card.addView(art, LinearLayout.LayoutParams(a.px(96), a.px(96)))

        // Fixed-size text: title one line, detail always two lines, so the card never resizes while it updates.
        title = a.text("", 16.5f, a.cText, true, lines = 1).apply { gravity = Gravity.CENTER }
        card.addView(title, a.lp(-1, -2, t = 16))
        detail = a.text("", 13.5f, a.cSub).apply { gravity = Gravity.CENTER; setLines(2); ellipsize = android.text.TextUtils.TruncateAt.END }
        card.addView(detail, a.lp(-1, -2, t = 4))

        // Width set from the screen once, never from the text.
        val dm = a.resources.displayMetrics
        val w = minOf((dm.widthPixels * 0.78f).toInt(), a.px(340))
        veil.addView(card, FrameLayout.LayoutParams(w, -2, Gravity.CENTER).apply { bottomMargin = a.px(40) })
        parent.addView(veil, FrameLayout.LayoutParams(-1, -1))
    }

    /** Starts (after [delayMs]) or updates the popup. */
    fun show(message: String, sub: String = "", delayMs: Long = 600) {
        baseTitle = message.trimEnd('…', '.', ' ')
        title.text = dotted(3)
        detail.text = sub
        card.removeCallbacks(hideNow)
        if (!showing) { card.removeCallbacks(showLater); if (delayMs <= 0) reveal() else card.postDelayed(showLater, delayMs) }
    }

    /** Updates the small line under the title (e.g. "Downloading 300 of 1,000 emails"). */
    fun progress(sub: String) {
        detail.text = sub
    }

    /** Title with [n] visible dots; the rest are drawn invisible so the text never shifts. */
    private fun dotted(n: Int): CharSequence {
        val s = android.text.SpannableString("$baseTitle...")
        if (n < 3) s.setSpan(android.text.style.ForegroundColorSpan(Color.TRANSPARENT), baseTitle.length + n, s.length, 0)
        return s
    }

    private var shownAt = 0L
    private val hideNow = Runnable { hide() }

    private fun reveal() {
        if (showing) return
        showing = true
        shownAt = System.currentTimeMillis()
        // Stop a fade-out still running from the last hide() (its end would hide the card again).
        card.animate().setListener(null); card.animate().cancel(); veil.animate().cancel(); bob?.cancel(); dots?.cancel()
        veil.visibility = View.VISIBLE; veil.alpha = 0f; veil.animate().alpha(1f).setDuration(200).start()
        card.alpha = 0f; card.scaleX = 0.85f; card.scaleY = 0.85f
        card.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(260).setInterpolator(OvershootInterpolator(1.4f))
            .setListener(null).start()
        startAnims()
    }

    private var lastDots = -1
    private fun startAnims() {
        bob?.cancel(); dots?.cancel()
        bob = ObjectAnimator.ofFloat(envelope, View.TRANSLATION_Y, a.px(4).toFloat(), -a.px(4).toFloat()).apply {
            duration = 700; repeatMode = ValueAnimator.REVERSE; repeatCount = ValueAnimator.INFINITE
            interpolator = AccelerateDecelerateInterpolator(); start()
        }
        dots = ValueAnimator.ofInt(0, 4).apply {
            duration = 1400; repeatCount = ValueAnimator.INFINITE
            // Only when the number of dots changes: setting the text every frame redraws the card ~60 times a second.
            addUpdateListener { val n = (it.animatedValue as Int).coerceAtMost(3); if (n != lastDots) { lastDots = n; title.text = dotted(n) } }
            start()
        }
    }

    /** The screen went to the background: stop the animations (they would keep the phone busy unseen). */
    fun pause() { bob?.cancel(); dots?.cancel() }
    /** Back on screen: start them again if the popup is up. */
    fun resume() { if (showing) startAnims() }

    fun hide() {
        card.removeCallbacks(showLater)
        if (!showing) return
        // Stay up at least a moment once shown, so a quick refresh is still seen (not a flash).
        val left = 900 - (System.currentTimeMillis() - shownAt)
        if (left > 0) { card.removeCallbacks(hideNow); card.postDelayed(hideNow, left); return }
        showing = false
        veil.animate().alpha(0f).setDuration(180).start()
        card.animate().alpha(0f).scaleX(0.9f).scaleY(0.9f).setDuration(180).setListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                veil.visibility = View.GONE; bob?.cancel(); dots?.cancel(); envelope.translationY = 0f
            }
        }).start()
    }
}
