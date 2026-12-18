package com.ajit.dynamicisland.service

import android.app.job.JobParameters
import android.app.job.JobService
import com.ajit.dynamicisland.core.AccessibilityGuard

/**
 * Checks every ~15 minutes whether the accessibility service is still enabled (some battery savers
 * turn it off) and, if not, posts the one-tap "turn it back on" notification. Persisted across
 * reboots; the actual check is quick and runs on the main thread (prefs + Settings.Secure read).
 */
class AccessibilityGuardJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        try { AccessibilityGuard.checkAndNotify(this) } catch (_: Exception) {}
        jobFinished(params, false)
        return false
    }

    override fun onStopJob(params: JobParameters): Boolean = false
}
