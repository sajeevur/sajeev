package com.sajeev.mail

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * The active account ([Accounts]): its Gmail address, and either Google sign-in or an app password. The password
 * is encrypted with a key kept in the Android Keystore.
 */
object Account {
    private const val ALIAS = "mail_account_key"
    private fun prefs(c: Context) = c.getSharedPreferences("account" + Accounts.sfx(c), Context.MODE_PRIVATE)

    fun email(c: Context): String? = prefs(c).getString("email", null)
    fun password(c: Context): String? {
        val enc = prefs(c).getString("pass", null) ?: return null
        return try { decrypt(enc) } catch (e: Exception) { null }
    }
    /** Signed in with Google (token) rather than an app password. */
    fun google(c: Context) = (prefs(c).getString("mode", "password") == "google").also { googleMode = it }
    /** Last known value of [google], for places without a Context (error messages). */
    @Volatile var googleMode = false
    fun signedIn(c: Context) = email(c) != null && (google(c) || password(c) != null)

    fun save(c: Context, email: String, pass: String, server: Server = Providers.GMAIL) {
        prefs(c).edit().putString("email", email).putString("mode", "password").putString("pass", encrypt(pass))
            .putString("srvName", server.name).putString("imapHost", server.imapHost).putInt("imapPort", server.imapPort)
            .putString("smtpHost", server.smtpHost).putInt("smtpPort", server.smtpPort).apply()
        googleMode = false; label = server.name
    }
    fun saveGoogle(c: Context, email: String, name: String = "") {
        val e = prefs(c).edit().putString("email", email).putString("mode", "google").remove("pass")
            .remove("srvName").remove("imapHost").remove("imapPort").remove("smtpHost").remove("smtpPort")
        if (name.isNotBlank() && this.name(c).isBlank()) e.putString("name", name.trim().take(80))
        e.apply()
        googleMode = true; label = "Gmail"
    }
    /** The account's mail servers (accounts from before other providers were possible are Gmail). */
    fun server(c: Context): Server {
        val p = prefs(c)
        val host = p.getString("imapHost", null)
        val s = if (host == null) Providers.GMAIL else Server(p.getString("srvName", null) ?: host, host, p.getInt("imapPort", 993),
            p.getString("smtpHost", null) ?: host.replaceFirst("imap", "smtp"), p.getInt("smtpPort", 465),
            Providers.known(email(c) ?: "")?.appPasswordUrl)
        label = s.name
        return s
    }
    fun gmail(c: Context) = server(c).gmail
    /** Last known provider name ("Gmail", "Yahoo Mail"…), for messages made without a Context. */
    @Volatile var label = "Gmail"

    /** Your name on emails you send ("Name <you@gmail.com>"); blank = address only. */
    fun name(c: Context): String = prefs(c).getString("name", "") ?: ""
    fun setName(c: Context, n: String) { prefs(c).edit().putString("name", n.replace(Regex("[\\p{Cntrl}<>\"]"), "").trim().take(80)).apply() }

    /** Added under new emails, replies and forwards; blank = none. */
    fun signature(c: Context): String = prefs(c).getString("sig", "") ?: ""
    fun setSignature(c: Context, s: String) { prefs(c).edit().putString("sig", s.trimEnd().take(2000)).apply() }

    fun clear(c: Context) { prefs(c).edit().clear().apply() }

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        g.init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build())
        return g.generateKey()
    }
    private fun encrypt(s: String): String {
        val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, key())
        return Base64.encodeToString(c.iv + c.doFinal(s.toByteArray()), Base64.NO_WRAP)
    }
    private fun decrypt(s: String): String {
        val b = Base64.decode(s, Base64.NO_WRAP)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, b, 0, 12))
        return String(c.doFinal(b, 12, b.size - 12))
    }
}
