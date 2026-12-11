package com.sajeev.launcher

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.BatteryManager
import android.text.format.DateFormat
import android.view.View
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Home-screen clock drawn by Launcher: digital, analogue, stacked or word style. */
class ClockView(c: Context) : View(c) {
    companion object {
        const val DIGITAL = 0; const val ANALOG = 1; const val STACKED = 2; const val WORD = 3; const val OFF = 4
        val STYLES = listOf("Digital", "Analogue", "Stacked", "Words", "Off")
        val DIALS = listOf("Minimal", "Ticks", "Numbers")
        val POSITIONS = listOf("Top left", "Top centre", "Centre")
        val DATE_FORMATS = listOf("Wednesday, 9 December", "Wed, 9 Dec", "Numeric (09/12)", "Hidden")
        val HOURS = listOf("Follow phone", "12-hour", "24-hour")

        private val ONES = listOf("", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten",
            "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen")
        private val TENS = listOf("", "", "twenty", "thirty", "forty", "fifty")

        fun is24(c: Context) = when (P.clock24) { 1 -> false; 2 -> true; else -> DateFormat.is24HourFormat(c) }

        fun dateText(c: Context): String? {
            val now = Date()
            return when (P.dateFmt) {
                0 -> SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(now)
                1 -> SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(now)
                2 -> DateFormat.getDateFormat(c).format(now)
                else -> null
            }
        }

        /** "⏰ Thu 07:00 · 🔋 78%" (each part optional). */
        fun infoText(c: Context): String? {
            val parts = ArrayList<String>()
            if (P.showAlarm) c.getSystemService(AlarmManager::class.java).nextAlarmClock?.let {
                val pat = if (is24(c)) "EEE HH:mm" else "EEE h:mm a"
                parts += "⏰ " + SimpleDateFormat(pat, Locale.getDefault()).format(Date(it.triggerTime))
            }
            if (P.showBattery) {
                val i = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                val lvl = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
                val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
                val charging = (i?.getIntExtra(BatteryManager.EXTRA_STATUS, 0) ?: 0) == BatteryManager.BATTERY_STATUS_CHARGING
                if (lvl >= 0) parts += (if (charging) "⚡ " else "🔋 ") + "${lvl * 100 / scale}%"
            }
            return parts.takeIf { it.isNotEmpty() }?.joinToString("   ·   ")
        }
    }

    private val cal = Calendar.getInstance()
    private val text = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val ticker = Runnable { invalidate(); schedule() }
    private var running = false
    /** Centre the drawing horizontally (else left-aligned). */
    var centered = false

    private fun sp(v: Float) = v * resources.displayMetrics.scaledDensity
    private fun dp(v: Float) = v * resources.displayMetrics.density
    private fun color() = Ui.color(context, P.clockColor)
    private fun shadowFor(col: Int) = if (Color.luminance(col) < 0.4f) 0x66FFFFFF else 0x88000000.toInt()
    private fun needsSeconds() = P.clockSeconds && (P.clockStyle == DIGITAL || P.clockStyle == ANALOG)

    private fun setupText(sizeSp: Float) {
        text.typeface = Ui.font(P.clockFont, P.clockWeight)
        text.textSize = sp(sizeSp)
        val col = color()
        text.color = col
        text.setShadowLayer(dp(6f), 0f, dp(2f), shadowFor(col))
    }

    /** Lines of text for the text styles. */
    private fun lines(): List<String> {
        cal.timeInMillis = System.currentTimeMillis()
        val h24 = cal.get(Calendar.HOUR_OF_DAY); val m = cal.get(Calendar.MINUTE); val s = cal.get(Calendar.SECOND)
        val is24 = is24(context)
        val h = if (is24) h24 else (if (h24 % 12 == 0) 12 else h24 % 12)
        val hh = if (is24) "%02d".format(h) else h.toString()
        return when (P.clockStyle) {
            STACKED -> listOf("%02d".format(if (is24) h24 else h), "%02d".format(m))
            WORD -> {
                val h12 = if (h24 % 12 == 0) 12 else h24 % 12
                val hw = ONES[h12].replaceFirstChar { it.uppercase() }
                val mw = when {
                    m == 0 -> "o'clock"
                    m < 10 -> "oh " + ONES[m]
                    m < 20 -> ONES[m]
                    else -> TENS[m / 10] + (if (m % 10 != 0) "-" + ONES[m % 10] else "")
                }
                listOf(hw, mw)
            }
            else -> listOf(hh + ":" + "%02d".format(m) + if (P.clockSeconds) ":%02d".format(s) else "")
        }
    }

    private fun lineSize() = when (P.clockStyle) {
        STACKED -> P.clockSize * 1.05f
        WORD -> P.clockSize * 0.55f
        else -> P.clockSize.toFloat()
    }

    override fun onMeasure(wSpec: Int, hSpec: Int) {
        val w = MeasureSpec.getSize(wSpec)
        val h = when (P.clockStyle) {
            OFF -> 0
            ANALOG -> dp(P.clockSize * 1.9f).toInt().coerceAtMost(w)
            else -> {
                setupText(lineSize())
                val fm = text.fontMetrics
                val one = fm.descent - fm.ascent
                val n = lines().size
                (one * n - (n - 1) * one * 0.12f + dp(4f)).toInt()
            }
        }
        setMeasuredDimension(w, h)
    }

    override fun onDraw(cv: Canvas) {
        when (P.clockStyle) {
            OFF -> return
            ANALOG -> drawAnalog(cv)
            else -> {
                setupText(lineSize())
                val fm = text.fontMetrics
                val one = fm.descent - fm.ascent
                var y = -fm.ascent
                lines().forEach { l ->
                    val x = if (centered) (width - text.measureText(l)) / 2f else 0f
                    cv.drawText(l, x, y, text)
                    y += one * 0.88f
                }
            }
        }
    }

    private fun drawAnalog(cv: Canvas) {
        cal.timeInMillis = System.currentTimeMillis()
        val d = min(width, height).toFloat()
        val r = d / 2f - dp(4f)
        val cx = if (centered) width / 2f else d / 2f
        val cy = height / 2f
        val col = color()
        val sh = shadowFor(col)

        // Face: soft glass disc.
        line.style = Paint.Style.FILL
        line.color = 0x1FFFFFFF
        line.clearShadowLayer()
        cv.drawCircle(cx, cy, r, line)

        line.color = col
        line.setShadowLayer(dp(3f), 0f, dp(1f), sh)
        when (P.dialStyle) {
            0 -> for (i in 0 until 4) {   // minimal: four dots
                val a = Math.toRadians(i * 90.0 - 90)
                cv.drawCircle(cx + (r * .86f) * cos(a).toFloat(), cy + (r * .86f) * sin(a).toFloat(), r * .035f, line)
            }
            1 -> for (i in 0 until 60) {   // ticks
                val a = Math.toRadians(i * 6.0 - 90)
                val big = i % 5 == 0
                line.strokeWidth = if (big) r * .035f else r * .012f
                line.alpha = if (big) 255 else 140
                val r1 = r * (if (big) .80f else .86f); val r2 = r * .92f
                cv.drawLine(cx + r1 * cos(a).toFloat(), cy + r1 * sin(a).toFloat(), cx + r2 * cos(a).toFloat(), cy + r2 * sin(a).toFloat(), line)
            }
            else -> {   // numbers
                text.typeface = Ui.font(P.clockFont, 3.coerceAtLeast(P.clockWeight))
                text.textSize = r * .2f; text.color = col; text.setShadowLayer(dp(3f), 0f, dp(1f), sh)
                for (i in 1..12) {
                    val a = Math.toRadians(i * 30.0 - 90)
                    val s = i.toString()
                    val x = cx + r * .78f * cos(a).toFloat() - text.measureText(s) / 2
                    val y = cy + r * .78f * sin(a).toFloat() - (text.descent() + text.ascent()) / 2
                    cv.drawText(s, x, y, text)
                }
            }
        }
        line.alpha = 255

        val sec = cal.get(Calendar.SECOND)
        val min = cal.get(Calendar.MINUTE) + sec / 60f
        val hr = cal.get(Calendar.HOUR) + min / 60f
        fun hand(angleDeg: Float, len: Float, w: Float, c: Int) {
            val a = Math.toRadians(angleDeg - 90.0)
            line.color = c; line.strokeWidth = w
            cv.drawLine(cx - len * .12f * cos(a).toFloat(), cy - len * .12f * sin(a).toFloat(),
                cx + len * cos(a).toFloat(), cy + len * sin(a).toFloat(), line)
        }
        line.style = Paint.Style.STROKE
        hand(hr * 30f, r * .5f, r * .075f, col)
        hand(min * 6f, r * .74f, r * .05f, col)
        if (P.clockSeconds) hand(sec * 6f, r * .82f, r * .018f, Ui.accent(context))
        line.style = Paint.Style.FILL
        line.color = if (P.clockSeconds) Ui.accent(context) else col
        cv.drawCircle(cx, cy, r * .06f, line)
    }

    /** Settings changed: new size/style. */
    fun refresh() { requestLayout(); invalidate(); if (running) schedule() }

    private fun schedule() {
        removeCallbacks(ticker)
        if (!running) return
        val now = System.currentTimeMillis()
        val delay = if (needsSeconds()) 1000 - now % 1000 else 60_000 - now % 60_000
        postDelayed(ticker, delay + 5)
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        running = isVisible
        if (isVisible) { invalidate(); schedule() } else removeCallbacks(ticker)
    }

    override fun onDetachedFromWindow() { running = false; removeCallbacks(ticker); super.onDetachedFromWindow() }
}
