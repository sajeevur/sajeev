package com.sajeev.mail

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

/**
 * Checks the Inbox for new mail while Mail is closed, every so often (Settings → Check in the background), and
 * shows a notification for new unread emails. Android's job scheduler runs it only when there's a network and
 * spreads the runs out to save battery; it keeps going after a restart of the phone.
 *
 * Only the account in use is checked. Nothing runs while Mail is on the screen (it refreshes by itself then), and
 * the work queues behind any mail work the app is doing, so the two never use the connection at once.
 */
class SyncJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        val app = applicationContext
        BaseActivity.worker.execute {
            runCatching { check(app) }
            if (!BaseActivity.onScreen()) Imap.disconnect()   // nothing left open in the background
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean = true   // stopped early (network gone): try again later

    companion object {
        private const val JOB_ID = 4711
        private const val CHANNEL = "new_mail"

        /** Starts, changes or stops the background check to match the setting. Call after sign-in and on changes. */
        fun schedule(c: Context) {
            val js = c.getSystemService(JobScheduler::class.java) ?: return
            val mins = Mailbox.backgroundMins(c)
            if (mins == 0 || !Account.signedIn(c)) { js.cancel(JOB_ID); return }
            val ms = mins * 60_000L
            // Already scheduled the same way: leave it (rescheduling would restart the wait).
            js.getPendingJob(JOB_ID)?.let { if (it.intervalMillis == ms) return }
            val job = JobInfo.Builder(JOB_ID, ComponentName(c, SyncJob::class.java))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(ms, ms / 3)
                .setPersisted(true)
                .build()
            runCatching { js.schedule(job) }
        }

        /** Android 13+ asks before an app may show notifications. */
        fun allowed(c: Context) = Build.VERSION.SDK_INT < 33 ||
            c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

        private fun check(c: Context) {
            if (BaseActivity.onScreen() || BaseActivity.switching || !Account.signedIn(c) || Mailbox.backgroundMins(c) == 0) return
            val before = Mailbox.cache(c, "inbox")
            if (before.mails.isEmpty()) return   // never loaded: it loads (without a pile of notifications) when you open Mail
            val known = before.mails.keys.max()
            Imap.sync(c, "inbox") { }
            val now = Mailbox.cache(c, "inbox").mails.values
            // Only when something arrived since the last check; the notification then lists every unread email
            // that came in since you last had Mail open, so an earlier one isn't dropped by a later check.
            if (now.none { it.uid > known }) return
            val since = seenUpTo(c) ?: known
            val fresh = now.filter { it.uid > since && !it.seen }.sortedByDescending { it.date }
            if (fresh.isNotEmpty()) notify(c, fresh)
            Mailbox.onUpdated?.let { f -> BaseActivity.main.post { f("inbox") } }
        }

        private fun notify(c: Context, fresh: List<Mail>) {
            if (!allowed(c)) return
            val nm = c.getSystemService(NotificationManager::class.java) ?: return
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "New mail", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "New emails in your Inbox"
            })
            val account = Account.email(c) ?: ""
            // Locked emails and senders: their subject stays hidden (it would show on the lock screen).
            val locked = Mailbox.locked(c); val lockedSenders = Mailbox.lockedSenders(c)
            fun subject(m: Mail) = if (m.msgId in locked || Mailbox.isSenderLocked(lockedSenders, m.addr)) "🔒 Locked email"
                else m.subject.ifBlank { "(no subject)" }
            val home = Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            val b = Notification.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_mail)
                .setColor(0xFF1A56DB.toInt())
                .setAutoCancel(true)
                .setCategory(Notification.CATEGORY_EMAIL)
                .setSubText(account)
                .setWhen(fresh.first().date).setShowWhen(true)
                .setNumber(fresh.size)
            if (fresh.size == 1) {
                val m = fresh.first()
                // Opens the email, with the list behind it for Back.
                val read = Intent(c, ReadActivity::class.java).putExtra("folder", "inbox").putExtra("uid", m.uid)
                b.setContentTitle(m.name.ifBlank { m.addr })
                    .setContentText(subject(m))
                    .setContentIntent(PendingIntent.getActivities(c, 1, arrayOf(home, read), flags))
            } else {
                val style = Notification.InboxStyle()
                fresh.take(6).forEach { style.addLine("${it.name.ifBlank { it.addr }}: ${subject(it)}") }
                if (fresh.size > 6) style.setSummaryText("+${fresh.size - 6} more")
                b.setContentTitle("${"%,d".format(fresh.size)} new emails")
                    .setContentText(fresh.take(3).joinToString(", ") { it.name.ifBlank { it.addr } })
                    .setStyle(style)
                    .setContentIntent(PendingIntent.getActivity(c, 0, home, flags))
            }
            // On a locked phone screen: just how many, no names or subjects.
            b.setVisibility(Notification.VISIBILITY_PRIVATE).setPublicVersion(Notification.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_mail).setColor(0xFF1A56DB.toInt())
                .setContentTitle("Mail").setContentText(if (fresh.size == 1) "1 new email" else "${"%,d".format(fresh.size)} new emails").build())
            runCatching { nm.notify(Accounts.active(c).ifEmpty { "first" }, 1, b.build()) }
        }

        private fun prefs(c: Context) = c.getSharedPreferences("sync", Context.MODE_PRIVATE)
        private fun seenUpTo(c: Context): Long? = prefs(c).getLong("seen" + Accounts.sfx(c), -1).takeIf { it >= 0 }

        /** Mail is open on the list: the notification has done its job, and what's there now counts as seen. */
        fun clear(c: Context) {
            runCatching { c.getSystemService(NotificationManager::class.java)?.cancel(Accounts.active(c).ifEmpty { "first" }, 1) }
            Mailbox.cache(c, "inbox").mails.keys.maxOrNull()?.let { prefs(c).edit().putLong("seen" + Accounts.sfx(c), it).apply() }
        }
    }
}
