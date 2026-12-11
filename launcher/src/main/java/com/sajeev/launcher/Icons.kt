package com.sajeev.launcher

import android.content.Context
import android.content.pm.LauncherActivityInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Process
import android.os.UserHandle
import androidx.core.graphics.PathParser
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/** Draws every app icon: shape, style, background, border, shadow, padding, built-in glyphs. */
object Icons {
    // Shapes
    const val SYSTEM = 0
    val SHAPES = listOf("System default", "Circle", "Squircle", "Rounded square", "Square", "Teardrop",
        "Hexagon", "Octagon", "Pebble", "Flower", "Leaf")
    // Styles
    const val ST_ORIGINAL = 0; const val ST_THEMED = 1; const val ST_YOU = 2; const val ST_YOU_DARK = 3
    const val ST_GLASS = 4; const val ST_COLOR = 5; const val ST_MONO = 6
    val STYLES = listOf("Original", "Themed (Android)", "Built-in · Material You", "Built-in · Material You dark",
        "Built-in · Glass", "Built-in · Colourful", "Monochrome")
    val BACKGROUNDS = listOf("Original", "White", "Black", "Material You", "Glass")
    val BORDERS = listOf("None", "Thin white", "Accent colour")

    private val PALETTE = intArrayOf(0xFFE53935.toInt(), 0xFF8E24AA.toInt(), 0xFF3949AB.toInt(), 0xFF039BE5.toInt(),
        0xFF00897B.toInt(), 0xFF43A047.toInt(), 0xFFFB8C00.toInt(), 0xFFD81B60.toInt(), 0xFF6D4C41.toInt(), 0xFF1E88E5.toInt(),
        0xFF5E35B1.toInt(), 0xFFF4511E.toInt())

    fun builtinStyle(st: Int) = st in ST_YOU..ST_COLOR

    /** Style signature: icons are re-drawn whenever this changes. */
    fun signature(c: Context) = listOf(P.iconShape, P.iconCorner, P.iconStyle, P.iconBg, P.iconBorder, P.iconShadow,
        P.iconPad, Ui.accent(c)).joinToString("|")

    // ───────────── shapes ─────────────

    private val pebble by lazy {
        PathParser.createPathFromPathData("M55,0C25,0 0,25 0,50 0,78 28,100 55,100 85,100 100,85 100,58 100,30 86,0 55,0Z")
    }

    fun shapePath(shape: Int, s: Float): Path {
        val p = Path()
        val h = s / 2
        when (shape) {
            1 -> p.addCircle(h, h, h, Path.Direction.CW)
            2 -> superellipse(p, s, 4.0)
            3 -> { val r = s * P.iconCorner / 100f; p.addRoundRect(0f, 0f, s, s, r, r, Path.Direction.CW) }
            4 -> p.addRoundRect(0f, 0f, s, s, s * .05f, s * .05f, Path.Direction.CW)
            5 -> { val k = s * .14f; p.addRoundRect(RectF(0f, 0f, s, s), floatArrayOf(h, h, h, h, k, k, h, h), Path.Direction.CW) }
            6 -> polygon(p, 6, s, -90.0, s * .09f)
            7 -> polygon(p, 8, s, -67.5, s * .07f)
            8 -> p.addPath(pebble, Matrix().apply { setScale(s / 100f, s / 100f) })
            9 -> polar(p, s) { t -> 0.86 + 0.14 * cos(8 * t) }
            10 -> { val k = s * .10f; p.addRoundRect(RectF(0f, 0f, s, s), floatArrayOf(h, h, k, k, h, h, k, k), Path.Direction.CW) }
            else -> {
                val mask = runCatching { AdaptiveIconDrawable(ColorDrawable(), ColorDrawable()).iconMask }.getOrNull()
                if (mask != null && !mask.isEmpty) p.addPath(mask, Matrix().apply { setScale(s / 100f, s / 100f) })
                else p.addCircle(h, h, h, Path.Direction.CW)
            }
        }
        return p
    }

    private fun superellipse(p: Path, s: Float, n: Double) {
        val h = s / 2.0
        for (i in 0..120) {
            val t = 2 * Math.PI * i / 120
            val c = cos(t); val sn = sin(t)
            val x = h + h * sign(c) * abs(c).pow(2 / n)
            val y = h + h * sign(sn) * abs(sn).pow(2 / n)
            if (i == 0) p.moveTo(x.toFloat(), y.toFloat()) else p.lineTo(x.toFloat(), y.toFloat())
        }
        p.close()
    }

    private fun polar(p: Path, s: Float, r: (Double) -> Double) {
        val h = s / 2.0
        for (i in 0..180) {
            val t = 2 * Math.PI * i / 180
            val rr = h * r(t)
            val x = (h + rr * cos(t)).toFloat(); val y = (h + rr * sin(t)).toFloat()
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
    }

    /** Regular polygon with rounded corners, fitted to the square. */
    private fun polygon(p: Path, n: Int, s: Float, startDeg: Double, round: Float) {
        val h = s / 2f
        val pts = (0 until n).map {
            val a = Math.toRadians(startDeg + it * 360.0 / n)
            floatArrayOf(h + h * cos(a).toFloat(), h + h * sin(a).toFloat())
        }
        for (i in 0 until n) {
            val prev = pts[(i + n - 1) % n]; val cur = pts[i]; val next = pts[(i + 1) % n]
            fun toward(a: FloatArray, b: FloatArray): FloatArray {
                val dx = b[0] - a[0]; val dy = b[1] - a[1]
                val len = kotlin.math.sqrt(dx * dx + dy * dy)
                return floatArrayOf(a[0] + dx / len * round, a[1] + dy / len * round)
            }
            val a = toward(cur, prev); val b = toward(cur, next)
            if (i == 0) p.moveTo(a[0], a[1]) else p.lineTo(a[0], a[1])
            p.quadTo(cur[0], cur[1], b[0], b[1])
        }
        p.close()
    }

    // ───────────── rendering ─────────────

    private fun isDefault(glyph: String?, shapeOv: Int) = glyph == null && shapeOv < 0 && P.iconShape == SYSTEM &&
        P.iconStyle == ST_ORIGINAL && P.iconBg == 0 && P.iconBorder == 0 && !P.iconShadow && P.iconPad == 0

    /** Built-in styles change every app: a matching icon, or else the app's first letter. */
    fun glyphFor(info: LauncherActivityInfo, key: String, override: String?): String? = when {
        override == "orig" -> null
        override != null -> override
        builtinStyle(P.iconStyle) -> Glyphs.auto(info) ?: letterId(info, key)
        else -> null
    }

    fun letterId(info: LauncherActivityInfo, key: String): String {
        val name = P.nameOverride(key) ?: info.label.toString()
        val ch = name.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar() ?: '•'
        return "letter:$ch"
    }

    /** App icon with all styling applied. */
    fun render(c: Context, info: LauncherActivityInfo, key: String, user: UserHandle, px: Int,
               glyphOv: String? = P.iconOverride(key), shapeOv: Int = P.shapeOverride(key)): Bitmap =
        try { renderStyled(c, info, key, user, px, glyphOv, shapeOv) }
        catch (e: Throwable) {
            lastError = e.toString()
            // Never show a generic icon because styling failed: fall back to the app's real icon.
            val d = runCatching { info.getBadgedIcon(0) }.getOrElse { c.packageManager.defaultActivityIcon }
            Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888).also { b -> d.setBounds(0, 0, px, px); d.draw(Canvas(b)) }
        }

    private fun renderStyled(c: Context, info: LauncherActivityInfo, key: String, user: UserHandle, px: Int,
                             glyphOv: String?, shapeOv: Int): Bitmap {
        val art = runCatching { info.getIcon(0) }.getOrElse { c.packageManager.defaultActivityIcon }
        var glyph = glyphFor(info, key, glyphOv)
        // Themed: old-style (non-adaptive) icons can't be tinted nicely, so they get a themed letter.
        if (glyph == null && glyphOv != "orig" && P.iconStyle == ST_THEMED && art !is AdaptiveIconDrawable) glyph = letterId(info, key)
        if (isDefault(glyph, shapeOv)) {
            val d = runCatching { info.getBadgedIcon(0) }.getOrElse { c.packageManager.defaultActivityIcon }
            return Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888).also { b ->
                d.setBounds(0, 0, px, px); d.draw(Canvas(b))
            }
        }
        val shape = if (shapeOv >= 0) shapeOv else P.iconShape
        val b = draw(c, px, shape, glyph) { canvas, rect ->
            drawArt(c, canvas, rect, art)
        }
        if (user == Process.myUserHandle()) return b
        // Work profile: keep the briefcase badge.
        val badged = c.packageManager.getUserBadgedIcon(BitmapDrawable(c.resources, b), user)
        return Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888).also { o ->
            badged.setBounds(0, 0, px, px); badged.draw(Canvas(o))
        }
    }

    /** Last styling failure (shown in Settings → Icons to help diagnose). */
    @Volatile var lastError: String? = null

    /** Styled icon from any drawable (used by tests). */
    internal fun renderDrawable(c: Context, d: Drawable, px: Int, shape: Int, glyph: String?) =
        draw(c, px, shape, glyph) { canvas, rect -> drawArt(c, canvas, rect, d) }

    /** A built-in glyph tile (for the icon picker). */
    fun renderGlyph(c: Context, id: String, px: Int, shape: Int = P.iconShape) = draw(c, px, shape, id) { _, _ -> }

    /** Just the shape, as a preview chip. */
    fun renderShape(c: Context, shape: Int, px: Int, color: Int): Bitmap {
        val b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val m = px * .08f
        val path = shapePath(shape, px - 2 * m).apply { offset(m, m) }
        Canvas(b).drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
        return b
    }

    private fun draw(c: Context, px: Int, shape: Int, glyph: String?, art: (Canvas, RectF) -> Unit): Bitmap {
        val b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(b)
        // Leave room for the shadow so its blur fades out inside the bitmap instead of being cut off.
        val margin = if (P.iconShadow) px * .085f else px * .01f
        val s = px - 2 * margin
        val rect = RectF(margin, margin, margin + s, margin + s)
        val path = shapePath(shape, s).apply { offset(margin, margin) }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)


        // Draw the art into its own bitmap, then fill the shape with it (BitmapShader):
        // nothing outside the shape is ever painted, and the edge is anti-aliased.
        val content = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val cc = Canvas(content)
        cc.clipRect(rect)
        if (glyph != null) drawGlyph(c, cc, rect, glyph) else art(cc, rect)
        val shaderPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            shader = android.graphics.BitmapShader(content, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            if (P.iconStyle == ST_MONO) colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
        }
        if (P.iconShadow) {
            // Shadow from a plain black fill: a shadow layer on the shader paint takes the icon's colours.
            canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.TRANSPARENT
                setShadowLayer(px * .03f, 0f, px * .02f, 0x73000000)
            })
        }
        canvas.drawPath(path, shaderPaint)
        content.recycle()

        if (P.iconBorder != 0) {
            canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = px * .035f
                color = if (P.iconBorder == 1) 0xE6FFFFFF.toInt() else Ui.accent(c)
            })
        }
        return b
    }

    private fun bgColor(c: Context): Int? = when (P.iconBg) {
        1 -> Color.WHITE
        2 -> 0xFF111214.toInt()
        3 -> c.getColor(android.R.color.system_accent1_100)
        4 -> 0x40FFFFFF
        else -> null
    }

    /** Original app art inside the shape. */
    private fun drawArt(c: Context, canvas: Canvas, rect: RectF, d: Drawable) {
        val pad = P.iconPad / 100f
        if (d is AdaptiveIconDrawable) {
            val full = Rect(); rect.roundOut(full)
            if (P.iconStyle == ST_THEMED) {
                // Android's own themed icon if the app has one, otherwise a tinted silhouette of its logo.
                canvas.drawColor(c.getColor(android.R.color.system_accent1_100))
                d.setBounds(full)
                val layer = (if (Build.VERSION.SDK_INT >= 33) d.monochrome else null) ?: d.foreground
                layer?.mutate()?.let { l ->
                    l.bounds = expanded(full, pad)
                    l.colorFilter = PorterDuffColorFilter(c.getColor(android.R.color.system_accent1_800), PorterDuff.Mode.SRC_IN)
                    l.draw(canvas)
                }
                return
            }
            // Both layers get the same bounds: the 108/72 bleed around the visible area, centred on it.
            // (AdaptiveIconDrawable.setBounds would place the layers relative to 0,0, ignoring the
            // icon's offset, which shifted background artwork up and to the left.)
            val layerBounds = expanded(full, pad)
            val bg = bgColor(c)
            if (bg == null) d.background?.mutate()?.let { b -> b.bounds = layerBounds; b.draw(canvas) } else canvas.drawColor(bg)
            d.foreground?.mutate()?.let { fg -> fg.bounds = layerBounds; fg.draw(canvas) }
        } else {
            canvas.drawColor(bgColor(c) ?: Color.WHITE)
            val inner = rect.width() * (0.72f - pad * 0.6f)
            val l = rect.centerX() - inner / 2; val t = rect.centerY() - inner / 2
            d.setBounds(l.toInt(), t.toInt(), (l + inner).toInt(), (t + inner).toInt())
            d.draw(canvas)
        }
    }

    /** Adaptive layer bounds (25% bleed each side), shrunk by the padding setting. */
    private fun expanded(r: Rect, pad: Float): Rect {
        val bleed = r.width() / 4f
        val shrink = r.width() * pad / 2f
        val e = bleed - shrink
        return Rect((r.left - e).toInt(), (r.top - e).toInt(), (r.right + e).toInt(), (r.bottom + e).toInt())
    }

    private fun drawGlyph(c: Context, canvas: Canvas, rect: RectF, id: String) {
        val st = P.iconStyle
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val glyphColor: Int
        when (st) {
            ST_YOU_DARK -> { canvas.drawColor(c.getColor(android.R.color.system_neutral1_800)); glyphColor = c.getColor(android.R.color.system_accent1_200) }
            ST_GLASS -> { canvas.drawColor(0x40FFFFFF); glyphColor = Color.WHITE }
            ST_COLOR -> {
                val base = PALETTE[abs(id.hashCode()) % PALETTE.size]
                paint.shader = LinearGradient(0f, rect.top, 0f, rect.bottom, lighten(base), base, Shader.TileMode.CLAMP)
                canvas.drawRect(rect, paint); paint.shader = null
                glyphColor = Color.WHITE
            }
            ST_MONO -> { canvas.drawColor(Color.WHITE); glyphColor = 0xFF111214.toInt() }
            else -> { canvas.drawColor(c.getColor(android.R.color.system_accent1_100)); glyphColor = c.getColor(android.R.color.system_accent1_800) }
        }
        val size = rect.width() * 0.56f * (1f - P.iconPad / 100f)
        if (id.startsWith("letter:")) {
            paint.color = glyphColor
            paint.typeface = Ui.font(0, 4)
            paint.textSize = size * 1.05f
            paint.textAlign = Paint.Align.CENTER
            val t = id.removePrefix("letter:")
            canvas.drawText(t, rect.centerX(), rect.centerY() - (paint.descent() + paint.ascent()) / 2, paint)
            return
        }
        val path = Glyphs.path(id) ?: return
        val m = Matrix().apply {
            setScale(size / 24f, size / 24f)
            postTranslate(rect.centerX() - size / 2, rect.centerY() - size / 2)
        }
        val p = Path(path).apply { transform(m) }
        paint.color = glyphColor
        canvas.drawPath(p, paint)
    }

    private fun lighten(c: Int): Int {
        fun ch(v: Int) = (v + (255 - v) * 0.28f).toInt()
        return Color.rgb(ch(Color.red(c)), ch(Color.green(c)), ch(Color.blue(c)))
    }
}
