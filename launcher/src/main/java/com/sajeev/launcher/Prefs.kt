package com.sajeev.launcher

import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences

/** All settings in one place. Apps are identified by "pkg/.Activity#userSerial" keys. */
object P {
    private lateinit var sp: SharedPreferences
    /** Bumped on every change so the home screen knows to re-apply settings. */
    var version = 0; private set

    // Held strongly: SharedPreferences only keeps a weak reference to listeners.
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> version++ }

    fun init(c: Context) {
        sp = c.getSharedPreferences("launcher", Context.MODE_PRIVATE)
        sp.registerOnSharedPreferenceChangeListener(listener)
    }

    private fun int(k: String, d: Int) = sp.getInt(k, d)
    private fun bool(k: String, d: Boolean) = sp.getBoolean(k, d)
    private fun putInt(k: String, v: Int) = sp.edit().putInt(k, v).apply()
    private fun putBool(k: String, v: Boolean) = sp.edit().putBoolean(k, v).apply()

    // Look
    var columns get() = int("columns", 5); set(v) = putInt("columns", v)
    var iconDp get() = int("iconDp", 54); set(v) = putInt("iconDp", v)
    var rowGap get() = int("rowGap", 16); set(v) = putInt("rowGap", v)          // dp between icon rows
    var labels get() = bool("labels", true); set(v) = putBool("labels", v)
    var blur get() = bool("blur", true); set(v) = putBool("blur", v)
    var dim get() = int("dim", 45); set(v) = putInt("dim", v)          // drawer darkness %
    var clock get() = bool("clock", true); set(v) = putBool("clock", v)
    var autoKeyboard get() = bool("autoKeyboard", false); set(v) = putBool("autoKeyboard", v)
    var homeDim get() = int("homeDim", 0); set(v) = putInt("homeDim", v)        // home darkening %
    var dockAlpha get() = int("dockAlpha", 18); set(v) = putInt("dockAlpha", v) // dock glass opacity %
    var searchPos get() = int("searchPos", SEARCH_BOTTOM); set(v) = putInt("searchPos", v)
    var groupsJson: String get() = sp.getString("groups", "[]") ?: "[]"; set(v) = sp.edit().putString("groups", v).apply()
    var haptics get() = bool("haptics", true); set(v) = putBool("haptics", v)

    // Gestures
    var doubleTapLock get() = bool("doubleTapLock", true); set(v) = putBool("doubleTapLock", v)
    var swipeDownShade get() = bool("swipeDown", true); set(v) = putBool("swipeDown", v)

    // Protection
    var protectSettings get() = bool("protectSettings", false); set(v) = putBool("protectSettings", v)
    var lockLayout get() = bool("lockLayout", false); set(v) = putBool("lockLayout", v)
    var relockSec get() = int("relockSec", 0); set(v) = putInt("relockSec", v)
    var pinHash: String? get() = sp.getString("pinHash", null); set(v) = sp.edit().putString("pinHash", v).apply()
    var pinSalt: String? get() = sp.getString("pinSalt", null); set(v) = sp.edit().putString("pinSalt", v).apply()
    var firstRunDone get() = bool("firstRun", false); set(v) = putBool("firstRun", v)

    // App sets and lists
    fun set(name: String): MutableSet<String> = HashSet(sp.getStringSet(name, emptySet()) ?: emptySet())
    fun putSet(name: String, s: Set<String>) = sp.edit().putStringSet(name, HashSet(s)).apply()
    fun list(name: String): MutableList<String> =
        (sp.getString(name, "") ?: "").split('\n').filter { it.isNotEmpty() }.toMutableList()
    fun putList(name: String, l: List<String>) = sp.edit().putString(name, l.distinct().joinToString("\n")).apply()

    val hidden get() = set("hidden")
    /** Hidden by hand + hidden right now by a schedule. */
    fun hiddenNow(): Set<String> = hidden + Schedules.hiddenNow()
    val locked get() = set("locked")
    fun isHidden(key: String) = hidden.contains(key)
    fun isLocked(key: String) = locked.contains(key)
    fun toggleSet(name: String, key: String, on: Boolean) = putSet(name, set(name).apply { if (on) add(key) else remove(key) })

    /** Packages that have at least one locked icon (the lock service works per package). */
    fun lockedPackages(): Set<String> = locked.mapNotNull { pkgOf(it) }.toSet()
    fun pkgOf(key: String): String? = ComponentName.unflattenFromString(key.substringBefore('#'))?.packageName

    const val SEARCH_BOTTOM = 0
    const val SEARCH_TOP = 1
    const val SEARCH_HIDDEN = 2
    const val HOME = "home"
    const val DOCK = "dock"
    const val DOCK_MAX = 5
}
