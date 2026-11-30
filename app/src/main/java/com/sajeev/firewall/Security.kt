package com.sajeev.firewall

import android.app.Activity
import android.app.KeyguardManager
import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal

/** Device admin: while active, Android refuses to uninstall the app. */
class AdminReceiver : DeviceAdminReceiver() {
    override fun onDisableRequested(c: Context, i: Intent): CharSequence =
        "Turning this off removes uninstall protection from Firewall."
}

object Security {
    const val REQ_AUTH = 77
    private var pendingOk: (() -> Unit)? = null
    private var pendingFail: (() -> Unit)? = null

    private fun p(c: Context) = c.getSharedPreferences(Rules.PREFS, Context.MODE_PRIVATE)
    fun lockEnabled(c: Context) = p(c).getBoolean("applock", true)
    fun setLockEnabled(c: Context, on: Boolean) = p(c).edit().putBoolean("applock", on).apply()

    fun deviceSecure(c: Context) = c.getSystemService(KeyguardManager::class.java).isDeviceSecure

    fun admin(c: Context) = ComponentName(c, AdminReceiver::class.java)
    fun dpm(c: Context) = c.getSystemService(DevicePolicyManager::class.java)
    fun adminActive(c: Context) = dpm(c).isAdminActive(admin(c))

    fun adminIntent(c: Context): Intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
        .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin(c))
        .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
            "Prevents Firewall from being uninstalled until you turn this off inside the app.")

    /** Ask for fingerprint / face / PIN / pattern — whatever the phone has. */
    fun authenticate(a: Activity, title: String, onOk: () -> Unit, onFail: () -> Unit) {
        if (!deviceSecure(a)) { onOk(); return } // no screen lock set up: nothing to check against
        if (Build.VERSION.SDK_INT >= 29) {
            val b = BiometricPrompt.Builder(a).setTitle(title).setSubtitle("Firewall is locked")
            if (Build.VERSION.SDK_INT >= 30) {
                b.setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
            } else {
                @Suppress("DEPRECATION") b.setDeviceCredentialAllowed(true)
            }
            b.build().authenticate(CancellationSignal(), a.mainExecutor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(r: BiometricPrompt.AuthenticationResult?) = onOk()
                    override fun onAuthenticationError(code: Int, msg: CharSequence?) = onFail()
                })
        } else {
            val i = a.getSystemService(KeyguardManager::class.java)
                .createConfirmDeviceCredentialIntent(title, "Firewall is locked")
            if (i == null) { onOk(); return }
            pendingOk = onOk; pendingFail = onFail
            @Suppress("DEPRECATION") a.startActivityForResult(i, REQ_AUTH)
        }
    }

    /** Call from Activity.onActivityResult for Android 8–9. */
    fun onResult(ok: Boolean) {
        val f = if (ok) pendingOk else pendingFail
        pendingOk = null; pendingFail = null
        f?.invoke()
    }
}
