package com.sajeev.mail

import android.app.PendingIntent
import android.content.Context
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Tasks
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit

/**
 * "Sign in with Google": Google's own account picker and Allow screen give the app a short-lived access token
 * for Gmail (scope https://mail.google.com/), used for IMAP/SMTP with XOAUTH2. No password is stored.
 */
object GoogleAuth {
    private val scopes = listOf(Scope("https://mail.google.com/"), Scope("email"))
    /** For [email] (one of the phone's Google accounts) when given, so each account gets its own token. */
    private fun request(email: String?) = AuthorizationRequest.builder().setRequestedScopes(scopes).apply {
        if (email != null) setAccount(android.accounts.Account(email, "com.google"))
    }.build()

    /** Google needs the user to pick an account / tap Allow: launch [intent]. */
    class NeedsConsent(val intent: PendingIntent) : Exception("Google needs you to allow access.")

    /**
     * A fresh access token for [email] (default: the active account) — background thread only. Throws
     * [NeedsConsent] when Google must ask the user.
     */
    fun token(c: Context, email: String? = Account.email(c)): String {
        val r = try {
            Tasks.await(Identity.getAuthorizationClient(c).authorize(request(email)), 60, TimeUnit.SECONDS)
        } catch (e: ExecutionException) { throw e.cause ?: e }
        return fromResult(r)
    }

    fun fromResult(r: AuthorizationResult): String {
        if (r.hasResolution()) throw NeedsConsent(r.pendingIntent!!)
        return r.accessToken ?: throw IllegalStateException("Google gave no access token")
    }

    /** Forget a token Gmail rejected so the next [token] call gets a new one. */
    fun invalidate(c: Context, token: String) { runCatching { GoogleAuthUtil.clearToken(c, token) } }

    /** The Gmail address the token belongs to, and the account's name (may be blank). */
    fun profile(token: String): Pair<String, String> {
        val con = URL("https://www.googleapis.com/oauth2/v3/userinfo").openConnection() as HttpURLConnection
        con.setRequestProperty("Authorization", "Bearer $token"); con.connectTimeout = 15000; con.readTimeout = 15000
        try {
            if (con.responseCode != 200) throw IllegalStateException("Google didn't say which account this is (${con.responseCode})")
            val o = JSONObject(con.inputStream.bufferedReader().readText())
            return o.getString("email").lowercase() to o.optString("name", "")
        } finally { con.disconnect() }
    }

    /** SHA-1 of the key this APK is signed with: must match the Android client in Google Cloud. */
    fun appSha1(c: Context): String = runCatching {
        val pm = c.packageManager
        val sig = if (android.os.Build.VERSION.SDK_INT >= 28)
            pm.getPackageInfo(c.packageName, android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES).signingInfo!!.apkContentsSigners[0]
        else @Suppress("DEPRECATION") pm.getPackageInfo(c.packageName, android.content.pm.PackageManager.GET_SIGNATURES).signatures!![0]
        java.security.MessageDigest.getInstance("SHA-1").digest(sig.toByteArray()).joinToString(":") { "%02X".format(it) }
    }.getOrDefault("unknown")

    /** The permanent Mail key registered in Google Cloud. */
    const val EXPECTED_SHA1 = "65:C3:36:25:FA:4D:D7:E9:1C:BA:5D:39:8B:13:E1:CA:1E:2D:63:00"

    fun explain(e: ApiException): String = when (e.statusCode) {
        10 -> "Google doesn't recognise this app yet. Finish the one-time Google Cloud setup " +
            "(Android client with package com.sajeev.mail and this build's SHA-1), then try again."
        7 -> "No internet connection."
        12501, 16 -> "Sign-in was cancelled."
        8, 13 -> "Google had a problem signing you in (code ${e.statusCode}). Try again in a minute."
        else -> "Google sign-in failed (code ${e.statusCode}). ${e.status.statusMessage ?: e.message ?: ""}".trim()
    }
}
