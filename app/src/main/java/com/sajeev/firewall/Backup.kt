package com.sajeev.firewall

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

/** Export / import app rules, strict mode and allowed IPs as a JSON file. */
object Backup {
    private val SKIP = setOf("enabled", "status", "applock", "screenoff_active", "screenoff_started", "always_on", "always_on_known", "temp_allow", "battery_asked")

    fun export(c: Context, uri: Uri) {
        val o = JSONObject().put("app", "firewall").put("version", 1)
        val prefs = JSONObject()
        c.getSharedPreferences(Rules.PREFS, Context.MODE_PRIVATE).all.forEach { (k, v) ->
            if (k in SKIP) return@forEach
            when (v) {
                is Set<*> -> prefs.put(k, JSONObject().put("set", JSONArray(v.map { it.toString() })))
                is Boolean, is Int, is Long, is String -> prefs.put(k, v)
            }
        }
        o.put("prefs", prefs)
        c.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(o.toString(2).toByteArray()) }
    }

    /** Returns the number of settings restored. */
    fun import(c: Context, uri: Uri): Int {
        val txt = c.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
        val o = JSONObject(txt)
        require(o.optString("app") == "firewall") { "Not a Firewall backup" }
        val prefs = o.getJSONObject("prefs")
        val ed = c.getSharedPreferences(Rules.PREFS, Context.MODE_PRIVATE).edit()
        var n = 0
        prefs.keys().forEach { k ->
            if (k in SKIP) return@forEach
            when (val v = prefs.get(k)) {
                is JSONObject -> { val a = v.getJSONArray("set"); ed.putStringSet(k, (0 until a.length()).map { a.getString(it) }.toSet()) }
                is Boolean -> ed.putBoolean(k, v)
                is Int -> ed.putInt(k, v)
                is Long -> ed.putLong(k, v)
                is String -> ed.putString(k, v)
            }
            n++
        }
        ed.apply()
        return n
    }
}
