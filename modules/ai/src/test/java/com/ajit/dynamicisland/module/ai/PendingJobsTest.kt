package com.ajit.dynamicisland.module.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PendingJobsTest {
    private class Recorder {
        val done = mutableListOf<String>()
        val errors = mutableListOf<Pair<Int, String>>()
        val partials = mutableListOf<String>()
    }

    private fun job(id: String, caller: String = "app.one", label: String = caller, r: Recorder = Recorder()) =
        Job(id, caller, label, { r.done += it }, { code, msg -> r.errors += code to msg }, { r.partials += it })

    @Test fun enqueueReportsWhoIsAhead() {
        val q = PendingJobs()
        assertEquals(Enqueued.Queued(0, null), q.enqueue(job("a"), wait = true))
        assertEquals(Enqueued.Queued(1, "app.one"), q.enqueue(job("b", caller = "app.two", label = "App Two"), wait = true))
        assertEquals(2, q.size)
    }

    @Test fun waitFalseRefusesOnlyWhenAnotherCallerIsPending() {
        val q = PendingJobs()
        q.enqueue(job("a", caller = "app.one", label = "App One"), wait = true)
        assertEquals(Enqueued.Busy("App One"), q.enqueue(job("b", caller = "app.two", label = "App Two"), wait = false))
        assertEquals(1, q.size)
        assertTrue(q.enqueue(job("c", caller = "app.one", label = "App One"), wait = false) is Enqueued.Queued)
        assertEquals(2, q.size)
    }

    @Test fun cancelledWaitingJobLeavesTheQueueAndItsWorkerTaskSkipsIt() {
        val q = PendingJobs()
        val a = job("a"); val b = job("b"); val c = job("c")
        q.enqueue(a, wait = true); q.enqueue(b, wait = true); q.enqueue(c, wait = true)
        assertTrue(q.start(a))
        val result = q.cancel("b")
        assertTrue(result is CancelResult.Waiting)
        assertSame(b, (result as CancelResult.Waiting).job)
        assertEquals(2, q.size)
        // The worker's queued task for b finds it gone and does nothing; c still runs after a.
        assertFalse(q.start(b))
        q.finish(a)
        assertTrue(q.start(c))
        q.finish(c)
        assertEquals(0, q.size)
    }

    @Test fun cancellingTheRunningJobLeavesItForTheWorker() {
        val q = PendingJobs()
        val a = job("a")
        q.enqueue(a, wait = true)
        assertTrue(q.start(a))
        assertEquals(CancelResult.Running, q.cancel("a"))
        assertEquals(1, q.size)
        q.finish(a)
        assertEquals(0, q.size)
    }

    @Test fun cancelUnknownOrFinishedIsNotPending() {
        val q = PendingJobs()
        assertEquals(CancelResult.NotPending, q.cancel("nope"))
        val a = job("a")
        q.enqueue(a, wait = true)
        q.finish(a)
        assertEquals(CancelResult.NotPending, q.cancel("a"))
    }

    @Test fun restartClearsWaitingJobsAndTheirWorkerTasksDoNothing() {
        val q = PendingJobs()
        val a = job("a"); val b = job("b"); val c = job("c")
        q.enqueue(a, wait = true); q.enqueue(b, wait = true); q.enqueue(c, wait = true)
        assertTrue(q.start(a))
        q.finish(a)   // the job that got stuck already left the queue with its own error
        val waiting = q.clear()
        assertEquals(listOf(b, c), waiting)
        assertEquals(0, q.size)
        assertFalse(q.start(b))
        assertFalse(q.start(c))
    }

    @Test fun listenerIsToldAtMostOnceEvenWhenCancelAndRestartRace() {
        val r = Recorder()
        val j = job("a", r = r)
        j.error(5, "Cancelled")
        j.error(4, "AI Engine got stuck")
        j.done("late answer")
        assertEquals(listOf(5 to "Cancelled"), r.errors)
        assertTrue(r.done.isEmpty())
    }

    @Test fun doneWinsAndBlocksLaterErrorsAndPartials() {
        val r = Recorder()
        val j = job("a", r = r)
        j.partial("Hel")
        j.done("Hello")
        j.error(4, "late failure")
        j.partial("late partial")
        assertEquals(listOf("Hel"), r.partials)
        assertEquals(listOf("Hello"), r.done)
        assertTrue(r.errors.isEmpty())
    }
}
