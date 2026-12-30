package com.sajeev.firewall

import android.app.Service
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.util.Log

// When a VpnService's process dies, Android unbinds the VPN before handling the death and then never
// performs the START_STICKY restart. This separate service does get restarted, and brings the VPN back.
class Guard : Service() {
    override fun onBind(i: Intent?) = null

    override fun onStartCommand(i: Intent?, flags: Int, startId: Int): Int {
        if (!Rules.isEnabled(this)) { stopSelf(); return START_NOT_STICKY }
        revive(this)
        return START_STICKY
    }

    companion object {
        private const val JOB = 1
        private const val EVERY_MS = 15 * 60_000L

        fun revive(c: Context) {
            if (Rules.isEnabled(c) && !FirewallService.running && VpnService.prepare(c) == null) FirewallService.start(c)
        }

        fun on(c: Context) {
            try { c.startService(Intent(c, Guard::class.java)) } catch (e: IllegalStateException) { Log.w("Firewall", "guard refused", e) }
            val js = c.getSystemService(JobScheduler::class.java)
            if (js.getPendingJob(JOB) == null) js.schedule(JobInfo.Builder(JOB, ComponentName(c, GuardJob::class.java))
                .setPeriodic(EVERY_MS).setPersisted(true).build())
        }

        fun off(c: Context) {
            c.stopService(Intent(c, Guard::class.java))
            c.getSystemService(JobScheduler::class.java).cancel(JOB)
        }
    }
}

class GuardJob : JobService() {
    override fun onStartJob(p: JobParameters?): Boolean { Guard.revive(this); return false }
    override fun onStopJob(p: JobParameters?) = false
}
