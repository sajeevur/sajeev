package com.sajeev.mail

import android.content.Intent
import android.net.Uri

/** Bulk actions on whole senders / domains, shared by the main list and the sender screen. */

/** Lock / unlock a whole sender or domain (protects every email from them from deleting). */
fun BaseActivity.lockGroup(key: String, label: String, byDomain: Boolean, then: () -> Unit) {
    val set = Mailbox.lockedSenders(this)
    val who = if (byDomain) "everyone at $label" else "“$label”"
    if (key in set) confirm("Unlock $who?", "Their emails can be deleted again.", "Unlock") {
        authenticate("Unlock $label") { Mailbox.setSenderLocked(this, key, false); toast("Unlocked $label"); then() }
    }
    else popup(R.drawable.ic_lock, "Lock $who?", "Their emails can't be deleted, not even with Delete all or Block.")
        .secondary("Cancel").primary("Lock") { Mailbox.setSenderLocked(this, key, true); toast("Locked $label"); then() }.show()
}

private fun BaseActivity.who(groups: List<Group>) =
    if (groups.size == 1) "“${groups[0].label}”" else BaseActivity.plural(groups.size, "sender")

/** A bulk action failed: say why, and if it got part of the way, show the list as it is now. */
private fun BaseActivity.failed(then: () -> Unit): (Throwable) -> Unit = { e -> showError(Imap.explain(e)); if (e is Imap.Partial) then() }

/** "Moved 12 emails to Trash · 2 locked emails kept" */
fun trashed(n: Int, kept: Int) = "Moved ${BaseActivity.plural(n, "email")} to Trash" +
    (if (kept > 0) " · ${BaseActivity.plural(kept, "locked email")} kept" else "")

private fun BaseActivity.cachedCount(groups: List<Group>) = groups.sumOf { it.count }

private fun BaseActivity.scanNote() =
    if (Mailbox.scanLimit(this) > 0) " Older ones are included too." else ""

/** Locked senders / domains can't be deleted or blocked: say so instead of asking. */
private fun BaseActivity.allLocked(groups: List<Group>, what: String): Boolean {
    val set = Mailbox.lockedSenders(this)
    val locked = groups.filter { Mailbox.groupLocked(set, it.key) }
    if (locked.isEmpty() || (what == "delete" && locked.size < groups.size)) return false
    showError(if (locked.size == 1) "${who(locked)} is locked. Unlock it first to $what." else
        "${BaseActivity.plural(locked.size, "sender")} are locked. Unlock them first to $what.")
    return true
}

fun BaseActivity.deleteGroups(folder: String, groups: List<Group>, byDomain: Boolean, then: () -> Unit) {
    if (allLocked(groups, "delete")) return
    confirm("Delete all from ${who(groups)}?",
        "${BaseActivity.plural(cachedCount(groups), "email")} go to Trash.${scanNote()}",
        "Delete") {
        busy("Deleting…", {
            val uids = Imap.uidsFor(this, folder, groups.map { it.key }, byDomain)
            val kept = Imap.delete(this, folder, uids); (uids.size - kept) to kept
        }, failed(then)) { (n, kept) -> toast(trashed(n, kept)); then() }
    }
}

fun BaseActivity.archiveGroups(groups: List<Group>, byDomain: Boolean, then: () -> Unit) {
    confirm("Archive all from ${who(groups)}?",
        "${BaseActivity.plural(cachedCount(groups), "email")} leave the Inbox and " +
            (if (Account.gmail(this)) "stay in All mail." else "move to the Archive folder.") + scanNote(), "Archive") {
        busy("Archiving…", {
            val uids = Imap.uidsFor(this, "inbox", groups.map { it.key }, byDomain)
            Imap.archive(this, uids); uids.size
        }, failed(then)) { n -> toast("Archived ${BaseActivity.plural(n, "email")}"); then() }
    }
}

fun BaseActivity.notSpamGroups(groups: List<Group>, then: () -> Unit) {
    busy("Moving to Inbox…", {
        val uids = groups.flatMap { g -> g.mails.map { it.uid } }
        Imap.notSpam(this, uids); uids.size
    }, failed(then)) { n -> toast("Moved ${BaseActivity.plural(n, "email")} to Inbox"); then() }
}

fun BaseActivity.readGroups(folder: String, groups: List<Group>, then: () -> Unit) {
    val uids = groups.flatMap { g -> g.mails.filter { !it.seen }.map { it.uid } }
    if (uids.isEmpty()) { toast("Already all read"); return }
    busy("Marking as read…", { Imap.markRead(this, folder, uids); uids.size }, failed(then)) { n ->
        toast("Marked ${BaseActivity.plural(n, "email")} as read"); then()
    }
}

fun BaseActivity.blockGroups(folder: String, groups: List<Group>, byDomain: Boolean, then: () -> Unit) {
    if (allLocked(groups, "block")) return
    val what = if (byDomain) "everyone at ${who(groups)}" else who(groups)
    confirm("Block $what?",
        "Their emails go to Trash now, and new ones will too. Unblock any time in Settings.", "Block") {
        Mailbox.block(this, groups.map { it.key })
        busy("Blocking…", {
            val uids = Imap.uidsFor(this, folder, groups.map { it.key }, byDomain)
            val kept = Imap.delete(this, folder, uids); (uids.size - kept) to kept
        }, failed(then)) { (n, kept) -> toast("Blocked. " + trashed(n, kept)); then() }
    }
}

fun BaseActivity.unsubscribeGroups(folder: String, groups: List<Group>, byDomain: Boolean, then: () -> Unit) {
    val targets = groups.mapNotNull { g -> g.mails.firstOrNull { it.unsub.isNotEmpty() }?.let { g to it } }
    if (targets.isEmpty()) {
        toast(if (groups.size == 1) "This sender doesn't offer an unsubscribe link. Use Block instead."
              else "None of these senders offer an unsubscribe link. Use Block instead.")
        return
    }
    val missing = groups.size - targets.size
    confirm("Unsubscribe from ${who(targets.map { it.first })}?",
        "Uses the sender's own unsubscribe link." +
            (if (missing > 0) " ${BaseActivity.plural(missing, "sender")} offer no unsubscribe link and will be skipped." else ""),
        "Unsubscribe") {
        busy("Unsubscribing…", { targets.map { (g, m) -> g to Imap.unsubscribe(this, m) } }) { results ->
            val done = results.filter { it.second is Imap.Unsub.Done }.map { it.first }
            val pages = results.mapNotNull { (it.second as? Imap.Unsub.OpenPage)?.url }
            if (done.isEmpty() && pages.isEmpty()) {
                showError("Couldn't unsubscribe. The sender's unsubscribe link didn't work. Use Block instead.")
                return@busy
            }
            val msg = buildString {
                if (done.isNotEmpty()) append("Unsubscribed from ${who(done)}.")
                if (pages.isNotEmpty()) {
                    if (isNotEmpty()) append("\n\n")
                    append(if (pages.size == 1) "One sender needs you to confirm on their web page (opening it now)."
                           else "${pages.size} senders need you to confirm on their web page. Opening the first; open the others from each sender.")
                }
                append("\n\nAlso delete the ${BaseActivity.plural(cachedCount(groups), "email")} you already have from them?")
            }
            pages.firstOrNull()?.let { runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(it)).addCategory(Intent.CATEGORY_BROWSABLE)) } }
            popup(if (done.isNotEmpty()) R.drawable.ic_check_circle else R.drawable.ic_unsub, "Unsubscribe", msg,
                if (done.isNotEmpty()) cGreen else cAccent)
                .secondary("Keep") { then() }
                .primary("Delete them", danger = true) {
                    busy("Deleting…", {
                        val uids = Imap.uidsFor(this, folder, groups.map { it.key }, byDomain)
                        val kept = Imap.delete(this, folder, uids); (uids.size - kept) to kept
                    }, failed(then)) { (n, kept) -> toast(trashed(n, kept)); then() }
                }.apply { cancelable = false }.show()
        }
    }
}
