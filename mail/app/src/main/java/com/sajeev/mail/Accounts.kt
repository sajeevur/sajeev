package com.sajeev.mail

import android.content.Context

/**
 * Several Gmail accounts on one phone. Each account has an id and keeps everything of its own apart: sign-in
 * ([Account]), cached emails, blocked / locked senders, contacts and the draft all live in files named with the
 * id. The first account (from before there were several) has the empty id, so its files keep their old names.
 * One account is active at a time; switching closes the connection and reopens the app on the other account.
 */
object Accounts {
    private fun p(c: Context) = c.getSharedPreferences("accounts", Context.MODE_PRIVATE)
    @Volatile private var activeId: String? = null

    /** Accounts in the order they were added. */
    fun ids(c: Context): List<String> {
        val s = p(c).getString("ids", null)
        if (s != null) {
            val ids = if (s.isEmpty()) emptyList() else s.split(',')
            // The first account's id is "", so a list of just that one is saved as "" and read back as empty
            // (and adding a second account then dropped it). Its sign-in is still there until signed out,
            // so put it back first in the list.
            return if ("" !in ids && email(c, "") != null) listOf("") + ids else ids
        }
        // First run of this version: the one account signed in so far (if any) becomes the first.
        val legacy = c.getSharedPreferences("account", Context.MODE_PRIVATE).getString("email", null)
        val ids = if (legacy != null) listOf("") else emptyList()
        p(c).edit().putString("ids", ids.joinToString(",")).putString("active", "").apply()
        return ids
    }
    private fun setIds(c: Context, ids: List<String>) { p(c).edit().putString("ids", ids.joinToString(",")).apply() }

    fun active(c: Context): String = activeId ?: (p(c).getString("active", null) ?: ids(c).firstOrNull() ?: "").also { activeId = it }

    /** File-name suffix for an account's data ("" for the first account). */
    fun sfx(c: Context, id: String = active(c)) = if (id.isEmpty()) "" else "_$id"

    fun email(c: Context, id: String): String? =
        c.getSharedPreferences("account" + sfx(c, id), Context.MODE_PRIVATE).getString("email", null)

    fun emails(c: Context) = ids(c).mapNotNull { id -> email(c, id)?.let { id to it } }

    /** The account to sign [email] in to: its own if it's already here, else a new one. */
    fun idFor(c: Context, email: String): String {
        ids(c).firstOrNull { email(c, it) == email }?.let { return it }
        if (ids(c).isEmpty() && email(c, "") == null) return ""
        // Never reuse an id, so a new account can't pick up a removed one's leftovers.
        val n = p(c).getInt("next", 2)
        p(c).edit().putInt("next", n + 1).apply()
        return n.toString()
    }

    /** Makes [id] the active account (and adds it to the list). Call with no IMAP work running. */
    fun use(c: Context, id: String) {
        if (id !in ids(c)) setIds(c, ids(c) + id)
        activeId = id
        p(c).edit().putString("active", id).apply()
        Mailbox.forget()
        Imap.disconnect()
    }

    /** Takes [id] off the list; its files must already be cleared. Returns the account to use next, if any. */
    fun remove(c: Context, id: String): String? {
        val left = ids(c) - id
        setIds(c, left)
        if (id.isNotEmpty()) for (n in listOf("account", "settings", "sender_fetch", "draft")) c.deleteSharedPreferences(n + sfx(c, id))
        return left.firstOrNull()
    }
}
