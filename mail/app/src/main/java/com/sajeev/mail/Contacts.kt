package com.sajeev.mail

import android.content.Context
import org.json.JSONArray
import java.io.File

/** One address to suggest while typing To / Cc / Bcc. */
data class Contact(val addr: String, val name: String, val score: Int)

/**
 * Address book built from mail: people you've sent to (from Gmail's Sent folder, ranked first) and everyone who
 * has emailed you (from the cached folders). No-reply style addresses are left out unless you've written to them.
 */
object Contacts {
    private fun file(c: Context) = File(c.filesDir, "contacts_sent${Accounts.sfx(c)}.json")
    private val noReply = Regex("no-?reply|do-?not-?reply|mailer-daemon|bounce|notification", RegexOption.IGNORE_CASE)

    fun sentAge(c: Context) = System.currentTimeMillis() - file(c).lastModified()

    fun saveSent(c: Context, list: List<Contact>) {
        val a = JSONArray(); for (x in list) a.put(JSONArray().put(x.addr).put(x.name).put(x.score))
        file(c).writeText(a.toString())
    }

    fun load(c: Context): List<Contact> {
        val map = HashMap<String, Contact>()
        val me = Account.email(c)
        runCatching {
            val a = JSONArray(file(c).readText())
            for (i in 0 until a.length()) {
                val x = a.getJSONArray(i)
                map[x.getString(0)] = Contact(x.getString(0), x.getString(1), 1000 + 10 * x.getInt(2))
            }
        }
        for ((k, _) in Mailbox.FOLDERS) for ((addr, list) in Mailbox.cache(c, k).mails.values.groupBy { it.addr }) {
            val old = map[addr]
            if (old == null && noReply.containsMatchIn(addr)) continue
            val name = old?.name?.ifBlank { null } ?: list.firstOrNull { it.name.isNotBlank() }?.name ?: ""
            map[addr] = Contact(addr, name, (old?.score ?: 0) + list.size)
        }
        map.remove(me)
        return map.values.sortedByDescending { it.score }
    }
}
