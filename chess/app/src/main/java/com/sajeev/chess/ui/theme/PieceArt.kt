package com.sajeev.chess.ui.theme

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.PathParser
import com.sajeev.chess.engine.BISHOP
import com.sajeev.chess.engine.BLACK
import com.sajeev.chess.engine.KING
import com.sajeev.chess.engine.KNIGHT
import com.sajeev.chess.engine.PAWN
import com.sajeev.chess.engine.QUEEN
import com.sajeev.chess.engine.ROOK
import com.sajeev.chess.engine.WHITE
import com.sajeev.chess.engine.colorOf
import com.sajeev.chess.engine.pieceOf
import com.sajeev.chess.engine.typeOf

/**
 * The app's own geometric piece set, drawn on a 100 x 100 grid.
 * Every theme uses these shapes; only the rendering differs.
 */
object PieceShapes {
    private const val BASE = "M28.5 78 H71.5 A4.5 4.5 0 0 1 71.5 87 H28.5 A4.5 4.5 0 0 1 28.5 78 Z"

    private val BODY = mapOf(
        PAWN to "M37 40 A13 13 0 1 0 63 40 A13 13 0 1 0 37 40 Z M36 78 Q38 56 50 52 Q62 56 64 78 Z",
        ROOK to "M31 78 L34 42 L29 40 L29 22 L38 22 L38 30 L46 30 L46 22 L54 22 L54 30 L62 30 L62 22 L71 22 L71 40 L66 42 L69 78 Z",
        KNIGHT to "M31 78 L35 58 L27 52 L31 42 L46 20 L53 27 L63 25 L74 45 L67 52 L57 46 L56 54 L68 78 Z",
        BISHOP to "M50 16 C67 30 67 52 56 60 L63 78 L37 78 L44 60 C33 52 33 30 50 16 Z",
        QUEEN to "M28 78 L32 48 L22 28 L39 40 L50 18 L61 40 L78 28 L68 48 L72 78 Z",
        KING to "M33 78 L37 46 L28 36 L72 36 L63 46 L67 78 Z " +
            "M48.5 10 H51.5 Q53.5 10 53.5 12 V32 Q53.5 34 51.5 34 H48.5 Q46.5 34 46.5 32 V12 Q46.5 10 48.5 10 Z " +
            "M41 16.5 H59 Q61 16.5 61 18.5 V21.5 Q61 23.5 59 23.5 H41 Q39 23.5 39 21.5 V18.5 Q39 16.5 41 16.5 Z",
    )

    /** Accent marks; the Boolean says whether the mark is a stroked line (true) or a filled shape. */
    private val DETAIL: Map<Int, Pair<String, Boolean>> = mapOf(
        BISHOP to ("M43 36 L57 46" to true),
        KNIGHT to ("M52 35 A3 3 0 1 0 58 35 A3 3 0 1 0 52 35 Z" to false),
        QUEEN to ("M45 60 A5 5 0 1 0 55 60 A5 5 0 1 0 45 60 Z" to false),
        KING to ("M42 56 L58 56" to true),
        ROOK to ("M42 54 L58 54" to true),
    )

    private val bodyCache = HashMap<Int, Path>()
    private val detailCache = HashMap<Int, Path>()

    fun body(type: Int): Path = bodyCache.getOrPut(type) {
        PathParser.createPathFromPathData(BODY.getValue(type) + " " + BASE)
    }

    fun detail(type: Int): Path? = DETAIL[type]?.let { (d, _) -> detailCache.getOrPut(type) { PathParser.createPathFromPathData(d) } }

    fun detailIsStroke(type: Int): Boolean = DETAIL[type]?.second ?: false
}

/** Renders and caches piece sprites for a theme at a given square size. */
object PieceArt {
    private data class Key(val theme: ChessTheme, val size: Int)
    private val cache = object : LinkedHashMap<Key, Map<Int, ImageBitmap>>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, Map<Int, ImageBitmap>>?): Boolean = size > 8
    }

    fun sprites(theme: ChessTheme, sizePx: Int): Map<Int, ImageBitmap> = synchronized(cache) {
        val size = sizePx.coerceAtLeast(8)
        cache.getOrPut(Key(theme, size)) {
            val out = HashMap<Int, ImageBitmap>()
            for (c in intArrayOf(WHITE, BLACK)) for (t in PAWN..KING) {
                out[pieceOf(c, t)] = render(theme, pieceOf(c, t), size).asImageBitmap()
            }
            out
        }
    }

    fun render(theme: ChessTheme, piece: Int, size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        if (theme.pieceStyle == PieceStyle.PIXEL) {
            renderPixel(theme, piece, size, bmp)
            return bmp
        }
        val canvas = Canvas(bmp)
        val type = typeOf(piece)
        val white = colorOf(piece) == WHITE
        val scaleK = when (theme.pieceStyle) { PieceStyle.GLASS, PieceStyle.NEON -> 0.84f; else -> 0.9f }
        val s = size * scaleK / 100f
        val off = (size - 100f * s) / 2f
        val m = Matrix().apply { setScale(s, s); postTranslate(off, off + size * 0.01f) }
        val body = Path(PieceShapes.body(type)).apply { transform(m) }
        val detail = PieceShapes.detail(type)?.let { Path(it).apply { transform(m) } }
        val detailStroke = PieceShapes.detailIsStroke(type)
        val fills = if (white) theme.whiteFill else theme.blackFill
        val stroke = if (white) theme.whiteStroke else theme.blackStroke
        val detailColor = if (white) theme.whiteDetail else theme.blackDetail
        val glow = if (white) theme.whiteGlow else theme.blackGlow
        val top = off
        val bottom = off + 100f * s
        val left = off
        val right = off + 100f * s

        fun paint(): Paint = Paint(Paint.ANTI_ALIAS_FLAG)
        fun gradient(colors: List<Color>, diagonal: Boolean): Shader? {
            if (colors.size < 2) return null
            val x1 = if (diagonal) right else left + (right - left) * 0.4f
            val y1 = bottom
            val pos = FloatArray(colors.size) { it / (colors.size - 1f) }
            return LinearGradient(left, top, x1, y1, colors.map { it.toArgb() }.toIntArray(), pos, Shader.TileMode.CLAMP)
        }
        fun shadow(color: Color, radius: Float, dx: Float, dy: Float) {
            val p = paint().apply { this.color = color.toArgb(); maskFilter = BlurMaskFilter(radius.coerceAtLeast(0.5f), BlurMaskFilter.Blur.NORMAL) }
            canvas.save(); canvas.translate(dx, dy); canvas.drawPath(body, p); canvas.restore()
        }
        fun fill(colors: List<Color>, diagonal: Boolean = false) {
            val p = paint()
            val g = gradient(colors, diagonal)
            if (g != null) p.shader = g else p.color = colors[0].toArgb()
            canvas.drawPath(body, p)
        }
        fun outline(color: Color, width: Float, shader: Shader? = null) {
            val p = paint().apply {
                style = Paint.Style.STROKE; strokeWidth = width * s; strokeJoin = Paint.Join.ROUND
                if (shader != null) this.shader = shader else this.color = color.toArgb()
            }
            canvas.drawPath(body, p)
        }
        fun drawDetail(color: Color, shader: Shader? = null) {
            detail ?: return
            val p = paint().apply {
                if (shader != null) this.shader = shader else this.color = color.toArgb()
                if (detailStroke) { style = Paint.Style.STROKE; strokeWidth = 4f * s; strokeCap = Paint.Cap.ROUND }
            }
            canvas.drawPath(detail, p)
        }

        when (theme.pieceStyle) {
            PieceStyle.GLASS -> {
                shadow(Color.Black.copy(alpha = 0.45f), size * 0.03f, 0f, size * 0.03f)
                shadow(glow.copy(alpha = 0.85f), size * 0.07f, 0f, 0f)
                fill(fills)
                outline(stroke, 1.4f)
                drawDetail(detailColor)
            }
            PieceStyle.STONE -> {
                shadow(glow, size * 0.03f, size * 0.03f, size * 0.04f)
                fill(fills, diagonal = true)
                outline(stroke, 2.5f)
                drawDetail(detailColor)
            }
            PieceStyle.NEON -> {
                val core = lerp(fills[0], Color.White, 0.35f)
                val p = paint().apply { color = fills[0].copy(alpha = 0.12f).toArgb() }
                canvas.drawPath(body, p)
                val g1 = paint().apply {
                    style = Paint.Style.STROKE; strokeWidth = 7f * s; strokeJoin = Paint.Join.ROUND
                    color = glow.copy(alpha = 0.55f).toArgb(); maskFilter = BlurMaskFilter(size * 0.06f, BlurMaskFilter.Blur.NORMAL)
                }
                canvas.drawPath(body, g1)
                val g2 = paint().apply {
                    style = Paint.Style.STROKE; strokeWidth = 4f * s; strokeJoin = Paint.Join.ROUND
                    color = glow.toArgb(); maskFilter = BlurMaskFilter(size * 0.02f, BlurMaskFilter.Blur.NORMAL)
                }
                canvas.drawPath(body, g2)
                outline(core, 2.6f)
                drawDetail(core)
            }
            PieceStyle.TONAL -> {
                shadow(Color.Black.copy(alpha = 0.25f), size * 0.025f, 0f, size * 0.02f)
                fill(fills)
                outline(stroke, 3f)
                drawDetail(detailColor)
            }
            PieceStyle.FLAT -> {
                fill(fills)
                outline(stroke, 3f)
                drawDetail(detailColor)
            }
            PieceStyle.MARBLE -> {
                shadow(glow, size * 0.03f, 0f, size * 0.035f)
                fill(fills, diagonal = true)
                drawVeins(canvas, body, white, left, top, s)
                val gold = LinearGradient(left, top, right, bottom,
                    intArrayOf(0xFFFFF1B8.toInt(), 0xFFD4A73C.toInt(), 0xFF8A6414.toInt()), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
                outline(stroke, 3.5f, gold)
                drawDetail(detailColor, LinearGradient(left, top, right, bottom,
                    intArrayOf(0xFFFFF1B8.toInt(), 0xFFD4A73C.toInt(), 0xFF8A6414.toInt()), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP))
            }
            PieceStyle.PIXEL -> Unit
        }
        return bmp
    }

    private fun drawVeins(canvas: Canvas, clip: Path, white: Boolean, left: Float, top: Float, s: Float) {
        canvas.save()
        canvas.clipPath(clip)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.9f * s
            color = if (white) 0x40A09080 else 0x50D4A73C
        }
        val v = Path()
        v.moveTo(left + 20 * s, top + 30 * s); v.cubicTo(left + 45 * s, top + 40 * s, left + 40 * s, top + 60 * s, left + 75 * s, top + 70 * s)
        v.moveTo(left + 60 * s, top + 20 * s); v.cubicTo(left + 55 * s, top + 45 * s, left + 70 * s, top + 55 * s, left + 62 * s, top + 85 * s)
        canvas.drawPath(v, p)
        canvas.restore()
    }

    /** 8-bit version: rasterise the shape on a 16 x 16 grid, add highlight, shade and outline, then scale up without smoothing. */
    private fun renderPixel(theme: ChessTheme, piece: Int, size: Int, out: Bitmap) {
        val n = 16
        val type = typeOf(piece)
        val white = colorOf(piece) == WHITE
        val mask = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        val c = Canvas(mask)
        val m = Matrix().apply { setScale((n - 2) / 100f, n / 100f); postTranslate(1f, 0f) }
        val body = Path(PieceShapes.body(type)).apply { transform(m) }
        c.drawPath(body, Paint().apply { color = 0xFF000000.toInt() })
        val dmask = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        PieceShapes.detail(type)?.let { d ->
            val dp = Path(d).apply { transform(m) }
            Canvas(dmask).drawPath(dp, Paint().apply {
                color = 0xFF000000.toInt()
                if (PieceShapes.detailIsStroke(type)) { style = Paint.Style.STROKE; strokeWidth = 0.9f }
            })
        }
        fun on(x: Int, y: Int) = x in 0 until n && y in 0 until n && (mask.getPixel(x, y) ushr 24) > 110
        val fills = if (white) theme.whiteFill else theme.blackFill
        val base = fills[0].toArgb()
        val hi = fills.getOrElse(1) { fills[0] }.toArgb()
        val shade = fills.getOrElse(2) { fills[0] }.toArgb()
        val outline = (if (white) theme.whiteStroke else theme.blackStroke).toArgb()
        val small = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        for (y in 0 until n) for (x in 0 until n) {
            if (on(x, y)) {
                var col = base
                if (!on(x - 1, y) || !on(x, y - 1)) col = hi
                if (!on(x + 1, y) || !on(x, y + 1)) col = shade
                if ((dmask.getPixel(x, y) ushr 24) > 110) col = outline
                small.setPixel(x, y, col)
            } else if (on(x - 1, y) || on(x + 1, y) || on(x, y - 1) || on(x, y + 1)) {
                small.setPixel(x, y, outline)
            }
        }
        val canvas = Canvas(out)
        val inset = (size * 0.06f).toInt()
        val dst = android.graphics.Rect(inset, inset, size - inset, size - inset)
        canvas.drawBitmap(small, null, dst, Paint().apply { isFilterBitmap = false; isAntiAlias = false })
        mask.recycle(); dmask.recycle(); small.recycle()
    }
}
