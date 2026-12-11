package com.sajeev.launcher

import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.app.TimePickerDialog
import android.content.Context
import android.text.InputType
import android.text.format.DateFormat
import android.view.Gravity
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

/** One time window. Minutes after midnight; days bit 0 = Monday … bit 6 = Sunday. end < start = overnight. */
class Sched(var start: Int, var end: Int, var days: Int)

/** A named list of apps you choose once, hidden during its time windows. */
class Group(var id: Long, var name: String, var apps: MutableSet<String>, var scheds: MutableList<Sched>, var on: Boolean) {
    fun copy() = Group(id, name, HashSet(apps), scheds.map { Sched(it.start, it.end, it.days) }.toMutableList(), on)
}

object Schedules {
    private val DAYS = arrayOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

    fun load(): MutableList<Group> = try {
        val arr = JSONArray(P.groupsJson)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val apps = o.getJSONArray("apps").let { a -> (0 until a.length()).map { a.getString(it) }.toMutableSet() }
            val sc = o.getJSONArray("scheds").let { a ->
                (0 until a.length()).map { val s = a.getJSONObject(it); Sched(s.getInt("s"), s.getInt("e"), s.getInt("d")) }.toMutableList()
            }
            Group(o.getLong("id"), o.getString("name"), apps, sc, o.optBoolean("on", true))
        }.toMutableList()
    } catch (e: Exception) { mutableListOf() }

    fun save(list: List<Group>) {
        val arr = JSONArray()
        list.forEach { g ->
            arr.put(JSONObject().put("id", g.id).put("name", g.name).put("on", g.on)
                .put("apps", JSONArray(g.apps.toList()))
                .put("scheds", JSONArray(g.scheds.map { JSONObject().put("s", it.start).put("e", it.end).put("d", it.days) })))
        }
        P.groupsJson = arr.toString()
    }

    private fun dayIdx(c: Calendar) = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7   // Monday = 0
    private fun has(days: Int, d: Int) = days and (1 shl d) != 0

    fun active(s: Sched, c: Calendar = Calendar.getInstance()): Boolean {
        val m = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
        val d = dayIdx(c)
        return when {
            s.start == s.end -> has(s.days, d)                                   // all day
            s.start < s.end -> has(s.days, d) && m >= s.start && m < s.end
            else -> (has(s.days, d) && m >= s.start) || (has(s.days, (d + 6) % 7) && m < s.end)  // overnight
        }
    }

    fun isActive(g: Group) = g.on && g.scheds.any { active(it) }

    /** Apps hidden right now by any schedule. */
    fun hiddenNow(): Set<String> = load().filter { isActive(it) }.flatMap { it.apps }.toSet()

    fun activeGroupFor(key: String): Group? = load().firstOrNull { isActive(it) && key in it.apps }

    fun time(c: Context, min: Int): String {
        val h = min / 60; val m = min % 60
        return if (DateFormat.is24HourFormat(c)) "%02d:%02d".format(h, m)
        else "%d:%02d %s".format(if (h % 12 == 0) 12 else h % 12, m, if (h < 12) "AM" else "PM")
    }

    fun days(d: Int): String = when (d) {
        0x7F -> "Every day"
        0x1F -> "Mon–Fri"
        0x60 -> "Sat–Sun"
        else -> DAYS.indices.filter { has(d, it) }.joinToString(" ") { DAYS[it] }
    }

    fun describe(c: Context, s: Sched) =
        (if (s.start == s.end) "All day" else "${time(c, s.start)}–${time(c, s.end)}") + " · " + days(s.days)

    fun until(c: Context, g: Group): String? {
        val s = g.scheds.firstOrNull { active(it) } ?: return null
        return if (s.start == s.end) "today" else time(c, s.end)
    }

    // ───────────── editor ─────────────

    /** Edit (or create, when g == null) a group. Calls changed() after save/delete. */
    fun edit(a: Activity, g0: Group?, changed: () -> Unit) = open(a, g0?.copy() ?: Group(System.currentTimeMillis(), "", HashSet(),
        mutableListOf(Sched(9 * 60, 17 * 60, 0x1F)), true), g0 == null, changed)

    private fun open(a: Activity, g: Group, isNew: Boolean, changed: () -> Unit) {
        lateinit var d: Dialog
        val dp = { v: Int -> Ui.dp(a, v) }
        val name = EditText(a).apply {
            setText(g.name); hint = "Group name (e.g. Social, Games)"
            setTextColor(Ui.WHITE); setHintTextColor(0x99FFFFFF.toInt()); textSize = 17f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            background = Ui.glass(a, 16, 0x1F); setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        val reopen = { g.name = name.text.toString().trim(); d.dismiss(); open(a, g, isNew, changed) }
        val box = Ui.vbox(a).apply {
            addView(name, LinearLayout.LayoutParams(-1, -2))
            addView(label(a, "APPS"))
            addView(row(a, if (g.apps.isEmpty()) "No apps chosen" else "${g.apps.size} apps: " +
                g.apps.mapNotNull { Repo.get(it)?.label }.sorted().joinToString(", "), "Choose") {
                g.name = name.text.toString().trim(); d.dismiss()
                Ui.chooseApps(a, "Apps in this group", g.apps) { sel -> g.apps = HashSet(sel); open(a, g, isNew, changed) }
            })
            addView(label(a, "HIDE DURING"))
            g.scheds.forEachIndexed { i, s ->
                addView(row(a, describe(a, s), "✕", onLabel = {
                    g.name = name.text.toString().trim(); d.dismiss()
                    pick(a, s, { open(a, g, isNew, changed) }) { ns -> g.scheds[i] = ns; open(a, g, isNew, changed) }
                }) { g.scheds.removeAt(i); reopen() })
            }
            addView(Ui.pill(a, "+ Add time", filled = false) {
                g.name = name.text.toString().trim(); d.dismiss()
                pick(a, null, { open(a, g, isNew, changed) }) { ns -> g.scheds.add(ns); open(a, g, isNew, changed) }
            }.apply { (layoutParams as LinearLayout.LayoutParams).apply { topMargin = dp(8); gravity = Gravity.START } })
            val sw = Switch(a).apply { isChecked = g.on; text = "Schedule on"; setTextColor(Ui.WHITE); textSize = 16f
                setOnCheckedChangeListener { _, on -> g.on = on } }
            addView(sw, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(18) })
        }
        val scroll = ScrollView(a).apply { addView(box) }
        val footer = LinearLayout(a).apply {
            gravity = Gravity.END
            if (!isNew) addView(Ui.pill(a, "Delete", filled = false) {
                AlertDialog.Builder(a).setTitle("Delete “${g.name}”?").setPositiveButton("Delete") { _, _ ->
                    save(load().filter { it.id != g.id }); d.dismiss(); changed()
                }.setNegativeButton("Cancel", null).show()
            }, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(10) })
            addView(Ui.pill(a, "Save") {
                g.name = name.text.toString().trim().ifEmpty { "Group" }
                when {
                    g.apps.isEmpty() -> Guard.toast(a, "Choose at least one app")
                    g.scheds.isEmpty() -> Guard.toast(a, "Add at least one time")
                    else -> {
                        val all = load(); val i = all.indexOfFirst { it.id == g.id }
                        if (i >= 0) all[i] = g else all.add(g)
                        save(all); d.dismiss(); changed()
                        Guard.toast(a, if (isActive(g)) "Saved · hidden now until ${until(a, g)}" else "Saved")
                    }
                }
            })
        }
        d = Ui.sheet(a, if (isNew) "New app group" else "Edit group", scroll, footer)
    }

    private fun label(a: Activity, t: String) = Ui.text(a, t, 12f, bold = true, color = Ui.accent(a)).apply {
        letterSpacing = 0.1f; setPadding(Ui.dp(a, 4), Ui.dp(a, 20), 0, Ui.dp(a, 6))
    }

    private fun row(a: Activity, text: String, action: String, onLabel: (() -> Unit)? = null, onAction: () -> Unit) =
        LinearLayout(a).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = Ui.glass(a, 16, 0x14)
            setPadding(Ui.dp(a, 16), Ui.dp(a, 6), Ui.dp(a, 6), Ui.dp(a, 6))
            addView(Ui.text(a, text, 15f).apply { maxLines = 3; setOnClickListener { (onLabel ?: onAction)() } },
                LinearLayout.LayoutParams(0, -2, 1f))
            addView(Ui.text(a, action, 15f, bold = true, color = Ui.accent(a)).apply {
                setPadding(Ui.dp(a, 14), Ui.dp(a, 10), Ui.dp(a, 14), Ui.dp(a, 10))
                background = Ui.ripple(a, null, 14); setOnClickListener { onAction() }
            })
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = Ui.dp(a, 6) }
        }

    /** Start time → end time → days. */
    private fun pick(a: Activity, s: Sched?, cancel: () -> Unit, done: (Sched) -> Unit) {
        val is24 = DateFormat.is24HourFormat(a)
        val st = s?.start ?: (9 * 60); val en = s?.end ?: (17 * 60)
        TimePickerDialog(a, { _, h1, m1 ->
            TimePickerDialog(a, { _, h2, m2 ->
                val checked = BooleanArray(7) { ((s?.days ?: 0x7F) and (1 shl it)) != 0 }
                AlertDialog.Builder(a).setTitle("On which days?")
                    .setMultiChoiceItems(DAYS.map { full(it) }.toTypedArray(), checked) { _, i, on -> checked[i] = on }
                    .setPositiveButton("OK") { _, _ ->
                        val days = checked.indices.filter { checked[it] }.fold(0) { acc, i -> acc or (1 shl i) }
                        if (days == 0) { Guard.toast(a, "Pick at least one day"); cancel() }
                        else done(Sched(h1 * 60 + m1, h2 * 60 + m2, days))
                    }
                    .setNegativeButton("Cancel") { _, _ -> cancel() }
                    .setOnCancelListener { cancel() }.show()
            }, en / 60, en % 60, is24).apply { setTitle("Show again at"); setOnCancelListener { cancel() } }.show()
        }, st / 60, st % 60, is24).apply { setTitle("Hide from"); setOnCancelListener { cancel() } }.show()
    }

    private fun full(d: String) = mapOf("Mon" to "Monday", "Tue" to "Tuesday", "Wed" to "Wednesday", "Thu" to "Thursday",
        "Fri" to "Friday", "Sat" to "Saturday", "Sun" to "Sunday")[d] ?: d
}
