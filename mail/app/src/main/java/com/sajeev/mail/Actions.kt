package com.sajeev.mail

import android.content.Intent
import android.net.Uri

/** Bulk actions on whole senders / domains, shared by the main list and the sender screen. */

private fun BaseActivity.who(groups: List<Group>) =
    if (groups.size == 1) "“${groups[0].label}”" else BaseActivity.plural(groups.size, "sender")

private fun BaseActivity.cachedCount(groups: List<Group>) = groups.sumOf { it.count }

private fun BaseActivity.scanNote() =
    if (Mailbox.scanLimit(this) > 0) " Older emails from them that weren't scanned are included too." else ""

fun BaseActivity.deleteGroups(folder: String, groups: List<Group>, byDomain: Boolean, then: () -> Unit) {
    confirm("Delete all from ${who(groups)}?",
        "${BaseActivity.plural(cachedCount(groups), "email")} will be moved to Gmail's Trash (Gmail empties it after 30 days).${scanNote()}",
        "Delete") {
        busy("Deleting…", {
            val uids = Imap.uidsFor(this, folder, groups.map { it.key }, byDomain)
            Imap.delete(this, folder, uids); uids.size
        }) { n -> toast("Moved ${BaseActivity.plural(n, "email")} to Trash"); then() }
    }
}

fun BaseActivity.archiveGroups(groups: List<Group>, byDomain: Boolean, then: () -> Unit) {
    confirm("Archive all from ${who(groups)}?",
        "${BaseActivity.plural(cachedCount(groups), "email")} will leave the Inbox but stay in All mail.${scanNote()}", "Archive") {
        busy("Archiving…", {
            val uids = Imap.uidsFor(this, "inbox", groups.map { it.key }, byDomain)
            Imap.archive(this, uids); uids.size
        }) { n -> toast("Archived ${BaseActivity.plural(n, "email")}"); then() }
    }
}

fun BaseActivity.notSpamGroups(groups: List<Group>, then: () -> Unit) {
    busy("Moving to Inbox…", {
        val uids = groups.flatMap { g -> g.mails.map { it.uid } }
        Imap.notSpam(this, uids); uids.size
    }) { n -> toast("Moved ${BaseActivity.plural(n, "email")} to Inbox"); then() }
}

fun BaseActivity.readGroups(folder: String, groups: List<Group>, then: () -> Unit) {
    val uids = groups.flatMap { g -> g.mails.filter { !it.seen }.map { it.uid } }
    if (uids.isEmpty()) { toast("Already all read"); return }
    busy("Marking as read…", { Imap.markRead(this, folder, uids); uids.size }) { n ->
        toast("Marked ${BaseActivity.plural(n, "email")} as read"); then()
    }
}

fun BaseActivity.blockGroups(folder: String, groups: List<Group>, byDomain: Boolean, then: () -> Unit) {
    val what = if (byDomain) "everyone at ${who(groups)}" else who(groups)
    confirm("Block $what?",
        "Their ${BaseActivity.plural(cachedCount(groups), "email")} here go to Trash now, and new emails from them are moved to Trash " +
            "every time this app refreshes your Inbox. (Unblock any time in ⚙ Settings.)", "Block") {
        Mailbox.block(this, groups.map { it.key })
        busy("Blocking…", {
            val uids = Imap.uidsFor(this, folder, groups.map { it.key }, byDomain)
            Imap.delete(this, folder, uids); uids.size
        }) { n -> toast("Blocked. Moved ${BaseActivity.plural(n, "email")} to Trash"); then() }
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
        "Uses the unsubscribe link the sender put in their emails: a one-click request, or a short \"unsubscribe\" email " +
            "sent from your address, or their unsubscribe page." +
            (if (missing > 0) "\n\n${BaseActivity.plural(missing, "sender")} offer no unsubscribe link and will be skipped." else ""),
        "Unsubscribe") {
        busy("Unsubscribing…", { targets.map { (g, m) -> g to Imap.unsubscribe(this, m) } }) { results ->
            val done = results.filter { it.second is Imap.Unsub.Done }.map { it.first }
            val pages = results.mapNotNull { (it.second as? Imap.Unsub.OpenPage)?.url }
            val msg = buildString {
                if (done.isNotEmpty()) append("Unsubscribed from ${who(done)}.")
                if (pages.isNotEmpty()) {
                    if (isNotEmpty()) append("\n\n")
                    append(if (pages.size == 1) "One sender needs you to confirm on their web page (opening it now)."
                           else "${pages.size} senders need you to confirm on their web page. Opening the first; open the others from each sender.")
                }
                append("\n\nAlso delete the ${BaseActivity.plural(cachedCount(groups), "email")} you already have from them?")
            }
            pages.firstOrNull()?.let { runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(it))) } }
            popup(if (done.isNotEmpty()) R.drawable.ic_check_circle else R.drawable.ic_unsub, "Unsubscribe", msg,
                if (done.isNotEmpty()) cGreen else cAccent)
                .secondary("Keep") { then() }
                .primary("Delete them", danger = true) {
                    busy("Deleting…", {
                        val uids = Imap.uidsFor(this, folder, groups.map { it.key }, byDomain)
                        Imap.delete(this, folder, uids); uids.size
                    }) { n -> toast("Moved ${BaseActivity.plural(n, "email")} to Trash"); then() }
                }.apply { cancelable = false }.show()
        }
    }
}
