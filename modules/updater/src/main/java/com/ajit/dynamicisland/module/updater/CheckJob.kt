package com.ajit.dynamicisland.module.updater

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.os.Handler
import android.os.Looper

/** Once a day, on any network, while the phone is in use: check for updates and say so once per release. */
class CheckJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        if (!UPrefs.auto(this) || !UPrefs.enabledByIsland(this)) return false
        Handler(Looper.getMainLooper()).post {
            // Updater.check always answers its callback, even when a check is already running or an install
            // is in progress, so jobFinished is always called and the job never waits for the system timeout.
            Updater.check(this) { n ->
                // A failed announcement (notification blocked, island offline) must not leave the job unfinished.
                if (n > 0) runCatching { announce(this) }
                jobFinished(params, n < 0)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters) = true

    companion object {
        private const val JOB_ID = 4711

        /** (Re)schedule or cancel the daily check to match the settings. */
        fun schedule(ctx: Context) {
            val js = ctx.getSystemService(JobScheduler::class.java) ?: return
            if (!UPrefs.auto(ctx) || !UPrefs.enabledByIsland(ctx)) { js.cancel(JOB_ID); return }
            if (js.getPendingJob(JOB_ID) != null) return
            js.schedule(JobInfo.Builder(JOB_ID, ComponentName(ctx, CheckJob::class.java))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(24 * 3600_000L, 6 * 3600_000L)
                .setPersisted(true)
                .build())
        }

        /** A notification (works even when the island is off) and an island card, once per release. */
        fun announce(ctx: Context) {
            val av = Updater.state as? Updater.State.Available ?: return
            if (UPrefs.announced(ctx) == av.release.version) return
            // Remember the release only after a channel really delivered it. If the island is off and
            // notifications aren't allowed yet, the next check tries again instead of losing it forever.
            val card = UpdaterModule.instance?.announce(av) == true
            val notification = Notices.available(ctx, av)
            if (UpdateRules.announceDelivered(card, notification)) UPrefs.setAnnounced(ctx, av.release.version)
        }
    }
}
