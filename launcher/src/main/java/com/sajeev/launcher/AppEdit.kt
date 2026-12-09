package com.sajeev.launcher

import android.app.Activity
import android.app.Dialog
import android.graphics.Bitmap
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.ViewGroup
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView

/** Long-press → "Edit icon & name": built-in icon or original, rename, own shape. */
object AppEdit {
    private const val AUTO = "__auto"

    fun show(a: Activity, app: AppItem) {
        val dp = { v: Int -> Ui.dp(a, v) }
        var glyph: String? = P.iconOverride(app.key)       // null = automatic
        var shape = P.shapeOverride(app.key)               // -1 = like all apps
        val big = dp(72)
        val preview = ImageView(a)
        fun updatePreview() = preview.setImageBitmap(
            runCatching { Icons.render(a, app.info, app.key, app.user, big, glyph, shape) }.getOrNull())
        updatePreview()

        val name = EditText(a).apply {
            setText(P.nameOverride(app.key) ?: ""); hint = app.original
            setTextColor(Ui.WHITE); setHintTextColor(0x99FFFFFF.toInt()); textSize = 17f
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            background = Ui.glass(a, 16, 0x1F); setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        val head = LinearLayout(a).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(preview, LinearLayout.LayoutParams(big, big).apply { marginEnd = dp(16) })
            addView(Ui.vbox(a).apply {
                addView(Ui.text(a, "Name (empty = original)", 12f, color = 0xB3FFFFFF.toInt()).apply { setPadding(dp(4), 0, 0, dp(6)) })
                addView(name, LinearLayout.LayoutParams(-1, -2))
            }, LinearLayout.LayoutParams(0, -2, 1f))
        }

        var onShape: () -> Unit = {}
        // Shape chips
        val chips = LinearLayout(a).apply { setPadding(0, dp(4), 0, dp(4)) }
        fun chipViews() {
            chips.removeAllViews()
            (listOf(-1) + Icons.SHAPES.indices).forEach { i ->
                val on = shape == i
                chips.addView(Ui.vbox(a).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                    background = Ui.ripple(a, if (on) Ui.round(a, 0x33FFFFFF, 14, Ui.accent(a)) else null, 14)
                    setPadding(dp(8), dp(8), dp(8), dp(6))
                    addView(ImageView(a).apply {
                        if (i >= 0) setImageBitmap(Icons.renderShape(a, i, dp(36), if (on) Ui.accent(a) else 0xCCFFFFFF.toInt()))
                        else setImageBitmap(Icons.renderShape(a, P.iconShape, dp(36), 0x55FFFFFF))
                    }, LinearLayout.LayoutParams(dp(36), dp(36)))
                    addView(Ui.text(a, if (i < 0) "Same as all" else Icons.SHAPES[i], 11f, color = 0xCCFFFFFF.toInt()).apply {
                        gravity = Gravity.CENTER; maxLines = 1; setPadding(0, dp(4), 0, 0) })
                    setOnClickListener { shape = i; chipViews(); updatePreview(); onShape(); Ui.haptic(this) }
                }, LinearLayout.LayoutParams(dp(84), -2))
            }
        }
        chipViews()

        // Icon grid: Automatic, Original, then the built-in set (searchable)
        val tile = dp(48)
        val cache = HashMap<String, Bitmap>()
        val search = EditText(a).apply {
            hint = "Search icons (bank, music, chat…)"
            setTextColor(Ui.WHITE); setHintTextColor(0x99FFFFFF.toInt()); textSize = 15f; isSingleLine = true
            background = Ui.glass(a, 16, 0x14); setPadding(dp(16), dp(10), dp(16), dp(10))
        }
        var items: List<String> = listOf(AUTO, "orig") + Glyphs.all.map { it.id }
        lateinit var adapter: RecyclerView.Adapter<RecyclerView.ViewHolder>
        adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            override fun getItemCount() = items.size
            override fun onCreateViewHolder(p: ViewGroup, t: Int): RecyclerView.ViewHolder {
                val cell = Ui.vbox(a).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                    setPadding(dp(2), dp(8), dp(2), dp(6))
                    addView(ImageView(a), LinearLayout.LayoutParams(tile, tile))
                    addView(TextView(a).apply {
                        textSize = 11f; setTextColor(0xCCFFFFFF.toInt()); gravity = Gravity.CENTER
                        maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(4), 0, 0)
                    }, LinearLayout.LayoutParams(-1, -2))
                    layoutParams = RecyclerView.LayoutParams(-1, -2)
                }
                return object : RecyclerView.ViewHolder(cell) {}
            }
            override fun onBindViewHolder(h: RecyclerView.ViewHolder, i: Int) {
                val id = items[i]
                val cell = h.itemView as LinearLayout
                val iv = cell.getChildAt(0) as ImageView
                val tv = cell.getChildAt(1) as TextView
                val bmp = cache.getOrPut(id) {
                    when (id) {
                        AUTO -> Icons.render(a, app.info, app.key, app.user, tile, null, shape)
                        "orig" -> Icons.render(a, app.info, app.key, app.user, tile, "orig", shape)
                        else -> Icons.renderGlyph(a, id, tile, if (shape >= 0) shape else P.iconShape)
                    }
                }
                iv.setImageBitmap(bmp)
                tv.text = when (id) { AUTO -> "Automatic"; "orig" -> "Original"; else -> Glyphs.get(id)?.name ?: id }
                val selected = (id == AUTO && glyph == null) || id == glyph
                cell.background = if (selected) Ui.round(a, 0x33FFFFFF, 14, Ui.accent(a)) else Ui.ripple(a, null, 14)
                cell.setOnClickListener {
                    glyph = if (id == AUTO) null else id
                    updatePreview(); Ui.haptic(cell)
                    notifyDataSetChanged()
                }
            }
        }
        onShape = { cache.clear(); adapter.notifyDataSetChanged() }
        val grid = RecyclerView(a).apply {
            layoutManager = GridLayoutManager(a, 5)
            this.adapter = adapter
            isNestedScrollingEnabled = false
        }
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, af: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val q = s.toString().trim().lowercase()
                items = listOf(AUTO, "orig") + Glyphs.all.filter {
                    q.isEmpty() || it.name.lowercase().contains(q) || it.id.contains(q)
                }.map { it.id }
                adapter.notifyDataSetChanged()
            }
        })

        val box = Ui.vbox(a).apply {
            addView(head)
            addView(label(a, "SHAPE"))
            addView(HorizontalScrollView(a).apply { isHorizontalScrollBarEnabled = false; addView(chips) })
            addView(label(a, "ICON"))
            addView(search, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(6) })
            addView(grid, LinearLayout.LayoutParams(-1, 0, 1f))
        }

        lateinit var d: Dialog
        val footer = LinearLayout(a).apply {
            gravity = Gravity.END
            addView(Ui.pill(a, "Reset all", filled = false) {
                P.setIconOverride(app.key, null); P.setShapeOverride(app.key, -1); P.setNameOverride(app.key, null)
                Repo.refreshApp(app.key); d.dismiss()
            }, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(10) })
            addView(Ui.pill(a, "Save") {
                P.setIconOverride(app.key, glyph)
                P.setShapeOverride(app.key, shape)
                P.setNameOverride(app.key, name.text.toString().takeIf { it.trim() != app.original })
                Repo.refreshApp(app.key)
                d.dismiss()
            })
        }
        d = Ui.sheet(a, "Edit ${app.original}", box, footer)
    }

    private fun label(a: Activity, t: String) = Ui.text(a, t, 12f, bold = true, color = Ui.accent(a)).apply {
        letterSpacing = 0.1f; setPadding(Ui.dp(a, 4), Ui.dp(a, 16), 0, Ui.dp(a, 6))
    }
}
