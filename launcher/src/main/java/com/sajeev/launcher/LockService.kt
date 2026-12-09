package com.sajeev.launcher

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager

/**
 * Optional accessibility service:
 *  - double-tap-to-lock and pull-down-shade gestures,
 *  - asks for fingerprint/PIN whenever a locked app comes to the front, however it was opened.
 * It only looks at which package is in front; it never reads screen content.
 */
class LockService : AccessibilityService() {
    companion object {
        var instance: LockService? = null; private set
        fun enabled(c: Context): Boolean {
            val s = Settings.Secure.getString(c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
            return s.split(':').any { it.startsWith(c.packageName + "/") }
        }
        fun lockScreen() = instance?.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) == true
        fun openShade() = instance?.performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS) == true
        /** Called after unlocking: the app is in front again even if no window event follows. */
        fun setFront(pkg: String) { instance?.front = pkg }
    }

    private var front: String? = null
    private var ignore = setOf<String>()
    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) { Guard.relockAll(); front = null }
    }

    override fun onServiceConnected() {
        instance = this
        registerReceiver(screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF))
        ignore = buildSet {
            add("com.android.systemui"); add("android")
            getSystemService(InputMethodManager::class.java).enabledInputMethodList.forEach { add(it.packageName) }
        }
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent) {
        if (e.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = e.packageName?.toString() ?: return
        if (pkg in ignore || pkg == front) return
        front?.let { Guard.left(it) }
        front = pkg
        if (pkg != packageName && pkg in P.lockedPackages() && !Guard.isUnlocked(pkg)) {
            startActivity(Intent(this, LockActivity::class.java)
                .putExtra(LockActivity.EXTRA_PKG, pkg)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS))
        }
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        instance = null
        runCatching { unregisterReceiver(screenOff) }
        super.onDestroy()
    }
}
