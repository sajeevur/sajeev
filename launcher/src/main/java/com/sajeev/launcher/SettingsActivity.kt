package com.sajeev.launcher

import android.app.Activity
import android.app.AlertDialog
import android.app.role.RoleManager
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.WindowInsets
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.view.View
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch

/** Settings, built as cards. Optionally behind fingerprint/PIN. */
class SettingsActivity : Activity() {
    private lateinit var list: LinearLayout
    private var unlocked = false
    private fun dp(v: Int) = Ui.dp(this, v)

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.setDecorFitsSystemWindows(false)
        list = Ui.vbox(this).apply { setPadding(dp(16), 0, dp(16), dp(24)) }
        val scroll = ScrollView(this).apply {
            addView(list)
            setOnApplyWindowInsetsListener { v, ins ->
                val s = ins.getInsets(WindowInsets.Type.systemBars())
                v.setPadding(0, s.top, 0, s.bottom); ins
            }
        }
        setContentView(scroll)
    }

    override fun onResume() {
        super.onResume()
        if (Guard.busy) return
        if (unlocked || !P.protectSettings) { unlocked = true; render() }
        else {
            list.removeAllViews()
            Guard.auth(this, "Launcher settings", onCancel0 = { finish() }) { unlocked = true; render() }
        }
    }

    override fun onStop() {
        super.onStop()
        // Ask again after leaving the screen.
        if (P.protectSettings && !isChangingConfigurations && !Guard.busy) { unlocked = false; list.removeAllViews() }
    }

    private fun render() {
        list.removeAllViews()
        iconPreview = null; clockPreview = null
        list.addView(Ui.text(this, "Launcher", 32f, bold = true).apply { setPadding(dp(4), dp(28), 0, dp(4)) })
        list.addView(Ui.text(this, "Smooth, private home screen", 14f, color = 0x99FFFFFF.toInt()).apply { setPadding(dp(4), 0, 0, dp(12)) })

        // Always visible: whether Launcher is the Home app, and a way to set it or switch back.
        val isHome = HomeRole.isDefault(this)
        list.addView(card {
            background = Ui.round(context, if (isHome) 0xFF1B2A22.toInt() else 0xFF3A2320.toInt(), 24)
            addView(Ui.text(context, if (isHome) "✓  Launcher is your Home app" else "⚠  Launcher is not your Home app", 17f, bold = true))
            addView(Ui.text(context,
                if (isHome) "Pressing Home opens Launcher. To go back to the Moto launcher, change the Home app."
                else "Pressing Home still opens your old launcher. Set Launcher as the Home app to use it.",
                14f, color = 0xB3FFFFFF.toInt()).apply { setPadding(0, dp(4), 0, dp(14)) })
            addView(Ui.pill(context, if (isHome) "Change Home app" else "Set as Home app", filled = !isHome) {
                if (isHome) HomeRole.openSystemSettings(this@SettingsActivity) else HomeRole.request(this@SettingsActivity)
            }.apply { (layoutParams as LinearLayout.LayoutParams).gravity = Gravity.START })
        })

        section("Look")
        list.addView(card {
            choice("Grid columns", listOf("3", "4", "5", "6"), (P.columns - 3).coerceIn(0, 3)) { P.columns = it + 3 }
            slider("Row spacing", 0, 48, P.rowGap, { "$it dp" }) { P.rowGap = it }
            choice("Search bar", listOf("Bottom", "Top", "Hidden"), P.searchPos) { P.searchPos = it }
            toggle("Blur wallpaper behind app drawer", null, P.blur) { P.blur = it }
            if (P.blur && !WallBlur.hasAccess()) row("Allow wallpaper access for blur",
                "Android only lets apps read the wallpaper with “All files access”. Used only to blur it; Launcher has no internet") {
                runCatching {
                    startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, android.net.Uri.parse("package:$packageName")))
                }.onFailure { startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
            }
            slider("App drawer darkness", 0, 85, P.dim, { "$it %" }) { P.dim = it }
            slider("Home screen darkness", 0, 70, P.homeDim, { if (it == 0) "Clear" else "$it %" }) { P.homeDim = it }
            slider("Dock glass", 0, 60, P.dockAlpha, { if (it == 0) "Invisible" else "$it %" }) { P.dockAlpha = it }
            row("Wallpaper", "Change the home screen wallpaper") {
                runCatching { startActivity(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Wallpaper")) }
            }
        })

        section("Icons")
        list.addView(card {
            iconPreview = LinearLayout(context).apply {
                gravity = Gravity.CENTER
                background = Ui.round(context, 0xFF26282F.toInt(), 18)
                setPadding(dp(8), dp(14), dp(8), dp(14))
            }
            addView(iconPreview, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(6) })
            slider("Icon size", 40, 96, P.iconDp, { "$it dp" }) { P.iconDp = it }
            choice("Shape", Icons.SHAPES, P.iconShape) { P.iconShape = it }
            if (P.iconShape == 3) slider("Corner roundness", 0, 50, P.iconCorner, { "$it %" }) { P.iconCorner = it }
            choice("Style", Icons.STYLES, P.iconStyle) { P.iconStyle = it }
            addView(Ui.text(context, "Built-in styles use Launcher's own icon set, matched to each app. Change one app: long-press it → Edit icon & name.",
                12f, color = 0x80FFFFFF.toInt()).apply { setPadding(0, 0, 0, dp(6)) })
            choice("Background (original icons)", Icons.BACKGROUNDS, P.iconBg) { P.iconBg = it }
            choice("Border", Icons.BORDERS, P.iconBorder) { P.iconBorder = it }
            toggle("Shadow under icons", null, P.iconShadow) { P.iconShadow = it }
            slider("Icon padding", 0, 30, P.iconPad, { if (it == 0) "None" else "$it %" }) { P.iconPad = it }
        })
        refreshIconPreview()

        section("App names")
        list.addView(card {
            toggle("Names on home screen", null, P.labelsHome) { P.labelsHome = it }
            toggle("Names in app drawer", null, P.labels) { P.labels = it }
            toggle("Names in dock", null, P.labelsDock) { P.labelsDock = it }
            choice("Font", Ui.FONTS, P.labelFont) { P.labelFont = it }
            choice("Weight", Ui.WEIGHTS, P.labelWeight) { P.labelWeight = it }
            slider("Text size", 9, 18, P.labelSize, { "$it sp" }) { P.labelSize = it }
            choice("Colour", Ui.COLORS, P.labelColor) { P.labelColor = it }
            toggle("Text shadow", "Easier to read on bright wallpapers", P.labelShadow) { P.labelShadow = it }
            choice("Long names", listOf("One line", "Two lines"), P.labelLines - 1) { P.labelLines = it + 1 }
        })

        section("Clock & date")
        list.addView(card {
            clockPreview = ClockView(context)
            datePreview = TextView(context)
            infoPreview = TextView(context)
            addView(Ui.vbox(context).apply {
                background = android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                    intArrayOf(0xFF2B2440.toInt(), 0xFF10243A.toInt())).apply { cornerRadius = Ui.dpf(context, 18f) }
                setPadding(dp(18), dp(18), dp(18), dp(18))
                addView(clockPreview, LinearLayout.LayoutParams(-1, -2))
                addView(datePreview, LinearLayout.LayoutParams(-1, -2))
                addView(infoPreview, LinearLayout.LayoutParams(-1, -2))
            }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(6) })
            choice("Style", ClockView.STYLES, P.clockStyle) { P.clockStyle = it }
            if (P.clockStyle == ClockView.ANALOG) choice("Dial", ClockView.DIALS, P.dialStyle) { P.dialStyle = it }
            if (P.clockStyle != ClockView.ANALOG) choice("Font", Ui.FONTS, P.clockFont) { P.clockFont = it }
            if (P.clockStyle != ClockView.ANALOG) choice("Weight", Ui.WEIGHTS, P.clockWeight) { P.clockWeight = it }
            slider("Size", 40, 140, P.clockSize, { "$it" }) { P.clockSize = it }
            choice("Colour", Ui.COLORS, P.clockColor) { P.clockColor = it }
            choice("Position", ClockView.POSITIONS, P.clockPos) { P.clockPos = it }
            choice("Date", ClockView.DATE_FORMATS, P.dateFmt) { P.dateFmt = it }
            choice("Hours", ClockView.HOURS, P.clock24) { P.clock24 = it }
            toggle("Show seconds", "Digital and analogue styles", P.clockSeconds) { P.clockSeconds = it }
            toggle("Next alarm under the date", null, P.showAlarm) { P.showAlarm = it }
            toggle("Battery under the date", null, P.showBattery) { P.showBattery = it }
        })
        refreshClockPreview()

        section("Hide apps on a schedule")
        list.addView(card {
            addView(Ui.text(context, "Choose a group of apps once, then hide it at set times (e.g. Social apps during work).",
                13f, color = 0xB3FFFFFF.toInt()).apply { setPadding(0, dp(2), 0, dp(6)) })
            Schedules.load().forEach { g ->
                val state = when {
                    !g.on -> "Off"
                    Schedules.isActive(g) -> "Hidden now · until ${Schedules.until(context, g)}"
                    else -> "Visible now"
                }
                row("${g.name}  ·  ${g.apps.size} apps", state + "\n" + g.scheds.joinToString("\n") { Schedules.describe(context, it) }) {
                    // Editing/turning off a running schedule needs the owner.
                    Guard.auth(this@SettingsActivity, "Edit “${g.name}”") { Schedules.edit(this@SettingsActivity, g) { render() } }
                }
            }
            row("+ New app group", null) { Schedules.edit(this@SettingsActivity, null) { render() } }
        })

        section("Behaviour")
        list.addView(card {
            toggle("Double-tap to lock screen", "Fingerprint unlock keeps working", P.doubleTapLock) { P.doubleTapLock = it }
            toggle("Swipe down for notifications", null, P.swipeDownShade) { P.swipeDownShade = it }
            toggle("Open keyboard with app drawer", null, P.autoKeyboard) { P.autoKeyboard = it }
            toggle("Vibration feedback", null, P.haptics) { P.haptics = it }
            val on = LockService.enabled(context)
            row("Accessibility service", if (on) "On: app lock everywhere, double-tap lock, swipe-down" else "Off: needed for app lock everywhere, double-tap lock") {
                Actions.askService(this@SettingsActivity, "Launcher accessibility service",
                    "It only sees which app is in front, never screen content. Nothing leaves the phone (Launcher has no internet permission).")
            }
        })

        section("Privacy & protection")
        list.addView(card {
            val hiddenN = P.hiddenNow().size; val lockedN = P.locked.size
            row("Hidden apps", "$hiddenN hidden · also: long-press ⚙ in the app drawer") {
                Actions.vault(this@SettingsActivity) { render() }
            }
            row("Locked apps", "$lockedN locked · fingerprint/PIN to open") {
                Guard.ensureSecret(this@SettingsActivity) {
                    Guard.auth(this@SettingsActivity, "Locked apps") {
                        Ui.chooseApps(this@SettingsActivity, "Lock apps", P.locked) { sel ->
                            P.putSet("locked", sel); render()
                            if (sel.isNotEmpty() && !LockService.enabled(this@SettingsActivity))
                                Actions.askService(this@SettingsActivity, "Lock apps everywhere",
                                    "Locked apps ask for your fingerprint when opened from Launcher. To also cover recents, notifications and links, turn on the accessibility service.")
                        }
                    }
                }
            }
            toggle("Protect these settings", "Fingerprint/PIN to open settings", P.protectSettings, guardOff = true) { on ->
                if (on) Guard.ensureSecret(this@SettingsActivity) { P.protectSettings = true } else P.protectSettings = false
            }
            toggle("Lock home layout", "Long-press does nothing on the home screen and apps, so nothing can be changed, hidden or uninstalled", P.lockLayout, guardOff = true) { P.lockLayout = it }
            choice("Re-lock apps", listOf("Immediately", "After 30 s", "After 1 min", "After 5 min", "At screen off"),
                listOf(0, 30, 60, 300, 86_400).indexOf(P.relockSec).coerceAtLeast(0)) { P.relockSec = listOf(0, 30, 60, 300, 86_400)[it] }
            row(if (P.pinHash == null) "Set Launcher PIN" else "Change Launcher PIN",
                if (Guard.deviceSecure(context)) "Not needed: your phone lock is used" else "Used because the phone has no screen lock") {
                if (P.pinHash == null) Guard.setPin(this@SettingsActivity) { render() }
                else Guard.auth(this@SettingsActivity, "Change PIN") { Guard.setPin(this@SettingsActivity) { render() } }
            }
            val admin = Guard.adminActive(context)
            toggle("Uninstall protection", "Stops Launcher being removed (with your hidden/locked list)", admin, guardOff = true) { on ->
                if (on) startActivity(Guard.adminIntent(context))
                else { Guard.dpm(context).removeActiveAdmin(Guard.admin(context)); list.postDelayed({ render() }, 400) }
            }
        })

        section("Backup")
        list.addView(card {
            row("Export settings", "Layout, icons, names, groups, hidden & locked lists → a file you choose. PIN is not included") {
                startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("application/json").putExtra(Intent.EXTRA_TITLE,
                        "launcher-backup-" + java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US).format(java.util.Date()) + ".json"), REQ_EXPORT)
            }
            row("Import settings", "Replaces current settings with a backup file") {
                startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("*/*"), REQ_IMPORT)
            }
        })

        section("About")
        list.addView(card {
            addView(Ui.text(context,
                "No ads, no tracking, no internet permission.\n\n" +
                "Gestures: swipe up = all apps · swipe down = notifications · double-tap = lock · long-press empty space = menu · long-press app = shortcuts & options.\n\n" +
                "Hidden apps are hidden from the launcher only (they still appear in Android Settings → Apps).",
                14f, color = 0xB3FFFFFF.toInt()))
            addView(Ui.text(context, "Version " + runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull(),
                12f, color = 0x66FFFFFF).apply { setPadding(0, dp(12), 0, 0) })
        })
    }

    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        HomeRole.onResult(this, req)
        val uri = data?.data
        if (res == RESULT_OK && uri != null) when (req) {
            REQ_EXPORT -> runCatching {
                contentResolver.openOutputStream(uri, "wt")!!.use { it.write(P.exportJson().toByteArray()) }
            }.onSuccess { Guard.toast(this, "Settings exported") }.onFailure { Guard.toast(this, "Export failed") }
            REQ_IMPORT -> {
                val text = runCatching { contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) } }.getOrNull()
                Guard.auth(this, "Import settings") {
                    runCatching { P.importJson(text ?: error("unreadable")) }
                        .onSuccess { Repo.applyStyle(0, ""); Guard.toast(this, "Settings imported") }
                        .onFailure { Guard.toast(this, "Not a valid Launcher backup") }
                    render()
                }
            }
        }
        render()
    }

    // ───────────── live previews ─────────────

    private var iconPreview: LinearLayout? = null
    private var clockPreview: ClockView? = null
    private var datePreview: TextView? = null
    private var infoPreview: TextView? = null

    private fun refreshPreviews() { refreshIconPreview(); refreshClockPreview() }

    private fun refreshIconPreview() {
        val row = iconPreview ?: return
        row.removeAllViews()
        val keys = (P.list(P.DOCK) + P.list(P.HOME)).distinct()
        val apps = (keys.mapNotNull { Repo.get(it) } + Repo.apps).distinct().take(5)
        val px = dp(P.iconDp.coerceAtMost(60))
        apps.forEach { app ->
            row.addView(ImageView(this).apply {
                setImageBitmap(runCatching { Icons.render(this@SettingsActivity, app.info, app.key, app.user, px) }.getOrNull())
            }, LinearLayout.LayoutParams(0, px, 1f).apply { setMargins(dp(4), 0, dp(4), 0) })
        }
    }

    private fun refreshClockPreview() {
        val cv = clockPreview ?: return
        val centered = P.clockPos != 0
        cv.centered = centered
        cv.visibility = if (P.clockStyle == ClockView.OFF) View.GONE else View.VISIBLE
        cv.refresh()
        val col = Ui.color(this, P.clockColor)
        listOf(datePreview!!, infoPreview!!).forEach { t ->
            t.gravity = if (centered) Gravity.CENTER_HORIZONTAL else Gravity.START
            t.setTextColor(col); t.typeface = Ui.font(P.clockFont, P.clockWeight.coerceAtLeast(3))
        }
        datePreview!!.textSize = (P.clockSize * 0.22f).coerceIn(13f, 24f)
        infoPreview!!.textSize = (P.clockSize * 0.17f).coerceIn(12f, 18f)
        val d = ClockView.dateText(this); datePreview!!.text = d ?: ""; datePreview!!.visibility = if (d == null) View.GONE else View.VISIBLE
        val i = ClockView.infoText(this); infoPreview!!.text = i ?: ""; infoPreview!!.visibility = if (i == null) View.GONE else View.VISIBLE
    }

    companion object { private const val REQ_EXPORT = 10; private const val REQ_IMPORT = 11 }

    // ───────────── building blocks ─────────────

    private fun section(t: String) = list.addView(Ui.text(this, t.uppercase(), 12f, bold = true, color = Ui.accent(this)).apply {
        letterSpacing = 0.1f; setPadding(dp(6), dp(22), 0, dp(8)) })

    private fun card(fill: LinearLayout.() -> Unit) = Ui.vbox(this).apply {
        background = Ui.round(context, 0xFF1B1C22.toInt(), 24)
        setPadding(dp(18), dp(14), dp(18), dp(14))
        fill()
    }

    private fun LinearLayout.rowBase(title: String, sub: String?): LinearLayout {
        val texts = Ui.vbox(context).apply {
            addView(Ui.text(context, title, 16f))
            if (sub != null) addView(Ui.text(context, sub, 13f, color = 0x99FFFFFF.toInt()).apply { setPadding(0, dp(2), 0, 0) })
        }
        val r = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, dp(10))
            addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
        }
        addView(r, LinearLayout.LayoutParams(-1, -2))
        return r
    }

    private fun LinearLayout.row(title: String, sub: String?, onClick: () -> Unit) {
        rowBase(title, sub).apply {
            background = Ui.ripple(context, null, 12)
            addView(Ui.text(context, "›", 22f, color = 0x66FFFFFF))
            setOnClickListener { onClick() }
        }
    }

    /** guardOff: turning it OFF needs fingerprint/PIN (so a thief can't just disable protection). */
    private fun LinearLayout.toggle(title: String, sub: String?, value: Boolean, guardOff: Boolean = false, set: (Boolean) -> Unit) {
        val sw = Switch(context).apply { isChecked = value; isClickable = false }
        rowBase(title, sub).apply {
            addView(sw)
            setOnClickListener {
                val next = !sw.isChecked
                val apply = { sw.isChecked = next; set(next); refreshPreviews(); Ui.haptic(this) }
                if (guardOff && !next) Guard.auth(this@SettingsActivity, "Turn off “$title”") { apply() } else apply()
            }
        }
    }

    private fun LinearLayout.choice(title: String, options: List<String>, current: Int, set: (Int) -> Unit) {
        val value = Ui.text(context, options[current], 14f, bold = true, color = Ui.accent(context))
        rowBase(title, null).apply {
            addView(value)
            setOnClickListener {
                AlertDialog.Builder(this@SettingsActivity).setTitle(title)
                    .setSingleChoiceItems(options.toTypedArray(), current) { d, i -> set(i); d.dismiss(); render() }.show()
            }
        }
    }

    private fun LinearLayout.slider(title: String, min: Int, max: Int, value: Int, fmt: (Int) -> String, set: (Int) -> Unit) {
        val label = Ui.text(context, fmt(value), 14f, bold = true, color = Ui.accent(context))
        rowBase(title, null).addView(label)
        addView(SeekBar(context).apply {
            this.min = min; this.max = max; progress = value
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar, v: Int, user: Boolean) { label.text = fmt(v) }
                override fun onStartTrackingTouch(s: SeekBar) {}
                override fun onStopTrackingTouch(s: SeekBar) { set(s.progress); refreshPreviews() }
            })
        }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(6) })
    }
}
