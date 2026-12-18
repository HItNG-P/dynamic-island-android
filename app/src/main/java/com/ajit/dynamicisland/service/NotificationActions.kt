package com.ajit.dynamicisland.service

import android.app.PendingIntent
import android.content.Context
import android.os.Handler
import android.os.Looper
import com.ajit.dynamicisland.core.IslandRepository
import com.ajit.dynamicisland.core.Launcher
import com.ajit.dynamicisland.core.inbox.InboxStore
import java.lang.ref.WeakReference

/**
 * Universal "Mark as read" for every notification (not only SMS).
 *
 * Android has no cross-app read API. Best effort, in order:
 *  1. if the notification itself offers a "Mark as read"/"Read" action, fire that action's
 *     PendingIntent (the app marks its own conversation read);
 *  2. otherwise dismiss the system notification with [android.service.notification.NotificationListenerService.cancelNotification]
 *     (many apps treat dismissal as read; for the rest it at least clears the notification).
 *
 * In both cases the Inbox row is only marked read — it is never deleted or truncated — and the
 * island card is removed. The Inbox history/log stays intact.
 */
object NotificationActions {
    /** Stable id for the action the island manages; the card renderer gives it a guaranteed slot. */
    const val MARK_READ_ID = "__markread"

    private val readTitle = Regex("(?i)^\\s*(mark\\s+(as\\s+)?read|read)\\s*$")
    private val handler = Handler(Looper.getMainLooper())

    @Volatile private var listener: WeakReference<IslandNotificationListener>? = null

    fun isReadAction(title: String): Boolean = readTitle.matches(title.trim())

    fun register(l: IslandNotificationListener) { listener = WeakReference(l) }
    fun unregister(l: IslandNotificationListener) { if (listener?.get() === l) listener = null }

    /**
     * Mark one notification read. [explicit] is the app's own read-action PendingIntent when it has
     * one; otherwise the notification is dismissed. Safe to call from the main thread (the UI).
     */
    fun markRead(ctx: Context, key: String, explicit: PendingIntent?) {
        val app = ctx.applicationContext
        InboxStore.markReadByKey(app, key)
        IslandRepository.remove("n:$key")
        if (explicit != null) {
            try { explicit.send(app, 0, null, null, null, null, Launcher.options()) } catch (_: Exception) {}
            // Some apps mark read without dismissing their notification; clear it shortly after the
            // action has been delivered (the parser only offers Mark read for clearable notifications).
            handler.postDelayed({ cancel(key) }, 700)
        } else {
            cancel(key)
        }
    }

    fun cancel(key: String): Boolean = try { listener?.get()?.cancelByKey(key) ?: false } catch (_: Exception) { false }
}
