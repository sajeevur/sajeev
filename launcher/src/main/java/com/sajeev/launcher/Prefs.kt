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
    // Icons
    var iconShape get() = int("iconShape", 0); set(v) = putInt("iconShape", v)
    var iconCorner get() = int("iconCorner", 28); set(v) = putInt("iconCorner", v)   // % for rounded square
    var iconStyle get() = int("iconStyle", 0); set(v) = putInt("iconStyle", v)
    var iconBg get() = int("iconBg", 0); set(v) = putInt("iconBg", v)
    var iconBorder get() = int("iconBorder", 0); set(v) = putInt("iconBorder", v)
    var iconShadow get() = bool("iconShadow", false); set(v) = putBool("iconShadow", v)
    var iconPad get() = int("iconPad", 0); set(v) = putInt("iconPad", v)              // % smaller art

    // App names
    var labelsHome get() = bool("labelsHome", true); set(v) = putBool("labelsHome", v)
    var labelsDock get() = bool("labelsDock", false); set(v) = putBool("labelsDock", v)
    var labelFont get() = int("labelFont", 0); set(v) = putInt("labelFont", v)
    var labelWeight get() = int("labelWeight", 2); set(v) = putInt("labelWeight", v)
    var labelSize get() = int("labelSize", 12); set(v) = putInt("labelSize", v)
    var labelColor get() = int("labelColor", 0); set(v) = putInt("labelColor", v)
    var labelShadow get() = bool("labelShadow", true); set(v) = putBool("labelShadow", v)
    var labelLines get() = int("labelLines", 1); set(v) = putInt("labelLines", v)

    // Clock & date
    var clockStyle get() = int("clockStyle", 0); set(v) = putInt("clockStyle", v)
    var dialStyle get() = int("dialStyle", 1); set(v) = putInt("dialStyle", v)
    var clockFont get() = int("clockFont", 0); set(v) = putInt("clockFont", v)
    var clockWeight get() = int("clockWeight", 0); set(v) = putInt("clockWeight", v)
    var clockSize get() = int("clockSize", 78); set(v) = putInt("clockSize", v)
    var clockColor get() = int("clockColor", 0); set(v) = putInt("clockColor", v)
    var clockPos get() = int("clockPos", 0); set(v) = putInt("clockPos", v)
    var dateFmt get() = int("dateFmt", 0); set(v) = putInt("dateFmt", v)
    var clock24 get() = int("clock24", 0); set(v) = putInt("clock24", v)              // 0 phone, 1 12h, 2 24h
    var clockSeconds get() = bool("clockSeconds", false); set(v) = putBool("clockSeconds", v)
    var showAlarm get() = bool("showAlarm", true); set(v) = putBool("showAlarm", v)
    var showBattery get() = bool("showBattery", false); set(v) = putBool("showBattery", v)

    // Per-app changes
    fun nameOverride(key: String): String? = sp.getString("name:$key", null)
    fun setNameOverride(key: String, v: String?) =
        sp.edit().apply { if (v.isNullOrBlank()) remove("name:$key") else putString("name:$key", v.trim()) }.apply()
    /** null = automatic, "orig" = the app's own icon, otherwise a built-in glyph id. */
    fun iconOverride(key: String): String? = sp.getString("icon:$key", null)
    fun setIconOverride(key: String, v: String?) =
        sp.edit().apply { if (v == null) remove("icon:$key") else putString("icon:$key", v) }.apply()
    fun shapeOverride(key: String): Int = sp.getInt("shape:$key", -1)
    fun setShapeOverride(key: String, v: Int) =
        sp.edit().apply { if (v < 0) remove("shape:$key") else putInt("shape:$key", v) }.apply()

    // Backup (PIN is never exported)
    private val noBackup = setOf("pinHash", "pinSalt", "firstRun")

    fun exportJson(): String {
        val prefs = org.json.JSONObject()
        sp.all.forEach { (k, v) ->
            if (k in noBackup || v == null) return@forEach
            val o = org.json.JSONObject()
            when (v) {
                is Int -> o.put("t", "i").put("v", v)
                is Boolean -> o.put("t", "b").put("v", v)
                is Long -> o.put("t", "l").put("v", v)
                is Float -> o.put("t", "f").put("v", v.toDouble())
                is String -> o.put("t", "s").put("v", v)
                is Set<*> -> o.put("t", "set").put("v", org.json.JSONArray(v.map { it.toString() }))
                else -> return@forEach
            }
            prefs.put(k, o)
        }
        return org.json.JSONObject().put("app", "com.sajeev.launcher").put("v", 1).put("prefs", prefs).toString(2)
    }

    /** Replaces all settings with the backup (keeps the PIN). Throws on a bad file. */
    fun importJson(text: String) {
        val root = org.json.JSONObject(text)
        require(root.optString("app") == "com.sajeev.launcher") { "Not a Launcher backup" }
        val prefs = root.getJSONObject("prefs")
        val e = sp.edit()
        sp.all.keys.filter { it !in noBackup }.forEach { e.remove(it) }
        prefs.keys().forEach { k ->
            if (k in noBackup) return@forEach
            val o = prefs.getJSONObject(k)
            when (o.getString("t")) {
                "i" -> e.putInt(k, o.getInt("v"))
                "b" -> e.putBoolean(k, o.getBoolean("v"))
                "l" -> e.putLong(k, o.getLong("v"))
                "f" -> e.putFloat(k, o.getDouble("v").toFloat())
                "s" -> e.putString(k, o.getString("v"))
                "set" -> e.putStringSet(k, o.getJSONArray("v").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() })
            }
        }
        e.putBoolean("firstRun", true)
        e.commit()
    }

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
