package com.sajeev.launcher

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import android.widget.FrameLayout

/**
 * Fades its content out towards the top and bottom edges by erasing with a gradient
 * (works over a transparent/blurred background, unlike an overlay). Replaces View's own
 * fading edge, which drew the edge rows squashed on some phones.
 */
@SuppressLint("ViewConstructor")
class FadeFrame(
    c: Context,
    private val fadePx: Float,
    private val canUp: () -> Boolean,
    private val canDown: () -> Boolean,
) : FrameLayout(c) {
    private val erase = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) }
    private var topShader: LinearGradient? = null
    private var bottomShader: LinearGradient? = null
    private var shaderH = -1

    init { setWillNotDraw(false) }

    override fun dispatchDraw(canvas: Canvas) {
        val up = canUp(); val down = canDown()
        if (!up && !down || width == 0 || height == 0) { super.dispatchDraw(canvas); return }
        val w = width.toFloat(); val h = height.toFloat()
        val f = fadePx.coerceAtMost(h / 3f)
        if (shaderH != height) {   // built once per size, not per frame
            shaderH = height
            topShader = LinearGradient(0f, 0f, 0f, f, Color.BLACK, Color.TRANSPARENT, Shader.TileMode.CLAMP)
            bottomShader = LinearGradient(0f, h - f, 0f, h, Color.TRANSPARENT, Color.BLACK, Shader.TileMode.CLAMP)
        }
        // The middle is drawn straight; only the two thin fade strips go through an offscreen layer
        // (a full-screen layer on every scroll frame made scrolling stutter). Children are display
        // lists, so drawing them again per strip is cheap.
        val c0 = canvas.save()
        canvas.clipRect(0f, if (up) f else 0f, w, if (down) h - f else h)
        super.dispatchDraw(canvas)
        canvas.restoreToCount(c0)
        if (up) {
            val sl = canvas.saveLayer(0f, 0f, w, f, null)
            super.dispatchDraw(canvas)
            erase.shader = topShader; canvas.drawRect(0f, 0f, w, f, erase)
            canvas.restoreToCount(sl)
        }
        if (down) {
            val sl = canvas.saveLayer(0f, h - f, w, h, null)
            super.dispatchDraw(canvas)
            erase.shader = bottomShader; canvas.drawRect(0f, h - f, w, h, erase)
            canvas.restoreToCount(sl)
        }
    }
}
