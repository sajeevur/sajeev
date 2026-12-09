package com.sajeev.mail

import android.content.Context

/**
 * One unsent email kept on the phone, so nothing you typed is lost when you leave the compose screen (or Android
 * closes the app). It comes back the next time you tap Compose.
 */
object Drafts {
    class Draft(
        val title: String, val to: String, val cc: String, val bcc: String, val subject: String, val body: String,
        val inReplyTo: String?, val references: String?, val attachments: Int,
    )

    private fun prefs(c: Context) = c.getSharedPreferences("draft" + Accounts.sfx(c), Context.MODE_PRIVATE)

    fun save(c: Context, d: Draft) {
        prefs(c).edit().clear()
            .putString("title", d.title).putString("to", d.to).putString("cc", d.cc).putString("bcc", d.bcc)
            .putString("subject", d.subject).putString("body", d.body)
            .putString("inReplyTo", d.inReplyTo).putString("references", d.references)
            .putInt("att", d.attachments).putLong("t", System.currentTimeMillis())
            .apply()
    }

    fun load(c: Context): Draft? {
        val p = prefs(c)
        if (!p.contains("t")) return null
        return Draft(
            p.getString("title", null) ?: "New email", p.getString("to", "")!!, p.getString("cc", "")!!,
            p.getString("bcc", "")!!, p.getString("subject", "")!!, p.getString("body", "")!!,
            p.getString("inReplyTo", null), p.getString("references", null), p.getInt("att", 0),
        )
    }

    fun clear(c: Context) { prefs(c).edit().clear().apply() }
}
