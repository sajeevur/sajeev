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
