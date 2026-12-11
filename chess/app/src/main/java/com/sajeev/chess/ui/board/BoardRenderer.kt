package com.sajeev.chess.ui.board

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontFamily
import com.sajeev.chess.ui.theme.BoardFrame
import com.sajeev.chess.ui.theme.ChessTheme
import com.sajeev.chess.ui.theme.ThemeId
import kotlin.random.Random

/** Where the 8 x 8 grid sits inside the board image. */
data class BoardGeom(val size: Float, val inset: Float, val sq: Float, val flipped: Boolean) {
    fun col(sq64: Int): Int = if (flipped) 7 - (sq64 and 7) else (sq64 and 7)
    fun row(sq64: Int): Int = if (flipped) (sq64 shr 3) else 7 - (sq64 shr 3)
    fun left(sq64: Int): Float = inset + col(sq64) * sq
    fun top(sq64: Int): Float = inset + row(sq64) * sq
    fun centerX(sq64: Int): Float = left(sq64) + sq / 2
    fun centerY(sq64: Int): Float = top(sq64) + sq / 2

    /** Square under a point, or -1. */
    fun squareAt(x: Float, y: Float): Int {
        val c = ((x - inset) / sq).toInt()
        val r = ((y - inset) / sq).toInt()
        if (x < inset || y < inset || c !in 0..7 || r !in 0..7) return -1
        val file = if (flipped) 7 - c else c
        val rank = if (flipped) r else 7 - r
        return rank * 8 + file
    }

    companion object {
        fun insetFraction(theme: ChessTheme): Float = when (theme.frame) {
            BoardFrame.GLASS -> 0.032f
            BoardFrame.SOFT -> 0.02f
            BoardFrame.LINE -> 0.008f
            BoardFrame.RAISED -> 0.04f
            BoardFrame.NEON -> 0.022f
            BoardFrame.GOLD -> 0.04f
            BoardFrame.PIXEL -> 0.03f
        }

        fun of(theme: ChessTheme, size: Float, flipped: Boolean): BoardGeom {
            val inset = size * insetFraction(theme)
            return BoardGeom(size, inset, (size - 2 * inset) / 8f, flipped)
        }
    }
}

object BoardRenderer {
    fun typeface(f: FontFamily, bold: Boolean = true): Typeface = when (f) {
        FontFamily.Serif -> Typeface.create(Typeface.SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
        FontFamily.Monospace -> Typeface.create(Typeface.MONOSPACE, if (bold) Typeface.BOLD else Typeface.NORMAL)
        else -> Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    fun render(theme: ChessTheme, sizePx: Int, flipped: Boolean, coordinates: Boolean = true): ImageBitmap {
        val size = sizePx.coerceAtLeast(16)
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val g = BoardGeom.of(theme, size.toFloat(), flipped)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val full = RectF(0f, 0f, size.toFloat(), size.toFloat())
        val sq = g.sq

        // Frame / panel
        when (theme.frame) {
            BoardFrame.GLASS -> {
                val r = size * 0.055f
                p.color = Color.White.copy(alpha = 0.07f).toArgb()
                c.drawRoundRect(full, r, r, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = size * 0.003f + 1f
                p.shader = LinearGradient(0f, 0f, 0f, size.toFloat(),
                    intArrayOf(Color.White.copy(alpha = 0.32f).toArgb(), Color.White.copy(alpha = 0.08f).toArgb()), null, Shader.TileMode.CLAMP)
                c.drawRoundRect(RectF(1f, 1f, size - 1f, size - 1f), r, r, p)
                p.shader = null; p.style = Paint.Style.FILL
            }
            BoardFrame.SOFT -> {
                p.color = theme.panel.toArgb()
                c.drawRoundRect(full, size * 0.06f, size * 0.06f, p)
            }
            BoardFrame.LINE -> Unit
            BoardFrame.RAISED -> {
                val m = size * 0.012f
                val r = size * 0.075f
                val rect = RectF(m, m, size - m, size - m)
                p.maskFilter = BlurMaskFilter(m * 1.2f, BlurMaskFilter.Blur.NORMAL)
                p.color = 0x66B5A48C
                c.save(); c.translate(m * 0.6f, m * 0.6f); c.drawRoundRect(rect, r, r, p); c.restore()
                p.color = 0xCCFFFAF2.toInt()
                c.save(); c.translate(-m * 0.6f, -m * 0.6f); c.drawRoundRect(rect, r, r, p); c.restore()
                p.maskFilter = null
                p.color = theme.bg.toArgb()
                c.drawRoundRect(rect, r, r, p)
            }
            BoardFrame.NEON -> {
                p.color = theme.bg.toArgb(); c.drawRect(full, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f; p.color = 0xFF13303A.toInt()
                c.drawRect(RectF(1f, 1f, size - 1f, size - 1f), p)
            }
            BoardFrame.GOLD -> {
                p.shader = LinearGradient(0f, 0f, size.toFloat(), size.toFloat(),
                    intArrayOf(0xFFFFF1B8.toInt(), 0xFFD4A73C.toInt(), 0xFF8A6414.toInt(), 0xFFE9C769.toInt(), 0xFF8A6414.toInt()),
                    floatArrayOf(0f, 0.3f, 0.6f, 0.85f, 1f), Shader.TileMode.CLAMP)
                c.drawRoundRect(full, size * 0.015f, size * 0.015f, p)
                p.shader = null
                p.style = Paint.Style.STROKE; p.strokeWidth = size * 0.004f; p.color = 0xFF5A420E.toInt()
                c.drawRect(RectF(g.inset - 1, g.inset - 1, size - g.inset + 1, size - g.inset + 1), p)
                p.style = Paint.Style.FILL
            }
            BoardFrame.PIXEL -> Unit
        }
        p.style = Paint.Style.FILL

        val gap = sq * theme.tileGap
        val radius = sq * theme.tileRadius
        val rnd = Random(42)
        for (s in 0..63) {
            val light = ((s and 7) + (s shr 3)) % 2 == 1
            val l = g.left(s) + gap / 2
            val t = g.top(s) + gap / 2
            val rect = RectF(l, t, l + sq - gap, t + sq - gap)
            p.color = (if (light) theme.lightSq else theme.darkSq).toArgb()
            when (theme.id) {
                ThemeId.MARBLE -> drawMarbleTile(c, rect, light, rnd)
                ThemeId.STONE -> {
                    c.drawRoundRect(rect, radius, radius, p)
                    drawBevel(c, rect, radius, light)
                }
                else -> if (radius > 0f) c.drawRoundRect(rect, radius, radius, p) else c.drawRect(rect, p)
            }
            if (theme.id == ThemeId.NEON) {
                val gp = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 0.8f; color = 0xFF0F2027.toInt() }
                c.drawRect(rect, gp)
                if (!light) {
                    gp.style = Paint.Style.FILL; gp.color = 0xFF1D3F4A.toInt()
                    c.drawCircle(rect.centerX(), rect.centerY(), sq * 0.025f, gp)
                }
            }
        }

        // Frame details drawn above tiles
        when (theme.frame) {
            BoardFrame.LINE -> {
                p.style = Paint.Style.STROKE; p.strokeWidth = g.inset * 2; p.color = theme.text.toArgb()
                c.drawRect(RectF(g.inset, g.inset, size - g.inset, size - g.inset), p)
            }
            BoardFrame.NEON -> {
                p.style = Paint.Style.STROKE; p.strokeWidth = size * 0.006f; p.color = theme.accent.toArgb()
                val k = size * 0.06f
                val e = p.strokeWidth / 2
                c.drawLines(floatArrayOf(e, e, k, e, e, e, e, k, size - e, size - e, size - k, size - e, size - e, size - e, size - e, size - k), p)
            }
            BoardFrame.PIXEL -> {
                val w = size * 0.014f
                p.style = Paint.Style.STROKE; p.strokeWidth = w; p.color = theme.panelBorder.toArgb()
                c.drawRect(RectF(g.inset - w / 2, g.inset - w / 2, size - g.inset + w / 2, size - g.inset + w / 2), p)
            }
            else -> Unit
        }

        if (coordinates && sq > 18) {
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = sq * 0.17f
                typeface = typeface(theme.numbers)
            }
            for (i in 0..7) {
                // rank labels on the left column
                val rankSq = if (flipped) (i * 8 + 7) else ((7 - i) * 8)
                val lightR = ((rankSq and 7) + (rankSq shr 3)) % 2 == 1
                tp.color = (if (lightR) theme.coordLight else theme.coordDark).toArgb()
                c.drawText("${(rankSq shr 3) + 1}", g.left(rankSq) + gap / 2 + sq * 0.06f, g.top(rankSq) + gap / 2 + sq * 0.2f, tp)
                // file labels on the bottom row
                val fileSq = if (flipped) (56 + (7 - i)) else i
                val lightF = ((fileSq and 7) + (fileSq shr 3)) % 2 == 1
                tp.color = (if (lightF) theme.coordLight else theme.coordDark).toArgb()
                val label = "${'a' + (fileSq and 7)}"
                c.drawText(label, g.left(fileSq) + sq - gap / 2 - sq * 0.06f - tp.measureText(label), g.top(fileSq) + sq - gap / 2 - sq * 0.07f, tp)
            }
        }
        return bmp.asImageBitmap()
    }

    private fun drawBevel(c: Canvas, rect: RectF, r: Float, light: Boolean) {
        val w = rect.width() * 0.05f
        c.save()
        val clip = Path().apply { addRoundRect(rect, r, r, Path.Direction.CW) }
        c.clipPath(clip)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = w * 2
            maskFilter = BlurMaskFilter(w, BlurMaskFilter.Blur.NORMAL)
        }
        p.color = if (light) 0xCCFFFAF2.toInt() else 0x99C6B59C.toInt()
        c.save(); c.translate(w, w); c.drawRoundRect(rect, r, r, p); c.restore()
        p.color = if (light) 0x88E2D6C4.toInt() else 0x88E8DCCB.toInt()
        c.save(); c.translate(-w, -w); c.drawRoundRect(rect, r, r, p); c.restore()
        c.restore()
    }

    private fun drawMarbleTile(c: Canvas, rect: RectF, light: Boolean, rnd: Random) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val a = if (light) intArrayOf(0xFFF8F6F1.toInt(), 0xFFEBE6DC.toInt(), 0xFFF3EFE7.toInt()) else intArrayOf(0xFF6A736F.toInt(), 0xFF4C5551.toInt(), 0xFF3A423F.toInt())
        val angle = rnd.nextFloat()
        p.shader = LinearGradient(rect.left, rect.top + rect.height() * angle, rect.right, rect.bottom - rect.height() * angle, a, null, Shader.TileMode.CLAMP)
        c.drawRect(rect, p)
        p.shader = null
        c.save()
        c.clipRect(rect)
        val vein = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = rect.width() * 0.012f + 0.5f
            color = if (light) 0x55A09687 else 0x99F2CF6B.toInt()
        }
        repeat(if (light) 2 else 1) {
            val path = Path()
            val y0 = rect.top + rect.height() * rnd.nextFloat()
            val y1 = rect.top + rect.height() * rnd.nextFloat()
            path.moveTo(rect.left - 2, y0)
            path.cubicTo(rect.left + rect.width() * 0.35f, y0 + rect.height() * (rnd.nextFloat() - 0.5f),
                rect.left + rect.width() * 0.65f, y1 + rect.height() * (rnd.nextFloat() - 0.5f), rect.right + 2, y1)
            c.drawPath(path, vein)
            vein.strokeWidth *= 0.55f
        }
        c.restore()
    }
}
