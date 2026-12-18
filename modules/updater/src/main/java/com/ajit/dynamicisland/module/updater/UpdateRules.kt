package com.ajit.dynamicisland.module.updater

/**
 * Pure decisions of the updater: which check requests run, what "up to date" means, how Android's
 * install prompt is shown, and what gets advertised to the island. [Updater] only does the Android
 * calls around them, so these rules can be unit-tested without a phone.
 */
object UpdateRules {
    /** What a check request should do when the updater may already be busy. */
    enum class CheckGate {
        /** Nothing running: start a check. */
        START,
        /** A check is already running: attach to it so this caller gets its result too (its job can finish). */
        JOIN_RUNNING,
        /** An update is being installed: don't check; answer this caller now so its job can finish. */
        BUSY_INSTALLING,
    }

    /** How Android's install confirmation should be shown. */
    enum class ConfirmRoute {
        /** The Updater screen is in front: start the confirmation activity directly. */
        LAUNCH,
        /** In the background an activity start is blocked: post a tap-to-confirm notification. */
        NOTIFY,
        /** Can't launch and can't notify: fail (retryable) instead of waiting forever. */
        FAIL,
    }

    fun checkGate(checking: Boolean, installing: Boolean): CheckGate = when {
        installing -> CheckGate.BUSY_INSTALLING
        checking -> CheckGate.JOIN_RUNNING
        else -> CheckGate.START
    }

    fun confirmRoute(screenVisible: Boolean, canNotify: Boolean): ConfirmRoute = when {
        screenVisible -> ConfirmRoute.LAUNCH
        canNotify -> ConfirmRoute.NOTIFY
        else -> ConfirmRoute.FAIL
    }

    /** True only once every update was installed; a failed item (e.g. signed with another key) keeps its error visible. */
    fun allInstalled(done: List<Boolean>): Boolean = done.all { it }

    /**
     * Indexes to write to updates.json: updates that can still be installed. A failure that retrying
     * can't fix (KeyMismatch) is no longer advertised as "update available" to the island's Modules tab.
     */
    fun advertised(done: List<Boolean>, actionable: List<Boolean>): List<Int> =
        done.indices.filter { !done[it] && actionable[it] }

    /** How many updates the island tile should count: anything not installed yet, including a failed one. */
    fun remaining(done: List<Boolean>): Int = done.count { !it }

    /**
     * Remember a release as announced only if at least one channel delivered it (the island card or
     * the notification). Otherwise the next check tries again instead of losing the announcement.
     */
    fun announceDelivered(card: Boolean, notification: Boolean): Boolean = card || notification
}
