package com.sajeev.launcher

import android.app.Activity
import android.app.AlertDialog
import android.app.KeyguardManager
import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import android.os.SystemClock
import android.text.InputType
import android.util.Base64
import android.view.Gravity
import android.widget.EditText
import android.widget.Toast
import java.security.MessageDigest
import java.security.SecureRandom

/** While active, Android refuses to uninstall Launcher. */
class AdminReceiver : DeviceAdminReceiver() {
    override fun onDisableRequested(c: Context, i: Intent): CharSequence =
        "This removes uninstall protection from Launcher."
}

/**
 * Fingerprint / face / phone PIN when the phone has a screen lock;
 * otherwise Launcher's own PIN. Remembers unlocked apps until they leave the screen.
 */
object Guard {
    /** pkg -> unlocked until (elapsedRealtime). Long.MAX_VALUE = while it stays in front. */
    private val unlocked = HashMap<String, Long>()
    private var fails = 0
    private var lockoutUntil = 0L

    private fun now() = SystemClock.elapsedRealtime()
    fun isUnlocked(pkg: String) = (unlocked[pkg] ?: 0L) > now()
    fun markUnlocked(pkg: String) { unlocked[pkg] = Long.MAX_VALUE }
    /** True while a fingerprint/PIN prompt is up (it may briefly stop the activity). */
    var busy = false; private set
    /** After a successful unlock from Launcher. Without the service we can't see the app leave, so use the timer. */
    fun unlockedFromLauncher(pkg: String) {
        if (LockService.instance != null) markUnlocked(pkg)
        else if (P.relockSec > 0) unlocked[pkg] = now() + P.relockSec * 1000L
    }
    /** The app left the screen: start its re-lock timer. */
    fun left(pkg: String) {
        if (unlocked[pkg] == Long.MAX_VALUE) {
            if (P.relockSec <= 0) unlocked.remove(pkg) else unlocked[pkg] = now() + P.relockSec * 1000L
        }
    }
    fun relockAll() = unlocked.clear()

    fun deviceSecure(c: Context) = c.getSystemService(KeyguardManager::class.java).isDeviceSecure
    fun hasSecret(c: Context) = deviceSecure(c) || P.pinHash != null

    /** Make sure something can actually protect: a phone screen lock, or a Launcher PIN. */
    fun ensureSecret(a: Activity, then: () -> Unit) {
        if (hasSecret(a)) then() else setPin(a, "Your phone has no screen lock, so set a Launcher PIN to protect apps.", then)
    }

    fun auth(a: Activity, title: String, onCancel0: () -> Unit = {}, ok0: () -> Unit) {
        busy = true
        val ok = { busy = false; ok0() }
        val onCancel = { busy = false; onCancel0() }
        when {
            deviceSecure(a) -> {
                BiometricPrompt.Builder(a)
                    .setTitle(title)
                    .setAllowedAuthenticators(Authenticators.BIOMETRIC_WEAK or Authenticators.DEVICE_CREDENTIAL)
                    .build()
                    .authenticate(CancellationSignal(), a.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(r: BiometricPrompt.AuthenticationResult?) = ok()
                        override fun onAuthenticationError(code: Int, msg: CharSequence?) = onCancel()
                    })
            }
            P.pinHash != null -> askPin(a, title, onCancel, ok)
            else -> ok()
        }
    }

    private fun pinField(a: Activity) = EditText(a).apply {
        inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        gravity = Gravity.CENTER
        textSize = 24f
        letterSpacing = 0.4f
        hint = "••••"
    }

    private fun askPin(a: Activity, title: String, onCancel: () -> Unit, ok: () -> Unit) {
        if (now() < lockoutUntil) {
            toast(a, "Too many tries. Wait ${(lockoutUntil - now()) / 1000 + 1} s"); onCancel(); return
        }
        val f = pinField(a)
        val d = AlertDialog.Builder(a).setTitle(title).setMessage("Enter Launcher PIN").setView(Ui.padded(a, f))
            .setPositiveButton("Unlock", null).setNegativeButton("Cancel") { _, _ -> onCancel() }
            .setOnCancelListener { onCancel() }.create()
        d.setOnShowListener {
            Ui.showKeyboard(f)
            d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                if (hash(f.text.toString(), P.pinSalt ?: "") == P.pinHash) {
                    fails = 0; d.dismiss(); ok()
                } else {
                    f.text.clear(); f.error = "Wrong PIN"
                    if (++fails >= 5) { fails = 0; lockoutUntil = now() + 30_000; d.dismiss(); onCancel(); toast(a, "Locked for 30 s") }
                }
            }
        }
        d.show()
    }

    fun setPin(a: Activity, message: String = "4–8 digits. Used when the phone has no screen lock.", then: () -> Unit = {}) {
        val f1 = pinField(a); val f2 = pinField(a).apply { hint = "Repeat" }
        val box = Ui.vbox(a).apply { addView(f1); addView(f2) }
        val d = AlertDialog.Builder(a).setTitle("Set Launcher PIN").setMessage(message).setView(Ui.padded(a, box))
            .setPositiveButton("Save", null).setNegativeButton("Cancel", null).create()
        d.setOnShowListener {
            Ui.showKeyboard(f1)
            d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val p = f1.text.toString()
                when {
                    p.length !in 4..8 -> f1.error = "4–8 digits"
                    p != f2.text.toString() -> f2.error = "Doesn't match"
                    else -> {
                        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }.let { Base64.encodeToString(it, Base64.NO_WRAP) }
                        P.pinSalt = salt; P.pinHash = hash(p, salt)
                        d.dismiss(); toast(a, "PIN saved"); then()
                    }
                }
            }
        }
        d.show()
    }

    private fun hash(pin: String, salt: String): String {
        var h = (salt + pin).toByteArray()
        val md = MessageDigest.getInstance("SHA-256")
        repeat(10_000) { h = md.digest(h) }   // slow it down a little against guessing
        return Base64.encodeToString(h, Base64.NO_WRAP)
    }

    // Uninstall protection
    fun admin(c: Context) = ComponentName(c, AdminReceiver::class.java)
    fun dpm(c: Context) = c.getSystemService(DevicePolicyManager::class.java)
    fun adminActive(c: Context) = dpm(c).isAdminActive(admin(c))
    fun adminIntent(c: Context): Intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
        .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin(c))
        .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
            "Stops Launcher (and with it your hidden and locked apps) from being uninstalled until you turn this off in Launcher settings.")

    fun toast(c: Context, s: String) = Toast.makeText(c, s, Toast.LENGTH_SHORT).show()
}
