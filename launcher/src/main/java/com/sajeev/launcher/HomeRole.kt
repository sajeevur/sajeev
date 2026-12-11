package com.sajeev.launcher

import android.app.Activity
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings

/** Is Launcher the phone's Home app, and how to make it so (or switch back). */
object HomeRole {
    const val REQ = 4242

    /** Checked two ways: the Home role, and which app Android actually opens for Home. */
    fun isDefault(c: Context): Boolean {
        val role = runCatching { c.getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME) }.getOrDefault(false)
        val resolved = c.packageManager.resolveActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName
        return role || resolved == c.packageName
    }

    /** Ask Android to make Launcher the Home app; falls back to the Default apps screen. */
    fun request(a: Activity) {
        val rm = a.getSystemService(RoleManager::class.java)
        if (rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
            runCatching { a.startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME), REQ); return }
        }
        openSystemSettings(a)
    }

    /** Android's own "Home app" picker: to choose Launcher or switch back to another launcher. */
    fun openSystemSettings(a: Activity) {
        val tries = listOf(
            Intent(Settings.ACTION_HOME_SETTINGS),
            Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        )
        for (i in tries) if (runCatching { a.startActivity(i) }.isSuccess) return
    }

    /** Role dialog result: if it was refused (or Android won't show it again), open Settings instead. */
    fun onResult(a: Activity, req: Int) {
        if (req == REQ && !isDefault(a)) {
            Guard.toast(a, "Pick “Launcher” as the Home app")
            openSystemSettings(a)
        }
    }
}
