package com.ajit.dynamicisland.core

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ajit.dynamicisland.OnboardingActivity
import com.ajit.dynamicisland.R
import com.ajit.dynamicisland.screens.Setup
import com.ajit.dynamicisland.service.AccessibilityGuardJob

/**
 * Accessibility protection (best effort).
 *
 * Android/OEM battery savers — "Ultra battery saver", "Maximum power saving", some HyperOS/One UI
 * modes — can switch an accessibility service off on their own. No ordinary app may force it back on
 * (that would need WRITE_SECURE_SETTINGS, which is not granted). What this can do:
 *  - a persisted 15-minute JobScheduler check (and an immediate check when the service is unbound),
 *  - if Accessibility is off while the island is meant to be on, a high-priority notification with
 *    one tap to the Accessibility settings, plus a second action with keep-alive tips,
 *  - the notification is cleared as soon as the service is back.
 *
 * The UI copy says plainly that Android makes the final decision; nothing here is simulated.
 */
object AccessibilityGuard {
    private const val CHANNEL = "island_guard"
    private const val NOTIF_ID = 41
    const val JOB_ID = 4712

    /** Persisted periodic check. Safe to call repeatedly. */
    fun schedule(ctx: Context) {
        val js = ctx.getSystemService(JobScheduler::class.java) ?: return
        if (js.getPendingJob(JOB_ID) != null) return
        try {
            js.schedule(
                JobInfo.Builder(JOB_ID, ComponentName(ctx, AccessibilityGuardJob::class.java))
                    .setPeriodic(15 * 60_000L)
                    .setPersisted(true)
                    .build()
            )
        } catch (_: Exception) {}
    }

    fun cancelNotification(ctx: Context) {
        try { NotificationManagerCompat.from(ctx).cancel(NOTIF_ID) } catch (_: Exception) {}
    }

    /**
     * If the accessibility service is off while the master switch is on, make sure the one-tap
     * "turn it back on" notification is showing. Returns true when the service is missing.
     */
    fun checkAndNotify(ctx: Context): Boolean {
        if (!Prefs(ctx).islandOn) { cancelNotification(ctx); return false }
        if (Setup.accessibility(ctx)) { cancelNotification(ctx); return false }
        notifyDisabled(ctx)
        return true
    }

    /** The service was unbound/destroyed. Only notify when Accessibility is really off now. */
    fun onServiceStopped(ctx: Context) {
        try { if (!Setup.accessibility(ctx)) checkAndNotify(ctx) } catch (_: Exception) {}
    }

    private fun notifyDisabled(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val nm = NotificationManagerCompat.from(ctx)
        if (!nm.areNotificationsEnabled()) return
        try {
            ctx.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
                NotificationChannel(CHANNEL, "Island protection", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Tells you when battery saver or the system turned the island's Accessibility service off"
                }
            )
        } catch (_: Exception) {}
        val open = PendingIntent.getActivity(ctx, 1,
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val tips = PendingIntent.getActivity(ctx, 2,
            Intent(ctx, OnboardingActivity::class.java).putExtra(OnboardingActivity.EXTRA_STEP, 2).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_tab_island)
            .setContentTitle("Dynamic Island was turned off")
            .setContentText("Battery saver or the system disabled Accessibility. Tap to turn it back on.")
            .setStyle(NotificationCompat.BigTextStyle().bigText(
                "Battery saver (for example Ultra battery saver) or the system disabled Dynamic Island's Accessibility service. " +
                    "Tap to open Accessibility and switch Dynamic Island back on. Tip: add the island to battery-unrestricted apps too."))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .addAction(0, "Keep it running", tips)
            .build()
        try { nm.notify(NOTIF_ID, n) } catch (_: Exception) {}
    }
}
