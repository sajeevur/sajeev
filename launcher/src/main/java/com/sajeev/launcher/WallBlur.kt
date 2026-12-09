package com.sajeev.launcher

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Environment
import java.util.concurrent.Executors

/**
 * Our own wallpaper blur: works on every phone, even where Android's window blur is off (many Motos).
 * Android 13+ only lets apps read the wallpaper with "All files access"; without it we fall back to a tint.
 */
object WallBlur {
    private val exec = Executors.newSingleThreadExecutor()
    @Volatile var bitmap: Bitmap? = null; private set

    fun hasAccess() = runCatching { Environment.isExternalStorageManager() }.getOrDefault(false)

    fun load(c: Context, done: (Bitmap?) -> Unit) {
        val ctx = c.applicationContext
        exec.execute {
            val b = try { make(ctx) } catch (e: Throwable) { null }
            bitmap = b
            android.os.Handler(android.os.Looper.getMainLooper()).post { done(b) }
        }
    }

    private fun make(c: Context): Bitmap? {
        if (!hasAccess()) return null
        val d = WallpaperManager.getInstance(c).drawable ?: return null   // null for most live wallpapers
        val dm = c.resources.displayMetrics
        // Small copy at screen aspect ratio (centre crop, like the home screen shows it), then blur it.
        val w = 72; val h = (72f * dm.heightPixels / dm.widthPixels).toInt()
        val iw = d.intrinsicWidth.coerceAtLeast(1); val ih = d.intrinsicHeight.coerceAtLeast(1)
        val scale = maxOf(w.toFloat() / iw, h.toFloat() / ih)
        val sw = (iw * scale).toInt(); val sh = (ih * scale).toInt()
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        d.setBounds((w - sw) / 2, (h - sh) / 2, (w - sw) / 2 + sw, (h - sh) / 2 + sh)
        d.draw(Canvas(out))
        repeat(3) { boxBlur(out, 3) }
        return out
    }

    private fun boxBlur(b: Bitmap, r: Int) {
        val w = b.width; val h = b.height
        val px = IntArray(w * h); b.getPixels(px, 0, w, 0, 0, w, h)
        val tmp = IntArray(w * h)
        fun pass(src: IntArray, dst: IntArray, len: Int, lines: Int, step: Int, lineStep: Int) {
            for (l in 0 until lines) {
                val base = l * lineStep
                for (i in 0 until len) {
                    var a = 0; var rr = 0; var g = 0; var bb = 0; var n = 0
                    for (k in -r..r) {
                        val j = i + k; if (j < 0 || j >= len) continue
                        val p = src[base + j * step]
                        a += p ushr 24; rr += (p shr 16) and 255; g += (p shr 8) and 255; bb += p and 255; n++
                    }
                    dst[base + i * step] = ((a / n) shl 24) or ((rr / n) shl 16) or ((g / n) shl 8) or (bb / n)
                }
            }
        }
        pass(px, tmp, w, h, 1, w)      // horizontal
        pass(tmp, px, h, w, w, 1)      // vertical
        b.setPixels(px, 0, w, 0, 0, w, h)
    }
}
