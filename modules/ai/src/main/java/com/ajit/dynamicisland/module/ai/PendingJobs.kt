package com.ajit.dynamicisland.module.ai

import android.os.Bundle
import java.util.concurrent.atomic.AtomicBoolean

/**
 * A request waiting or running, and which app sent it (to explain "busy"). [done]/[error] tell the
 * caller at most once, so a cancel or a restart racing with the worker can't notify the same request
 * twice.
 */
internal class Job(
    val id: String,
    val caller: String,
    val callerLabel: String,
    private val onDone: (String) -> Unit,
    private val onError: (Int, String) -> Unit,
    private val onPartial: (String) -> Unit = {},
    private val onProgress: (Bundle) -> Unit = {},
) {
    private val finished = AtomicBoolean(false)

    fun done(text: String) { if (finished.compareAndSet(false, true)) call { onDone(text) } }
    fun error(code: Int, message: String) { if (finished.compareAndSet(false, true)) call { onError(code, message) } }
    fun partial(text: String) { if (!finished.get()) call { onPartial(text) } }
    fun progress(p: Bundle) { if (!finished.get()) call { onProgress(p) } }

    private fun call(block: () -> Unit) {
        runCatching(block).onFailure { android.util.Log.w("AiEngine", "listener callback failed", it) }
    }
}

/** Result of [PendingJobs.enqueue]. */
internal sealed class Enqueued {
    /** Waiting behind [ahead] requests; [busyWith] is the label of the request running now. */
    data class Queued(val ahead: Int, val busyWith: String?) : Enqueued()
    /** Refused at once (wait = false): [with] is the other app's request in the way. */
    data class Busy(val with: String) : Enqueued()
}

/** Result of [PendingJobs.cancel]. */
internal sealed class CancelResult {
    /** Waiting or running no more (already finished, or never queued). */
    object NotPending : CancelResult()
    /** It was waiting and never started: it has been taken out of the queue and must be told E_CANCELLED. */
    data class Waiting(val job: Job) : CancelResult()
    /** It is running: the worker will stop it and report the outcome. */
    object Running : CancelResult()
}

/**
 * The AI requests waiting or running, in arrival order. Pure Kotlin so the queue rules — who is
 * ahead, what cancelling a waiting request does, and what a stuck engine leaves behind — are unit
 * tested without the native runtime.
 *
 * One worker thread takes requests off the queue in order: [start] marks one as running, [finish]
 * removes it. A request taken out of the queue before it starts (cancelled, or cleared by a restart)
 * is skipped by the worker.
 */
internal class PendingJobs {
    private val waiting = ArrayDeque<Job>()
    private var running: Job? = null

    /** Adds [job]; with wait = false, refuses it when another app's request is already pending. */
    @Synchronized fun enqueue(job: Job, wait: Boolean): Enqueued {
        val other = waiting.firstOrNull { it.caller != job.caller }
        if (!wait && other != null) return Enqueued.Busy(other.callerLabel)
        val ahead = waiting.size
        val busyWith = waiting.firstOrNull()?.callerLabel
        waiting.addLast(job)
        return Enqueued.Queued(ahead, busyWith)
    }

    val size: Int get() = synchronized(this) { waiting.size }

    /** The worker starts [job]; false when it was cancelled or cleared before it could start. */
    @Synchronized fun start(job: Job): Boolean {
        if (waiting.none { it === job }) return false
        running = job
        return true
    }

    /** The worker finished [job] (answered, failed or cancelled). */
    @Synchronized fun finish(job: Job) {
        waiting.remove(job)
        if (running === job) running = null
    }

    @Synchronized fun cancel(id: String): CancelResult {
        val job = waiting.firstOrNull { it.id == id } ?: return CancelResult.NotPending
        if (job === running) return CancelResult.Running
        waiting.remove(job)
        return CancelResult.Waiting(job)
    }

    /** A stuck engine: take every waiting request out of the queue and return them to be failed. */
    @Synchronized fun clear(): List<Job> {
        val all = waiting.toList()
        waiting.clear()
        running = null
        return all
    }
}
