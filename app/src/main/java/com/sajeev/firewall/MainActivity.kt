package com.sajeev.firewall

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.*

class MainActivity : Activity() {

    data class AppItem(val pkg: String, val label: String, val icon: Drawable, val system: Boolean)
    data class Group(val key: String, val pkg: String?, val label: String, val events: List<ActivityLog.Entry>)

    // ---- palette (light / dark) ----
    private val dark by lazy {
        (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }
    private val cBg get() = if (dark) 0xFF101317.toInt() else 0xFFF2F4F8.toInt()
    private val cCard get() = if (dark) 0xFF1C2027.toInt() else Color.WHITE
    private val cText get() = if (dark) 0xFFE8EAED.toInt() else 0xFF1B1F24.toInt()
    private val cSub get() = if (dark) 0xFF9AA0A6.toInt() else 0xFF5F6368.toInt()
    private val cLine get() = if (dark) 0xFF2A2F37.toInt() else 0xFFE3E6EB.toInt()
    private val cAccent = 0xFF1A56DB.toInt()
    private val cGreen = 0xFF1E8E3E.toInt()
    private val cRed = 0xFFD93025.toInt()
    private val cAmber get() = if (dark) 0xFFFFB74D.toInt() else 0xFF9A5B00.toInt()
    private val cAmberSoft get() = if (dark) 0xFF33270F.toInt() else 0xFFFFF4E0.toInt()
    private val cGreenSoft get() = if (dark) 0xFF17331F.toInt() else 0xFFE6F4EA.toInt()
    private val cBlueSoft get() = if (dark) 0xFF16233F.toInt() else 0xFFE8F0FE.toInt()
    private val cBlueLine get() = if (dark) 0xFF2B3F66.toInt() else 0xFFC6D7FB.toInt()
    private val cRedSoft get() = if (dark) 0xFF3A1D1B.toInt() else 0xFFFCE8E6.toInt()

    private var all = listOf<AppItem>()
    private var shown = listOf<AppItem>()
    private var rows = listOf<Any>()          // String = section header, AppItem = app
    private var recent = mapOf<String, Long>()
    private var groups = listOf<Group>()
    private var showSystem = false
    private var query = ""
    private var logQuery = ""
    private var chartQuery = ""
    /** The three search boxes (Apps, Activity, Charts) share one text. */
    private val searchBoxes = arrayOfNulls<EditText>(3)
    private var shownGroups = listOf<Group>()
    private lateinit var summaryHint: TextView
    /** Charts/Summary range: 0 = today, 1 = last 24 hours, 2 = last 7 days. */
    private var range: Int
        get() = getSharedPreferences("ui", MODE_PRIVATE).getInt("range", 1)
        set(v) { getSharedPreferences("ui", MODE_PRIVATE).edit().putInt("range", v).apply() }
    private val rangeNames = listOf("Today", "24 hours", "7 days")

    private fun rangeStart(): Long {
        val now = System.currentTimeMillis()
        val t = when (range) {
            0 -> java.util.Calendar.getInstance().apply {
                set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
            }.timeInMillis
            1 -> now - 24 * 3600 * 1000L
            else -> now - ActivityLog.KEEP_MS
        }
        return maxOf(t, ActivityLog.since())
    }
    private fun rangeSnap() = rangeStart().let { c -> ActivityLog.snapshot().filter { it.time >= c } }
    private fun rangeLabel(): String {
        val f = java.text.SimpleDateFormat("d MMM, HH:mm", java.util.Locale.getDefault())
        val start = rangeStart()
        val wanted = when (range) { 0 -> 0L; 1 -> System.currentTimeMillis() - 24 * 3600 * 1000L; else -> System.currentTimeMillis() - ActivityLog.KEEP_MS }
        return if (range != 0 && start > wanted + 60_000) "Since ${f.format(start)}"
            else "${f.format(start)} – ${f.format(System.currentTimeMillis())}"
    }
    private fun groupsOf(snap: List<ActivityLog.Entry>) = snap.groupBy { it.pkg ?: it.label }
        .map { (k, v) -> Group(k, v.first().pkg, v.first().label, v) }
        .sortedByDescending { it.events.first().time }
    private val icons = HashMap<String, Drawable?>()

    private lateinit var statusCard: LinearLayout
    private lateinit var statusTitle: TextView
    private lateinit var statusSub: TextView
    private lateinit var power: ImageView
    private lateinit var headerState: TextView
    private lateinit var statBlocked: TextView
    private lateinit var statApps: TextView
    private lateinit var statCountries: TextView
    private lateinit var statIps: TextView
    private lateinit var tabCharts: TextView
    private val tabViews = mutableListOf<TextView>()
    /** Tabs 3–5 reuse the Apps list with a filter: Allowed, Not allowed, Blocked. */
    private fun isAppsTab(n: Int) = n == 0 || n >= 3
    private fun slotOf(n: Int) = if (isAppsTab(n)) 0 else n
    private lateinit var chartsPanel: ScrollView
    private lateinit var chartsBox: LinearLayout
    private var currentTab = 0
    private lateinit var tabApps: TextView
    private lateinit var tabLog: TextView
    private lateinit var appsPanel: LinearLayout
    private lateinit var logPanel: LinearLayout
    private lateinit var logSummary: TextView
    private lateinit var logEmpty: TextView
    private lateinit var appsAdapter: BaseAdapter
    private lateinit var logAdapter: BaseAdapter

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, k ->
        if (k == "status" || k == "enabled") runOnUiThread { refreshHeader(); checkHealth() }
    }

    private fun px(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun round(color: Int, r: Int, stroke: Int? = null) = GradientDrawable().apply {
        setColor(color); cornerRadius = px(r).toFloat()
        if (stroke != null) setStroke(px(1), stroke)
    }
    private fun text(s: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = s; textSize = size; setTextColor(color)
        if (bold) setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL))
    }
    private fun lp(w: Int, h: Int, weight: Float = 0f) = LinearLayout.LayoutParams(w, h, weight)
    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        actionBar?.hide()
        GeoIp.init(this)
        reloadRules()
        window.statusBarColor = cAccent

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(cBg) }
        rootView = root
        // Keep content clear of the status / navigation bars (Android 15 draws edge-to-edge).
        root.setOnApplyWindowInsetsListener { v, insets ->
            val top: Int; val bottom: Int
            if (Build.VERSION.SDK_INT >= 30) {
                val b = insets.getInsets(WindowInsets.Type.systemBars()); top = b.top; bottom = b.bottom
            } else {
                @Suppress("DEPRECATION") run { top = insets.systemWindowInsetTop; bottom = insets.systemWindowInsetBottom }
            }
            v.setPadding(0, 0, 0, bottom)
            header.setPadding(px(20), top + px(10), px(16), px(14))
            insets
        }

        // ---- header ----
        header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setBackgroundColor(cGreen) }
        val titles = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val titleRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        titleRow.addView(ImageView(this).apply {
            background = getDrawable(R.drawable.ic_launcher_background)
            setImageResource(R.drawable.ic_launcher_foreground)
            clipToOutline = true
            outlineProvider = object : android.view.ViewOutlineProvider() {
                override fun getOutline(v: View, o: android.graphics.Outline) { o.setOval(0, 0, v.width, v.height) }
            }
        }, LinearLayout.LayoutParams(px(34), px(34)).apply { rightMargin = px(10) })
        titleRow.addView(text("Firewall", 24f, Color.WHITE, true))
        titles.addView(titleRow)
        headerState = text("", 13f, 0xE6FFFFFF.toInt())
        titles.addView(headerState)
        header.addView(titles, lp(0, WRAP, 1f))
        power = ImageView(this).apply {
            setImageResource(R.drawable.ic_power)
            setPadding(px(12), px(12), px(12), px(12))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0x40FFFFFF) }
            contentDescription = "Turn firewall on or off"
            setOnClickListener { toggleFirewall() }
        }
        header.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_settings)
            setPadding(px(13), px(13), px(13), px(13))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0x26FFFFFF) }
            contentDescription = "Settings"
            setOnClickListener { securityDialog() }
        }, lp(px(48), px(48)).apply { rightMargin = px(10) })
        header.addView(power, lp(px(52), px(52)))
        root.addView(header)

        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(14), px(14), px(14), 0) }
        root.addView(body, lp(MATCH, 0, 1f))

        banner = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; visibility = View.GONE
            setPadding(px(16), px(10), px(14), px(10)); setOnClickListener { issuesDialog() }
        }
        val bannerText = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        bannerTitle = text("", 15f, cRed, true)
        bannerSub = text("", 12.5f, cText).apply { maxLines = 2; ellipsize = TextUtils.TruncateAt.END }
        bannerText.addView(bannerTitle); bannerText.addView(bannerSub)
        banner.addView(bannerText, lp(0, WRAP, 1f))
        bannerArrow = text("›", 22f, cRed, true).apply { setPadding(px(10), 0, 0, 0) }
        banner.addView(bannerArrow)
        body.addView(banner, lp(MATCH, WRAP).apply { bottomMargin = px(10) })

        // ---- summary card ----
        statusCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = round(cBlueSoft, 16, cBlueLine)
            setPadding(px(16), px(14), px(16), px(14))
            setOnClickListener { showSummary() }
        }
        statusTitle = text("", 16f, cAccent, true)
        statusSub = text("", 12f, cSub)
        statusCard.addView(statusTitle); statusCard.addView(statusSub)
        val tiles = LinearLayout(this).apply { setPadding(0, px(12), 0, 0) }
        statBlocked = statTile(tiles, "Blocked")
        statApps = statTile(tiles, "Apps")
        statCountries = statTile(tiles, "Countries")
        statIps = statTile(tiles, "Allowed IPs")
        statusCard.addView(tiles)
        summaryHint = text("Tap for details ›", 12f, cAccent).apply {
            gravity = Gravity.END; setPadding(0, px(8), 0, 0)
        }
        statusCard.addView(summaryHint)
        body.addView(statusCard)

        // ---- strict mode card ----
        val strict = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; background = round(cCard, 14)
            setPadding(px(18), px(12), px(12), px(12))
        }
        val sv = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        sv.addView(text("Strict mode", 16f, cText, true))
        sv.addView(text("Block every app unless you allow it", 13f, cSub))
        strict.addView(sv, lp(0, WRAP, 1f))
        strict.addView(Switch(this).apply {
            isChecked = Rules.strict(this@MainActivity)
            setOnCheckedChangeListener { _, on ->
                Rules.setStrict(this@MainActivity, on); reloadRules()
                if (on) Toast.makeText(this@MainActivity,
                    "All apps blocked. Allow the ones you trust (browser, WhatsApp, Play Store, Google Play services…).",
                    Toast.LENGTH_LONG).show()
                appsAdapter.notifyDataSetChanged(); restartIfOn(); refreshHeader()
            }
        })
        body.addView(strict, lp(MATCH, WRAP).apply { topMargin = px(10) })

        // ---- segmented tabs ----
        // Scrolls sideways: Apps · Activity · Charts · Allowed · Not allowed · Blocked
        val seg = LinearLayout(this).apply { setPadding(px(4), px(4), px(4), px(4)) }
        val segScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false; background = round(cCard, 22); addView(seg)
        }
        listOf("Apps", "Activity", "Charts", "Allowed", "Not allowed", "Blocked").forEachIndexed { i, name ->
            val tv = text(name, 15f, cText, true).apply {
                gravity = Gravity.CENTER; setPadding(px(18), px(10), px(18), px(10)); setOnClickListener { selectTab(i) }
            }
            tabViews.add(tv); seg.addView(tv, lp(WRAP, WRAP))
        }
        tabApps = tabViews[0]; tabLog = tabViews[1]; tabCharts = tabViews[2]
        body.addView(segScroll, lp(MATCH, WRAP).apply { topMargin = px(12); bottomMargin = px(10) })

        // ---- apps panel ----
        appsPanel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        // Search bar: fixed 🔍 icon, text field, and a × to clear (shown while typing).
        val searchBar = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; background = round(cCard, 22); setPadding(px(14), 0, px(6), 0)
        }
        searchBar.addView(text("🔍", 15f, cSub), lp(WRAP, WRAP).apply { rightMargin = px(8) })
        val clear = text("✕", 15f, cSub).apply { setPadding(px(10), px(8), px(10), px(8)); visibility = View.GONE }
        val search = EditText(this).apply {
            hint = "Search apps"; isSingleLine = true; textSize = 15f
            setTextColor(cText); setHintTextColor(cSub)
            background = null; setPadding(0, px(10), 0, px(10))
            addTextChangedListener(object : TextWatcher {
                override fun afterTextChanged(s: Editable?) {
                    query = s.toString(); clear.visibility = if (query.isEmpty()) View.GONE else View.VISIBLE; filter()
                }
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            })
        }
        clear.setOnClickListener { search.setText("") }
        searchBoxes[0] = search
        searchBar.addView(search, lp(0, WRAP, 1f))
        searchBar.addView(clear)
        appsPanel.addView(searchBar)
        val sysRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(px(6), px(6), 0, px(4)) }
        sysRow.addView(text("Show system apps", 14f, cSub), lp(0, WRAP, 1f))
        sysRow.addView(Switch(this).apply {
            setOnCheckedChangeListener { sw, on ->
                if (!on) { showSystem = false; filter(); return@setOnCheckedChangeListener }
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("⚠  Show system apps?")
                    .setMessage("System apps are part of Android itself (Google Play services, Phone, Messages, " +
                        "Settings, updaters…).\n\nBlocking the wrong one can break notifications, calls over Wi-Fi, " +
                        "app updates, location or the Play Store.\n\nOnly change these if you know what they do.")
                    .setPositiveButton("I understand, show them") { _, _ -> showSystem = true; filter() }
                    .setNegativeButton("Cancel") { _, _ -> sw.isChecked = false }
                    .setOnCancelListener { sw.isChecked = false }
                    .show()
            }
        })
        appsPanel.addView(sysRow)
        val appsList = ListView(this).apply { divider = null; dividerHeight = 0; isVerticalScrollBarEnabled = false; isFastScrollEnabled = true; selector = android.graphics.drawable.ColorDrawable(0) }
        appsAdapter = object : BaseAdapter() {
            override fun getCount() = rows.size
            override fun getItem(i: Int) = rows[i]
            override fun getViewTypeCount() = 2
            override fun getItemViewType(i: Int) = if (rows[i] is String) 1 else 0
            override fun isEnabled(i: Int) = rows[i] !is String
            override fun getItemId(i: Int) = i.toLong()
            override fun getView(i: Int, convert: View?, parent: ViewGroup?): View {
                val r = rows[i]
                if (r is String) return (convert as? TextView ?: text("", 13f, cSub, true).apply {
                    setPadding(px(6), px(14), 0, px(6)); isAllCaps = true; letterSpacing = 0.06f
                }).also { it.text = r }
                return appRow(r as AppItem, convert)
            }
        }
        appsList.adapter = appsAdapter
        appsPanel.addView(appsList, lp(MATCH, 0, 1f))
        body.addView(appsPanel, lp(MATCH, 0, 1f))

        // ---- activity panel ----
        logPanel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        val logTop = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(px(4), 0, 0, px(6)) }
        logSummary = text("", 14f, cSub)
        logTop.addView(logSummary, lp(0, WRAP, 1f))
        logPanel.addView(logTop)
        logPanel.addView(searchField("Search apps in activity", 1) { logQuery = it; refreshLog() },
            lp(MATCH, WRAP).apply { bottomMargin = px(6) })
        logEmpty = text("No blocked connections yet.\nBlocked attempts will appear here.", 14f, cSub).apply {
            gravity = Gravity.CENTER; setPadding(0, px(40), 0, px(40))
        }
        logPanel.addView(logEmpty)
        val logList = ListView(this).apply { divider = null; dividerHeight = 0; isVerticalScrollBarEnabled = false; selector = android.graphics.drawable.ColorDrawable(0) }
        logAdapter = object : BaseAdapter() {
            override fun getCount() = shownGroups.size
            override fun getItem(i: Int) = shownGroups[i]
            override fun getItemId(i: Int) = i.toLong()
            override fun getView(i: Int, convert: View?, parent: ViewGroup?): View = groupRow(shownGroups[i])
        }
        logList.adapter = logAdapter
        logPanel.addView(logList, lp(MATCH, 0, 1f))
        logPanel.addView(text("Country data: IP geolocation by DB-IP.com (offline)", 11f, cSub).apply {
            gravity = Gravity.CENTER; setPadding(0, px(4), 0, px(6))
        })
        body.addView(logPanel, lp(MATCH, 0, 1f))

        // ---- charts panel ----
        chartsPanel = ScrollView(this).apply { visibility = View.GONE; isVerticalScrollBarEnabled = false }
        chartsBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, px(16)) }
        val chartsWrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        chartsWrap.addView(searchField("Filter charts by app", 2) { chartQuery = it; buildCharts() },
            lp(MATCH, WRAP).apply { bottomMargin = px(10) })
        chartsWrap.addView(chartsBox)
        chartsPanel.addView(chartsWrap)
        body.addView(chartsPanel, lp(MATCH, 0, 1f))

        setContentView(root)
        showTab(intent?.getStringExtra("tab") == "log")
        getSharedPreferences(Rules.PREFS, MODE_PRIVATE).registerOnSharedPreferenceChangeListener(prefListener)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 2)
        loadApps()
    }

    private lateinit var header: LinearLayout
    private lateinit var banner: LinearLayout
    private lateinit var bannerTitle: TextView
    private lateinit var bannerSub: TextView
    private lateinit var bannerArrow: TextView
    private lateinit var rootView: View

    // ---------- app lock ----------
    private var unlocked = false
    private var authInProgress = false
    private var leftAt = 0L

    override fun onStart() {
        super.onStart()
        if (authInProgress) return
        val needLock = Security.lockEnabled(this) && Security.deviceSecure(this) &&
            (!unlocked || System.currentTimeMillis() - leftAt > 30_000)
        applyRecentsPrivacy()
        if (!needLock) { rootView.visibility = View.VISIBLE; return }
        if (unlocked) {
            // Re-locking after the user left: dialogs (Settings, Allow app…, Restore…) are separate
            // windows that hiding rootView doesn't cover, so they would stay usable without unlocking.
            // Recreating the activity closes them; the new instance then asks to unlock.
            unlocked = false; rootView.visibility = View.INVISIBLE; recreate(); return
        }
        unlocked = false
        rootView.visibility = View.INVISIBLE
        authInProgress = true
        Security.authenticate(this, "Unlock Firewall",
            onOk = { authInProgress = false; unlocked = true; rootView.visibility = View.VISIBLE },
            onFail = { authInProgress = false; finish() })
    }

    override fun onStop() {
        super.onStop()
        if (unlocked && !authInProgress) leftAt = System.currentTimeMillis()
    }

    /** With app lock on, keep the app's contents (rules, blocked activity) out of the Recents preview. */
    private fun applyRecentsPrivacy() {
        if (Build.VERSION.SDK_INT >= 33)
            setRecentsScreenshotEnabled(!(Security.lockEnabled(this) && Security.deviceSecure(this)))
    }

    // ---------- health banner ----------
    private var issues = listOf<Health.Issue>()
    private var resumed = false
    private val healthPool = java.util.concurrent.Executors.newSingleThreadExecutor()
    private val healthBusy = java.util.concurrent.atomic.AtomicBoolean(false)
    private val healthTick = object : Runnable {
        override fun run() { checkHealth(); rootView.postDelayed(this, 10_000) }
    }

    private fun checkHealth() {
        if (!resumed || !healthBusy.compareAndSet(false, true)) return
        healthPool.execute {
            val found = try { Health.check(this) } catch (_: Exception) { issues }
            healthBusy.set(false)
            runOnUiThread { showIssues(found) }
        }
    }

    private fun showIssues(found: List<Health.Issue>) {
        issues = found
        val top = found.firstOrNull()
        banner.visibility = if (top == null) View.GONE else View.VISIBLE
        if (top == null) return
        val color = if (top.urgent) cRed else cAmber
        banner.background = round(if (top.urgent) cRedSoft else cAmberSoft, 14, color)
        bannerTitle.setTextColor(color); bannerArrow.setTextColor(color)
        bannerTitle.text = "⚠ " + top.title
        bannerSub.text = if (found.size == 1) top.detail
            else "Also: " + found.drop(1).joinToString(", ") { it.title }
    }

    private fun fixIssue(i: Health.Issue) {
        if (i.fix == null) {
            if (i.id == "off") toggleFirewall() else FirewallService.start(this)
            return
        }
        try { startActivity(i.fix) } catch (_: Exception) {
            try { startActivity(Intent(android.provider.Settings.ACTION_SETTINGS)) } catch (_: Exception) { }
        }
    }

    private fun issuesDialog() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(22), px(8), px(22), px(8)) }
        val dlg = AlertDialog.Builder(this).setTitle(if (issues.size == 1) "1 issue" else "${issues.size} issues")
            .setView(ScrollView(this).apply { addView(box) }).setPositiveButton("Close", null).create()
        issues.forEach { i ->
            val color = if (i.urgent) cRed else cAmber
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; background = round(if (i.urgent) cRedSoft else cAmberSoft, 12)
                setPadding(px(14), px(10), px(14), px(10)); setOnClickListener { dlg.dismiss(); fixIssue(i) }
            }
            row.addView(text(i.title + "  ›", 15f, color, true))
            row.addView(text(i.detail, 13f, cText).apply { setPadding(0, px(3), 0, 0) })
            if (i.canHide) row.addView(text("Don't show again", 13f, cSub, true).apply {
                setPadding(0, px(8), px(12), px(4))
                setOnClickListener { Health.hide(this@MainActivity, i.id); dlg.dismiss(); checkHealth() }
            })
            box.addView(row, lp(MATCH, WRAP).apply { bottomMargin = px(8) })
        }
        dlg.show()
    }

    override fun onDestroy() {
        getSharedPreferences(Rules.PREFS, MODE_PRIVATE).unregisterOnSharedPreferenceChangeListener(prefListener)
        healthPool.shutdown()
        super.onDestroy()
    }

    // ---------- schedules ----------

    /** 24-hour time picker: two wheels, hours 00–23 and minutes 00–59. No AM/PM. */
    private fun pickTime(title: String, minute: Int, onPick: (Int) -> Unit) {
        val two = NumberPicker.Formatter { String.format("%02d", it) }
        val hp = NumberPicker(this).apply { minValue = 0; maxValue = 23; value = minute / 60; setFormatter(two); wrapSelectorWheel = true }
        val mp = NumberPicker(this).apply { minValue = 0; maxValue = 59; value = minute % 60; setFormatter(two); wrapSelectorWheel = true }
        val row = LinearLayout(this).apply { gravity = Gravity.CENTER; setPadding(0, px(12), 0, px(4)) }
        row.addView(hp)
        row.addView(text(":", 28f, cText, true).apply { setPadding(px(14), 0, px(14), 0) })
        row.addView(mp)
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        box.addView(row)
        box.addView(text("24-hour clock · e.g. 13:00 = 1 PM", 12f, cSub).apply { gravity = Gravity.CENTER; setPadding(0, 0, 0, px(8)) })
        AlertDialog.Builder(this).setTitle(title).setView(box)
            .setPositiveButton("OK") { _, _ -> hp.clearFocus(); mp.clearFocus(); onPick(hp.value * 60 + mp.value) }
            .setNegativeButton("Cancel", null).show()
    }

    private fun schedulesDialog() {
        val list = Schedules.all(this)
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(22), px(8), px(22), px(8)) }
        val dlg = AlertDialog.Builder(this).setTitle("Schedules")
            .setView(ScrollView(this).apply { addView(box) })
            .setPositiveButton("Done", null)
            .setNeutralButton("+ Add", null).create()
        fun fill() {
            box.removeAllViews()
            if (list.isEmpty()) box.addView(text("No schedules yet. Tap + Add, e.g. block social apps 23:00–07:00 every day.", 13.5f, cSub))
            list.forEach { s ->
                val r = LinearLayout(this).apply {
                    gravity = Gravity.CENTER_VERTICAL; setPadding(0, px(10), 0, px(10))
                    setOnClickListener { editSchedule(s) { list.removeAll { it.id == s.id }; if (it != null) list.add(it); Schedules.save(this@MainActivity, list); fill() } }
                }
                val t = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                val active = Schedules.isActive(s)
                t.addView(text(s.name + if (active) "  · active now" else "", 15f, if (active) cRed else cText, true))
                t.addView(text("${Schedules.fmt(s.start)}–${Schedules.fmt(s.end)} · ${Schedules.daysText(s.days)} · ${s.pkgs.size} app(s)", 12.5f, cSub))
                r.addView(t, lp(0, WRAP, 1f))
                r.addView(Switch(this).apply {
                    isChecked = s.enabled
                    setOnCheckedChangeListener { _, on -> s.enabled = on; Schedules.save(this@MainActivity, list); fill() }
                })
                box.addView(r)
            }
        }
        fill()
        dlg.setOnShowListener {
            dlg.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                editSchedule(null) { if (it != null) { list.add(it); Schedules.save(this, list); fill() } }
            }
        }
        dlg.show()
    }

    /** Edit (or create when s == null). onDone(null) means delete. */
    private fun editSchedule(s: Schedules.Schedule?, onDone: (Schedules.Schedule?) -> Unit) {
        val w = s?.copy(pkgs = s.pkgs.toMutableSet())
            ?: Schedules.Schedule(System.currentTimeMillis(), "Schedule", 0x7F, 23 * 60, 7 * 60, mutableSetOf(), true)
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(22), px(8), px(22), 0) }
        val name = EditText(this).apply { setText(w.name); isSingleLine = true; hint = "Name (e.g. Night, Study)" }
        box.addView(name)
        fun link(): TextView = text("", 14.5f, cAccent, true).apply { setPadding(0, px(12), 0, px(4)) }
        val tStart = link(); val tEnd = link(); val tDays = link(); val tApps = link()
        fun refresh() {
            tStart.text = "From ${Schedules.fmt(w.start)} ›"; tEnd.text = "Until ${Schedules.fmt(w.end)} ›"
            tDays.text = "Days: ${Schedules.daysText(w.days)} ›"
            val names = w.pkgs.map { appLabel(it) }.sorted()
            tApps.text = "Apps to block: " + (if (names.isEmpty()) "none" else names.take(3).joinToString(", ") +
                if (names.size > 3) " +${names.size - 3}" else "") + " ›"
        }
        refresh()
        tStart.setOnClickListener { pickTime("Start time", w.start) { w.start = it; refresh() } }
        tEnd.setOnClickListener { pickTime("End time", w.end) { w.end = it; refresh() } }
        tDays.setOnClickListener {
            val checked = BooleanArray(7) { w.days and (1 shl it) != 0 }
            AlertDialog.Builder(this).setTitle("Days")
                .setMultiChoiceItems(arrayOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"), checked) { _, i, on -> checked[i] = on }
                .setPositiveButton("OK") { _, _ -> w.days = checked.foldIndexed(0) { i, acc, on -> if (on) acc or (1 shl i) else acc }; refresh() }
                .setNegativeButton("Cancel", null).show()
        }
        tApps.setOnClickListener {
            val apps = all.filter { !it.system || it.pkg in w.pkgs }.sortedWith(compareBy<AppItem> { it.pkg !in w.pkgs }.thenBy { it.label.lowercase() })
            val checked = BooleanArray(apps.size) { apps[it].pkg in w.pkgs }
            AlertDialog.Builder(this).setTitle("Apps to block")
                .setMultiChoiceItems(apps.map { it.label }.toTypedArray(), checked) { _, i, on -> checked[i] = on }
                .setPositiveButton("OK") { _, _ ->
                    w.pkgs.clear(); apps.forEachIndexed { i, a -> if (checked[i]) w.pkgs.add(a.pkg) }; refresh()
                }.setNegativeButton("Cancel", null).show()
        }
        listOf(tStart, tEnd, tDays, tApps).forEach { box.addView(it) }
        box.addView(text("Selected apps lose internet (Wi-Fi and mobile data) during this time. " +
            "An end time earlier than the start runs overnight. The firewall must be on.", 12.5f, cSub).apply { setPadding(0, px(10), 0, 0) })
        val b = AlertDialog.Builder(this).setTitle(if (s == null) "New schedule" else "Edit schedule")
            .setView(ScrollView(this).apply { addView(box) })
            .setPositiveButton("Save") { _, _ ->
                w.name = name.text.toString().trim().ifEmpty { "Schedule" }
                if (w.pkgs.isEmpty()) Toast.makeText(this, "No apps selected — this schedule won't block anything", Toast.LENGTH_LONG).show()
                onDone(w)
            }
            .setNegativeButton("Cancel", null)
        if (s != null) b.setNeutralButton("Delete") { _, _ -> onDone(null) }
        b.show()
    }

    private fun securityDialog() {
        val page = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(14), px(14), px(14), px(24)) }
        var box = LinearLayout(this)
        fun card(title: String, note: String? = null) {
            box = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; background = round(cCard, 16, cLine); setPadding(px(16), px(14), px(16), px(12))
            }
            box.addView(text(title, 15f, cAccent, true))
            if (note != null) box.addView(text(note, 12.5f, cSub).apply { setPadding(0, px(2), 0, px(4)) })
            page.addView(box, lp(MATCH, WRAP).apply { bottomMargin = px(12) })
        }
        fun link(label: String, onTap: () -> Unit) = text(label, 14.5f, cAccent, true).apply {
            setPadding(0, px(10), 0, px(8)); setOnClickListener { onTap() }
        }
        card("Security")
        fun row(title: String, sub: String, checked: Boolean): Switch {
            val r = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, px(10), 0, px(10)) }
            val t = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            t.addView(text(title, 16f, cText, true)); t.addView(text(sub, 12.5f, cSub))
            r.addView(t, lp(0, WRAP, 1f))
            val sw = Switch(this).apply { isChecked = checked }
            r.addView(sw); box.addView(r)
            return sw
        }
        val secure = Security.deviceSecure(this)
        val lockSw = row("App lock",
            if (secure) "Fingerprint, face or phone PIN to open Firewall"
            else "Set a screen lock (PIN/fingerprint) in phone Settings first",
            Security.lockEnabled(this) && secure)
        lockSw.isEnabled = secure
        val adminSw = row("Uninstall protection",
            "Android blocks uninstalling Firewall while this is on", Security.adminActive(this))
        // Daily summary
        card("Notifications")
        val dsSw = row("Evening summary", "Notification with today's blocked attempts and data used", DailySummary.enabled(this))
        val dsTime = text("", 13.5f, cAccent, true).apply { setPadding(0, 0, 0, px(6)) }
        fun dsText() { dsTime.text = "Time: ${Schedules.fmt(DailySummary.minute(this))} ›" }
        dsText(); box.addView(dsTime)
        dsSw.setOnCheckedChangeListener { _, on -> DailySummary.set(this, on, DailySummary.minute(this)) }
        dsTime.setOnClickListener {
            val m = DailySummary.minute(this)
            pickTime("Summary time", m) { DailySummary.set(this, dsSw.isChecked, it); dsText() }
        }
        // Schedules
        card("Schedules")
        val schedCount = Schedules.all(this).size
        box.addView(text("Block apps at set times: ${if (schedCount == 0) "none yet" else "$schedCount schedule(s)"} ›", 14f, cAccent, true).apply {
            setPadding(0, px(8), 0, px(4)); setOnClickListener { schedulesDialog() }
        })
        if (Build.VERSION.SDK_INT >= 31 &&
            !getSystemService(android.app.AlarmManager::class.java).canScheduleExactAlarms()) {
            box.addView(text("Allow \"Alarms & reminders\" so schedules and timed allows switch on time ›", 13.5f, cAccent, true).apply {
                setPadding(0, px(6), 0, px(4))
                setOnClickListener {
                    try { startActivity(Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        android.net.Uri.parse("package:$packageName"))) } catch (_: Exception) { }
                }
            })
        }
        // Battery optimisation
        card("Battery")
        box.addView(text(if (Extras.batteryFree(this)) "Battery: Unrestricted ✓" else "Battery: Optimised — tap to set Unrestricted ›",
            14f, cAccent, true).apply {
            setPadding(0, px(8), 0, px(4))
            setOnClickListener { try { startActivity(Extras.batteryIntent(this@MainActivity)) } catch (_: Exception) {
                startActivity(Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } }
        })
        box.addView(text("Stops Android from killing the firewall to save battery.", 12.5f, cSub))
        // Always-on VPN (only the user can turn it on, in Android settings)
        card("Always-on VPN")
        val aoState = when (FirewallService.alwaysOn()) {
            null -> "Unknown (turn the firewall on to check)"
            true -> "On ✓"
            false -> "Off"
        }
        val ldState = if (FirewallService.alwaysOn() == null) "Unknown" else if (FirewallService.lockdown()) "On ✓" else "Off"
        box.addView(text("Always-on VPN: $aoState\nBlock connections without VPN: $ldState\nOpen VPN settings ›", 14f, cAccent, true).apply {
            setPadding(0, px(8), 0, px(4))
            setOnClickListener { openVpnSettings() }
        })
        box.addView(text("In VPN settings tap ⚙ next to Firewall and turn both on. Then blocked apps can't connect even while " +
            "Firewall starts, updates or changes rules. Apps you allowed then go through Firewall: this uses a little more battery, " +
            "and a few bank or video apps may refuse it. If one does, turn \"Block connections without VPN\" off.", 12.5f, cSub))
        // Screen-off internet cut
        card("Screen off")
        val soLabel = { m: Int -> if (m == 0) "Off" else "After $m min" }
        val so = text("", 14f, cAccent, true).apply { setPadding(0, px(8), 0, px(4)) }
        fun soText() { so.text = "Cut internet when screen is off: ${soLabel(ScreenOff.minutes(this))} ›" }
        soText()
        so.setOnClickListener {
            val names = ScreenOff.CHOICES.map { soLabel(it) }.toTypedArray()
            AlertDialog.Builder(this).setTitle("Cut internet when screen is off")
                .setSingleChoiceItems(names, ScreenOff.CHOICES.indexOf(ScreenOff.minutes(this)).coerceAtLeast(0)) { d, w ->
                    val m = ScreenOff.CHOICES[w]
                    if (m > 0 && VpnService.prepare(this) != null)
                        Toast.makeText(this, "Turn the firewall on once first, so Android grants VPN permission", Toast.LENGTH_LONG).show()
                    ScreenOff.setMinutes(this, m); soText(); d.dismiss()
                }.setNegativeButton("Cancel", null).show()
        }
        box.addView(so)
        box.addView(text("Blocks every app after the screen has been off this long, and restores when it turns on. " +
            "Skipped while hotspot is on.", 12.5f, cSub))
        card("New apps")
        val newSw = row("Ask about new apps",
            "Notify with Allow / Block when an app is installed (while the firewall is on)", NewApps.enabled(this))
        newSw.setOnCheckedChangeListener { _, on -> NewApps.setEnabled(this, on) }
        card("Allowed IPs", "Addresses every app may reach, even blocked apps (Android 13+).")
        val ipCount = Rules.allowedIps(this).size
        box.addView(link("${if (ipCount == 0) "None yet" else "$ipCount address(es)"} · Manage ›") { manageIps() })
        card("Activity history", "Blocked attempts are kept on this phone for 7 days.")
        box.addView(link("Clear history…") {
            AlertDialog.Builder(this).setTitle("Clear activity?")
                .setMessage("This deletes all saved history (up to 7 days), including what Charts show.")
                .setPositiveButton("Clear") { _, _ -> ActivityLog.clear(this) }
                .setNegativeButton("Cancel", null).show()
        })
        card("Backup & restore")
        box.addView(text("Saves app rules, strict mode and allowed IPs to a file.", 12.5f, cSub))
        val bk = LinearLayout(this).apply { setPadding(0, px(6), 0, px(10)) }
        val dlgRef = arrayOfNulls<android.app.Dialog>(1)
        bk.addView(text("BACK UP…", 14f, cAccent, true).apply {
            setPadding(0, px(10), px(24), px(10))
            setOnClickListener {
                dlgRef[0]?.dismiss()
                val name = "firewall-backup-" + java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US).format(java.util.Date()) + ".json"
                @Suppress("DEPRECATION") startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType("application/json")
                    .putExtra(Intent.EXTRA_TITLE, name), REQ_BACKUP)
            }
        })
        bk.addView(text("RESTORE…", 14f, cAccent, true).apply {
            setPadding(0, px(10), 0, px(10))
            setOnClickListener {
                dlgRef[0]?.dismiss()
                @Suppress("DEPRECATION") startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), REQ_RESTORE)
            }
        })
        box.addView(bk)
        // Full-screen window with its own top bar.
        val dlg = android.app.Dialog(this, if (dark) android.R.style.Theme_DeviceDefault_NoActionBar
            else android.R.style.Theme_DeviceDefault_Light_NoActionBar)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(cBg) }
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setBackgroundColor(cAccent) }
        bar.addView(text("←", 22f, Color.WHITE, true).apply {
            setPadding(px(16), px(12), px(12), px(12)); setOnClickListener { dlg.dismiss() }
        })
        bar.addView(text("Settings", 20f, Color.WHITE, true), lp(0, WRAP, 1f))
        root.addView(bar, lp(MATCH, WRAP))
        root.addView(ScrollView(this).apply { addView(page) }, lp(MATCH, 0, 1f))
        root.setOnApplyWindowInsetsListener { v, insets ->
            val top: Int; val bottom: Int
            if (Build.VERSION.SDK_INT >= 30) {
                val b = insets.getInsets(WindowInsets.Type.systemBars()); top = b.top; bottom = b.bottom
            } else {
                @Suppress("DEPRECATION") run { top = insets.systemWindowInsetTop; bottom = insets.systemWindowInsetBottom }
            }
            bar.setPadding(0, top, 0, 0); v.setPadding(0, 0, 0, bottom); insets
        }
        dlg.setContentView(root)
        dlg.window?.let { w ->
            w.setLayout(MATCH, MATCH)
            @Suppress("DEPRECATION") run { w.statusBarColor = cAccent }
        }
        dlg.setOnDismissListener { refreshLog() }
        dlg.show()
        dlgRef[0] = dlg

        lockSw.setOnCheckedChangeListener { sw, on ->
            if (on) { Security.setLockEnabled(this, true); applyRecentsPrivacy(); return@setOnCheckedChangeListener }
            Security.authenticate(this, "Turn off app lock",
                onOk = { Security.setLockEnabled(this, false); applyRecentsPrivacy() },
                onFail = { sw.isChecked = true })
        }
        adminSw.setOnCheckedChangeListener { sw, on ->
            if (on) {
                dlg.dismiss()
                @Suppress("DEPRECATION") startActivityForResult(Security.adminIntent(this), REQ_ADMIN)
            } else {
                Security.authenticate(this, "Remove uninstall protection",
                    onOk = { Security.dpm(this).removeActiveAdmin(Security.admin(this))
                        Toast.makeText(this, "Uninstall protection off", Toast.LENGTH_SHORT).show() },
                    onFail = { sw.isChecked = true })
            }
        }
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        if (intent?.getStringExtra("tab") == "log") showTab(true)
    }

    private fun showTab(logTab: Boolean) = selectTab(if (logTab) 1 else 0)

    private fun selectTab(n: Int) {
        // Carry the search text from the tab we're leaving to the one we open.
        val q = searchBoxes.getOrNull(slotOf(currentTab))?.text?.toString() ?: ""
        searchBoxes.getOrNull(slotOf(n))?.let { if (it.text.toString() != q) { it.setText(q); it.setSelection(q.length) } }
        val changed = currentTab != n
        currentTab = n
        if (isAppsTab(n) && changed && ::appsAdapter.isInitialized) filter()
        appsPanel.visibility = if (isAppsTab(n)) View.VISIBLE else View.GONE
        logPanel.visibility = if (n == 1) View.VISIBLE else View.GONE
        chartsPanel.visibility = if (n == 2) View.VISIBLE else View.GONE
        if (n == 2) buildCharts()
        tabViews.forEachIndexed { i, tv ->
            val sel = i == n
            tv.background = if (sel) round(cAccent, 18) else null
            tv.setTextColor(if (sel) Color.WHITE else cSub)
        }
    }

    // ---------- Apps list ----------

    // Rule sets cached in memory so scrolling never touches storage.
    private var strictCache = false
    private var wifiSet = setOf<String>()
    private var dataSet = setOf<String>()
    private fun reloadRules() {
        strictCache = Rules.strict(this)
        wifiSet = Rules.listed(this, true); dataSet = Rules.listed(this, false)
    }
    private fun allowedCached(wifi: Boolean, pkg: String) =
        (pkg in (if (wifi) wifiSet else dataSet)) == strictCache

    private class AppHolder(val icon: ImageView, val name: TextView, val pkg: TextView,
                            val wifi: TextView, val data: TextView) { var item: AppItem? = null }

    private fun styleChip(tv: TextView, label: String, allowed: Boolean) {
        tv.text = (if (allowed) "✓ " else "✕ ") + label
        tv.setTextColor(if (allowed) cGreen else cRed)
        tv.background = if (allowed) chipOn else chipOff
    }
    private val chipOn by lazy { round(cGreenSoft, 14) }
    private val chipOff by lazy { round(cRedSoft, 14) }

    private fun appRow(item: AppItem, convert: View?): View {
        val h = convert?.tag as? AppHolder ?: run {
            val row = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL; background = round(cCard, 14)
                setPadding(px(12), px(10), px(10), px(10))
            }
            val icon = ImageView(this)
            row.addView(icon, lp(px(40), px(40)))
            val names = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(12), 0, px(6), 0) }
            val name = text("", 15f, cText, true).apply { isSingleLine = true; ellipsize = TextUtils.TruncateAt.END }
            val pkg = text("", 11f, cSub).apply { isSingleLine = true; ellipsize = TextUtils.TruncateAt.END }
            names.addView(name); names.addView(pkg)
            row.addView(names, lp(0, WRAP, 1f))
            val chips = listOf(true, false).map { wifi ->
                text("", 12f, cGreen, true).apply {
                    gravity = Gravity.CENTER; setPadding(px(8), px(6), px(8), px(6))
                    row.addView(this, lp(px(74), WRAP).apply { leftMargin = px(6) })
                }
            }
            val holder = AppHolder(icon, name, pkg, chips[0], chips[1])
            for ((tv, wifi) in listOf(chips[0] to true, chips[1] to false)) tv.setOnClickListener {
                val it2 = holder.item ?: return@setOnClickListener
                val allowed = allowedCached(wifi, it2.pkg)
                Rules.setAllowed(this, wifi, it2.pkg, !allowed)
                reloadRules()
                styleChip(tv, if (wifi) "Wi-Fi" else "Data", !allowed)
                restartIfOn()
            }
            wrapGap(row).also { it.tag = holder }
            holder
        }
        h.item = item
        h.icon.setImageDrawable(item.icon)
        h.name.text = item.label
        val t = recent[item.pkg]
        if (t != null) {
            // "●  Blocked · 2 min ago": coloured dot, calm grey text.
            val on = allowedCached(true, item.pkg) || allowedCached(false, item.pkg)
            val sp = android.text.SpannableString("●  Blocked · ${ago(t)}")
            sp.setSpan(android.text.style.ForegroundColorSpan(if (on) cSub else cRed), 0, 1, 0)
            h.pkg.text = sp; h.pkg.setTextColor(cSub)
        } else { h.pkg.text = item.pkg; h.pkg.setTextColor(cSub) }
        styleChip(h.wifi, "Wi-Fi", allowedCached(true, item.pkg))
        styleChip(h.data, "Data", allowedCached(false, item.pkg))
        return (h.icon.parent.parent as View)
    }

    /** ListView rows can't have margins, so wrap each card with spacing. */
    private fun wrapGap(v: View, gap: Int = 4) = FrameLayout(this).apply {
        setPadding(0, px(gap), 0, px(gap))
        addView(v, FrameLayout.LayoutParams(MATCH, WRAP))
    }

    // ---------- Activity list ----------

    private fun iconFor(pkg: String?): Drawable? = pkg?.let {
        icons.getOrPut(it) { try { packageManager.getApplicationIcon(it) } catch (_: Exception) { null } }
    }

    private fun ago(t: Long): String {
        val s = (System.currentTimeMillis() - t) / 1000
        return when {
            s < 60 -> "just now"
            s < 3600 -> "${s / 60} min ago"
            s < 86400 -> "${s / 3600} h ago"
            else -> "${s / 86400} d ago"
        }
    }

    private fun dest(e: ActivityLog.Entry): String {
        if (e.port == 53) return "🔎  DNS   ${e.host}"
        val cc = e.country?.let { if (it == "LAN") "Local" else it } ?: "??"
        val host = if (e.host.contains(':')) "[${e.host}]" else e.host
        return "${GeoIp.flag(e.country)}  $cc   $host:${e.port} · ${if (e.proto == 6) "TCP" else "UDP"}"
    }

    private fun groupRow(g: Group): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = round(cCard, 14, cLine)
            setPadding(px(14), px(12), px(12), px(12))
            setOnClickListener { showDetails(g) }
        }
        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val ic = iconFor(g.pkg)
        if (ic != null) top.addView(ImageView(this).apply { setImageDrawable(ic) }, lp(px(36), px(36)))
        else top.addView(text("❔", 22f, cSub).apply { gravity = Gravity.CENTER }, lp(px(36), px(36)))
        val names = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(12), 0, px(6), 0) }
        names.addView(text(g.label, 15f, cText, true).apply { isSingleLine = true; ellipsize = TextUtils.TruncateAt.END })
        val countries = g.events.mapNotNull { it.country }.filter { it != "LAN" }.distinct()
        names.addView(text("${g.events.size} blocked · ${ago(g.events.first().time)}" +
            if (countries.isNotEmpty()) " · " + countries.take(4).joinToString(" ") { GeoIp.flag(it) } else "",
            12f, cSub))
        top.addView(names, lp(0, WRAP, 1f))
        if (g.pkg != null) {
            val w = allowedCached(true, g.pkg); val d = allowedCached(false, g.pkg)
            val (label, bg, fg) = when {
                w && d -> Triple("✓ ALLOWED", cGreenSoft, cGreen)
                w || d -> Triple(if (w) "✓ WI-FI ONLY" else "✓ DATA ONLY", cGreenSoft, cGreen)
                else -> Triple("ALLOW", cAccent, Color.WHITE)
            }
            top.addView(text(label, 12f, fg, true).apply {
                background = round(bg, 14); setPadding(px(12), px(7), px(12), px(7))
                setOnClickListener { askAllow(g) }
            })
        }
        card.addView(top)
        val dests = destinations(g)
        card.addView(View(this).apply { setBackgroundColor(cLine) }, lp(MATCH, px(1)).apply { topMargin = px(10); bottomMargin = px(4) })
        card.addView(destTable(dests.take(4), clickable = false))
        if (dests.size > 4) card.addView(text("+${dests.size - 4} more — tap for full table", 12f, cAccent).apply {
            setPadding(0, px(6), 0, 0)
        })
        return wrapGap(card, 8)
    }

    private fun showDetails(g: Group) {
        if (g.pkg == null && g.events.first().port == 53) {
            AlertDialog.Builder(this).setTitle("DNS lookups")
                .setMessage("These are name lookups made on behalf of apps you have blocked, so they are blocked too. " +
                    "Nothing to allow here — allow the app itself and its lookups will work.\n\n" +
                    g.events.map { it.host }.distinct().take(40).joinToString("\n"))
                .setPositiveButton("OK", null).show()
            return
        }
        val dests = destinations(g)
        val scroll = ScrollView(this).apply { setPadding(px(18), px(8), px(18), 0) }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        box.addView(text("${dests.sumOf { it.hits }} attempts to ${dests.size} destination(s). " +
            if (Build.VERSION.SDK_INT >= 33) "Tap a row to allow that address." else "", 12f, cSub).apply {
            setPadding(0, 0, 0, px(8))
        })
        box.addView(destTable(dests, clickable = true))
        if (g.pkg != null && DataUsage.hasAccess(this)) {
            val du = text("", 12.5f, cText).apply { setPadding(0, px(12), 0, px(4)) }
            box.addView(du)
            val pkg = g.pkg; val start = rangeStart()
            Thread {
                val v = DataUsage.query(this, start, System.currentTimeMillis())[pkg]
                runOnUiThread {
                    du.text = "Data used (${rangeNames[range]}): " + if (v == null) "none" else
                        "${DataUsage.fmt(v.total)} · Wi-Fi ${DataUsage.fmt(v.wifi)} · Mobile ${DataUsage.fmt(v.mobile)}"
                }
            }.start()
        }
        scroll.addView(box)
        val b = AlertDialog.Builder(this).setTitle(g.label).setView(scroll).setNegativeButton("Close", null)
        if (g.pkg != null) b.setPositiveButton("Allow / block app…") { _, _ -> askAllow(g) }
        b.show()
    }

    data class Dest(val ip: String, val host: String, val port: Int, val proto: Int,
                    val country: String?, val hits: Int, val last: Long, val sample: ActivityLog.Entry)

    /** Collapse a group's events into one row per address:port, most-tried first. */
    private fun destinations(g: Group): List<Dest> =
        g.events.groupBy { it.ip + "|" + it.port + "|" + it.host }.map { (_, v) ->
            val e = v.first()
            Dest(e.ip, e.host, e.port, e.proto, e.country,
                ActivityLog.count(v),
                v.maxOf { it.time }, e)
        }.sortedWith(compareByDescending<Dest> { it.hits }.thenByDescending { it.last })

    private fun cell(s: String, w: Int, weight: Float = 0f, color: Int = cText, bold: Boolean = false,
                     mono: Boolean = false, end: Boolean = false) =
        text(s, 12f, color, bold).apply {
            isSingleLine = true; ellipsize = TextUtils.TruncateAt.MIDDLE
            if (mono) typeface = Typeface.MONOSPACE
            gravity = if (end) Gravity.END else Gravity.START
            layoutParams = lp(if (weight > 0) 0 else px(w), WRAP, weight)
        }

    /** Table: Country | Address | Type | Port | Hits */
    private fun destTable(rows: List<Dest>, clickable: Boolean): View {
        val t = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val head = LinearLayout(this).apply { setPadding(0, px(4), 0, px(4)) }
        head.addView(cell("COUNTRY", 66, color = cSub, bold = true))
        head.addView(cell("ADDRESS", 0, 1f, cSub, true))
        head.addView(cell("TYPE", 44, color = cSub, bold = true))
        head.addView(cell("PORT", 54, color = cSub, bold = true))
        head.addView(cell("HITS", 40, color = cSub, bold = true, end = true))
        t.addView(head)
        rows.forEachIndexed { i, d ->
            val r = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL; setPadding(0, px(6), 0, px(6))
                if (i % 2 == 0) background = round(if (dark) 0xFF232831.toInt() else 0xFFF5F7FA.toInt(), 6)
            }
            val dns = d.port == 53
            val cc = if (dns) "DNS" else when (d.country) { null -> "??"; "LAN" -> "LAN"; else -> d.country }
            r.addView(cell((if (dns) "🔎" else GeoIp.flag(d.country)) + " " + cc, 66))
            r.addView(cell(if (dns) d.host else d.ip, 0, 1f, mono = true))
            r.addView(cell(if (dns) "name" else if (d.ip.contains(':')) "IPv6" else "IPv4", 44, color = cSub))
            r.addView(cell("${d.port}/${if (d.proto == 6) "tcp" else "udp"}", 54, color = cSub, mono = true))
            r.addView(cell(d.hits.toString(), 40, color = cRed, bold = true, end = true))
            if (clickable && !dns) r.setOnClickListener { askAllowIp(d.sample) }
            t.addView(r)
        }
        return t
    }

    /** Trace-route alternative: open the browser. */
    private fun lookupOnline(ip: String) {
        val opts = listOf(
            "Owner & network (bgp.he.net)" to "https://bgp.he.net/ip/$ip",
            "Location & company (ipinfo.io)" to "https://ipinfo.io/$ip",
            "Trace route from this phone" to "",
            "Trace route / ping from many countries (ping.pe)" to "https://ping.pe/$ip")
        AlertDialog.Builder(this).setTitle("Look up $ip")
            .setItems(opts.map { it.first }.toTypedArray()) { _, w ->
                if (opts[w].second.isEmpty()) { traceDialog(ip); return@setItems }
                try { startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(opts[w].second))) }
                catch (_: Exception) { Toast.makeText(this, "No browser found", Toast.LENGTH_SHORT).show() }
            }.setNegativeButton("Cancel", null).show()
    }

    /** Undo an allowed address: it goes back to being blocked for blocked apps. */
    private fun askBlockIp(ip: String) {
        AlertDialog.Builder(this).setTitle("Block $ip again?")
            .setMessage("$ip is currently allowed for all apps. Blocking it removes it from the allowed list, " +
                "so blocked apps can't reach it any more.")
            .setPositiveButton("Block address") { _, _ ->
                Rules.setIpAllowed(this, ip, false); restartIfOn()
                Toast.makeText(this, "$ip blocked", Toast.LENGTH_SHORT).show()
            }
            .setNeutralButton("Look up…") { _, _ -> lookupOnline(ip) }
            .setNegativeButton("Cancel", null).show()
    }

    private fun askTrace() {
        val et = EditText(this).apply { hint = "IP or hostname, e.g. 8.8.8.8"; isSingleLine = true }
        AlertDialog.Builder(this).setTitle("Trace route")
            .setView(FrameLayout(this).apply { setPadding(px(22), px(8), px(22), 0); addView(et) })
            .setPositiveButton("Trace") { _, _ -> et.text.toString().trim().takeIf { it.isNotEmpty() }?.let { traceDialog(it) } }
            .setNegativeButton("Cancel", null).show()
    }

    private fun traceDialog(target: String) = TraceActivity.open(this, target)

    private fun askAllowIp(e: ActivityLog.Entry) {
        if (Build.VERSION.SDK_INT < 33) {
            Toast.makeText(this, "Allowing single addresses needs Android 13 or newer.", Toast.LENGTH_LONG).show(); return
        }
        if (e.ip in Rules.allowedIps(this)) { askBlockIp(e.ip); return }
        AlertDialog.Builder(this)
            .setTitle("Allow ${e.ip}?")
            .setMessage("${GeoIp.flag(e.country)} ${e.country ?: "Unknown country"}\n\n" +
                "Android lets a firewall without root allow an address for ALL apps, not one app only. " +
                "Every app will be able to reach ${e.ip}.")
            .setPositiveButton("Allow address") { _, _ ->
                Rules.setIpAllowed(this, e.ip, true); restartIfOn()
                Toast.makeText(this, "${e.ip} allowed", Toast.LENGTH_SHORT).show()
            }
            .setNeutralButton("Look up…") { _, _ -> lookupOnline(e.ip) }
            .setNegativeButton("Cancel", null).show()
    }

    private fun manageIps() {
        val ips = Rules.allowedIps(this).sorted()
        if (ips.isEmpty()) {
            AlertDialog.Builder(this).setTitle("Allowed IPs")
                .setMessage("You haven't allowed any IP addresses.\n\nTo allow one: open Activity, tap an app's card, " +
                    "then tap the address you want and choose \"Allow address\".\n\n" +
                    "Note: uninstalling Firewall erases all your settings, including this list.")
                .setPositiveButton("OK", null).show(); return
        }
        AlertDialog.Builder(this).setTitle("Allowed addresses — tap to remove")
            .setItems(ips.map { ip ->
                val cc = try { GeoIp.country(java.net.InetAddress.getByName(ip)) } catch (_: Exception) { null }
                "${GeoIp.flag(cc)}  $ip"
            }.toTypedArray()) { _, i ->
                Rules.setIpAllowed(this, ips[i], false); restartIfOn()
                Toast.makeText(this, "${ips[i]} removed", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Close", null).show()
    }

    private fun askAllow(g: Group) {
        val pkg = g.pkg ?: return
        val until = Extras.tempUntil(this, pkg)
        val dark = pkg in Extras.screenOnly(this)
        val fmtT = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
        AlertDialog.Builder(this)
            .setTitle(g.label)
            .setItems(arrayOf("Allow on Wi-Fi", "Allow on mobile data", "Allow on both", "Block everywhere",
                if (until != null) "End temporary allow (until ${fmtT.format(java.util.Date(until))})" else "Allow for 15 minutes",
                "Allow for 1 hour",
                if (dark) "✓ Block when screen is off (tap to stop)" else "Block when screen is off")) { _, w ->
                if (w >= 4) {
                    when (w) {
                        4 -> if (until != null) Extras.endTemp(this, pkg) else Extras.allowFor(this, pkg, 15)
                        5 -> Extras.allowFor(this, pkg, 60)
                        6 -> Extras.setScreenOnly(this, pkg, !dark)
                    }
                    reloadRules(); appsAdapter.notifyDataSetChanged(); logAdapter.notifyDataSetChanged(); restartIfOn()
                    Toast.makeText(this, when (w) {
                        4 -> if (until != null) "${g.label}: temporary allow ended" else "${g.label} allowed for 15 min"
                        5 -> "${g.label} allowed for 1 hour"
                        else -> if (dark) "${g.label}: no longer blocked when screen off" else "${g.label} blocked while screen is off"
                    }, Toast.LENGTH_SHORT).show()
                    return@setItems
                }
                if (w == 3) {
                    Rules.setAllowed(this, true, pkg, false); Rules.setAllowed(this, false, pkg, false)
                    reloadRules(); appsAdapter.notifyDataSetChanged(); logAdapter.notifyDataSetChanged(); restartIfOn()
                    Toast.makeText(this, "${g.label} blocked", Toast.LENGTH_SHORT).show()
                    return@setItems
                }
                if (w != 1) Rules.setAllowed(this, true, pkg, true)
                if (w != 0) Rules.setAllowed(this, false, pkg, true)
                reloadRules(); logAdapter.notifyDataSetChanged()
                appsAdapter.notifyDataSetChanged(); restartIfOn()
                Toast.makeText(this, "${g.label} allowed", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun refreshLog() {
        // Same period as the Summary card (Today / 24 hours / 7 days), so the numbers match.
        val snap = rangeSnap()
        groups = groupsOf(snap)
        shownGroups = if (logQuery.isBlank()) groups
            else groups.filter { it.label.contains(logQuery, true) || (it.pkg?.contains(logQuery, true) == true) }
        logSummary.text = if (snap.isEmpty()) "Recent activity"
            else "${ActivityLog.count(snap)} blocked attempts · ${groups.count { it.pkg != null }} app(s) · ${rangeNames[range]}"
        logEmpty.visibility = if (shownGroups.isEmpty()) View.VISIBLE else View.GONE
        logEmpty.text = if (snap.isEmpty()) "No blocked connections (${rangeNames[range]}).\nChange the period in Charts."
            else "No apps match \"$logQuery\"."
        logAdapter.notifyDataSetChanged()
        updateStats()
        if (currentTab == 2) buildCharts()
        if (currentTab >= 3 || (currentTab == 0 && Recent.last24h(this).keys != recent.keys)) filter()
    }

    // ---------- summary + charts ----------

    private fun statTile(parent: LinearLayout, label: String): TextView {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        val v = text("0", 20f, cText, true).apply { gravity = Gravity.CENTER }
        box.addView(v); box.addView(text(label, 11f, cSub).apply { gravity = Gravity.CENTER })
        parent.addView(box, lp(0, WRAP, 1f))
        return v
    }

    /** Rounded search box with fixed icon and a clear button. */
    private fun searchField(hint: String, slot: Int, onChange: (String) -> Unit): LinearLayout {
        val bar = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; background = round(cCard, 22); setPadding(px(14), 0, px(6), 0)
        }
        bar.addView(text("🔍", 14f, cSub), lp(WRAP, WRAP).apply { rightMargin = px(8) })
        val clear = text("✕", 14f, cSub).apply { setPadding(px(10), px(6), px(10), px(6)); visibility = View.GONE }
        val et = EditText(this).apply {
            this.hint = hint; isSingleLine = true; textSize = 14f
            setTextColor(cText); setHintTextColor(cSub); background = null; setPadding(0, px(8), 0, px(8))
            addTextChangedListener(object : TextWatcher {
                override fun afterTextChanged(e: Editable?) {
                    val q = e.toString(); clear.visibility = if (q.isEmpty()) View.GONE else View.VISIBLE; onChange(q)
                }
                override fun beforeTextChanged(x: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(x: CharSequence?, a: Int, b: Int, c: Int) {}
            })
        }
        clear.setOnClickListener { et.setText("") }
        searchBoxes[slot] = et
        bar.addView(et, lp(0, WRAP, 1f)); bar.addView(clear)
        return bar
    }

    private fun appLabel(pkg: String): String =
        all.firstOrNull { it.pkg == pkg }?.label ?: try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
        } catch (_: Exception) { pkg }

    /** Charts card: top apps by data used in the selected range (Android network stats). */
    private fun dataUsageSection() {
        val sec = section("Data usage", "Wi-Fi + mobile data per app · from Android's stats (updates every few minutes)")
        if (!DataUsage.hasAccess(this)) {
            sec.addView(text("To show data used by each app, allow Usage access for Firewall. " +
                "Nothing leaves your phone.", 13f, cText).apply { setPadding(0, px(8), 0, px(8)) })
            sec.addView(text("Allow Usage access ›", 14f, cAccent, true).apply {
                setPadding(0, px(6), 0, px(4))
                setOnClickListener { try { startActivity(DataUsage.settingsIntent()) } catch (_: Exception) { } }
            })
            return
        }
        val loading = text("Loading…", 13f, cSub).apply { setPadding(0, px(8), 0, 0) }
        sec.addView(loading)
        val start = rangeStart(); val end = System.currentTimeMillis()
        Thread {
            val q = chartQuery
            val u = DataUsage.query(this, start, end).entries
                .filter { q.isBlank() || it.key.contains(q, true) || appLabel(it.key).contains(q, true) }
                .sortedByDescending { it.value.total }
            runOnUiThread {
                sec.removeView(loading)
                if (u.isEmpty()) { sec.addView(text("No data used in this period.", 13f, cSub).apply { setPadding(0, px(8), 0, 0) }); return@runOnUiThread }
                val tw = u.sumOf { it.value.wifi }; val tm = u.sumOf { it.value.mobile }
                val t = LinearLayout(this).apply { setPadding(0, px(10), 0, px(4)) }
                statTile(t, "Total").text = DataUsage.fmt(tw + tm)
                statTile(t, "Wi-Fi").text = DataUsage.fmt(tw)
                statTile(t, "Mobile").text = DataUsage.fmt(tm)
                sec.addView(t)
                val max = u.first().value.total
                u.take(10).forEach { (pkg, v) ->
                    val name = appLabel(pkg)
                    // bar values in KB so large totals fit in Int
                    bar(sec, name, (v.total / 1024).toInt(), (max / 1024).toInt().coerceAtLeast(1), iconFor(pkg),
                        DataUsage.fmt(v.total)) { usageDialog(name, v) }
                }
            }
        }.start()
    }

    private fun usageDialog(name: String, v: DataUsage.Usage) {
        AlertDialog.Builder(this).setTitle(name).setMessage(
            "${rangeNames[range]} · ${rangeLabel()}\n\n" +
            "Wi-Fi: ${DataUsage.fmt(v.wifi)}\n   ↓ ${DataUsage.fmt(v.wifiRx)}   ↑ ${DataUsage.fmt(v.wifiTx)}\n\n" +
            "Mobile data: ${DataUsage.fmt(v.mobile)}\n   ↓ ${DataUsage.fmt(v.mobRx)}   ↑ ${DataUsage.fmt(v.mobTx)}\n\n" +
            "Total: ${DataUsage.fmt(v.total)}"
        ).setPositiveButton("Close", null).show()
    }

    /** Detail dialog for one IP or one country: which apps, addresses, ports, hostnames. */
    private fun breakdown(title: String, es: List<ActivityLog.Entry>, ip: String?) {
        fun hits(l: List<ActivityLog.Entry>) = ActivityLog.count(l)
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(22), px(4), px(22), px(8)) }
        fun head(t: String) = box.addView(text(t, 13f, cAccent, true).apply { setPadding(0, px(14), 0, px(4)) })
        fun line(t: String) = box.addView(text(t, 13.5f, cText).apply { setPadding(0, px(3), 0, px(3)) })
        val first = es.firstOrNull()
        head("Overview")
        line("Blocked attempts: ${hits(es)}")
        if (first != null) {
            if (ip != null) {
                line("Country: ${GeoIp.flag(first.country)} ${first.country ?: "unknown"}")
                line("Type: ${if (ip.contains(':')) "IPv6" else "IPv4"}")
                if (ip in Rules.allowedIps(this)) line("Status: allowed")
            }
            val tf = java.text.SimpleDateFormat("d MMM, HH:mm", java.util.Locale.getDefault())
            line("First seen: ${tf.format(es.minOf { it.time })}")
            line("Last seen: ${tf.format(es.maxOf { it.time })}")
        }
        head("Apps")
        es.groupBy { it.label }.map { it.key to hits(it.value) }.sortedByDescending { it.second }
            .forEach { line("${it.first} — ${it.second}") }
        val names = es.map { it.host }.filter { it.isNotBlank() && it != ip }.distinct()
        if (names.isNotEmpty()) { head("Hostnames"); names.take(20).forEach { line(it) } }
        if (ip == null) {
            head("IP addresses")
            es.groupBy { it.ip }.map { it.key to hits(it.value) }.sortedByDescending { it.second }
                .take(30).forEach { line("${it.first} — ${it.second}") }
        }
        head("Ports")
        line(es.groupBy { it.port }.map { (p, v) -> "$p (${if (v.first().proto == 17) "UDP" else "TCP"}) × ${hits(v)}" }.joinToString(" · "))
        val b = AlertDialog.Builder(this).setTitle(title)
            .setView(ScrollView(this).apply { addView(box) }).setNegativeButton("Close", null)
        if (ip != null && first != null) {
            if (ip in Rules.allowedIps(this)) b.setPositiveButton("Block address…") { _, _ -> askBlockIp(ip) }
            else b.setPositiveButton("Allow address…") { _, _ -> askAllowIp(first) }
        }
        if (ip != null) b.setNeutralButton("Look up…") { _, _ -> lookupOnline(ip) }
        b.show()
    }

    /** Full breakdown behind the summary card. */
    private fun showSummary() {
        val on = Rules.isEnabled(this)
        val snap = rangeSnap()
        val hits = appHits(groupsOf(snap)).filter { it.first.pkg != null }
        val ctry = snap.mapNotNull { it.country }.filter { it != "LAN" }
            .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }
        val strict = Rules.strict(this)
        val word = if (strict) "Allowed" else "Blocked"
        val lw = Rules.listed(this, true); val ld = Rules.listed(this, false)
        val allowW = all.filter { it.pkg in lw }.map { it.label }
        val allowD = all.filter { it.pkg in ld }.map { it.label }
        val ips = Rules.allowedIps(this).sorted()

        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(22), px(4), px(22), px(8)) }
        fun head(t: String) = box.addView(text(t, 13f, cAccent, true).apply { setPadding(0, px(14), 0, px(4)) })
        fun line(t: String) = box.addView(text(t, 13.5f, cText).apply { setPadding(0, px(3), 0, px(3)) })
        fun none(t: String) = box.addView(text(t, 13f, cSub).apply { setPadding(0, px(3), 0, px(3)) })

        head("Period · ${rangeNames[range]}")
        line(rangeLabel())
        head("Status")
        line(if (on) "On · ${Rules.status(this)}" else "Off · nothing is being blocked")
        line("Strict mode: ${if (strict) "on (block unless allowed)" else "off (allow unless blocked)"}")
        head("Data used")
        if (!DataUsage.hasAccess(this)) none("Allow Usage access (Charts → Data usage) to see this")
        else DataUsage.query(this, rangeStart(), System.currentTimeMillis()).values.let { u ->
            line("Total ${DataUsage.fmt(u.sumOf { it.total })} · Wi-Fi ${DataUsage.fmt(u.sumOf { it.wifi })} · Mobile ${DataUsage.fmt(u.sumOf { it.mobile })}")
        }
        head("Blocked attempts · ${hits.sumOf { it.second }}")
        if (hits.isEmpty()) none("Nothing blocked yet")
        hits.forEach { (g, n) -> line("${g.label} — $n") }
        head("Countries · ${ctry.size}")
        if (ctry.isEmpty()) none("None yet")
        ctry.forEach { line("${GeoIp.flag(it.key)} ${it.key} — ${it.value}") }
        head("$word on Wi-Fi · ${allowW.size}")
        if (allowW.isEmpty()) none("None") else line(allowW.joinToString(", "))
        head("$word on mobile data · ${allowD.size}")
        if (allowD.isEmpty()) none("None") else line(allowD.joinToString(", "))
        head("Allowed IPs · ${ips.size}")
        if (ips.isEmpty()) none("None") else ips.forEach { line(it) }

        AlertDialog.Builder(this).setTitle("Summary")
            .setView(ScrollView(this).apply { addView(box) })
            .setPositiveButton("Close", null).show()
    }

    /** Attempts per app, counting every retry. */
    private fun appHits(gs: List<Group> = groups): List<Pair<Group, Int>> = gs.map { g ->
        g to ActivityLog.count(g.events)
    }.sortedByDescending { it.second }

    private fun updateStats() {
        if (!::statBlocked.isInitialized) return
        val snap = rangeSnap(); val gs = groupsOf(snap)
        statBlocked.text = appHits(gs).sumOf { it.second }.toString()
        statApps.text = gs.count { it.pkg != null }.toString()
        summaryHint.text = "${rangeNames[range]} · tap for details ›"
        statCountries.text = snap.mapNotNull { it.country }.filter { it != "LAN" }.distinct().size.toString()
        statIps.text = Rules.allowedIps(this).size.toString()
    }

    private fun section(title: String, note: String? = null): LinearLayout {
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = round(cCard, 14, cLine)
            setPadding(px(16), px(14), px(16), px(12))
        }
        c.addView(text(title, 15f, cText, true))
        if (note != null) c.addView(text(note, 12f, cSub).apply { setPadding(0, px(2), 0, 0) })
        chartsBox.addView(c, lp(MATCH, WRAP).apply { bottomMargin = px(16) })
        return c
    }

    /** One horizontal bar: label · bar (length ∝ value, one hue) · value. */
    private fun bar(parent: LinearLayout, label: String, value: Int, max: Int, icon: Drawable? = null, shown: String? = null, onTap: (() -> Unit)? = null) {
        val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, px(7), 0, px(7)) }
        if (onTap != null) { row.setOnClickListener { onTap() }; row.isClickable = true }
        if (icon != null) row.addView(ImageView(this).apply { setImageDrawable(icon) }, lp(px(20), px(20)).apply { rightMargin = px(8) })
        row.addView(text(label, 12.5f, cText).apply {
            isSingleLine = true; ellipsize = TextUtils.TruncateAt.MIDDLE
        }, lp(px(if (icon != null) 112 else 140), WRAP))
        val track = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        track.addView(View(this).apply { background = round(cAccent, 4) },
            lp(0, px(12), value.toFloat().coerceAtLeast(0.001f)))
        if (max > value) track.addView(View(this), lp(0, px(12), (max - value).toFloat()))
        row.addView(track, lp(0, WRAP, 1f).apply { leftMargin = px(8); rightMargin = px(8) })
        row.addView(text(shown ?: value.toString(), 12.5f, cText, true).apply { gravity = Gravity.END }, lp(px(if (shown != null) 64 else 40), WRAP))
        if (onTap != null) row.addView(text("›", 16f, cSub).apply { gravity = Gravity.END }, lp(px(14), WRAP))
        parent.addView(row)
    }

    private fun buildCharts() {
        chartsBox.removeAllViews()
        // range picker + period label
        val pick = LinearLayout(this).apply { background = round(cCard, 20, cLine); setPadding(px(3), px(3), px(3), px(3)) }
        rangeNames.forEachIndexed { i, n ->
            pick.addView(text(n, 13f, if (i == range) Color.WHITE else cText, i == range).apply {
                gravity = Gravity.CENTER; setPadding(0, px(8), 0, px(8))
                if (i == range) background = round(cAccent, 18)
                setOnClickListener { range = i; refreshLog() }
            }, lp(0, WRAP, 1f))
        }
        chartsBox.addView(pick)
        chartsBox.addView(text(rangeLabel(), 12f, cSub).apply {
            gravity = Gravity.CENTER; setPadding(0, px(6), 0, px(10))
        })
        section("Network tools", "See the route your traffic takes to any address, hop by hop.").addView(
            text("📍  Trace route to an address ›", 14.5f, cAccent, true).apply {
                setPadding(0, px(10), 0, px(4)); setOnClickListener { askTrace() }
            })
        dataUsageSection()
        val snapAll = rangeSnap().let { l ->
            if (chartQuery.isBlank()) l else l.filter { it.label.contains(chartQuery, true) || (it.pkg?.contains(chartQuery, true) == true) }
        }
        val apps = appHits(groupsOf(snapAll)).filter { it.first.pkg != null }
        if (apps.isEmpty()) {
            chartsBox.addView(text("No blocked attempts in this period.", 14f, cSub).apply {
                gravity = Gravity.CENTER; setPadding(0, px(40), 0, px(40))
            })
            return
        }
        val total = apps.sumOf { it.second }
        val hi = apps.first(); val lo = apps.last()

        // Headline numbers
        val head = section("Overview", "Blocked attempts in this period. Allowed apps bypass the firewall and aren't counted.")
        val t1 = LinearLayout(this).apply { setPadding(0, px(12), 0, px(4)) }
        statTile(t1, "Total").text = total.toString()
        statTile(t1, "Average / app").text = (total / apps.size).toString()
        statTile(t1, "Apps").text = apps.size.toString()
        head.addView(t1)
        head.addView(text("▲ Highest: ${hi.first.label} — ${hi.second}", 13f, cText).apply { setPadding(0, px(8), 0, 0) })
        head.addView(text("▼ Lowest: ${lo.first.label} — ${lo.second}", 13f, cText).apply { setPadding(0, px(4), 0, 0) })

        // Activity by hour of day
        val sh = section("Activity by hour", if (range == 2) "All 7 days combined, by time of day" else "Blocked attempts per hour")
        val perHour = IntArray(24)
        val cal = java.util.Calendar.getInstance()
        snapAll.forEach { cal.timeInMillis = it.time; perHour[cal.get(java.util.Calendar.HOUR_OF_DAY)] += it.n }
        val peak = perHour.maxOrNull()?.coerceAtLeast(1) ?: 1
        val cols = LinearLayout(this).apply { gravity = Gravity.BOTTOM; setPadding(0, px(12), 0, 0) }
        perHour.forEachIndexed { h, n ->
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.BOTTOM }
            col.addView(View(this).apply { background = round(if (n == peak && n > 0) cRed else cAccent, 2) },
                lp(MATCH, maxOf(px(2), px(80) * n / peak)).apply { leftMargin = px(1); rightMargin = px(1) })
            col.setOnClickListener {
                Toast.makeText(this, String.format("%02d:00–%02d:59 · %d attempt(s)", h, h, n), Toast.LENGTH_SHORT).show()
            }
            cols.addView(col, lp(0, px(80), 1f))
        }
        sh.addView(cols)
        val axis = LinearLayout(this)
        listOf("0", "6", "12", "18", "23").forEachIndexed { i, t ->
            axis.addView(text(t, 10.5f, cSub).apply { gravity = when (i) { 0 -> Gravity.START; 4 -> Gravity.END; else -> Gravity.CENTER } }, lp(0, WRAP, 1f))
        }
        sh.addView(axis)
        val busiest = perHour.indices.maxByOrNull { perHour[it] } ?: 0
        if (perHour[busiest] > 0) sh.addView(text(String.format("Busiest: %02d:00–%02d:59 (%d) · tap a bar for its count",
            busiest, busiest, perHour[busiest]), 12f, cSub).apply { setPadding(0, px(6), 0, 0) })

        // Apps
        val sa = section("Apps trying to connect", "Top ${minOf(10, apps.size)} by attempts · tap for details")
        apps.take(10).forEach { (g, n) -> bar(sa, g.label, n, hi.second, iconFor(g.pkg)) { showDetails(g) } }

        // Destinations (IP)
        val snap = snapAll.filter { it.port != 53 }
        val ips = snap.groupBy { it.ip }.map { (ip, v) ->
            Triple(ip, v.first().country, ActivityLog.count(v))
        }.sortedByDescending { it.third }
        if (ips.isNotEmpty()) {
            val si = section("Most-contacted IP addresses", "Top ${minOf(10, ips.size)} of ${ips.size} · tap for details")
            val m = ips.first().third
            ips.take(10).forEach { (ip, cc, n) -> bar(si, "${GeoIp.flag(cc)} $ip", n, m) { breakdown(ip, snap.filter { it.ip == ip }, ip) } }
        }

        // Countries
        val ctry = snap.groupBy { it.country ?: "??" }.map { (cc, v) ->
            cc to ActivityLog.count(v)
        }.sortedByDescending { it.second }
        if (ctry.isNotEmpty()) {
            val sc = section("Countries", "Where blocked traffic was headed · tap for details")
            val m = ctry.first().second
            ctry.take(10).forEach { (cc, n) -> bar(sc, "${GeoIp.flag(if (cc == "??") null else cc)} $cc", n, m) {
                breakdown("${GeoIp.flag(if (cc == "??") null else cc)} Country $cc", snap.filter { (it.country ?: "??") == cc }, null)
            } }
        }

        // IPv4 vs IPv6
        val v6 = snap.count { it.ip.contains(':') }; val v4 = snap.size - v6
        if (snap.isNotEmpty()) {
            val sv = section("Address type")
            bar(sv, "IPv4", v4, maxOf(v4, v6)); bar(sv, "IPv6", v6, maxOf(v4, v6))
        }
    }

    // ---------- common ----------

    private fun loadApps() = Thread {
        val pm = packageManager
        val apps = pm.getInstalledApplications(0)
            .filter { it.packageName != packageName }
            .map {
                AppItem(it.packageName, pm.getApplicationLabel(it).toString(), pm.getApplicationIcon(it),
                    (it.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                        (it.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0)
            }
            .sortedBy { it.label.lowercase() }
        runOnUiThread { all = apps; filter() }
    }.start()

    override fun onResume() {
        super.onResume()
        if (Rules.isEnabled(this) && VpnService.prepare(this) != null) {
            Rules.setEnabled(this, false); Rules.setStatus(this, "Off (VPN permission was removed)")
        }
        FirewallService.onChange = { runOnUiThread { refreshHeader(); checkHealth() } }
        val down = Rules.isEnabled(this) && !FirewallService.running
        if (down) FirewallService.start(this)
        resumed = true
        rootView.removeCallbacks(healthTick)
        rootView.postDelayed(healthTick, if (down) 2500 else 0)
        ActivityLog.init(this)
        if (ScreenOff.minutes(this) > 0) try { ScreenOff.sync(this) } catch (_: Exception) { }
        try { Schedules.apply(this, restart = false); DailySummary.schedule(this) } catch (_: Exception) { }
        val bp = getSharedPreferences(Rules.PREFS, MODE_PRIVATE)
        if (Rules.isEnabled(this) && !Extras.batteryFree(this) && !bp.getBoolean("battery_asked", false)) {
            bp.edit().putBoolean("battery_asked", true).apply()
            AlertDialog.Builder(this).setTitle("Keep Firewall running")
                .setMessage("Android may stop Firewall to save battery, and blocked apps would then connect. " +
                    "Allow Firewall to run unrestricted? (You can change this later in Settings.)")
                .setPositiveButton("Allow") { _, _ -> try { startActivity(Extras.batteryIntent(this)) } catch (_: Exception) { } }
                .setNegativeButton("Not now", null).show()
        }
        refreshHeader()
        ActivityLog.listener = { runOnUiThread { refreshLog() } }
        refreshLog()
    }

    override fun onPause() {
        ActivityLog.listener = null; FirewallService.onChange = null
        resumed = false; rootView.removeCallbacks(healthTick)
        super.onPause()
    }

    private fun refreshHeader() {
        val on = Rules.isEnabled(this)
        val up = on && FirewallService.running
        val hc = if (up) cGreen else 0xFFE35D5B.toInt()
        header.setBackgroundColor(hc); window.statusBarColor = hc
        headerState.text = if (up) "Protected" else if (on) "Not protected" else "Off · tap the power button"
        statusTitle.text = if (on) "Summary" else "Firewall is off"
        statusSub.text = if (on) Rules.status(this) else "Nothing is being blocked right now"
        updateStats()
    }

    private fun filter() {
        recent = Recent.last24h(this)
        shown = all.filter {
            (showSystem || !it.system || it.pkg in recent) &&
                (query.isBlank() || it.label.contains(query, true) || it.pkg.contains(query, true))
        }
        if (currentTab >= 3) {
            val blockedPkgs = if (currentTab == 5) rangeSnap().mapNotNull { it.pkg }.toSet() else emptySet()
            val pick = all.filter {
                (query.isBlank() || it.label.contains(query, true) || it.pkg.contains(query, true)) && when (currentTab) {
                    3 -> allowedCached(true, it.pkg) || allowedCached(false, it.pkg)
                    4 -> !allowedCached(true, it.pkg) && !allowedCached(false, it.pkg) && (showSystem || !it.system)
                    else -> it.pkg in blockedPkgs
                }
            }
            val title = when (currentTab) {
                3 -> "Allowed on Wi-Fi or mobile data"
                4 -> "No internet (not allowed)"
                else -> "Tried to connect and were blocked · ${rangeNames[range]}"
            }
            rows = listOf<Any>("$title · ${pick.size}") + pick
            appsAdapter.notifyDataSetChanged(); return
        }
        val rec = shown.filter { it.pkg in recent }.sortedByDescending { recent[it.pkg] }
        rows = if (rec.isEmpty()) listOf<Any>("All apps · ${shown.size}") + shown
            else listOf<Any>("Recent · last 24 hours · ${rec.size}") + rec +
                listOf<Any>("All apps · ${shown.size}") + shown
        appsAdapter.notifyDataSetChanged()
    }

    private fun restartIfOn() { if (Rules.isEnabled(this)) FirewallService.start(this) }

    private fun openVpnSettings() = try { startActivity(Intent(android.provider.Settings.ACTION_VPN_SETTINGS)) }
        catch (_: Exception) { startActivity(Intent(android.provider.Settings.ACTION_SETTINGS)) }

    private fun turnOff() { Rules.setEnabled(this, false); FirewallService.stop(this); refreshHeader() }

    private fun toggleFirewall() {
        if (Rules.isEnabled(this) && FirewallService.lockdown()) {
            AlertDialog.Builder(this).setTitle("Every app will go offline")
                .setMessage("Android's “Block connections without VPN” is on, so no app has internet while Firewall is off. " +
                    "To use the internet without Firewall, turn that switch off first.")
                .setPositiveButton("VPN settings") { _, _ -> openVpnSettings() }
                .setNegativeButton("Cancel", null).setNeutralButton("Turn off anyway") { _, _ -> turnOff() }.show()
        } else if (Rules.isEnabled(this)) turnOff()
        else {
            val ask = VpnService.prepare(this)  // Android's VPN permission dialog (first time only)
            if (ask != null) startActivityForResult(ask, REQ_VPN) else onActivityResult(REQ_VPN, RESULT_OK, null)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        if (req == Security.REQ_AUTH) { Security.onResult(res == RESULT_OK); return }
        if (req == REQ_ADMIN) {
            Toast.makeText(this, if (Security.adminActive(this)) "Uninstall protection on" else "Uninstall protection not enabled",
                Toast.LENGTH_SHORT).show()
            return
        }
        if (req == REQ_BACKUP || req == REQ_RESTORE) {
            val uri = data?.data
            if (res != RESULT_OK || uri == null) return
            try {
                if (req == REQ_BACKUP) {
                    Backup.export(this, uri)
                    Toast.makeText(this, "Backup saved", Toast.LENGTH_SHORT).show()
                } else {
                    val n = Backup.import(this, uri)
                    restartIfOn(); recreate()
                    Toast.makeText(this, "Restored $n setting(s)", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this, "Failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
            return
        }
        if (req != REQ_VPN) return
        if (res == RESULT_OK) {
            Rules.setEnabled(this, true); FirewallService.start(this)
        } else {
            Toast.makeText(this,
                "VPN permission refused. If another VPN is set as Always-on, turn it off first.",
                Toast.LENGTH_LONG).show()
        }
        refreshHeader()
    }

    companion object { private const val REQ_VPN = 1; private const val REQ_ADMIN = 3; private const val REQ_BACKUP = 4; private const val REQ_RESTORE = 5 }
}
