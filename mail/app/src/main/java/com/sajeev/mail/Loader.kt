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
            background = a.round(a.cCard, 24); elevation = a.px(12).toFloat()
            setPadding(a.px(28), a.px(26), a.px(28), a.px(22)); visibility = View.GONE
            isClickable = true   // don't let taps fall through to the list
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

        title = a.text("", 16.5f, a.cText, true).apply { gravity = Gravity.CENTER }
        card.addView(title, a.lp(-2, -2, t = 16))
        detail = a.text("", 13.5f, a.cSub).apply { gravity = Gravity.CENTER; maxWidth = a.px(240) }
        card.addView(detail, a.lp(-2, -2, t = 4))

        parent.addView(card, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER).apply { bottomMargin = a.px(40) })
    }

    /** Starts (after [delayMs]) or updates the popup. */
    fun show(message: String, sub: String = "", delayMs: Long = 600) {
        baseTitle = message.trimEnd('…', '.', ' ')
        title.text = baseTitle + "…"
        detail.text = sub; detail.visibility = if (sub.isEmpty()) View.GONE else View.VISIBLE
        if (!showing && !card.isShown) { card.removeCallbacks(showLater); card.postDelayed(showLater, delayMs) }
    }

    /** Updates the small line under the title (e.g. "Downloading 300 of 1,000 emails"). */
    fun progress(sub: String) {
        detail.text = sub; detail.visibility = if (sub.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun reveal() {
        if (showing) return
        showing = true
        card.visibility = View.VISIBLE
        card.alpha = 0f; card.scaleX = 0.85f; card.scaleY = 0.85f
        card.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(260).setInterpolator(OvershootInterpolator(1.4f))
            .setListener(null).start()
        bob = ObjectAnimator.ofFloat(envelope, View.TRANSLATION_Y, a.px(4).toFloat(), -a.px(4).toFloat()).apply {
            duration = 700; repeatMode = ValueAnimator.REVERSE; repeatCount = ValueAnimator.INFINITE
            interpolator = AccelerateDecelerateInterpolator(); start()
        }
        dots = ValueAnimator.ofInt(0, 4).apply {
            duration = 1400; repeatCount = ValueAnimator.INFINITE
            addUpdateListener { title.text = baseTitle + ".".repeat((it.animatedValue as Int).coerceAtMost(3)) }
            start()
        }
    }

    fun hide() {
        card.removeCallbacks(showLater)
        if (!showing) return
        showing = false
        card.animate().alpha(0f).scaleX(0.9f).scaleY(0.9f).setDuration(180).setListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                card.visibility = View.GONE; bob?.cancel(); dots?.cancel(); envelope.translationY = 0f
            }
        }).start()
    }
}
