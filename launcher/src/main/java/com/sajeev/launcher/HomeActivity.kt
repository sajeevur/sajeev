package com.sajeev.launcher

import android.annotation.SuppressLint
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.ClipData
import android.view.ViewGroup
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.GestureDetector
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.WindowInsetsAnimation
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextClock
import android.widget.TextView
import androidx.dynamicanimation.animation.DynamicAnimation
import androidx.dynamicanimation.animation.FloatPropertyCompat
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import kotlin.math.abs
import kotlin.math.max

class HomeActivity : Activity() {
    private lateinit var root: GestureLayout
    private lateinit var home: LinearLayout
    private lateinit var clockBox: LinearLayout
    private lateinit var clockView: ClockView
    private lateinit var dateView: TextView
    private lateinit var infoView: TextView
    private lateinit var homeRv: RecyclerView
    private lateinit var dock: LinearLayout
    private lateinit var hint: View
    private lateinit var scrim: View
    private lateinit var drawer: LinearLayout
    private lateinit var search: EditText
    private lateinit var webRow: TextView
    private lateinit var drawerRv: RecyclerView
    private lateinit var rail: LinearLayout
    private lateinit var bubble: TextView
    private lateinit var doneChip: TextView
    private lateinit var anchor: View
    private lateinit var homeBanner: LinearLayout
    private var bannerSnoozed = false
    private lateinit var homeArea: FrameLayout
    private lateinit var dropBar: LinearLayout
    private var openMenu: Ui.Menu? = null
    private var drag: DragInfo? = null
    private var dropped = false

    /** What is being dragged and where it came from. */
    private class DragInfo(val app: AppItem, val source: Int)
    private companion object { const val FROM_DRAWER = 0; const val FROM_HOME = 1; const val FROM_DOCK = 2 }
    private lateinit var homeAdapter: AppAdapter
    private lateinit var drawerAdapter: AppAdapter

    private var progress = 0f
    private var spring: SpringAnimation? = null
    private var appliedVersion = -1
    private var editMode = false
    private var visible: List<AppItem> = emptyList()
    private lateinit var homeDim: View
    private lateinit var wallView: ImageView
    private lateinit var searchRow: LinearLayout
    private lateinit var listBox: FrameLayout
    private var hasWallBlur = false
    private var lastHidden: Set<String> = emptySet()
    private var lastInsets: WindowInsets? = null
    private val repoListener: () -> Unit = { refresh() }

    private fun dp(v: Int) = Ui.dp(this, v)
    private fun iconPx() = dp(P.iconDp)

    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) { Guard.relockAll() }
    }

    /** Every minute: re-check scheduled hiding; refresh only when the hidden set actually changes. */
    private val tick = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) { updateClockTexts(); if (P.hiddenNow() != lastHidden) refresh() }
    }

    @Suppress("DEPRECATION")
    private val wallChanged = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            loadWallBlur()
            Repo.applyStyle(iconRenderPx(), Icons.signature(this@HomeActivity))   // accent colour follows the wallpaper
        }
    }

    // ───────────────────────────── lifecycle ─────────────────────────────

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.setDecorFitsSystemWindows(false)
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        build()
        setContentView(root)
        Repo.listen(repoListener)
        registerReceiver(screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF))
        registerReceiver(tick, IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK); addAction(Intent.ACTION_TIME_CHANGED); addAction(Intent.ACTION_TIMEZONE_CHANGED)
        })
        @Suppress("DEPRECATION")
        registerReceiver(wallChanged, IntentFilter(Intent.ACTION_WALLPAPER_CHANGED))
        applyPrefs()
    }

    override fun onResume() {
        super.onResume()
        homeBanner.visibility = if (!bannerSnoozed && !HomeRole.isDefault(this)) View.VISIBLE else View.GONE
        if (P.version != appliedVersion) applyPrefs() else refresh()
        if (P.blur && !hasWallBlur && WallBlur.hasAccess()) loadWallBlur()
        updateClockTexts()
    }

    override fun onStop() {
        super.onStop()
        // Coming back home always shows the home screen, not a half-open drawer.
        spring?.cancel()
        motionLayers(false)
        if (progress > 0f) { setProgress(0f); onDrawerClosed() }
        setEdit(false)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Home button while already home: close whatever is open.
        if (editMode) setEdit(false)
        if (progress > 0f) animateTo(0f)
    }

    @Deprecated("Deprecated in Java")
    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        when {
            editMode -> setEdit(false)
            progress > 0f -> animateTo(0f)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        HomeRole.onResult(this, req)
    }

    override fun onDestroy() {
        Repo.unlisten(repoListener)
        runCatching { unregisterReceiver(screenOff) }
        runCatching { unregisterReceiver(tick) }
        runCatching { unregisterReceiver(wallChanged) }
        super.onDestroy()
    }

    // ───────────────────────────── views ─────────────────────────────

    @SuppressLint("ClickableViewAccessibility")
    private fun build() {
        root = GestureLayout()
        val shadow = 0x88000000.toInt()

        // Home layer: clock, pinned apps (near the thumb), dock.
        clockView = ClockView(this).apply {
            setOnClickListener { tryStart(Intent(AlarmClock.ACTION_SHOW_ALARMS)) }
        }
        dateView = TextView(this).apply {
            setPadding(dp(2), dp(4), 0, 0)
            setOnClickListener {
                tryStart(Intent(Intent.ACTION_VIEW, CalendarContract.CONTENT_URI.buildUpon().appendPath("time").build()))
            }
        }
        infoView = TextView(this).apply {
            setPadding(dp(2), dp(6), 0, 0)
            setOnClickListener { tryStart(Intent(AlarmClock.ACTION_SHOW_ALARMS)) }
        }
        clockBox = Ui.vbox(this).apply {
            setPadding(dp(28), dp(36), dp(28), 0)
            addView(clockView, LinearLayout.LayoutParams(-1, -2))
            addView(dateView, LinearLayout.LayoutParams(-1, -2))
            addView(infoView, LinearLayout.LayoutParams(-1, -2))
        }

        homeAdapter = AppAdapter({ P.labelsHome }, ::iconPx,
            onClick = { app, v -> if (!editMode) Actions.launch(this, app, v) },
            onLong = { app, v -> if (!editMode) appMenu(app, v, onHome = true) },
            onDrag = { app, v -> startDrag(app, v, FROM_HOME) })
        homeRv = RecyclerView(this).apply {
            layoutManager = GridLayoutManager(context, P.columns)
            adapter = homeAdapter
            overScrollMode = View.OVER_SCROLL_NEVER
            itemAnimator?.changeDuration = 0
            setPadding(dp(8), 0, dp(8), dp(8))
        }
        ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(
            ItemTouchHelper.UP or ItemTouchHelper.DOWN or ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT, 0) {
            override fun isLongPressDragEnabled() = editMode
            override fun onMove(rv: RecyclerView, a: RecyclerView.ViewHolder, t: RecyclerView.ViewHolder): Boolean {
                homeAdapter.move(a.bindingAdapterPosition, t.bindingAdapterPosition); Ui.haptic(rv); return true
            }
            override fun onSwiped(vh: RecyclerView.ViewHolder, dir: Int) {}
            override fun onSelectedChanged(vh: RecyclerView.ViewHolder?, state: Int) {
                vh?.itemView?.animate()?.scaleX(1.15f)?.scaleY(1.15f)?.setDuration(150)?.start()
            }
            override fun clearView(rv: RecyclerView, vh: RecyclerView.ViewHolder) {
                super.clearView(rv, vh)
                vh.itemView.animate().scaleX(1f).scaleY(1f).setDuration(200).start()
                P.putList(P.HOME, homeAdapter.items.map { it.key })
            }
        }).attachToRecyclerView(homeRv)

        dock = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), dp(10), dp(6), dp(10))
        }
        hint = View(this).apply { background = Ui.round(context, 0x88FFFFFF.toInt(), 3) }

        home = Ui.vbox(this).apply {
            addView(clockBox)
            homeArea = FrameLayout(context).apply {
                addView(homeRv, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
            }
            addView(homeArea, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(dock, LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(14), 0, dp(14), dp(10)) })
            addView(hint, LinearLayout.LayoutParams(dp(28), dp(4)).apply {
                gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(6) })
        }

        // Drawer layer: blurred wallpaper + dim scrim, search, A–Z grid.
        scrim = View(this).apply { setBackgroundColor(Color.BLACK); alpha = 0f }

        search = EditText(this).apply {
            hint = "Search apps"
            setHintTextColor(0x99FFFFFF.toInt()); setTextColor(Color.WHITE); textSize = 16f
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            imeOptions = EditorInfo.IME_ACTION_GO or EditorInfo.IME_FLAG_NO_EXTRACT_UI
            background = null
            setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_search, 0, 0, 0)
            compoundDrawablePadding = dp(12)
            setPadding(dp(16), dp(13), dp(8), dp(13))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) { filter() }
            })
            setOnEditorActionListener { _, id, _ ->
                if (id == EditorInfo.IME_ACTION_GO) {
                    val first = visible.firstOrNull()
                    if (first != null) Actions.launch(this@HomeActivity, first, drawerRv.findViewHolderForAdapterPosition(0)?.itemView)
                    else webSearch()
                    true
                } else false
            }
        }
        val gear = gearButton()
        searchRow = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = Ui.glass(context, 28, 0x38)
            elevation = Ui.dpf(context, 2f)
            setPadding(0, 0, dp(4), 0)
            addView(search, LinearLayout.LayoutParams(0, -2, 1f))
            addView(gear, LinearLayout.LayoutParams(dp(48), dp(48)))
        }
        webRow = Ui.text(this, "", 15f).apply {
            setPadding(dp(20), dp(14), dp(20), dp(14))
            background = Ui.ripple(context, Ui.glass(context, 20, 0x1A), 20)
            visibility = View.GONE
            setOnClickListener { webSearch() }
        }

        drawerAdapter = AppAdapter({ P.labels }, ::iconPx,
            onClick = { app, v -> Actions.launch(this, app, v) },
            onLong = { app, v -> appMenu(app, v, onHome = false) },
            onDrag = { app, v -> startDrag(app, v, FROM_DRAWER) })
        drawerRv = RecyclerView(this).apply {
            layoutManager = GridLayoutManager(context, P.columns)
            adapter = drawerAdapter
            setHasFixedSize(true)
            setItemViewCacheSize(40)
            clipToPadding = false
            itemAnimator = null
            isVerticalScrollBarEnabled = false
            addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrollStateChanged(rv: RecyclerView, st: Int) {
                    if (st == RecyclerView.SCROLL_STATE_DRAGGING) { Ui.hideKeyboard(search); search.clearFocus() }
                }
            })
        }
        rail = Ui.vbox(this).apply { gravity = Gravity.CENTER_HORIZONTAL; setPadding(0, dp(8), 0, dp(8)) }
        bubble = Ui.text(this, "", 30f, bold = true).apply {
            gravity = Gravity.CENTER
            background = Ui.round(context, Ui.accent(context), 36)
            setTextColor(Color.BLACK)
            alpha = 0f
        }
        setupRail()

        // Rows fade out softly at the top/bottom edge (only where there is more to scroll).
        val fade = FadeFrame(this, Ui.dpf(this, 40f),
            canUp = { drawerRv.canScrollVertically(-1) }, canDown = { drawerRv.canScrollVertically(1) })
        fade.addView(drawerRv, FrameLayout.LayoutParams(-1, -1))
        drawerRv.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) = fade.invalidate()
        })
        listBox = FrameLayout(this).apply {
            addView(fade, FrameLayout.LayoutParams(-1, -1))
            addView(rail, FrameLayout.LayoutParams(dp(26), -2, Gravity.END or Gravity.CENTER_VERTICAL))
            addView(bubble, FrameLayout.LayoutParams(dp(72), dp(72), Gravity.END).apply { marginEnd = dp(52) })
        }
        drawer = Ui.vbox(this).apply { visibility = View.INVISIBLE }
        homeDim = View(this).apply { setBackgroundColor(Color.BLACK); alpha = 0f }
        wallView = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; alpha = 0f; visibility = View.INVISIBLE }

        doneChip = Ui.pill(this, "Drag icons to rearrange  ·  Done") { setEdit(false) }.apply { visibility = View.GONE }
        // Shown on the home screen whenever Launcher isn't the phone's Home app.
        homeBanner = Ui.vbox(this).apply {
            background = Ui.round(context, 0xF22C2E35.toInt(), 22, 0x33FFFFFF)
            setPadding(dp(18), dp(14), dp(18), dp(14))
            elevation = Ui.dpf(context, 8f)
            visibility = View.GONE
            addView(Ui.text(context, "Launcher isn't your Home app", 16f, bold = true))
            addView(Ui.text(context, "Pressing Home opens your old launcher.", 13f, color = 0xB3FFFFFF.toInt()).apply {
                setPadding(0, dp(2), 0, dp(10)) })
            addView(LinearLayout(context).apply {
                addView(Ui.pill(context, "Set as Home app") { HomeRole.request(this@HomeActivity) })
                addView(Ui.pill(context, "Not now", filled = false) {
                    bannerSnoozed = true; homeBanner.visibility = View.GONE
                }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(10) })
            })
        }
        anchor = View(this)

        root.addView(homeDim, FrameLayout.LayoutParams(-1, -1))
        root.addView(home, FrameLayout.LayoutParams(-1, -1))
        root.addView(wallView, FrameLayout.LayoutParams(-1, -1))
        root.addView(scrim, FrameLayout.LayoutParams(-1, -1))
        root.addView(drawer, FrameLayout.LayoutParams(-1, -1))
        root.addView(doneChip, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL))
        root.addView(homeBanner, FrameLayout.LayoutParams(-1, -2, Gravity.TOP).apply { setMargins(dp(16), 0, dp(16), 0) })
        root.addView(anchor, FrameLayout.LayoutParams(1, 1))
        dropBar = LinearLayout(this).apply { gravity = Gravity.CENTER; visibility = View.GONE }
        root.addView(dropBar, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))
        root.setOnDragListener { _, e -> onDragEvent(e) }

        root.setOnApplyWindowInsetsListener { _, ins -> applyInsets(ins); WindowInsets.CONSUMED }
        // Move the bottom search bar together with the keyboard, frame by frame.
        root.setWindowInsetsAnimationCallback(object : WindowInsetsAnimation.Callback(DISPATCH_MODE_STOP) {
            override fun onProgress(ins: WindowInsets, running: MutableList<WindowInsetsAnimation>): WindowInsets {
                applyInsets(ins); return ins
            }
        })
        root.addOnLayoutChangeListener { _, _, t, _, bm, _, ot, _, ob -> if (bm - t != ob - ot) setProgress(progress) }
    }

    private fun applyInsets(ins: WindowInsets) {
        lastInsets = ins
        val sys = ins.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
        val ime = ins.getInsets(WindowInsets.Type.ime())
        val bottom = max(sys.bottom, ime.bottom)
        home.setPadding(0, sys.top, 0, sys.bottom)
        (doneChip.layoutParams as FrameLayout.LayoutParams).topMargin = sys.top + dp(12)
        (homeBanner.layoutParams as FrameLayout.LayoutParams).topMargin = sys.top + dp(12)
        (dropBar.layoutParams as FrameLayout.LayoutParams).topMargin = sys.top + dp(10)
        if (P.searchPos == P.SEARCH_BOTTOM) {
            drawer.setPadding(0, sys.top + dp(10), 0, bottom + dp(10))
            drawerRv.setPadding(dp(6), dp(4), dp(26), dp(8))
        } else {
            drawer.setPadding(0, sys.top + dp(10), 0, 0)
            drawerRv.setPadding(dp(6), dp(4), dp(26), bottom + dp(12))
        }
    }

    /** Settings button (long-press: hidden apps). The launcher has no app-drawer icon, so this is the way in. */
    private fun gearButton() = ImageView(this).apply {
        setImageResource(R.drawable.ic_settings); alpha = 0.85f
        val p = dp(12); setPadding(p, p, p, p)
        background = Ui.ripple(context, null, 24)
        contentDescription = "Launcher settings (long-press: hidden apps)"
        setOnClickListener { openSettings() }
        setOnLongClickListener { Ui.haptic(it, HapticFeedbackConstants.LONG_PRESS); Actions.vault(this@HomeActivity) { refresh() }; true }
    }

    /** Search bar at the bottom (thumb reach), top, or not at all. */
    private fun layoutDrawer() {
        drawer.removeAllViews()
        val bar = LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(16), dp(6), dp(16), dp(6)) }
        val web = LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(16), dp(4), dp(16), dp(4)) }
        val list = LinearLayout.LayoutParams(-1, 0, 1f)
        when (P.searchPos) {
            P.SEARCH_TOP -> { drawer.addView(searchRow, bar); drawer.addView(webRow, web); drawer.addView(listBox, list) }
            P.SEARCH_HIDDEN -> {
                // No search bar, but keep a settings button so settings can always be reached.
                drawer.addView(LinearLayout(this).apply {
                    gravity = Gravity.END
                    addView(gearButton(), LinearLayout.LayoutParams(dp(44), dp(44)))
                }, LinearLayout.LayoutParams(-1, -2).apply { marginEnd = dp(12) })
                drawer.addView(listBox, list)
            }
            else -> { drawer.addView(listBox, list); drawer.addView(webRow, web); drawer.addView(searchRow, bar) }
        }
        lastInsets?.let { applyInsets(it) }
    }

    private fun loadWallBlur() {
        if (!P.blur) { hasWallBlur = false; wallView.setImageDrawable(null); setProgress(progress); return }
        WallBlur.load(this) { b ->
            hasWallBlur = b != null
            wallView.setImageBitmap(b)
            setProgress(progress)
        }
    }

    private fun iconRenderPx() = minOf(iconPx(), Ui.cellIconCap(this, P.columns))

    private fun applyPrefs() {
        appliedVersion = P.version
        Repo.applyStyle(iconRenderPx(), Icons.signature(this))
        applyClock()
        dock.background = if (P.dockAlpha <= 0) null else Ui.glass(this, 30, P.dockAlpha * 255 / 100)
        homeDim.alpha = P.homeDim / 100f
        if (P.searchPos == P.SEARCH_HIDDEN) search.text.clear()
        layoutDrawer()
        loadWallBlur()
        (homeRv.layoutManager as GridLayoutManager).spanCount = P.columns
        (drawerRv.layoutManager as GridLayoutManager).spanCount = P.columns
        drawerRv.recycledViewPool.clear()
        homeRv.recycledViewPool.clear()
        refresh()
    }

    private fun refresh() {
        if (!P.firstRunDone && Repo.apps.isNotEmpty()) {
            P.firstRunDone = true
            P.putList(P.DOCK, Repo.defaultDock())
            Guard.toast(this, "Swipe up for all apps · long-press any app for options")
        }
        lastHidden = P.hiddenNow()
        homeAdapter.items = P.list(P.HOME).filter { it !in lastHidden }.mapNotNull { Repo.get(it) }
        buildDock()
        filter()
    }

    /** Clock, date and info line from the "Clock & date" settings. */
    private fun applyClock() {
        val centered = P.clockPos != 0
        clockView.centered = centered
        clockView.visibility = if (P.clockStyle == ClockView.OFF) View.GONE else View.VISIBLE
        clockView.refresh()
        val col = Ui.color(this, P.clockColor)
        val shadow = if (android.graphics.Color.luminance(col) < 0.4f) 0x66FFFFFF else 0x88000000.toInt()
        for (t in listOf(dateView, infoView)) {
            t.gravity = if (centered) Gravity.CENTER_HORIZONTAL else Gravity.START
            t.setTextColor(col)
            t.typeface = Ui.font(P.clockFont, P.clockWeight.coerceAtLeast(3))
            t.setShadowLayer(dp(5).toFloat(), 0f, dp(1).toFloat(), shadow)
        }
        dateView.textSize = (P.clockSize * 0.22f).coerceIn(13f, 24f)
        infoView.textSize = (P.clockSize * 0.17f).coerceIn(12f, 18f)
        infoView.alpha = 0.85f
        val top = if (P.clockPos == 2) (resources.displayMetrics.heightPixels * 0.2f).toInt() else dp(36)
        clockBox.setPadding(dp(28), top, dp(28), 0)
        updateClockTexts()
    }

    private fun updateClockTexts() {
        val d = ClockView.dateText(this)
        dateView.text = d ?: ""
        dateView.visibility = if (d == null) View.GONE else View.VISIBLE
        val info = ClockView.infoText(this)
        infoView.text = info ?: ""
        infoView.visibility = if (info == null) View.GONE else View.VISIBLE
    }

    private fun buildDock() {
        dock.removeAllViews()
        val apps = P.list(P.DOCK).filter { it !in lastHidden }.mapNotNull { Repo.get(it) }.take(P.DOCK_MAX)
        dock.visibility = if (apps.isEmpty()) View.GONE else View.VISIBLE
        // Large icon sizes shrink to fit so the dock never overflows.
        val room = (resources.displayMetrics.widthPixels - dp(40)) / max(apps.size, 4) - dp(8)
        val px = minOf(iconPx(), room)
        apps.forEach { app ->
            val arm = Ui.DragArm()
            val iv = ImageView(this).apply {
                setImageBitmap(app.icon); contentDescription = app.label
                setOnClickListener { Actions.launch(this@HomeActivity, app, this) }
                setOnLongClickListener {
                    if (P.lockLayout) return@setOnLongClickListener false
                    Ui.haptic(it, HapticFeedbackConstants.LONG_PRESS)
                    arm.armed = true; it.parent?.requestDisallowInterceptTouchEvent(true)
                    appMenu(app, this, onHome = false); true
                }
            }
            Ui.pressableDrag(iv, arm) { startDrag(app, iv, FROM_DOCK) }
            dock.addView(Ui.vbox(this).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                addView(iv, LinearLayout.LayoutParams(px, px))
                if (P.labelsDock) addView(TextView(context).apply {
                    text = app.label; gravity = Gravity.CENTER
                    ellipsize = android.text.TextUtils.TruncateAt.END
                    setPadding(dp(2), dp(4), dp(2), 0)
                    Ui.styleLabel(this)
                }, LinearLayout.LayoutParams(-1, -2))
            }, LinearLayout.LayoutParams(0, -2, 1f))
        }
    }

    private fun filter() {
        val q = search.text.toString()
        val pool = Repo.apps.filter { it.key !in lastHidden }
        visible = Repo.search(q, pool)
        // Bottom search bar: results grow upward from the bar, best match nearest your thumb.
        val lm = drawerRv.layoutManager as GridLayoutManager
        val rev = P.searchPos == P.SEARCH_BOTTOM && q.isNotBlank()
        if (lm.reverseLayout != rev) lm.reverseLayout = rev
        drawerAdapter.items = visible
        if (q.isBlank()) {
            webRow.visibility = View.GONE
            rail.visibility = View.VISIBLE
            fillRail(pool)
        } else {
            rail.visibility = View.GONE
            webRow.text = "🔎   Search the web for “${q.trim()}”"
            webRow.visibility = if (visible.size <= 2) View.VISIBLE else View.GONE
        }
    }

    // ───────────────────────────── A–Z rail ─────────────────────────────

    private var railLetters = ""
    private var railLast: Char? = null

    private fun fillRail(pool: List<AppItem>) {
        val letters = pool.map { it.letter }.distinct().joinToString("")
        if (letters == railLetters) return
        railLetters = letters
        rail.removeAllViews()
        letters.forEach { ch ->
            rail.addView(Ui.text(this, ch.toString(), 10.5f, bold = true, color = 0xB3FFFFFF.toInt()).apply {
                gravity = Gravity.CENTER; setPadding(0, dp(1), 0, dp(1))
            }, LinearLayout.LayoutParams(-1, -2))
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupRail() {
        rail.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                    if (railLetters.isEmpty()) return@setOnTouchListener true
                    val idx = (e.y / v.height * railLetters.length).toInt().coerceIn(0, railLetters.length - 1)
                    val ch = railLetters[idx]
                    if (ch != railLast) {
                        railLast = ch
                        Ui.haptic(v)
                        val pos = visible.indexOfFirst { it.letter == ch }
                        if (pos >= 0) (drawerRv.layoutManager as GridLayoutManager).scrollToPositionWithOffset(pos, 0)
                        bubble.text = ch.toString()
                        for (i in 0 until rail.childCount) (rail.getChildAt(i) as TextView).apply {
                            val on = i == idx
                            setTextColor(if (on) Ui.accent(context) else 0xB3FFFFFF.toInt())
                            animate().scaleX(if (on) 1.6f else 1f).scaleY(if (on) 1.6f else 1f).translationX(if (on) -dp(10).toFloat() else 0f).setDuration(120).start()
                        }
                    }
                    bubble.translationY = (v.top + e.y - bubble.height / 2f).coerceAtLeast(0f)
                    if (bubble.alpha < 1f) bubble.animate().alpha(1f).setDuration(90).start()
                    v.parent.requestDisallowInterceptTouchEvent(true)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    railLast = null
                    bubble.animate().alpha(0f).setDuration(250).start()
                    for (i in 0 until rail.childCount) rail.getChildAt(i).animate()
                        .scaleX(1f).scaleY(1f).translationX(0f).setDuration(200).start()
                    for (i in 0 until rail.childCount) (rail.getChildAt(i) as TextView).setTextColor(0xB3FFFFFF.toInt())
                }
            }
            true
        }
    }

    // ───────────────────────────── drawer motion ─────────────────────────────

    private object Progress : FloatPropertyCompat<HomeActivity>("progress") {
        override fun getValue(a: HomeActivity) = a.progress
        override fun setValue(a: HomeActivity, v: Float) = a.setProgress(v)
    }

    /** 0 = home, 1 = drawer fully open. Everything visual is derived from this one number. */
    private fun setProgress(raw: Float) {
        val p = raw.coerceIn(0f, 1f)
        progress = p
        val h = root.height.toFloat().takeIf { it > 0 } ?: resources.displayMetrics.heightPixels.toFloat()
        drawer.translationY = (1f - p) * h * 0.92f
        drawer.alpha = (p * 1.4f).coerceAtMost(1f)
        drawer.visibility = if (p > 0.001f) View.VISIBLE else View.INVISIBLE
        // Blurred wallpaper copy fades in; without it, a slightly darker frosted tint.
        val blurred = hasWallBlur && P.blur
        wallView.visibility = if (blurred && p > 0.001f) View.VISIBLE else View.INVISIBLE
        wallView.alpha = p
        val dim = P.dim / 100f + if (blurred) 0f else 0.12f
        scrim.alpha = p * dim
        home.alpha = (1f - p * 1.3f).coerceAtLeast(0f)
        home.translationY = -p * dp(48)
        val s = 1f - 0.05f * p
        home.scaleX = s; home.scaleY = s
    }

    private fun animateTo(target: Float, velocity: Float = 0f) {
        spring?.cancel()
        motionLayers(true)
        spring = SpringAnimation(this, Progress, target).apply {
            spring.stiffness = if (target == 1f) 420f else 520f
            spring.dampingRatio = SpringForce.DAMPING_RATIO_NO_BOUNCY
            setStartVelocity(velocity)
            setMinimumVisibleChange(0.001f)
            addEndListener { _: DynamicAnimation<*>, canceled: Boolean, _: Float, _: Float ->
                if (!canceled) {
                    setProgress(target)
                    motionLayers(false)
                    if (target == 1f) onDrawerOpened() else onDrawerClosed()
                }
            }
            start()
        }
    }

    /**
     * While the drawer moves, home and drawer are each drawn once into a GPU layer and then only
     * slid / faded, instead of redrawing every icon, the blur and the edge fade on every frame.
     * Off again at rest, so scrolling the list doesn't re-render a layer.
     */
    private var layersOn = false
    private fun motionLayers(on: Boolean) {
        if (layersOn == on) return
        layersOn = on
        val t = if (on) View.LAYER_TYPE_HARDWARE else View.LAYER_TYPE_NONE
        home.setLayerType(t, null)
        drawer.setLayerType(t, null)
        // Render both layers right away, so the first frames of the swipe don't pay for it.
        if (on) runCatching { home.buildLayer(); drawer.buildLayer() }
    }

    private fun onDrawerOpened() {
        if (P.autoKeyboard && P.searchPos != P.SEARCH_HIDDEN) Ui.showKeyboard(search)
    }

    private fun onDrawerClosed() {
        Ui.hideKeyboard(search)
        search.clearFocus()
        if (search.text.isNotEmpty()) search.text.clear()
        drawerRv.scrollToPosition(0)
    }

    // ───────────────────────────── gestures ─────────────────────────────

    /** Root view: swipe up = drawer (follows the finger), swipe down = shade, double-tap = lock, long-press = menu. */
    @SuppressLint("ViewConstructor")
    private inner class GestureLayout : FrameLayout(this@HomeActivity) {
        private val slop = ViewConfiguration.get(context).scaledTouchSlop
        private var downX = 0f
        private var downY = 0f
        private var mode = 0          // 0 none, 1 drawer drag, 2 pull-down shade
        private var startP = 0f
        private var fired = false
        private var crossed = false
        private var vt: VelocityTracker? = null

        private val gd = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent) = true
            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (atRest()) doubleTap(); return true
            }
            override fun onLongPress(e: MotionEvent) {
                if (atRest() && mode == 0) homeMenu(e.x, e.y)
            }
        })

        private fun atRest() = progress == 0f && !editMode

        private fun begin(e: MotionEvent) {
            downX = e.x; downY = e.y; mode = 0; fired = false
            vt?.recycle(); vt = VelocityTracker.obtain().also { it.addMovement(e) }
        }

        private fun tryStart(e: MotionEvent): Boolean {
            val dx = e.x - downX; val dy = e.y - downY
            if (abs(dy) < slop || abs(dy) < abs(dx) * 1.2f || editMode) return false
            mode = when {
                spring?.isRunning == true -> 1
                progress == 0f && dy < 0 -> 1
                progress == 0f && dy > 0 && P.swipeDownShade -> 2
                progress == 1f && dy > 0 && !drawerRv.canScrollVertically(-1) && downX < width - dp(34) -> 1
                else -> 0
            }
            if (mode == 1) {
                spring?.cancel()
                startP = progress; downY = e.y; crossed = progress > 0.5f
                motionLayers(true)
                Ui.hideKeyboard(search)
            }
            return mode != 0
        }

        override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    begin(e)
                    // Catch the drawer mid-flight.
                    if (spring?.isRunning == true && progress in 0.02f..0.98f) {
                        spring?.cancel(); mode = 1; startP = progress; crossed = progress > 0.5f; return true
                    }
                }
                MotionEvent.ACTION_MOVE -> { vt?.addMovement(e); if (mode == 0 && tryStart(e)) return true }
            }
            return false
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(e: MotionEvent): Boolean {
            if (mode == 0) gd.onTouchEvent(e)
            if (e.actionMasked != MotionEvent.ACTION_DOWN) vt?.addMovement(e)
            when (e.actionMasked) {
                MotionEvent.ACTION_MOVE -> {
                    if (mode == 0 && tryStart(e)) {
                        gd.onTouchEvent(MotionEvent.obtain(e).apply { action = MotionEvent.ACTION_CANCEL })
                    }
                    when (mode) {
                        1 -> {
                            setProgress(startP - (e.y - downY) / height)
                            val over = progress > 0.5f
                            if (over != crossed) { crossed = over; Ui.haptic(this) }
                        }
                        2 -> if (!fired && e.y - downY > dp(56)) { fired = true; openShade() }
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (mode == 1) {
                        val v = vt?.let { it.computeCurrentVelocity(1000); it.yVelocity } ?: 0f
                        release(v)
                    }
                    mode = 0
                }
                MotionEvent.ACTION_CANCEL -> { if (mode == 1) release(0f); mode = 0 }
            }
            return true
        }

        private fun release(vy: Float) {
            val fling = dp(450)
            val target = when {
                vy < -fling -> 1f
                vy > fling -> 0f
                else -> if (progress > 0.5f) 1f else 0f
            }
            animateTo(target, -vy / height)
        }
    }

    private fun doubleTap() {
        if (!P.doubleTapLock) return
        if (!LockService.lockScreen()) {
            Actions.askService(this, "Double-tap to lock", "To lock the screen with a double-tap (and keep fingerprint unlock working), turn on the Launcher accessibility service.")
        }
    }

    @SuppressLint("WrongConstant")
    private fun openShade() {
        if (LockService.openShade()) return
        try {
            val sb = getSystemService("statusbar")
            sb.javaClass.getMethod("expandNotificationsPanel").invoke(sb)
        } catch (e: Exception) {
            Guard.toast(this, "Turn on the Launcher accessibility service for swipe-down")
        }
    }

    // ───────────────────────────── menus ─────────────────────────────

    private fun homeMenu(x: Float, y: Float) {
        if (P.lockLayout) return   // locked: long-press shows nothing
        Ui.haptic(root, HapticFeedbackConstants.LONG_PRESS)
        anchor.x = x; anchor.y = y
        val m = Ui.Menu(this)
            .item("Wallpaper") { tryStart(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Wallpaper")) }
            .item("Launcher settings") { openSettings() }
            .item("Hidden apps") { Actions.vault(this) { refresh() } }
        if (!P.lockLayout && homeAdapter.itemCount > 1) m.item("Rearrange home") { setEdit(true) }
        openMenu = m
        m.show(anchor)
    }

    private fun appMenu(app: AppItem, v: View, onHome: Boolean) {
        if (P.lockLayout) return   // locked: no menu, no changes, no uninstall
        val m = Ui.Menu(this)
        Actions.addShortcuts(this, m, app, v)
        if (!P.lockLayout) {
            val homeList = P.list(P.HOME)
            if (app.key in homeList) m.item("Remove from home") { P.putList(P.HOME, homeList - app.key); refresh() }
            else m.item("Add to home") { P.putList(P.HOME, homeList + app.key); refresh(); if (progress > 0f) animateTo(0f) }
            val dockList = P.list(P.DOCK)
            if (app.key in dockList) m.item("Remove from dock") { P.putList(P.DOCK, dockList - app.key); refresh() }
            else m.item("Add to dock") {
                if (dockList.size >= P.DOCK_MAX) Guard.toast(this, "Dock is full (${P.DOCK_MAX}). Remove one first")
                else { P.putList(P.DOCK, dockList + app.key); refresh() }
            }
            if (onHome && homeAdapter.itemCount > 1) m.item("Rearrange home") { setEdit(true) }
            m.divider()
            m.item("Hide app") { Actions.hide(this, app) { refresh() } }
            m.item(if (P.isLocked(app.key)) "Remove lock" else "Lock app") { Actions.toggleLock(this, app) { } }
            m.item("Edit icon & name") { AppEdit.show(this, app) }
        }
        m.item("App info") { Actions.info(this, app) }
        m.item("Uninstall") { Actions.uninstall(this, app) }
        openMenu = m
        m.show(v)
    }

    private fun setEdit(on: Boolean) {
        if (editMode == on) return
        editMode = on
        doneChip.visibility = if (on) View.VISIBLE else View.GONE
        homeRv.animate().scaleX(if (on) 0.96f else 1f).scaleY(if (on) 0.96f else 1f).setDuration(200).start()
        homeRv.background = if (on) Ui.glass(this, 24, 0x1A) else null
        if (!on) P.putList(P.HOME, homeAdapter.items.map { it.key })
    }

    // ───────────────────────────── drag & drop ─────────────────────────────

    private fun startDrag(app: AppItem, v: View, source: Int) {
        if (P.lockLayout || editMode) return
        openMenu?.dismiss(); openMenu = null
        val info = DragInfo(app, source)
        val ok = v.startDragAndDrop(ClipData.newPlainText("app", app.key), Ui.IconShadow(v), info, 0)
        if (!ok) return
        drag = info; dropped = false
        Ui.haptic(v, HapticFeedbackConstants.LONG_PRESS)
        if (source == FROM_DRAWER) animateTo(0f)
        if (source == FROM_HOME) v.alpha = 0.25f
        // An empty dock still accepts drops while dragging.
        if (dock.visibility != View.VISIBLE) {
            dock.visibility = View.VISIBLE
            dock.minimumHeight = iconPx() + dp(20)
        }
        showDropBar(source)
    }

    private val zones = ArrayList<Pair<String, TextView>>()

    private fun showDropBar(source: Int) {
        dropBar.removeAllViews(); zones.clear()
        val names = buildList {
            if (source != FROM_DRAWER) add("Remove")
            add("Hide"); add("App info"); add("Uninstall")
        }
        names.forEach { n ->
            val t = Ui.text(this, n, 14f, bold = true).apply {
                gravity = Gravity.CENTER
                setPadding(dp(14), dp(12), dp(14), dp(12))
                background = Ui.glass(context, 22, 0x40)
            }
            zones += n to t
            dropBar.addView(t, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(5), 0, dp(5), 0) })
        }
        dropBar.setPadding(dp(10), 0, dp(10), 0)
        dropBar.alpha = 0f; dropBar.translationY = -dp(20).toFloat()
        dropBar.visibility = View.VISIBLE
        dropBar.animate().alpha(1f).translationY(0f).setDuration(180).start()
    }

    private fun rectIn(v: View): android.graphics.Rect {
        val a = IntArray(2); v.getLocationInWindow(a)
        val r = IntArray(2); root.getLocationInWindow(r)
        val x = a[0] - r[0]; val y = a[1] - r[1]
        return android.graphics.Rect(x, y, x + v.width, y + v.height)
    }

    private fun zoneAt(x: Float, y: Float) =
        zones.firstOrNull { rectIn(it.second).apply { inset(-dp(6), -dp(10)) }.contains(x.toInt(), y.toInt()) }?.first

    private fun overDock(x: Float, y: Float) =
        dock.visibility == View.VISIBLE && rectIn(dock).apply { inset(0, -dp(12)) }.contains(x.toInt(), y.toInt())

    private fun overHome(x: Float, y: Float) = rectIn(homeArea).contains(x.toInt(), y.toInt())

    /** Index in the home grid under (x, y); the end of the list if below/after the icons. */
    private fun homeIndexAt(x: Float, y: Float): Int {
        val r = rectIn(homeRv)
        val child = homeRv.findChildViewUnder(x - r.left, y - r.top)
        val pos = child?.let { homeRv.getChildAdapterPosition(it) } ?: RecyclerView.NO_POSITION
        return if (pos == RecyclerView.NO_POSITION) homeAdapter.itemCount else pos
    }

    /** Index of the home icon under (x, y), or -1 over empty space. */
    private fun homeChildIndexAt(x: Float, y: Float): Int {
        val r = rectIn(homeRv)
        val child = homeRv.findChildViewUnder(x - r.left, y - r.top) ?: return -1
        return homeRv.getChildAdapterPosition(child)
    }

    private fun dockIndexAt(x: Float): Int {
        var i = 0
        for (c in 0 until dock.childCount) {
            val r = rectIn(dock.getChildAt(c))
            if (x > r.centerX()) i = c + 1
        }
        return i
    }

    private fun highlight(zone: String?, dockOn: Boolean, homeOn: Boolean) {
        zones.forEach { (n, t) ->
            val on = n == zone
            t.background = if (on) Ui.round(this, if (n == "Uninstall") 0xCCE53935.toInt() else Ui.accent(this), 22)
                else Ui.glass(this, 22, 0x40)
            t.setTextColor(if (on && n != "Uninstall") Color.BLACK else Color.WHITE)
        }
        val dockBg = if (P.dockAlpha <= 0) null else Ui.glass(this, 30, P.dockAlpha * 255 / 100)
        dock.background = if (dockOn) Ui.round(this, 0x55FFFFFF, 30, Ui.accent(this)) else dockBg
        homeArea.background = if (homeOn && drag?.source != FROM_HOME) Ui.round(this, 0x14FFFFFF, 24) else null
    }

    private var lastZone: String? = null

    private fun onDragEvent(e: android.view.DragEvent): Boolean {
        val info = e.localState as? DragInfo ?: return false
        when (e.action) {
            android.view.DragEvent.ACTION_DRAG_STARTED -> return true
            android.view.DragEvent.ACTION_DRAG_LOCATION -> {
                val zone = zoneAt(e.x, e.y)
                val onDock = zone == null && overDock(e.x, e.y)
                val onHome = zone == null && !onDock && overHome(e.x, e.y)
                if (zone != lastZone) { lastZone = zone; if (zone != null) Ui.haptic(root) }
                highlight(zone, onDock, onHome)
                // Home icons make room as you move over them.
                if (onHome && info.source == FROM_HOME) {
                    val from = homeAdapter.items.indexOfFirst { it.key == info.app.key }
                    // Only over another icon: empty space must not throw the icon to the end.
                    val to = homeChildIndexAt(e.x, e.y)
                    if (from >= 0 && to >= 0 && from != to) { homeAdapter.move(from, to); Ui.haptic(homeRv) }
                }
            }
            android.view.DragEvent.ACTION_DROP -> { dropped = true; drop(info, e.x, e.y) }
            android.view.DragEvent.ACTION_DRAG_ENDED -> endDrag()
        }
        return true
    }

    private fun drop(info: DragInfo, x: Float, y: Float) {
        val key = info.app.key
        val home = P.list(P.HOME); val dockList = P.list(P.DOCK)
        val zone = zoneAt(x, y)
        when {
            zone == "Remove" -> {
                P.putList(P.HOME, home - key); P.putList(P.DOCK, dockList - key)
            }
            zone == "Hide" -> Actions.hide(this, info.app) { refresh() }
            zone == "App info" -> Actions.info(this, info.app)
            zone == "Uninstall" -> Actions.uninstall(this, info.app)
            overDock(x, y) -> {
                val l = (dockList - key).toMutableList()
                if (info.source != FROM_DOCK && l.size >= P.DOCK_MAX) Guard.toast(this, "Dock is full (${P.DOCK_MAX}). Remove one first")
                else {
                    l.add(dockIndexAt(x).coerceIn(0, l.size), key)
                    P.putList(P.DOCK, l)
                    if (info.source == FROM_HOME) P.putList(P.HOME, home - key)
                }
            }
            overHome(x, y) -> {
                if (info.source == FROM_HOME) {
                    // Order already updated live; keep hidden-by-schedule icons at the end.
                    P.putList(P.HOME, homeAdapter.items.map { it.key } + home.filter { it in lastHidden })
                } else {
                    val before = homeAdapter.items.getOrNull(homeIndexAt(x, y))?.key
                    val l = (home - key).toMutableList()
                    val at = before?.let { l.indexOf(it) }?.takeIf { it >= 0 } ?: l.size
                    l.add(at, key)
                    P.putList(P.HOME, l)
                    if (info.source == FROM_DOCK) P.putList(P.DOCK, dockList - key)
                    if (info.source == FROM_DRAWER) Ui.haptic(root, HapticFeedbackConstants.CONFIRM)
                }
            }
        }
    }

    private fun endDrag() {
        drag = null; lastZone = null
        dock.minimumHeight = 0
        highlight(null, false, false)
        dropBar.animate().alpha(0f).translationY(-dp(20).toFloat()).setDuration(160)
            .withEndAction { dropBar.visibility = View.GONE }.start()
        refresh()   // restores the original order if dropped nowhere, shows the new layout otherwise
        homeRv.post { for (i in 0 until homeRv.childCount) (homeRv.getChildAt(i) as? ViewGroup)?.getChildAt(0)?.alpha = 1f }
    }

    // ───────────────────────────── misc ─────────────────────────────

    private fun openSettings() = startActivity(Intent(this, SettingsActivity::class.java))

    private fun webSearch() {
        val q = search.text.toString().trim()
        if (q.isEmpty()) return
        if (!tryStart(Intent(Intent.ACTION_WEB_SEARCH).putExtra("query", q)))
            tryStart(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.google.com/search?q=" + android.net.Uri.encode(q))))
    }

    private fun tryStart(i: Intent): Boolean = try {
        startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
    } catch (e: Exception) { false }
}
