package com.sajeev.mail

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** One email's header, as kept in the local cache. */
data class Mail(
    val uid: Long, val addr: String, val name: String, val subject: String, val date: Long,
    val seen: Boolean, val unsub: String, val oneClick: Boolean,
    /** Message-ID header: the same in every folder, so a lock follows the email (blank for old cache entries). */
    val msgId: String = "",
)

/** All emails from one sender (or one domain). */
class Group(val key: String, val label: String, val sub: String, val mails: List<Mail>) {
    val count get() = mails.size
    val unread = mails.count { !it.seen }
    val latest: Mail = mails.maxBy { it.date }
}

/** Local cache of email headers per folder, plus settings (blocked senders, scan size). */
object Mailbox {
    /** Folders shown as tabs. In Sent, emails are grouped by the person you sent them to. */
    val FOLDERS = listOf("inbox" to "Inbox", "sent" to "Sent", "spam" to "Spam", "all" to "All mail")
    /** The tabs for the active account: "All mail" is Gmail's; other providers have no such folder. */
    fun folders(c: Context) = if (Account.gmail(c)) FOLDERS else FOLDERS.filter { it.first != "all" }

    class Cache(
        var uidValidity: Long, @Volatile var mails: Map<Long, Mail>, var updated: Long,
        /** Scan size the cache was built with (a change means a full re-scan). */
        var limit: Int = -1,
        /** Gmail's change counter (CONDSTORE HIGHESTMODSEQ) at the last check: only changes after it are fetched. */
        var modseq: Long = -1,
    )
    private val caches = HashMap<String, Cache>()

    @Synchronized fun cache(c: Context, key: String): Cache = caches.getOrPut(Accounts.sfx(c) + "|" + key) { load(c, key) }

    /** Told when a folder's cache was updated in the background (the main screen redraws its list). */
    @Volatile var onUpdated: ((String) -> Unit)? = null

    /**
     * Fetches [folder]'s new emails in the background a few seconds from now (Gmail files a sent email in Sent
     * right after sending), then tells [onUpdated]. Failures are silent: the next refresh catches up.
     */
    fun refreshSoon(c: Context, folder: String, delayMs: Long = 3000) {
        val app = c.applicationContext
        BaseActivity.main.postDelayed({
            BaseActivity.worker.execute {
                if (BaseActivity.switching || cache(app, folder).updated == 0L) return@execute   // never loaded: it loads when opened
                if (runCatching { Imap.sync(app, folder) { } }.isSuccess) BaseActivity.main.post { onUpdated?.invoke(folder) }
            }
        }, delayMs)
    }

    /** Drop what's in memory (switching account). */
    @Synchronized fun forget() { caches.clear() }

    private fun file(c: Context, key: String) = File(c.filesDir, "cache${Accounts.sfx(c)}_$key.json")

    private fun load(c: Context, key: String): Cache = try {
        val o = JSONObject(file(c, key).readText())
        val a = o.getJSONArray("m")
        val map = HashMap<Long, Mail>(a.length() * 2)
        for (i in 0 until a.length()) {
            val m = a.getJSONArray(i)
            val mail = Mail(m.getLong(0), m.getString(1), m.getString(2), m.getString(3), m.getLong(4),
                m.getInt(5) == 1, m.getString(6), m.getInt(7) == 1, m.optString(8, ""))
            map[mail.uid] = mail
        }
        Cache(o.getLong("uv"), map, o.getLong("t"), o.optInt("lim", -1), o.optLong("ms", -1))
    } catch (e: Exception) { Cache(-1, emptyMap(), 0) }

    @Synchronized fun save(c: Context, key: String) {
        val cache = caches[Accounts.sfx(c) + "|" + key] ?: return
        val a = JSONArray()
        for (m in cache.mails.values) a.put(JSONArray().put(m.uid).put(m.addr).put(m.name).put(m.subject)
            .put(m.date).put(if (m.seen) 1 else 0).put(m.unsub).put(if (m.oneClick) 1 else 0).put(m.msgId))
        val tmp = File(c.filesDir, "cache${Accounts.sfx(c)}_$key.tmp")
        tmp.writeText(JSONObject().put("uv", cache.uidValidity).put("t", cache.updated)
            .put("lim", cache.limit).put("ms", cache.modseq).put("m", a).toString())
        tmp.renameTo(file(c, key))
    }

    /** Drop emails that were deleted / archived / moved. */
    @Synchronized fun remove(c: Context, key: String, uids: Collection<Long>) {
        val cache = cache(c, key); val set = uids.toHashSet()
        cache.mails = cache.mails.filterKeys { it !in set }
        save(c, key)
    }
    @Synchronized fun setSeen(c: Context, key: String, uids: Collection<Long>, seen: Boolean) {
        val cache = cache(c, key); val set = uids.toHashSet()
        cache.mails = cache.mails.mapValues { (k, m) -> if (k in set && m.seen != seen) m.copy(seen = seen) else m }
        save(c, key)
    }

    /** Fill in an email's Message-ID once known (from opening it). */
    @Synchronized fun setMsgId(c: Context, key: String, uid: Long, id: String) {
        val cache = cache(c, key); val m = cache.mails[uid] ?: return
        if (id.isBlank() || m.msgId == id) return
        cache.mails = cache.mails + (uid to m.copy(msgId = id)); save(c, key)
    }

    /**
     * Everything kept for the active account (signing out of it): cached emails, and its own settings: blocked
     * and locked lists, grouping, sort. The first account shares its settings file with the app-wide settings,
     * so only its own keys go; otherwise the next account to sign in would inherit them (and Block would then
     * bin that account's mail from those senders).
     */
    @Synchronized fun clearAll(c: Context) {
        caches.clear()
        for (f in FOLDERS) file(c, f.first).delete()
        settings(c).edit().apply { for (k in ACCOUNT_KEYS) remove(k) }.apply()
        fetchPrefs(c).edit().clear().apply()
        File(c.filesDir, "contacts_sent${Accounts.sfx(c)}.json").delete()
        File(c.cacheDir, "attachments").deleteRecursively()
        Drafts.clear(c)
    }

    /** Downloaded attachments are only a cache: drop ones older than a day. */
    fun trimAttachments(c: Context) {
        val cut = System.currentTimeMillis() - 24 * 3600_000L
        File(c.cacheDir, "attachments").listFiles()?.forEach { if (it.lastModified() < cut) it.deleteRecursively() }
    }

    // ---- grouping ----

    private val twoPart = setOf("co", "com", "org", "net", "gov", "ac", "edu", "ne", "or", "go", "gen", "firm", "ind", "nic", "res")
    /** "news.mail.amazon.co.in" -> "amazon.co.in" */
    fun domain(addr: String): String {
        val host = addr.substringAfterLast('@').lowercase()
        val p = host.split('.')
        if (p.size <= 2) return host
        val n = if (p.last().length == 2 && p[p.size - 2] in twoPart) 3 else 2
        return p.takeLast(n).joinToString(".")
    }

    fun groupKey(m: Mail, byDomain: Boolean) = if (byDomain) domain(m.addr) else m.addr

    fun groups(mails: Collection<Mail>, byDomain: Boolean): List<Group> =
        mails.groupBy { groupKey(it, byDomain) }.map { (k, list) ->
            val sorted = list.sortedByDescending { it.date }
            if (byDomain) {
                val senders = list.map { it.addr }.distinct().size
                val names = sorted.map { it.name }.filter { it.isNotBlank() }.distinct()
                Group(k, k, (if (senders == 1) sorted[0].addr else "$senders addresses") +
                    (names.firstOrNull()?.let { " · $it" } ?: ""), sorted)
            } else {
                val name = sorted.firstOrNull { it.name.isNotBlank() }?.name ?: k.substringBefore('@')
                Group(k, name, k, sorted)
            }
        }

    // ---- settings ----

    /** Keys of [settings] that belong to one account. */
    private val ACCOUNT_KEYS = listOf("byDomain", "sort2", "locked", "lockedSenders", "blocked")
    /** This account's settings (blocked / locked, grouping, sort). */
    private fun settings(c: Context) = c.getSharedPreferences("settings" + Accounts.sfx(c), Context.MODE_PRIVATE)
    /** Settings for the whole app (scan size, images). */
    private fun global(c: Context) = c.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private fun fetchPrefs(c: Context) = c.getSharedPreferences("sender_fetch" + Accounts.sfx(c), Context.MODE_PRIVATE)

    /** Automatic fetches wait at least this long after the last one; pull-down / ⟳ always fetch. */
    const val STALE_MS = 10 * 60_000L

    fun senderFetched(c: Context, folder: String, key: String) = fetchPrefs(c).getLong("$folder|$key", 0L)
    fun setSenderFetched(c: Context, folder: String, key: String) =
        fetchPrefs(c).edit().putLong("$folder|$key", System.currentTimeMillis()).apply()

    /** How many of the newest emails per folder to scan. 0 = all. */
    fun scanLimit(c: Context) = global(c).getInt("scan", 10000)
    fun setScanLimit(c: Context, n: Int) { global(c).edit().putInt("scan", n).apply() }

    /** Download images in emails automatically (default on). Off: images only after tapping "Show images". */
    /** When images in emails load by themselves: 0 never (tap "Show images"), 1 on Wi-Fi only (default), 2 always. */
    fun imageMode(c: Context): Int = global(c).let { s ->
        if (s.contains("images")) s.getInt("images", 1) else if (!s.getBoolean("autoImages", true)) 0 else 1
    }
    fun setImageMode(c: Context, m: Int) { global(c).edit().putInt("images", m).apply() }
    val IMAGE_MODES = listOf("Never" to "Tap \"Show images\" in an email", "On Wi-Fi only" to "Not on mobile data", "Always" to "Wi-Fi and mobile data")

    /** Load images now? Wi-Fi only means an unmetered connection (no mobile data, no metered hotspot). */
    fun autoImages(c: Context): Boolean = when (imageMode(c)) {
        2 -> true
        1 -> runCatching {
            val cm = c.getSystemService(android.net.ConnectivityManager::class.java)
            cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == true
        }.getOrDefault(false)
        else -> false
    }

    /** Reading size for emails, in percent (on top of Android's font size). */
    fun textZoom(c: Context) = global(c).getInt("textZoom", 100).let { z -> if (TEXT_ZOOMS.any { it.first == z }) z else 100 }
    fun setTextZoom(c: Context, z: Int) { global(c).edit().putInt("textZoom", z).apply() }
    val TEXT_ZOOMS = listOf(85 to "Small", 100 to "Normal", 115 to "Large", 130 to "Larger", 150 to "Largest")

    fun byDomain(c: Context) = settings(c).getBoolean("byDomain", false)
    fun setByDomain(c: Context, b: Boolean) { settings(c).edit().putBoolean("byDomain", b).apply() }

    /** 0 most emails, 1 newest (default), 2 unread, 3 A–Z. */
    fun sort(c: Context) = settings(c).getInt("sort2", 1)
    fun setSort(c: Context, s: Int) { settings(c).edit().putInt("sort2", s).apply() }

    /** Locked emails (by Message-ID): never deleted by this app, not even by Delete all or Block. */
    fun locked(c: Context): Set<String> = settings(c).getStringSet("locked", emptySet())!!.toSet()
    fun isLocked(c: Context, msgId: String) = msgId.isNotBlank() && msgId in locked(c)
    fun setLocked(c: Context, msgId: String, on: Boolean) {
        if (msgId.isBlank()) return
        settings(c).edit().putStringSet("locked", if (on) locked(c) + msgId else locked(c) - msgId).apply()
    }

    /** Locked senders / domains ("someone@x.com" or "x.com"): none of their emails is ever deleted by this app. */
    fun lockedSenders(c: Context): Set<String> = settings(c).getStringSet("lockedSenders", emptySet())!!.toSet()
    fun setSenderLocked(c: Context, key: String, on: Boolean) {
        settings(c).edit().putStringSet("lockedSenders", if (on) lockedSenders(c) + key else lockedSenders(c) - key).apply()
    }
    fun isSenderLocked(set: Set<String>, addr: String) =
        set.isNotEmpty() && (addr in set || domain(addr) in set || addr.substringAfterLast('@') in set)
    /** A group (sender address or domain key) is locked by its own entry, or a sender by its domain's. */
    fun groupLocked(set: Set<String>, key: String) = key in set || ('@' in key && isSenderLocked(set, key))

    /** Blocked entries: "someone@x.com" for a sender, "x.com" for a whole domain. */
    fun blocked(c: Context): Set<String> = settings(c).getStringSet("blocked", emptySet())!!.toSet()
    fun block(c: Context, keys: Collection<String>) {
        settings(c).edit().putStringSet("blocked", blocked(c) + keys).apply()
    }
    fun unblock(c: Context, key: String) {
        settings(c).edit().putStringSet("blocked", blocked(c) - key).apply()
    }
    fun isBlocked(blocked: Set<String>, addr: String) =
        addr in blocked || domain(addr) in blocked || addr.substringAfterLast('@') in blocked
}
