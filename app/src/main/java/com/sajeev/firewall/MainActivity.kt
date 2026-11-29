package com.sajeev.firewall

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.text.format.DateFormat
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*

class MainActivity : Activity() {

    data class AppItem(val pkg: String, val label: String, val icon: Drawable, val system: Boolean)

    private var all = listOf<AppItem>()
    private var shown = listOf<AppItem>()
    private var log = listOf<ActivityLog.Entry>()
    private var showSystem = false
    private var query = ""

    private lateinit var toggle: Button
    private lateinit var status: TextView
    private lateinit var hWifi: TextView
    private lateinit var hData: TextView
    private lateinit var appsPanel: LinearLayout
    private lateinit var logPanel: LinearLayout
    private lateinit var appsAdapter: BaseAdapter
    private lateinit var logAdapter: BaseAdapter

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, k ->
        if (k == "status" || k == "enabled") runOnUiThread { refreshHeader() }
    }

    private fun px(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(12), px(36), px(12), 0)
        }

        root.addView(TextView(this).apply {
            text = "Firewall"; textSize = 26f; setTypeface(null, Typeface.BOLD)
        })
        status = TextView(this).apply { textSize = 15f; setPadding(0, px(4), 0, px(4)) }
        root.addView(status)
        toggle = Button(this).apply {
            textSize = 18f
            setOnClickListener { if (Rules.isEnabled(this@MainActivity)) disable() else enable() }
        }
        root.addView(toggle)

        root.addView(CheckBox(this).apply {
            text = "Strict mode: block ALL apps unless I allow them"
            isChecked = Rules.strict(this@MainActivity)
            setOnCheckedChangeListener { _, on ->
                Rules.setStrict(this@MainActivity, on)
                if (on) Toast.makeText(this@MainActivity,
                    "Every app is now blocked. Allow the ones you trust (browser, WhatsApp, Play Store, Google Play services…).",
                    Toast.LENGTH_LONG).show()
                refreshHeader(); appsAdapter.notifyDataSetChanged(); restartIfOn()
            }
        })

        val tabs = LinearLayout(this)
        val tabApps = Button(this).apply { text = "Apps" }
        val tabLog = Button(this).apply { text = "Activity log" }
        tabs.addView(tabApps, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        tabs.addView(tabLog, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(tabs)

        // ---- Apps panel ----
        appsPanel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        appsPanel.addView(EditText(this).apply {
            hint = "Search apps"; isSingleLine = true
            addTextChangedListener(object : TextWatcher {
                override fun afterTextChanged(s: Editable?) { query = s.toString(); filter() }
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            })
        })
        appsPanel.addView(CheckBox(this).apply {
            text = "Show system apps"
            setOnCheckedChangeListener { _, on -> showSystem = on; filter() }
        })
        val header = LinearLayout(this).apply { gravity = Gravity.END }
        hWifi = TextView(this).apply { width = px(64); gravity = Gravity.CENTER }
        hData = TextView(this).apply { width = px(64); gravity = Gravity.CENTER }
        header.addView(hWifi); header.addView(hData)
        appsPanel.addView(header)
        val appsList = ListView(this)
        appsAdapter = object : BaseAdapter() {
            override fun getCount() = shown.size
            override fun getItem(i: Int) = shown[i]
            override fun getItemId(i: Int) = i.toLong()
            override fun getView(i: Int, convert: View?, parent: ViewGroup?): View = appRow(shown[i])
        }
        appsList.adapter = appsAdapter
        appsPanel.addView(appsList, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(appsPanel, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        // ---- Log panel ----
        logPanel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        val logTop = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        logTop.addView(TextView(this).apply {
            text = "Apps the firewall stopped from connecting. Tap one to allow it."
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        logTop.addView(Button(this).apply { text = "Clear"; setOnClickListener { ActivityLog.clear() } })
        logPanel.addView(logTop)
        val logList = ListView(this)
        logAdapter = object : BaseAdapter() {
            override fun getCount() = log.size
            override fun getItem(i: Int) = log[i]
            override fun getItemId(i: Int) = i.toLong()
            override fun getView(i: Int, convert: View?, parent: ViewGroup?): View {
                val e = log[i]
                return TextView(this@MainActivity).apply {
                    setPadding(px(4), px(8), px(4), px(8))
                    text = "${DateFormat.format("HH:mm:ss", e.time)}  ${e.label}\n" +
                        "   → ${e.host}:${e.port} ${if (e.proto == 6) "TCP" else "UDP"}   BLOCKED"
                }
            }
        }
        logList.adapter = logAdapter
        logList.setOnItemClickListener { _, _, i, _ -> askAllow(log[i]) }
        logPanel.addView(logList, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(logPanel, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        tabApps.setOnClickListener { showTab(false) }
        tabLog.setOnClickListener { showTab(true) }
        setContentView(root)

        getSharedPreferences(Rules.PREFS, MODE_PRIVATE).registerOnSharedPreferenceChangeListener(prefListener)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 2)
        if (intent?.getStringExtra("tab") == "log") showTab(true)
        loadApps()
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        if (intent?.getStringExtra("tab") == "log") showTab(true)
    }

    private fun showTab(logTab: Boolean) {
        appsPanel.visibility = if (logTab) View.GONE else View.VISIBLE
        logPanel.visibility = if (logTab) View.VISIBLE else View.GONE
    }

    private fun appRow(item: AppItem): View {
        val row = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(0, px(6), 0, px(6))
        }
        row.addView(ImageView(this).apply {
            setImageDrawable(item.icon); layoutParams = LinearLayout.LayoutParams(px(36), px(36))
        })
        row.addView(TextView(this).apply {
            text = item.label; setPadding(px(10), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        for (wifi in listOf(true, false)) {
            row.addView(CheckBox(this).apply {
                layoutParams = LinearLayout.LayoutParams(px(64), ViewGroup.LayoutParams.WRAP_CONTENT)
                isChecked = item.pkg in Rules.listed(this@MainActivity, wifi)
                setOnCheckedChangeListener { _, b ->
                    Rules.setListed(this@MainActivity, wifi, item.pkg, b); restartIfOn()
                }
            })
        }
        return row
    }

    private fun askAllow(e: ActivityLog.Entry) {
        val pkg = e.pkg ?: run {
            Toast.makeText(this, "Can't tell which app this was, so it can't be allowed from here.", Toast.LENGTH_LONG).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Allow ${e.label}?")
            .setItems(arrayOf("Allow on Wi-Fi", "Allow on Mobile data", "Allow on both")) { _, w ->
                if (w != 1) Rules.setAllowed(this, true, pkg, true)
                if (w != 0) Rules.setAllowed(this, false, pkg, true)
                appsAdapter.notifyDataSetChanged(); restartIfOn()
                Toast.makeText(this, "${e.label} allowed", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Keep blocked", null)
            .show()
    }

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
        if (Rules.isEnabled(this) && VpnService.prepare(this) != null) Rules.setEnabled(this, false)
        refreshHeader()
        ActivityLog.listener = { runOnUiThread { log = ActivityLog.snapshot(); logAdapter.notifyDataSetChanged() } }
        log = ActivityLog.snapshot(); logAdapter.notifyDataSetChanged()
    }

    override fun onPause() { ActivityLog.listener = null; super.onPause() }

    private fun refreshHeader() {
        val on = Rules.isEnabled(this)
        toggle.text = if (on) "TURN FIREWALL OFF" else "TURN FIREWALL ON"
        status.text = if (on) "Status: " + Rules.status(this) else "Status: OFF — nothing is blocked"
        status.setTextColor(if (on) Color.rgb(0x2E, 0x9E, 0x44) else Color.rgb(0xD0, 0x40, 0x40))
        val verb = if (Rules.strict(this)) "Allow" else "Block"
        hWifi.text = "$verb\nWi-Fi"; hData.text = "$verb\nData"
    }

    private fun filter() {
        shown = all.filter {
            (showSystem || !it.system) &&
                (query.isBlank() || it.label.contains(query, true) || it.pkg.contains(query, true))
        }
        appsAdapter.notifyDataSetChanged()
    }

    private fun restartIfOn() { if (Rules.isEnabled(this)) FirewallService.start(this) }

    private fun enable() {
        val ask = VpnService.prepare(this)  // shows Android's VPN permission dialog the first time
        if (ask != null) startActivityForResult(ask, REQ_VPN) else onActivityResult(REQ_VPN, RESULT_OK, null)
    }

    private fun disable() {
        Rules.setEnabled(this, false)
        FirewallService.stop(this)
        refreshHeader()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        if (req != REQ_VPN) return
        if (res == RESULT_OK) {
            Rules.setEnabled(this, true)
            FirewallService.start(this)
        } else {
            Toast.makeText(this,
                "VPN permission was refused. If another VPN app is set as Always-on, turn that off first.",
                Toast.LENGTH_LONG).show()
        }
        refreshHeader()
    }

    companion object { private const val REQ_VPN = 1 }
}
