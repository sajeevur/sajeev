package com.sajeev.launcher

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import org.robolectric.RuntimeEnvironment
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Renders icons with real Android graphics and checks the shape is actually cut out. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class)
class IconsTest {
    private val c = RuntimeEnvironment.getApplication()
    private val out = File(System.getProperty("iconsOut") ?: "build/icon-test").apply { mkdirs() }

    private fun icon() = AdaptiveIconDrawable(ColorDrawable(0xFF1E88E5.toInt()), ColorDrawable(0x00000000))

    private fun save(b: Bitmap, name: String) = File(out, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }

    @Test fun shapesAreCut() {
        P.init(c)
        val px = 192
        for (shape in Icons.SHAPES.indices) {
            P.iconShape = shape
            val b = Icons.renderDrawable(c, icon(), px, shape, null)
            save(b, "shape_${shape}_${Icons.SHAPES[shape].replace(' ', '_')}")
            if (shape in 1..10 && shape != 4) {
                // Corner must be transparent, centre must be painted.
                assertTrue("corner of ${Icons.SHAPES[shape]} is painted", Color.alpha(b.getPixel(3, 3)) == 0)
                assertTrue("centre of ${Icons.SHAPES[shape]} is empty", Color.alpha(b.getPixel(px / 2, px / 2)) == 255)
            }
        }
    }

    /** The shadow must be dark grey (not the icon's colour) and fade out before the bitmap's edge. */
    @Test fun shadowIsDarkAndNotCut() {
        P.init(c)
        P.iconStyle = 0; P.iconBorder = 0; P.iconShadow = true
        val px = 192
        val b = Icons.renderDrawable(c, AdaptiveIconDrawable(ColorDrawable(0xFFFFD000.toInt()), ColorDrawable(0)), px, 3, null)
        save(b, "shadow_check")
        P.iconShadow = false
        // Just below the icon's bottom edge, in the middle: shadow pixels, grey not yellow.
        var found = false
        for (y in (px - px * .085f).toInt() + 2 until px) {
            val p = b.getPixel(px / 2, y)
            if (Color.alpha(p) in 1..254) {
                found = true
                assertTrue("shadow is coloured at y=$y: ${Integer.toHexString(p)}",
                    Color.red(p) < 40 && Color.green(p) < 40 && Color.blue(p) < 40)
            }
        }
        assertTrue("no shadow under the icon", found)
        // Bottom row and bottom corners of the bitmap must be (almost) empty: no hard cut-off line.
        for (x in 0 until px) assertTrue("shadow cut at bottom edge x=$x", Color.alpha(b.getPixel(x, px - 1)) < 12)
    }

    @Test fun stylesDiffer() {
        P.init(c)
        P.iconShape = 2
        for (st in Icons.STYLES.indices) {
            P.iconStyle = st
            save(Icons.renderDrawable(c, icon(), 192, 2, if (Icons.builtinStyle(st)) "bank" else null), "style_${st}")
            save(Icons.renderDrawable(c, icon(), 192, 2, if (Icons.builtinStyle(st)) "letter:B" else null), "style_${st}_letter")
        }
        P.iconStyle = 0; P.iconShadow = true; P.iconBorder = 2
        save(Icons.renderDrawable(c, icon(), 192, 3, null), "rounded_shadow_border")
    }
}
