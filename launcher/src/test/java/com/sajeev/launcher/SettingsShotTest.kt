package com.sajeev.launcher

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File

/** Opens Settings with real graphics, searches it, and saves screenshots. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w411dp-h900dp-xxhdpi")
class SettingsShotTest {
    private val out = File(System.getProperty("iconsOut") ?: "build/icon-test").apply { mkdirs() }

    private fun shot(v: View, name: String) {
        v.measure(View.MeasureSpec.makeMeasureSpec(v.width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(v.height, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, v.width, v.height)
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(b))
        File(out, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun find(v: View, pred: (View) -> Boolean): View? {
        if (pred(v)) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) find(v.getChildAt(i), pred)?.let { return it }
        return null
    }

    private fun visibleTexts(v: View, acc: MutableList<String> = ArrayList()): List<String> {
        if (v.visibility != View.VISIBLE) return acc
        if (v is android.widget.TextView && v !is EditText) acc += v.text.toString()
        if (v is ViewGroup) for (i in 0 until v.childCount) visibleTexts(v.getChildAt(i), acc)
        return acc
    }

    @Test fun settingsSearch() {
        val c = RuntimeEnvironment.getApplication()
        P.init(c)
        val a = Robolectric.buildActivity(SettingsActivity::class.java).setup().get()
        ShadowLooper.idleMainLooper()
        val root = a.window.decorView
        shot(root, "settings_top")
        val search = find(root) { it is EditText } as EditText
        search.setText("search")
        ShadowLooper.idleMainLooper()
        shot(root, "settings_search")
        val texts = visibleTexts(root)
        assertTrue("drawer search option not found: $texts", texts.any { it == "App drawer search bar" })
        assertTrue("unrelated settings still shown: $texts", texts.none { it == "Icon size" || it == "Export settings" })
        search.setText("shape")
        ShadowLooper.idleMainLooper()
        val t2 = visibleTexts(root)
        assertTrue("shape not found: $t2", t2.any { it == "Shape" })
        search.setText("zzzz")
        ShadowLooper.idleMainLooper()
        assertTrue("no-match message missing", visibleTexts(root).contains("No settings match"))
    }
}
