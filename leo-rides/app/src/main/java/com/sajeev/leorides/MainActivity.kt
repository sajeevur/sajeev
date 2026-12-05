package com.sajeev.leorides

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewAssetLoader
import java.util.Locale

/**
 * Leo Rides: the whole game is an offline HTML5 canvas game in assets/index.html.
 * This activity hosts it full screen and adds vibration, back-button and pause handling.
 */
class MainActivity : Activity() {
    private lateinit var web: WebView
    private var cutL = 0f
    private var cutR = 0f
    private var cutT = 0f
    private var cutB = 0f
    private var tts: TextToSpeech? = null
    @Volatile private var ttsReady = false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= 28) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }

        val loader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()

        web = WebView(this)
        web.setBackgroundColor(Color.rgb(0x62, 0xBF, 0xF2))
        web.isHapticFeedbackEnabled = false
        web.overScrollMode = View.OVER_SCROLL_NEVER
        with(web.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = false
            allowContentAccess = false
            setSupportZoom(false)
            builtInZoomControls = false
            textZoom = 100
            cacheMode = WebSettings.LOAD_NO_CACHE
        }
        web.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                loader.shouldInterceptRequest(request.url)

            override fun onPageFinished(view: WebView, url: String) = pushInsets()
        }
        web.addJavascriptInterface(Bridge(), "LeoNative")
        web.setOnApplyWindowInsetsListener { v, insets ->
            if (Build.VERSION.SDK_INT >= 28) {
                val c = insets.displayCutout
                val d = resources.displayMetrics.density
                cutL = (c?.safeInsetLeft ?: 0) / d
                cutR = (c?.safeInsetRight ?: 0) / d
                cutT = (c?.safeInsetTop ?: 0) / d
                cutB = (c?.safeInsetBottom ?: 0) / d
                pushInsets()
            }
            v.onApplyWindowInsets(insets)
        }
        tts = TextToSpeech(this) { st ->
            if (st == TextToSpeech.SUCCESS) {
                val r = tts?.setLanguage(Locale.US) ?: TextToSpeech.LANG_NOT_SUPPORTED
                if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) tts?.setLanguage(Locale.getDefault())
                ttsReady = true
            }
        }
        web.clearCache(true)
        setContentView(web)
        hideBars()
        web.loadUrl("https://appassets.androidplatform.net/assets/index.html")
    }

    private fun pushInsets() {
        web.evaluateJavascript(
            "(function(s){s.setProperty('--sl','${cutL}px');s.setProperty('--sr','${cutR}px');" +
                "s.setProperty('--st','${cutT}px');s.setProperty('--sb','${cutB}px')})(document.documentElement.style)",
            null
        )
    }

    @Suppress("DEPRECATION")
    private fun hideBars() {
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.let {
                it.hide(WindowInsets.Type.systemBars())
                it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN)
        }
    }

    inner class Bridge {
        @JavascriptInterface
        fun vibrate(ms: Int) {
            val v: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
                (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (v == null || !v.hasVibrator()) return
            v.vibrate(VibrationEffect.createOneShot(ms.coerceIn(5, 400).toLong(), VibrationEffect.DEFAULT_AMPLITUDE))
        }

        @JavascriptInterface
        fun exit() = runOnUiThread { finish() }

        /** Dad's (and the kids') voice: Android text to speech with a per-character pitch and rate. */
        @JavascriptInterface
        fun speak(text: String, pitch: Float, rate: Float) {
            val t = tts ?: return
            if (!ttsReady) return
            t.setPitch(pitch.coerceIn(0.5f, 2f))
            t.setSpeechRate(rate.coerceIn(0.5f, 2f))
            t.speak(text.take(200), TextToSpeech.QUEUE_FLUSH, null, "leo")
        }

        @JavascriptInterface
        fun hasVoice(): Boolean = ttsReady

        @JavascriptInterface
        fun stopVoice() {
            tts?.stop()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideBars()
    }

    override fun onPause() {
        tts?.stop()
        web.evaluateJavascript("window.leoPause&&window.leoPause()", null)
        web.onPause()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        web.onResume()
        web.evaluateJavascript("window.leoResume&&window.leoResume()", null)
        hideBars()
    }

    @Deprecated("Handled by the game page")
    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        web.evaluateJavascript("window.leoBack?window.leoBack():false") { handled ->
            if (handled != "true") finish()
        }
    }

    override fun onDestroy() {
        tts?.shutdown()
        web.destroy()
        super.onDestroy()
    }
}
