package com.sajeev.firewall

import android.app.Activity
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.drawable.Drawable
import android.net.VpnService
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*

class MainActivity : Activity() {

    data class AppItem(val pkg: String, val label: String, val icon: Drawable, val system: Boolean)

    private var all = listOf<AppItem>()
    private var shown = listOf<AppItem>()
    private var showSystem = false
    private var query = ""
    private lateinit var master: Switch
    private lateinit var adapter: BaseAdapter
    private lateinit var status: TextView
    private val prefListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { p, k ->
        if (k == "status") runOnUiThread { status.text = "Status: " + p.getString(k, "Off") }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dp = resources.displayMetrics.density
        fun px(v: Int) = (v * dp).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(12), px(36), px(12), 0)
        }

        master = Switch(this).apply {
            text = "Firewall"
            textSize = 22f
            isChecked = Rules.isEnabled(this@MainActivity)
            setOnCheckedChangeListener { _, on -> if (on) enable() else disable() }
        }
        root.addView(master)
        status = TextView(this).apply { text = "Status: " + Rules.status(this@MainActivity); textSize = 15f }
        root.addView(status)
        getSharedPreferences("rules", MODE_PRIVATE).registerOnSharedPreferenceChangeListener(prefListener)

        root.addView(TextView(this).apply {
            text = "Tick an app's Wi-Fi or Data box to BLOCK its internet on that network. " +
                "Then force-stop that app (or reopen it) so old connections are dropped."
            setPadding(0, px(4), 0, px(8))
        })

        root.addView(EditText(this).apply {
            hint = "Search apps"
            isSingleLine = true
            addTextChangedListener(object : TextWatcher {
                override fun afterTextChanged(s: Editable?) { query = s.toString(); filter() }
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            })
        })
        root.addView(CheckBox(this).apply {
            text = "Show system apps"
            setOnCheckedChangeListener { _, on -> showSystem = on; filter() }
        })

        val header = LinearLayout(this).apply { gravity = Gravity.END }
        header.addView(TextView(this).apply { text = "Wi-Fi"; width = px(56); gravity = Gravity.CENTER })
        header.addView(TextView(this).apply { text = "Data"; width = px(56); gravity = Gravity.CENTER })
        root.addView(header)

        val list = ListView(this)
        adapter = object : BaseAdapter() {
            override fun getCount() = shown.size
            override fun getItem(i: Int) = shown[i]
            override fun getItemId(i: Int) = i.toLong()
            override fun getView(i: Int, convert: View?, parent: ViewGroup?): View {
                val item = shown[i]
                val row = LinearLayout(this@MainActivity).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, px(6), 0, px(6))
                }
                row.addView(ImageView(this@MainActivity).apply {
                    setImageDrawable(item.icon)
                    layoutParams = LinearLayout.LayoutParams(px(36), px(36))
                })
                row.addView(TextView(this@MainActivity).apply {
                    text = item.label
                    setPadding(px(10), 0, 0, 0)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                for (wifi in listOf(true, false)) {
                    row.addView(CheckBox(this@MainActivity).apply {
                        layoutParams = LinearLayout.LayoutParams(px(56), ViewGroup.LayoutParams.WRAP_CONTENT)
                        isChecked = item.pkg in Rules.blocked(this@MainActivity, wifi)
                        setOnCheckedChangeListener { _, b ->
                            Rules.setBlocked(this@MainActivity, wifi, item.pkg, b)
                            if (Rules.isEnabled(this@MainActivity)) FirewallService.start(this@MainActivity)
                        }
                    })
                }
                return row
            }
        }
        list.adapter = adapter
        root.addView(list, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)

        Thread {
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
    }

    override fun onResume() {
        super.onResume()
        // Keep the switch honest: if the VPN permission was revoked, show it off.
        val on = Rules.isEnabled(this) && VpnService.prepare(this) == null
        if (master.isChecked != on) master.isChecked = on
        status.text = "Status: " + Rules.status(this)
    }

    private fun filter() {
        shown = all.filter {
            (showSystem || !it.system) &&
                (query.isBlank() || it.label.contains(query, true) || it.pkg.contains(query, true))
        }
        adapter.notifyDataSetChanged()
    }

    private fun enable() {
        val ask = VpnService.prepare(this)
        if (ask != null) startActivityForResult(ask, REQ_VPN) else onActivityResult(REQ_VPN, RESULT_OK, null)
    }

    private fun disable() {
        Rules.setEnabled(this, false)
        FirewallService.stop(this)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        if (req != REQ_VPN) return
        if (res == RESULT_OK) {
            Rules.setEnabled(this, true)
            FirewallService.start(this)
        } else {
            master.isChecked = false
            Toast.makeText(this, "VPN permission is needed for the firewall", Toast.LENGTH_LONG).show()
        }
    }

    companion object { private const val REQ_VPN = 1 }
}
