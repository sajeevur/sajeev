package com.sajeev.launcher

import android.app.Activity
import android.app.AlertDialog
import android.app.role.RoleManager
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.WindowInsets
import android.app.Dialog
import android.os.SystemClock
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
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
    private lateinit var scroll: ScrollView
    private lateinit var header: LinearLayout
    private lateinit var searchBox: EditText
    private lateinit var noMatch: TextView
    private var unlocked = false
    /** Set while one of our own pickers (file, Home app…) is open: coming back from it needs no new unlock. */
    private var pickerOpenSince = 0L
    private fun dp(v: Int) = Ui.dp(this, v)

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.setDecorFitsSystemWindows(false)
        list = Ui.vbox(this).apply { setPadding(dp(16), 0, dp(16), dp(24)) }
        scroll = ScrollView(this).apply { addView(list); clipToPadding = false; isVerticalScrollBarEnabled = false }

        // Fixed header: title + search through every setting.
        searchBox = EditText(this).apply {
            hint = "Search settings"
            setHintTextColor(0x99FFFFFF.toInt()); setTextColor(0xFFFFFFFF.toInt()); textSize = 16f
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            imeOptions = EditorInfo.IME_ACTION_SEARCH or EditorInfo.IME_FLAG_NO_EXTRACT_UI
            background = null
            setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_search, 0, 0, 0)
            compoundDrawablePadding = dp(12)
            setPadding(dp(16), dp(12), dp(8), dp(12))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(e: Editable?) { applySearch(); clear.visibility = if (e.isNullOrEmpty()) View.GONE else View.VISIBLE }
            })
            setOnEditorActionListener { v, _, _ -> Ui.hideKeyboard(v); true }
        }
        header = Ui.vbox(this).apply {
            setPadding(dp(20), 0, dp(20), dp(10))
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xFF0E0F13.toInt(), 0xF20E0F13.toInt(), 0x000E0F13))
            addView(Ui.text(context, "Launcher settings", 28f, bold = true).apply { setPadding(dp(4), dp(18), 0, dp(12)) })
            addView(LinearLayout(context).apply {
                gravity = Gravity.CENTER_VERTICAL
                background = Ui.glass(context, 26, 0x24)
                addView(searchBox, LinearLayout.LayoutParams(0, -2, 1f))
                addView(clear, LinearLayout.LayoutParams(dp(44), dp(44)))
            }, LinearLayout.LayoutParams(-1, -2))
        }
        noMatch = Ui.text(this, "No settings match", 15f, color = 0x99FFFFFF.toInt()).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(48), 0, 0); visibility = View.GONE
        }
        val root = FrameLayout(this).apply {
            setBackgroundColor(0xFF0E0F13.toInt())
            addView(scroll, FrameLayout.LayoutParams(-1, -1))
            addView(noMatch, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))
            addView(header, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))
            setOnApplyWindowInsetsListener { _, ins ->
                val s = ins.getInsets(WindowInsets.Type.systemBars())
                val ime = ins.getInsets(WindowInsets.Type.ime())
                header.setPadding(dp(20), s.top, dp(20), dp(10))
                header.measure(View.MeasureSpec.makeMeasureSpec(resources.displayMetrics.widthPixels, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.UNSPECIFIED)
                scroll.setPadding(0, header.measuredHeight, 0, maxOf(s.bottom, ime.bottom))
                (noMatch.layoutParams as FrameLayout.LayoutParams).topMargin = header.measuredHeight
                ins
            }
        }
        setContentView(root)
        // Don't start with the search field focused (no keyboard popping up on open).
        root.isFocusableInTouchMode = true; root.requestFocus()
    }

    private val clear by lazy {
        ImageView(this).apply {
            setImageResource(android.R.drawable.ic_menu_close_clear_cancel); alpha = 0.7f
            val p = dp(12); setPadding(p, p, p, p)
            background = Ui.ripple(context, null, 22)
            contentDescription = "Clear search"
            visibility = View.GONE
            setOnClickListener { searchBox.text.clear() }
        }
    }

    override fun onResume() {
        super.onResume()
        if (Guard.busy) return
        // Away in one of our own pickers for long? Then ask again, as if the screen had been left.
        if (pickerOpenSince != 0L && P.protectSettings && SystemClock.elapsedRealtime() - pickerOpenSince > PICKER_GRACE_MS) unlocked = false
        pickerOpenSince = 0L
        if (unlocked || !P.protectSettings) { unlocked = true; render() }
        else {
            list.removeAllViews()
            Guard.auth(this, "Launcher settings", onCancel0 = { finish() }) { unlocked = true; render() }
        }
    }

    override fun onStop() {
        super.onStop()
        // Ask again after leaving the screen (but not for a file / Home-app picker we opened ourselves).
        if (P.protectSettings && !isChangingConfigurations && !Guard.busy && pickerOpenSince == 0L) {
            unlocked = false; list.removeAllViews()
        }
    }

    /** Opens a screen we come straight back from (file picker, Home-app chooser) without re-locking. */
    private fun openPicker(go: () -> Unit) { pickerOpenSince = SystemClock.elapsedRealtime(); go() }

    private fun render() {
        val y = scroll.scrollY
        list.removeAllViews()
        entries.clear(); cards.clear(); viewEntry.clear(); curHeader = null; curSection = ""
        iconPreview = null; clockPreview = null

        // Always visible: whether Launcher is the Home app, and a way to set it or switch back.
        val isHome = HomeRole.isDefault(this)
        list.addView(card(keywords = "home app default launcher moto set change") {
            background = Ui.round(context, if (isHome) 0xFF1B2A22.toInt() else 0xFF3A2320.toInt(), 24)
            addView(Ui.text(context, if (isHome) "✓  Launcher is your Home app" else "⚠  Launcher is not your Home app", 17f, bold = true))
            addView(Ui.text(context,
                if (isHome) "Pressing Home opens Launcher. To go back to the Moto launcher, change the Home app."
                else "Pressing Home still opens your old launcher. Set Launcher as the Home app to use it.",
                14f, color = 0xB3FFFFFF.toInt()).apply { setPadding(0, dp(4), 0, dp(14)) })
            addView(Ui.pill(context, if (isHome) "Change Home app" else "Set as Home app", filled = !isHome) {
                openPicker { if (isHome) HomeRole.openSystemSettings(this@SettingsActivity) else HomeRole.request(this@SettingsActivity) }
            }.apply { (layoutParams as LinearLayout.LayoutParams).gravity = Gravity.START })
        })

        section("Look")
        list.addView(card {
            choice("Grid columns", listOf("3", "4", "5", "6"), (P.columns - 3).coerceIn(0, 3)) { P.columns = it + 3 }
            slider("Row spacing", 0, 48, P.rowGap, { "$it dp" }) { P.rowGap = it }
            choice("App drawer search bar", listOf("Bottom", "Top", "Hidden"), P.searchPos, sub = "Where the “Search apps” bar sits in the app drawer") { P.searchPos = it }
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
            iconPreview!!.tag = KEEP
            slider("Icon size", 40, 96, P.iconDp, { "$it dp" }) { P.iconDp = it }
            choice("Shape", Icons.SHAPES, P.iconShape, preview = { i -> Icons.renderShape(this@SettingsActivity, i, dp(28), Ui.accent(this@SettingsActivity)) }) { P.iconShape = it }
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
            }.also { it.tag = KEEP }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(6) })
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
                if (!on) P.protectSettings = false
                else if (Guard.hasSecret(this@SettingsActivity)) P.protectSettings = true
                else {
                    render()   // stays off until a PIN is actually saved
                    Guard.setPin(this@SettingsActivity, "Your phone has no screen lock, so set a Launcher PIN to protect settings.") {
                        P.protectSettings = true; render()
                    }
                }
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
                openPicker { startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("application/json").putExtra(Intent.EXTRA_TITLE,
                        "launcher-backup-" + java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US).format(java.util.Date()) + ".json"), REQ_EXPORT) }
            }
            row("Import settings", "Replaces current settings with a backup file") {
                openPicker { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("*/*"), REQ_IMPORT) }
            }
        })

        section("About")
        list.addView(card(keywords = "about version gestures privacy help") {
            addView(Ui.text(context,
                "No ads, no tracking, no internet permission.\n\n" +
                "Gestures: swipe up = all apps · swipe down = notifications · double-tap = lock · long-press empty space = menu · long-press app = shortcuts & options.\n\n" +
                "Hidden apps are hidden from the launcher only (they still appear in Android Settings → Apps).",
                14f, color = 0xB3FFFFFF.toInt()).also { it.tag = KEEP })
            addView(Ui.text(context, "Version " + runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull(),
                12f, color = 0x66FFFFFF).apply { setPadding(0, dp(12), 0, 0) })
        })
        applySearch()
        scroll.post { scroll.scrollTo(0, y) }
    }

    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        pickerOpenSince = 0L
        if (P.protectSettings && !unlocked) return   // onResume asks for fingerprint/PIN first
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
        if (unlocked) render()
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

    companion object {
        private const val REQ_EXPORT = 10; private const val REQ_IMPORT = 11
        private const val PICKER_GRACE_MS = 3 * 60_000L
        /** Tag for card content that stays visible while searching (previews). */
        private const val KEEP = "keep"
    }

    // ───────────── search ─────────────

    /** One setting: its views (row, plus slider bar), the words it can be found by, and its card. */
    private class Entry(val views: MutableList<View>, val words: String, val card: LinearLayout)
    private val entries = ArrayList<Entry>()
    private val cards = ArrayList<Pair<LinearLayout, View?>>()      // card → its section title
    private val viewEntry = HashMap<View, Entry>()
    private var curHeader: View? = null
    private var curSection = ""
    private var curCard: LinearLayout? = null

    private fun applySearch() {
        val words = Repo.normalize(searchBox.text.toString()).split(' ').filter { it.isNotBlank() }
        val searching = words.isNotEmpty()
        val hits = entries.filter { e -> words.all { e.words.contains(it) } }.toHashSet()
        var any = false
        for ((card, head) in cards) {
            val cardKeywords = card.getTag(R.id.keywords) as? String ?: ""
            val wholeCard = searching && cardKeywords.isNotEmpty() && words.all { cardKeywords.contains(it) }
            var cardHit = !searching || wholeCard
            for (i in 0 until card.childCount) {
                val v = card.getChildAt(i)
                val e = viewEntry[v]
                val show = when {
                    !searching || wholeCard -> true
                    e != null -> e in hits
                    else -> false
                }
                if (e != null && show) cardHit = true
                v.visibility = if (show) View.VISIBLE else View.GONE
            }
            if (searching && cardHit && !wholeCard) for (i in 0 until card.childCount) card.getChildAt(i).let {
                if (it.tag == KEEP) it.visibility = View.VISIBLE
            }
            card.visibility = if (cardHit) View.VISIBLE else View.GONE
            head?.visibility = card.visibility
            if (cardHit) any = true
        }
        noMatch.visibility = if (searching && !any) View.VISIBLE else View.GONE
    }

    // ───────────── building blocks ─────────────

    private fun section(t: String) {
        val h = Ui.text(this, t.uppercase(), 12f, bold = true, color = Ui.accent(this)).apply {
            letterSpacing = 0.1f; setPadding(dp(6), dp(22), 0, dp(8)) }
        list.addView(h)
        curHeader = h; curSection = t
    }

    /** keywords: words that find the whole card (for cards that are mostly text). */
    private fun card(keywords: String = "", fill: LinearLayout.() -> Unit) = Ui.vbox(this).apply {
        background = Ui.round(context, 0xFF1B1C22.toInt(), 24)
        setPadding(dp(18), dp(8), dp(18), dp(8))
        if (keywords.isNotEmpty()) setTag(R.id.keywords, Repo.normalize(keywords))
        cards += this to curHeader
        curHeader = null
        curCard = this
        fill()
    }

    private fun LinearLayout.rowBase(title: String, sub: String?, extra: String = ""): LinearLayout {
        val texts = Ui.vbox(context).apply {
            addView(Ui.text(context, title, 16f))
            if (sub != null) addView(Ui.text(context, sub, 13f, color = 0x99FFFFFF.toInt()).apply { setPadding(0, dp(2), 0, 0) })
        }
        val r = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(12), dp(4), dp(12))
            addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
        }
        addView(r, LinearLayout.LayoutParams(-1, -2))
        val e = Entry(mutableListOf(r), Repo.normalize("$curSection $title ${sub ?: ""} $extra"), this)
        entries += e; viewEntry[r] = e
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

    /** A setting with a few options: tap → bottom sheet with every option (optionally with a preview picture). */
    private fun LinearLayout.choice(title: String, options: List<String>, current0: Int, sub: String? = null,
                                    preview: ((Int) -> android.graphics.Bitmap?)? = null, set: (Int) -> Unit) {
        val current = current0.coerceIn(0, options.lastIndex)   // an imported backup may hold an old value
        val value = Ui.text(context, options[current], 14f, bold = true, color = Ui.accent(context)).apply {
            maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; maxWidth = dp(160)
            setPadding(dp(12), 0, 0, 0)
        }
        rowBase(title, sub, options.joinToString(" ")).apply {
            background = Ui.ripple(context, null, 14)
            addView(value)
            setOnClickListener {
                lateinit var d: Dialog
                val box = Ui.vbox(context)
                options.forEachIndexed { i, o ->
                    val on = i == current
                    box.addView(LinearLayout(context).apply {
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(dp(14), dp(12), dp(14), dp(12))
                        background = Ui.ripple(context, if (on) Ui.round(context, 0x26FFFFFF, 16) else null, 16)
                        preview?.invoke(i)?.let { bm ->
                            addView(ImageView(context).apply { setImageBitmap(bm) },
                                LinearLayout.LayoutParams(dp(28), dp(28)).apply { marginEnd = dp(14) })
                        }
                        addView(Ui.text(context, o, 16f, bold = on, color = if (on) Ui.accent(context) else 0xFFFFFFFF.toInt()),
                            LinearLayout.LayoutParams(0, -2, 1f))
                        if (on) addView(Ui.text(context, "✓", 18f, bold = true, color = Ui.accent(context)))
                        setOnClickListener { Ui.haptic(this); d.dismiss(); if (i != current) { set(i); render() } }
                    }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(2) })
                }
                d = Ui.sheet(this@SettingsActivity, title, ScrollView(context).apply { addView(box); isVerticalScrollBarEnabled = false })
            }
        }
    }

    private fun LinearLayout.slider(title: String, min: Int, max: Int, value: Int, fmt: (Int) -> String, set: (Int) -> Unit) {
        val label = Ui.text(context, fmt(value), 14f, bold = true, color = Ui.accent(context))
        rowBase(title, null).addView(label)
        val bar = SeekBar(context).apply {
            this.min = min; this.max = max; progress = value
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar, v: Int, user: Boolean) { label.text = fmt(v) }
                override fun onStartTrackingTouch(s: SeekBar) {}
                override fun onStopTrackingTouch(s: SeekBar) { set(s.progress); refreshPreviews() }
            })
        }
        addView(bar, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(6) })
        entries.last().views += bar; viewEntry[bar] = entries.last()
    }
}
