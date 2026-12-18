package com.sajeev.firewall

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

/** Export / import app rules, strict mode and allowed IPs as a JSON file. */
object Backup {
    private val SETS = setOf("wifi", "mobile", "allow_wifi", "allow_mobile", "allow_ips", "screen_only")
    private val BOOLS = setOf("strict", "ask_new", "daily_on")
    private val INTS = setOf("screenoff_min", "daily_min")
    private const val SCHEDULES = "schedules"
    private val PKG = Regex("""^[A-Za-z0-9_]+(\.[A-Za-z0-9_]+)*$""")
    private const val MAX_BYTES = 2 * 1024 * 1024

    fun export(c: Context, uri: Uri) {
        val o = JSONObject().put("app", "firewall").put("version", 1)
        val prefs = JSONObject()
        c.getSharedPreferences(Rules.PREFS, Context.MODE_PRIVATE).all.forEach { (k, v) ->
            when {
                k in SETS && v is Set<*> -> prefs.put(k, JSONObject().put("set", JSONArray(v.map { it.toString() })))
                k in BOOLS && v is Boolean -> prefs.put(k, v)
                k in INTS && v is Int -> prefs.put(k, v)
                k == SCHEDULES && v is String -> prefs.put(k, v)
            }
        }
        o.put("prefs", prefs)
        c.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(o.toString(2).toByteArray()) }
    }

    /**
     * Returns the number of settings restored. Only known settings with the right type and a sane
     * value are accepted, and nothing is written unless the whole file checks out: a hand-edited or
     * foreign file must not be able to store a value the app would crash on every time it starts.
     */
    fun import(c: Context, uri: Uri): Int {
        val bytes = c.contentResolver.openInputStream(uri)!!.use { s ->
            val b = s.readNBytesCompat(MAX_BYTES + 1)
            require(b.size <= MAX_BYTES) { "File too large" }
            b
        }
        val o = JSONObject(bytes.toString(Charsets.UTF_8))
        require(o.optString("app") == "firewall") { "Not a Firewall backup" }
        val prefs = o.getJSONObject("prefs")
        val ed = c.getSharedPreferences(Rules.PREFS, Context.MODE_PRIVATE).edit()
        var n = 0
        prefs.keys().forEach { k ->
            val v = prefs.get(k)
            when {
                k in SETS -> {
                    val a = (v as? JSONObject)?.optJSONArray("set") ?: throw IllegalArgumentException("Bad value for $k")
                    val items = (0 until a.length()).map { a.getString(it) }.toSet()
                    val ok = if (k == "allow_ips") items.all { Rules.isIpLiteral(it) }
                             else items.all { it.length <= 255 && PKG.matches(it) }
                    require(ok) { "Bad entry in $k" }
                    ed.putStringSet(k, items)
                }
                k in BOOLS -> { require(v is Boolean) { "Bad value for $k" }; ed.putBoolean(k, v as Boolean) }
                k in INTS -> {
                    require(v is Int) { "Bad value for $k" }
                    val i = v as Int
                    require(if (k == "screenoff_min") i in ScreenOff.CHOICES else i in 0 until 24 * 60) { "Bad value for $k" }
                    ed.putInt(k, i)
                }
                k == SCHEDULES -> {
                    require(v is String && validSchedules(v)) { "Bad schedules" }
                    ed.putString(k, v as String)
                }
                else -> return@forEach   // unknown or runtime-only setting: ignore
            }
            n++
        }
        ed.commit()
        return n
    }

    private fun validSchedules(s: String): Boolean = try {
        val a = JSONArray(s)
        (0 until a.length()).all { i ->
            val o = a.getJSONObject(i); val ps = o.getJSONArray("pkgs")
            o.getLong("id"); o.getString("name")
            o.getInt("days") in 0..0x7F && o.getInt("start") in 0 until 24 * 60 && o.getInt("end") in 0 until 24 * 60 &&
                (0 until ps.length()).all { PKG.matches(ps.getString(it)) }
        }
    } catch (_: Exception) { false }

    /** InputStream.readNBytes is Android 13+; read at most [max] bytes on any version. */
    private fun java.io.InputStream.readNBytesCompat(max: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (out.size() < max) {
            val r = read(buf, 0, minOf(buf.size, max - out.size()))
            if (r < 0) break
            out.write(buf, 0, r)
        }
        return out.toByteArray()
    }
}
