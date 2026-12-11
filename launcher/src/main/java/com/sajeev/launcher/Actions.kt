package com.sajeev.launcher

import android.app.Activity
import android.app.ActivityOptions
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Rect
import android.net.Uri
import android.provider.Settings
import android.view.View
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

/** Things you can do with an app, shared by the home screen and settings. */
object Actions {
    private fun la(a: Activity) = a.getSystemService(LauncherApps::class.java)

    fun launch(a: Activity, app: AppItem, v: View?) {
        val go = {
            try {
                val r = v?.let { Rect().also { r -> it.getGlobalVisibleRect(r) } }
                val o = v?.let { ActivityOptions.makeScaleUpAnimation(it, 0, 0, it.width, it.height).toBundle() }
                la(a).startMainActivity(app.cn, app.user, r, o)
            } catch (e: Exception) {
                Guard.toast(a, "Can't open ${app.label}")
            }
        }
        if (P.isLocked(app.key) && !Guard.isUnlocked(app.pkg)) {
            Guard.auth(a, "Unlock ${app.label}") { Guard.unlockedFromLauncher(app.pkg); go() }
        } else go()
    }

    fun shortcuts(a: Activity, app: AppItem): List<ShortcutInfo> = try {
        val l = la(a)
        if (!l.hasShortcutHostPermission()) emptyList()
        else l.getShortcuts(LauncherApps.ShortcutQuery().setPackage(app.pkg).setActivity(app.cn)
            .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST), app.user)
            ?.filter { it.isEnabled }?.sortedWith(compareBy({ !it.isDeclaredInManifest }, { it.rank }))?.take(4) ?: emptyList()
    } catch (e: Exception) { emptyList() }

    fun addShortcuts(a: Activity, m: Ui.Menu, app: AppItem, v: View) {
        val list = shortcuts(a, app)
        list.forEach { si ->
            val icon = runCatching { la(a).getShortcutIconDrawable(si, a.resources.displayMetrics.densityDpi) }.getOrNull()
            m.item((si.shortLabel ?: si.longLabel ?: "").toString(), icon) {
                val go = {
                    runCatching { la(a).startShortcut(si, Rect().also { v.getGlobalVisibleRect(it) }, null) }
                        .onFailure { Guard.toast(a, "Shortcut unavailable") }
                }
                if (P.isLocked(app.key) && !Guard.isUnlocked(app.pkg))
                    Guard.auth(a, "Unlock ${app.label}") { Guard.unlockedFromLauncher(app.pkg); go() } else go()
            }
        }
        if (list.isNotEmpty()) m.divider()
    }

    fun info(a: Activity, app: AppItem) = runCatching { la(a).startAppDetailsActivity(app.cn, app.user, null, null) }

    fun uninstall(a: Activity, app: AppItem) = runCatching {
        a.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.pkg}")).putExtra(Intent.EXTRA_USER, app.user))
    }

    fun hide(a: Activity, app: AppItem, done: () -> Unit) = Guard.ensureSecret(a) {
        P.toggleSet("hidden", app.key, true)
        P.putList(P.HOME, P.list(P.HOME) - app.key)
        P.putList(P.DOCK, P.list(P.DOCK) - app.key)
        Guard.toast(a, "${app.label} hidden. Long-press ⚙ in the app drawer to see hidden apps")
        done()
    }

    fun toggleLock(a: Activity, app: AppItem, done: () -> Unit) {
        if (P.isLocked(app.key)) {
            Guard.auth(a, "Remove lock from ${app.label}") { P.toggleSet("locked", app.key, false); done() }
        } else Guard.ensureSecret(a) {
            P.toggleSet("locked", app.key, true)
            if (!LockService.enabled(a)) askService(a, "${app.label} is locked when opened from Launcher.",
                "To also lock it when opened from recents, notifications or links, turn on the Launcher accessibility service.")
            else Guard.toast(a, "${app.label} locked")
            done()
        }
    }

    fun askService(a: Activity, title: String, why: String) {
        AlertDialog.Builder(a).setTitle(title)
            .setMessage("$why\n\nSettings → Accessibility → Installed apps → Launcher → On.\n\n" +
                "If it is greyed out: Settings → Apps → Launcher → ⋮ (top right) → Allow restricted settings, then try again.")
            .setPositiveButton("Open settings") { _, _ ->
                runCatching { a.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            }
            .setNegativeButton("Later", null).show()
    }

    /** The hidden-apps vault: authenticate, then a grid of hidden apps. */
    fun vault(a: Activity, changed: () -> Unit) = Guard.auth(a, "Hidden apps") { openVault(a, changed) }

    private fun openVault(a: Activity, changed: () -> Unit) {
        lateinit var d: android.app.Dialog
        val hidden = P.hiddenNow().let { h -> Repo.apps.filter { it.key in h } }
        val px = Ui.dp(a, P.iconDp)
        lateinit var ad: AppAdapter
        ad = AppAdapter({ true }, { px },
            onClick = { app, v -> d.dismiss(); launch(a, app, v) },
            onLong = { app, v ->
                val m = Ui.Menu(a)
                val g = Schedules.activeGroupFor(app.key)
                if (g != null) m.item("Hidden by “${g.name}” until ${Schedules.until(a, g)}") { }
                if (P.isHidden(app.key)) m.item("Unhide") {
                        P.toggleSet("hidden", app.key, false); ad.items = ad.items - app; changed()
                    }
                m
                    .item(if (P.isLocked(app.key)) "Unlock app" else "Lock app") { toggleLock(a, app) {} }
                    .item("App info") { info(a, app) }
                    .show(v)
            }, allowWhenLocked = true)
        ad.items = hidden
        val content: View = if (hidden.isEmpty()) TextView(a).apply {
            text = "No hidden apps right now.\n\nLong-press any app → Hide app, choose below, or hide groups of apps on a schedule in Settings."
            setTextColor(0xB3FFFFFF.toInt()); textSize = 15f; setPadding(Ui.dp(a, 4), Ui.dp(a, 24), Ui.dp(a, 4), Ui.dp(a, 24))
        } else RecyclerView(a).apply { layoutManager = gridOf(a, P.columns); adapter = ad }
        val choose = Ui.pill(a, "Choose apps to hide", filled = false) {
            d.dismiss()
            Ui.chooseApps(a, "Hide apps", P.hidden) { sel ->
                P.putSet("hidden", sel)
                P.putList(P.HOME, P.list(P.HOME) - sel)
                P.putList(P.DOCK, P.list(P.DOCK) - sel)
                changed()
                openVault(a, changed)
            }
        }
        d = Ui.sheet(a, "Hidden apps", content, choose)
    }
}
