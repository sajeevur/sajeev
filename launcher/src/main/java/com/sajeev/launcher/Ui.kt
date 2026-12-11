package com.sajeev.launcher

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.view.inputmethod.InputMethodManager
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlin.math.roundToInt

object Ui {
    const val WHITE = Color.WHITE
    fun dp(c: Context, v: Int) = (v * c.resources.displayMetrics.density).roundToInt()
    fun dpf(c: Context, v: Float) = v * c.resources.displayMetrics.density

    /** Material You accent from the wallpaper (light tone, readable on dark glass). */
    fun accent(c: Context): Int = c.getColor(android.R.color.system_accent1_200)

    val FONTS = listOf("Sans", "Condensed", "Serif", "Monospace", "Casual", "Handwriting")
    private val FAMILIES = listOf("sans-serif", "sans-serif-condensed", "serif", "monospace", "casual", "cursive")
    val WEIGHTS = listOf("Thin", "Light", "Regular", "Medium", "Bold", "Black")
    private val WEIGHT_VALUES = intArrayOf(100, 300, 400, 500, 700, 900)
    val COLORS = listOf("White", "Material You", "Soft white", "Black", "Gold", "Mint", "Sky", "Rose", "Lavender")

    fun font(fontIdx: Int, weightIdx: Int): Typeface {
        val base = Typeface.create(FAMILIES.getOrElse(fontIdx) { "sans-serif" }, Typeface.NORMAL)
        return Typeface.create(base, WEIGHT_VALUES.getOrElse(weightIdx) { 400 }, false)
    }

    fun color(c: Context, idx: Int): Int = when (idx) {
        1 -> accent(c)
        2 -> 0xDDFFFFFF.toInt()
        3 -> 0xFF111214.toInt()
        4 -> 0xFFFFD54F.toInt()
        5 -> 0xFF80E8C4.toInt()
        6 -> 0xFF81D4FA.toInt()
        7 -> 0xFFF8A5C2.toInt()
        8 -> 0xFFC9B6FF.toInt()
        else -> Color.WHITE
    }

    private var labelTfKey = -1
    private var labelTf: Typeface = Typeface.DEFAULT
    fun labelTypeface(): Typeface {
        val k = P.labelFont * 10 + P.labelWeight
        if (k != labelTfKey) { labelTfKey = k; labelTf = font(P.labelFont, P.labelWeight) }
        return labelTf
    }

    private fun labelStyleSig(c: Context) =
        "${P.labelFont}|${P.labelWeight}|${P.labelSize}|${color(c, P.labelColor)}|${P.labelLines}|${P.labelShadow}"

    /** Applies the "App names" settings to a label. */
    fun styleLabel(t: TextView) {
        val sig = labelStyleSig(t.context)
        if (t.getTag(R.id.label_style) == sig) return   // already styled: setSingleLine etc. are costly
        t.setTag(R.id.label_style, sig)
        val c = t.context
        t.typeface = labelTypeface()
        t.textSize = P.labelSize.toFloat()
        val col = color(c, P.labelColor)
        t.setTextColor(col)
        t.maxLines = P.labelLines
        t.isSingleLine = P.labelLines == 1
        val dark = Color.luminance(col) < 0.4f
        if (P.labelShadow) t.setShadowLayer(dpf(c, 3f), 0f, dpf(c, 1f), if (dark) 0x99FFFFFF.toInt() else 0x99000000.toInt())
        else t.setShadowLayer(0f, 0f, 0f, 0)
    }

    /** Biggest icon that fits a grid cell, so large icon sizes never overlap. */
    fun cellIconCap(c: Context, cols: Int): Int {
        val w = c.resources.displayMetrics.widthPixels - dp(c, 40)
        return w / cols - dp(c, 8)
    }

    fun round(c: Context, color: Int, radiusDp: Int, stroke: Int = 0): GradientDrawable = GradientDrawable().apply {
        setColor(color); cornerRadius = dpf(c, radiusDp.toFloat())
        if (stroke != 0) setStroke(dp(c, 1), stroke)
    }

    /** Frosted panel look: translucent fill + hairline highlight. */
    fun glass(c: Context, radiusDp: Int, alpha: Int = 0x2E) =
        round(c, Color.argb(alpha, 255, 255, 255), radiusDp, Color.argb(0x22, 255, 255, 255))

    fun ripple(c: Context, content: Drawable?, radiusDp: Int): RippleDrawable =
        RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), content, round(c, Color.WHITE, radiusDp))

    fun text(c: Context, s: CharSequence, sp: Float, bold: Boolean = false, color: Int = WHITE) = TextView(c).apply {
        text = s; textSize = sp; setTextColor(color)
        if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    fun vbox(c: Context) = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }

    fun padded(c: Context, v: View) = FrameLayout(c).apply {
        val p = dp(c, 22); setPadding(p, dp(c, 8), p, 0); addView(v)
    }

    fun pill(c: Context, s: String, filled: Boolean = true, onClick: () -> Unit) = text(c, s, 15f, bold = true).apply {
        gravity = Gravity.CENTER
        val p = dp(c, 22); setPadding(p, dp(c, 11), p, dp(c, 11))
        background = ripple(c, if (filled) round(c, accent(c), 24) else glass(c, 24), 24)
        if (filled) setTextColor(Color.BLACK)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            .apply { gravity = Gravity.CENTER_HORIZONTAL }
        setOnClickListener { onClick() }
        pressable(this)
    }

    fun showKeyboard(v: View) {
        v.requestFocus()
        v.postDelayed({ v.context.getSystemService(InputMethodManager::class.java).showSoftInput(v, 0) }, 120)
    }

    fun hideKeyboard(v: View) =
        v.context.getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(v.windowToken, 0)

    fun haptic(v: View, type: Int = HapticFeedbackConstants.CLOCK_TICK) { if (P.haptics) v.performHapticFeedback(type) }

    /** Springy press feedback: shrink on touch, bounce back on release. */
    @SuppressLint("ClickableViewAccessibility")
    fun pressable(v: View, scale: Float = 0.9f) {
        v.setOnTouchListener { view, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> view.animate().scaleX(scale).scaleY(scale).setDuration(110)
                    .setInterpolator(DecelerateInterpolator()).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> view.animate().scaleX(1f).scaleY(1f).setDuration(320)
                    .setInterpolator(OvershootInterpolator(2.5f)).start()
            }
            false
        }
    }

    /** Set after a long-press; the next real finger movement turns it into a drag. */
    class DragArm { var armed = false }

    /** Springy press feedback + "long-press, then move = drag". */
    @SuppressLint("ClickableViewAccessibility")
    fun pressableDrag(v: View, arm: DragArm, onDrag: (() -> Unit)?) {
        val slop = android.view.ViewConfiguration.get(v.context).scaledTouchSlop * 1.5f
        var downX = 0f; var downY = 0f
        v.setOnTouchListener { view, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY; arm.armed = false
                    view.animate().scaleX(0.9f).scaleY(0.9f).setDuration(110).setInterpolator(DecelerateInterpolator()).start()
                }
                MotionEvent.ACTION_MOVE -> if (arm.armed && onDrag != null &&
                    kotlin.math.hypot(e.rawX - downX, e.rawY - downY) > slop) {
                    arm.armed = false
                    view.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
                    onDrag()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    arm.armed = false
                    view.animate().scaleX(1f).scaleY(1f).setDuration(320).setInterpolator(OvershootInterpolator(2.5f)).start()
                }
            }
            false
        }
    }

    /** The icon that follows the finger: a little bigger, held at its centre. */
    class IconShadow(private val v: View) : View.DragShadowBuilder(v) {
        private val scale = 1.18f
        override fun onProvideShadowMetrics(size: android.graphics.Point, touch: android.graphics.Point) {
            val w = (v.width * scale).toInt().coerceAtLeast(1); val h = (v.height * scale).toInt().coerceAtLeast(1)
            size.set(w, h); touch.set(w / 2, h / 2)
        }
        override fun onDrawShadow(canvas: android.graphics.Canvas) { canvas.scale(scale, scale); v.draw(canvas) }
    }

    /** A rounded bottom sheet over a blurred, dimmed background. */
    fun sheet(a: Activity, title: String, content: View, footer: View? = null): Dialog {
        val d = Dialog(a, android.R.style.Theme_DeviceDefault_NoActionBar)
        val box = vbox(a).apply {
            background = GradientDrawable().apply {
                setColor(0xF52C2E35.toInt())
                val r = dpf(a, 28f); cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
            }
            val p = dp(a, 20); setPadding(p, dp(a, 10), p, dp(a, 16))
            addView(View(a).apply { background = round(a, 0x55FFFFFF, 3) },
                LinearLayout.LayoutParams(dp(a, 36), dp(a, 4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(a, 14) })
            addView(text(a, title, 20f, bold = true).apply { setPadding(dp(a, 4), 0, 0, dp(a, 12)) })
            addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
            footer?.let { addView(it, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(a, 12) }) }
        }
        val root = FrameLayout(a).apply {
            setOnClickListener { d.dismiss() }
            addView(box, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
            box.setOnClickListener { }
            setOnApplyWindowInsetsListener { _, ins ->
                val nav = ins.getInsets(android.view.WindowInsets.Type.systemBars())
                box.setPadding(box.paddingLeft, box.paddingTop, box.paddingRight, dp(a, 16) + nav.bottom)
                (box.layoutParams as FrameLayout.LayoutParams).topMargin = nav.top + dp(a, 48)
                ins
            }
        }
        d.setContentView(root)
        d.window?.apply {
            setBackgroundDrawable(ColorDrawable(0x40000000))
            setLayout(-1, -1)
            setDecorFitsSystemWindows(false)
            statusBarColor = Color.TRANSPARENT; navigationBarColor = Color.TRANSPARENT
            if (P.blur && windowManager.isCrossWindowBlurEnabled) {
                addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                attributes = attributes.apply { blurBehindRadius = dp(a, 24) }
            }
            setWindowAnimations(android.R.style.Animation_InputMethod)
        }
        d.show()
        return d
    }

    /** Pick apps (for hidden / locked lists). Checked apps are listed first. */
    fun chooseApps(a: Activity, title: String, selected: Set<String>, onSave: (Set<String>) -> Unit) {
        val chosen = HashSet(selected)
        val apps = Repo.apps.sortedBy { if (it.key in selected) 0 else 1 }
        val rv = RecyclerView(a).apply {
            layoutManager = LinearLayoutManager(a)
            adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
                override fun getItemCount() = apps.size
                override fun onCreateViewHolder(p: ViewGroup, t: Int): RecyclerView.ViewHolder {
                    val row = LinearLayout(a).apply {
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(dp(a, 6), dp(a, 8), dp(a, 6), dp(a, 8))
                        background = ripple(a, null, 14)
                        addView(ImageView(a), LinearLayout.LayoutParams(dp(a, 40), dp(a, 40)))
                        addView(text(a, "", 16f).apply { setPadding(dp(a, 14), 0, 0, 0); maxLines = 1; ellipsize = TextUtils.TruncateAt.END },
                            LinearLayout.LayoutParams(0, -2, 1f))
                        addView(CheckBox(a).apply { isClickable = false; buttonTintList = ColorStateList.valueOf(accent(a)) })
                        layoutParams = RecyclerView.LayoutParams(-1, -2)
                    }
                    return object : RecyclerView.ViewHolder(row) {}
                }
                override fun onBindViewHolder(h: RecyclerView.ViewHolder, i: Int) {
                    val app = apps[i]; val row = h.itemView as LinearLayout
                    (row.getChildAt(0) as ImageView).setImageBitmap(app.icon)
                    (row.getChildAt(1) as TextView).text = app.label
                    val cb = row.getChildAt(2) as CheckBox
                    cb.isChecked = app.key in chosen
                    row.setOnClickListener {
                        if (!chosen.remove(app.key)) chosen.add(app.key)
                        cb.isChecked = app.key in chosen; haptic(row)
                    }
                }
            }
        }
        lateinit var d: Dialog
        val save = pill(a, "Save") { onSave(chosen); d.dismiss() }
        d = sheet(a, title, rv, save)
    }

    /** Floating glass menu shown next to an icon. */
    class Menu(private val a: Activity) {
        private val box = vbox(a).apply {
            background = round(a, 0xF7323439.toInt(), 22, 0x33FFFFFF)
            val p = dp(a, 6); setPadding(p, p, p, p)
            elevation = dpf(a, 12f)
        }
        private var pw: PopupWindow? = null

        fun item(label: String, icon: Drawable? = null, onClick: () -> Unit) = apply {
            box.addView(LinearLayout(a).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(a, 14), dp(a, 11), dp(a, 18), dp(a, 11))
                background = ripple(a, null, 16)
                if (icon != null) addView(ImageView(a).apply { setImageDrawable(icon) },
                    LinearLayout.LayoutParams(dp(a, 22), dp(a, 22)).apply { marginEnd = dp(a, 14) })
                addView(text(a, label, 15f).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
                setOnClickListener { pw?.dismiss(); onClick() }
            }, LinearLayout.LayoutParams(-1, -2))
        }

        fun divider() = apply {
            box.addView(View(a).apply { setBackgroundColor(0x22FFFFFF) },
                LinearLayout.LayoutParams(-1, dp(a, 1)).apply { setMargins(dp(a, 10), dp(a, 4), dp(a, 10), dp(a, 4)) })
        }

        fun dismiss() { pw?.dismiss() }

        fun show(anchor: View) {
            val w = dp(a, 236)
            box.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED)
            val h = box.measuredHeight
            val loc = IntArray(2); anchor.getLocationOnScreen(loc)
            val screen = a.window.decorView
            val above = loc[1] - h - dp(a, 8) > dp(a, 40)
            val y = if (above) loc[1] - h - dp(a, 8) else loc[1] + anchor.height + dp(a, 8)
            val x = (loc[0] + anchor.width / 2 - w / 2).coerceIn(dp(a, 12), screen.width - w - dp(a, 12))
            pw = PopupWindow(box, w, h, true).apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                elevation = dpf(a, 12f)
                animationStyle = 0
                showAtLocation(anchor, Gravity.NO_GRAVITY, x, y)
            }
            box.pivotX = (loc[0] + anchor.width / 2 - x).toFloat()
            box.pivotY = if (above) h.toFloat() else 0f
            box.scaleX = 0.85f; box.scaleY = 0.85f; box.alpha = 0f
            box.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(220).setInterpolator(OvershootInterpolator(1.4f)).start()
        }
    }
}

/** One icon (+ optional label). Shared by home grid, drawer, dock and the hidden-apps vault. */
class AppAdapter(
    private val showLabels: () -> Boolean,
    private val iconPx: () -> Int,
    private val onClick: (AppItem, View) -> Unit,
    private val onLong: (AppItem, View) -> Unit,
    private val cols: () -> Int = { P.columns },
    private val allowWhenLocked: Boolean = false,
    /** Long-press then move: start a drag of this app from this icon view. */
    private val onDrag: ((AppItem, View) -> Unit)? = null,
) : RecyclerView.Adapter<AppAdapter.VH>() {
    private var list: List<AppItem> = emptyList()
    var items: List<AppItem>
        get() = list
        @SuppressLint("NotifyDataSetChanged") set(v) { list = v; notifyDataSetChanged() }

    fun move(from: Int, to: Int) {
        list = list.toMutableList().apply { add(to, removeAt(from)) }
        notifyItemMoved(from, to)
    }

    init { setHasStableIds(true) }
    override fun getItemId(position: Int) = items[position].key.hashCode().toLong()
    override fun getItemCount() = items.size

    class VH(v: LinearLayout) : RecyclerView.ViewHolder(v) {
        val icon = v.getChildAt(0) as ImageView
        val label = v.getChildAt(1) as TextView
        val arm = Ui.DragArm()
        var bitmap: android.graphics.Bitmap? = null
    }

    override fun onCreateViewHolder(p: ViewGroup, type: Int): VH {
        val c = p.context
        val cell = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            addView(ImageView(c).apply { scaleType = ImageView.ScaleType.FIT_CENTER })
            addView(TextView(c).apply {
                setTextColor(Color.WHITE); textSize = 12f; maxLines = 1
                ellipsize = TextUtils.TruncateAt.END; gravity = Gravity.CENTER
                setShadowLayer(Ui.dpf(c, 3f), 0f, Ui.dpf(c, 1f), 0x99000000.toInt())
                setPadding(Ui.dp(c, 4), Ui.dp(c, 6), Ui.dp(c, 4), 0)
            }, LinearLayout.LayoutParams(-1, -2))
            layoutParams = RecyclerView.LayoutParams(-1, -2)
            isHapticFeedbackEnabled = true
        }
        val vh = VH(cell)
        Ui.pressableDrag(cell, vh.arm, onDrag?.let { d ->
            { vh.bindingAdapterPosition.takeIf { it in items.indices }?.let { d(items[it], vh.icon) } }
        })
        return vh
    }

    override fun onBindViewHolder(h: VH, i: Int) {
        val app = items[i]
        // Scrolling binds a row every few frames: only change what is different, so no extra layouts.
        val px = minOf(iconPx(), Ui.cellIconCap(h.itemView.context, cols()))
        val lp = h.icon.layoutParams
        if (lp == null || lp.width != px || lp.height != px) h.icon.layoutParams = LinearLayout.LayoutParams(px, px)
        if (h.bitmap !== app.icon) { h.bitmap = app.icon; h.icon.setImageBitmap(app.icon) }
        h.icon.alpha = 1f   // a reused view may still be faded from a drag
        val gap = Ui.dp(h.itemView.context, P.rowGap) / 2
        h.itemView.setPadding(0, gap, 0, gap)
        val show = showLabels()
        h.label.visibility = if (show) View.VISIBLE else View.GONE
        if (show) {
            if (h.label.text.toString() != app.label) h.label.text = app.label
            Ui.styleLabel(h.label)
        }
        h.itemView.contentDescription = app.label
        h.itemView.setOnClickListener { onClick(app, h.icon) }
        h.itemView.setOnLongClickListener {
            if (P.lockLayout && !allowWhenLocked) return@setOnLongClickListener false
            Ui.haptic(it, HapticFeedbackConstants.LONG_PRESS)
            if (onDrag != null) { h.arm.armed = true; it.parent?.requestDisallowInterceptTouchEvent(true) }
            onLong(app, h.icon); true
        }
    }
}

fun gridOf(c: Context, cols: Int) = GridLayoutManager(c, cols)
