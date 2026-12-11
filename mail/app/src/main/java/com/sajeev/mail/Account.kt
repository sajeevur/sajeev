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
 * The active account ([Accounts]): its address, and either Google sign-in or a password with its mail servers.
 * Passwords are encrypted with a key kept in the Android Keystore.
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

    /** The password for sending, when the outgoing server has its own sign-in (null: the same as for reading). */
    fun smtpPassword(c: Context): String? {
        val enc = prefs(c).getString("smtpPass", null) ?: return null
        return try { decrypt(enc) } catch (e: Exception) { null }
    }

    /**
     * Signs in with a password on [server]. [smtpPass] is the outgoing server's own password, when its sign-in
     * differs from the incoming one (null: the same).
     */
    fun save(c: Context, email: String, pass: String, server: Server = Providers.GMAIL, smtpPass: String? = null) {
        val e = prefs(c).edit().putString("email", email).putString("mode", "password").putString("pass", encrypt(pass))
            .putString("srvName", server.name).putString("imapHost", server.imapHost).putInt("imapPort", server.imapPort)
            .putString("smtpHost", server.smtpHost).putInt("smtpPort", server.smtpPort)
            .putBoolean("imapSsl", server.imapSsl).putBoolean("smtpSsl", server.smtpSsl)
        if (server.imapUser != null) e.putString("imapUser", server.imapUser) else e.remove("imapUser")
        if (server.smtpUser != null) e.putString("smtpUser", server.smtpUser) else e.remove("smtpUser")
        if (smtpPass != null) e.putString("smtpPass", encrypt(smtpPass)) else e.remove("smtpPass")
        e.apply()
        googleMode = false; label = server.name
    }
    fun saveGoogle(c: Context, email: String, name: String = "") {
        val e = prefs(c).edit().putString("email", email).putString("mode", "google").remove("pass")
        for (k in SERVER_KEYS) e.remove(k)
        if (name.isNotBlank() && this.name(c).isBlank()) e.putString("name", name.trim().take(80))
        e.apply()
        googleMode = true; label = "Gmail"
    }
    private val SERVER_KEYS = listOf("srvName", "imapHost", "imapPort", "smtpHost", "smtpPort", "imapSsl", "smtpSsl",
        "imapUser", "smtpUser", "smtpPass")

    /**
     * The account's mail servers (accounts from before other providers were possible are Gmail; those from before
     * the security choice existed take it from the port, as they always did).
     */
    fun server(c: Context): Server {
        val p = prefs(c)
        val host = p.getString("imapHost", null)
        val s = if (host == null) Providers.GMAIL else {
            val known = Providers.known(email(c) ?: "")
            val imapPort = p.getInt("imapPort", 993); val smtpPort = p.getInt("smtpPort", 465)
            Server(p.getString("srvName", null) ?: host, host, imapPort,
                p.getString("smtpHost", null) ?: host.replaceFirst("imap", "smtp"), smtpPort,
                known?.appPasswordUrl, known?.appPassword ?: false, known?.hint,
                imapSsl = if (p.contains("imapSsl")) p.getBoolean("imapSsl", true) else imapPort != 143,
                smtpSsl = if (p.contains("smtpSsl")) p.getBoolean("smtpSsl", true) else smtpPort != 587 && smtpPort != 25,
                imapUser = p.getString("imapUser", null), smtpUser = p.getString("smtpUser", null))
        }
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
