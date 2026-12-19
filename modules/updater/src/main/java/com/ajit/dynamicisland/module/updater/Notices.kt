package com.ajit.dynamicisland.module.updater

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

/**
 * The Updater's notifications: the once-per-release "update available" notice, and the fallback
 * "tap to confirm" prompt used when Android refuses to start the install confirmation from the
 * background. Shared by [CheckJob] and [Updater].
 */
object Notices {
    private const val CHANNEL = "updates"
    private const val AVAILABLE_ID = 1
    private const val CONFIRM_ID = 2

    /** Whether notifications may be posted now: the runtime permission on Android 13+, the user's toggle before that. */
    fun canNotify(ctx: Context): Boolean {
        if (ctx.getSystemService(NotificationManager::class.java)?.areNotificationsEnabled() != true) return false
        return Build.VERSION.SDK_INT < 33 ||
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }

    private fun manager(ctx: Context): NotificationManager? {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return null
        runCatching { nm.createNotificationChannel(NotificationChannel(CHANNEL, "Updates", NotificationManager.IMPORTANCE_DEFAULT)) }
        return nm
    }

    /** Posts "update available" (works even when the island is off). True if it was handed to the system. */
    @SuppressLint("MissingPermission") // POST_NOTIFICATIONS is checked by canNotify above (and not needed before Android 13)
    fun available(ctx: Context, av: Updater.State.Available): Boolean {
        if (!canNotify(ctx)) return false
        val nm = manager(ctx) ?: return false
        return runCatching {
            val open = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE)
            val names = av.items.joinToString(", ") { it.update.app.name }
            val n = Notification.Builder(ctx, CHANNEL)
                .setSmallIcon(R.drawable.ic_update)
                .setContentTitle(if (av.items.size == 1) "Update available" else "${av.items.size} updates available")
                .setContentText("$names · Dynamic Island ${av.release.version}")
                .setContentIntent(open).setAutoCancel(true).build()
            nm.notify(AVAILABLE_ID, n)
            true
        }.getOrDefault(false)
    }

    /**
     * "Tap to confirm the install" fallback: starting the installer's confirmation activity from the
     * background is blocked, but a tap on a notification is a user action and is allowed. Returns
     * false when notifications can't be posted, so the caller can fail the item instead of waiting.
     */
    @SuppressLint("MissingPermission") // POST_NOTIFICATIONS is checked by canNotify above (and not needed before Android 13)
    fun confirmInstall(ctx: Context, appName: String, confirm: Intent): Boolean {
        if (!canNotify(ctx)) return false
        val nm = manager(ctx) ?: return false
        return runCatching {
            val open = PendingIntent.getActivity(ctx, CONFIRM_ID, Intent(confirm).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val n = Notification.Builder(ctx, CHANNEL)
                .setSmallIcon(R.drawable.ic_update)
                .setContentTitle("Confirm the update")
                .setContentText("Tap to finish installing $appName")
                .setContentIntent(open).setAutoCancel(true).build()
            nm.notify(CONFIRM_ID, n)
            true
        }.getOrDefault(false)
    }

    /** The install result arrived (installed or cancelled): the confirm fallback is no longer needed. */
    fun cancelConfirm(ctx: Context) {
        runCatching { ctx.getSystemService(NotificationManager::class.java)?.cancel(CONFIRM_ID) }
    }
}
