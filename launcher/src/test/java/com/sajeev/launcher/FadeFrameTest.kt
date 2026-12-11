package com.sajeev.launcher

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import android.widget.FrameLayout
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The drawer edge fade: transparent at the very edge, smooth ramp, untouched in the middle, undistorted. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class)
class FadeFrameTest {
    private fun render(up: Boolean, down: Boolean): Bitmap {
        val c = RuntimeEnvironment.getApplication()
        val f = FadeFrame(c, 40f, { up }, { down })
        // Child: red top half, blue bottom half; a squash would move the colour boundary.
        f.addView(object : View(c) {
            override fun onDraw(cv: Canvas) {
                cv.drawColor(Color.RED); cv.clipRect(0, height / 2, width, height); cv.drawColor(Color.BLUE)
            }
        }, FrameLayout.LayoutParams(-1, -1))
        f.measure(View.MeasureSpec.makeMeasureSpec(100, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY))
        f.layout(0, 0, 100, 400)
        return Bitmap.createBitmap(100, 400, Bitmap.Config.ARGB_8888).also { f.draw(Canvas(it)) }
    }

    @Test fun fades() {
        val b = render(up = true, down = true)
        File("build/icon-test").mkdirs(); File("build/icon-test/fade.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue("top edge not faded", Color.alpha(b.getPixel(50, 0)) < 20)
        assertTrue("bottom edge not faded", Color.alpha(b.getPixel(50, 399)) < 20)
        assertTrue("fade not gradual", Color.alpha(b.getPixel(50, 20)) in 90..170)
        assertTrue("middle changed", b.getPixel(50, 100) == Color.RED && b.getPixel(50, 300) == Color.BLUE)
        // Colours inside the fade keep their hue: no stripes or squashing.
        assertTrue("top fade wrong colour", Color.red(b.getPixel(50, 20)) > 200 && Color.blue(b.getPixel(50, 20)) == 0)
        assertTrue("bottom fade wrong colour", Color.blue(b.getPixel(50, 380)) > 200 && Color.red(b.getPixel(50, 380)) == 0)
        assertTrue("boundary moved", b.getPixel(50, 199) == Color.RED && b.getPixel(50, 200) == Color.BLUE)
    }

    @Test fun noFadeWhenNothingToScroll() {
        val b = render(up = false, down = false)
        assertTrue(b.getPixel(50, 0) == Color.RED && b.getPixel(50, 399) == Color.BLUE)
    }
}
