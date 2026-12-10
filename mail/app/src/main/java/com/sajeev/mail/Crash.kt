package com.sajeev.mail

import android.content.Context
import java.io.File

/**
 * If Mail ever crashes, what went wrong is kept on the phone (never sent anywhere). The next time Mail opens it
 * says so once, with a button to copy the details for the developer.
 */
object Crash {
    @Volatile private var installed = false
    /** Checked once per start of the app. */
    @Volatile private var checked = false

    private fun file(c: Context) = File(c.filesDir, "last-crash.txt")

    /** Starts keeping crash details (once; the system's own crash handling still runs after). */
    fun install(c: Context) {
        if (installed) return
        installed = true
        val app = c.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching { file(app).writeText(report(app, t, e)) }
            previous?.uncaughtException(t, e)
        }
    }

    private fun report(c: Context, t: Thread, e: Throwable): String {
        val version = runCatching { c.packageManager.getPackageInfo(c.packageName, 0).versionName }.getOrNull() ?: "?"
        val trace = java.io.StringWriter().also { e.printStackTrace(java.io.PrintWriter(it)) }.toString()
        // Email addresses can turn up in error messages: they're left out.
        val clean = trace.replace(Regex("[\\w.%+-]+@[\\w-]+(\\.[\\w-]+)+"), "[address]")
        return "Mail $version · Android ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT}) · " +
            "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}\n" +
            java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).format(java.util.Date()) + " · ${t.name}\n\n" +
            clean.take(12_000)
    }

    /** The details of a crash since the app last opened, once (null if there was none). */
    fun take(c: Context): String? {
        if (checked) return null
        checked = true
        val f = file(c)
        if (!f.exists()) return null
        return runCatching { f.readText() }.getOrNull().also { f.delete() }?.ifBlank { null }
    }
}
