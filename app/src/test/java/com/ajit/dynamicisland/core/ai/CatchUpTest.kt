package com.ajit.dynamicisland.core.ai

import android.content.Context
import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ajit.dynamicisland.core.Prefs
import com.ajit.dynamicisland.core.inbox.InboxEntry
import com.ajit.dynamicisland.sdk.ai.AiContract
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Catch Me Up: one request at a time, honest progress, clear messages instead of silence. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class CatchUpTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()

    /** A fake engine that records requests and lets the test answer them. */
    private class Fake : CatchUp.Runner {
        var calls = 0
        var cancelled = 0
        lateinit var progress: (Bundle) -> Unit
        lateinit var partial: (String) -> Unit
        lateinit var done: (String) -> Unit
        lateinit var error: (Int, String) -> Unit
        override fun generate(system: String, prompt: String, maxTokens: Int, temperature: Float, onProgress: (Bundle) -> Unit,
                              onPartial: (String) -> Unit, onDone: (String) -> Unit, onError: (Int, String) -> Unit): String {
            calls++; progress = onProgress; partial = onPartial; done = onDone; error = onError; return "req$calls"
        }
        override fun cancel(id: String) { cancelled++ }
    }

    private val fake = Fake()
    private var entries = listOf(InboxEntry(1, "k", "p", "WhatsApp", "Priya", "Dinner at 7?", 0, false, "msg"))

    private fun idle() { Thread.sleep(50); ShadowLooper.idleMainLooper() }

    @Before fun setUp() {
        CatchUp.resetForTest()
        Prefs(ctx).set(Prefs.SMART_DIGEST, true)
        CatchUp.runnerFactory = { fake }
        CatchUp.engineAvailable = { true }
        CatchUp.loadEntries = { entries }
    }

    @After fun tearDown() = CatchUp.resetForTest()

    @Test fun secondTapShowsTheRunningOneAndNeverStartsAnother() {
        assertEquals(CatchUp.Start.STARTED, CatchUp.start(ctx)); idle()
        assertEquals(CatchUp.Start.ALREADY_RUNNING, CatchUp.start(ctx)); idle()
        assertEquals(1, fake.calls)
    }

    @Test fun showsEachStepFromTheEngine() {
        CatchUp.start(ctx); idle()
        assertEquals(CatchUp.Step.READING, (CatchUp.state as CatchUp.State.Working).step)
        fake.progress(Bundle().apply { putString(AiContract.P_STAGE, AiContract.STAGE_LOADING); putString(AiContract.P_MODEL, "Qwen3 1.7B") })
        val w = CatchUp.state as CatchUp.State.Working
        assertEquals(CatchUp.Step.LOADING, w.step); assertEquals("Loading Qwen3 1.7B", CatchUp.stepText(w))
        fake.partial("## Needs attention\n- Priya asks about dinner")
        assertEquals(CatchUp.Step.WRITING, (CatchUp.state as CatchUp.State.Working).step)
        fake.done("## Needs attention\n- Priya asks about dinner at 7")
        assertTrue(CatchUp.state is CatchUp.State.Done)
        assertNull("the gate is free again", AiGate.holder)
    }

    @Test fun busyEngineGivesAMessageNotSilence() {
        CatchUp.start(ctx); idle()
        fake.error(AiContract.E_BUSY, "AI Engine is busy with Meeting Notes. Try again when it's finished.")
        val f = CatchUp.state as CatchUp.State.Failed
        assertEquals(CatchUp.Reason.BUSY, f.reason)
        assertTrue(f.message.contains("Meeting Notes"))
        assertNull(AiGate.holder)
    }

    @Test fun refusesWhileReplySuggestionsRun() {
        assertTrue(AiGate.tryAcquire("Suggest replies"))
        assertEquals(CatchUp.Start.BLOCKED, CatchUp.start(ctx))
        val f = CatchUp.state as CatchUp.State.Failed
        assertTrue(f.message.startsWith("Suggest replies is running"))
        assertEquals(0, fake.calls)
        AiGate.release("Suggest replies")
    }

    @Test fun nothingNewReusesTheLastSummaryInstantly() {
        CatchUp.start(ctx); idle(); fake.done("- Priya asks about dinner"); CatchUp.dismiss()
        CatchUp.start(ctx); idle()
        val d = CatchUp.state as CatchUp.State.Done
        assertTrue(d.unchanged); assertEquals(1, fake.calls)
    }

    @Test fun cancelStopsTheRequestAndFreesTheGate() {
        CatchUp.start(ctx); idle()
        CatchUp.cancel()
        assertEquals(1, fake.cancelled)
        assertTrue(CatchUp.state is CatchUp.State.Idle)
        assertNull(AiGate.holder)
    }

    @Test fun offAndMissingEngineExplainThemselves() {
        Prefs(ctx).set(Prefs.SMART_DIGEST, false)
        CatchUp.start(ctx)
        assertEquals(CatchUp.Reason.OFF, (CatchUp.state as CatchUp.State.Failed).reason)
        Prefs(ctx).set(Prefs.SMART_DIGEST, true); CatchUp.engineAvailable = { false }
        CatchUp.start(ctx)
        assertEquals(CatchUp.Reason.NO_ENGINE, (CatchUp.state as CatchUp.State.Failed).reason)
        assertEquals(0, fake.calls)
    }

    @Test fun emptyInboxSaysAllCaughtUp() {
        entries = emptyList()
        CatchUp.start(ctx); idle()
        assertTrue(CatchUp.state is CatchUp.State.Empty)
        assertNull(AiGate.holder)
    }

    /** Waits until the engine has been asked [n] times (the load runs on its own thread). */
    private fun awaitCalls(n: Int) {
        repeat(100) {
            ShadowLooper.idleMainLooper()
            if (fake.calls >= n) return
            Thread.sleep(20)
        }
    }

    /**
     * Run 1 is still loading its notifications when it is cancelled and run 2 starts. When run 1's
     * slow load finally returns it must not start a second request or change run 2.
     */
    @Test fun aSlowLoadFromACancelledRunCannotTouchTheNewRun() {
        val firstStarted = CountDownLatch(1)
        val releaseFirst = CountDownLatch(1)
        val stale = listOf(entries[0], InboxEntry(2, "k2", "p", "Gmail", "Bank", "Statement ready", 0, false, "msg"))
        val fresh = listOf(InboxEntry(3, "k3", "p", "WhatsApp", "Priya", "Dinner at 7?", 0, false, "msg"))
        var loads = 0
        CatchUp.loadEntries = {
            if (loads++ == 0) { firstStarted.countDown(); releaseFirst.await(); stale } else fresh
        }
        assertEquals(CatchUp.Start.STARTED, CatchUp.start(ctx))
        assertTrue("run 1 is loading", firstStarted.await(2, TimeUnit.SECONDS))
        CatchUp.cancel()
        assertEquals(CatchUp.Start.STARTED, CatchUp.start(ctx))
        awaitCalls(1)
        assertEquals("only run 2 reaches the engine", 1, fake.calls)
        val run = CatchUp.state as CatchUp.State.Working
        assertEquals(CatchUp.Step.READING, run.step); assertEquals(1, run.count)

        releaseFirst.countDown()
        Thread.sleep(100); ShadowLooper.idleMainLooper()
        assertEquals("the stale load did not start another request", 1, fake.calls)
        val still = CatchUp.state as CatchUp.State.Working
        assertEquals(CatchUp.Step.READING, still.step); assertEquals("run 2 keeps its own notifications", 1, still.count)

        fake.done("- Priya asks about dinner")
        val d = CatchUp.state as CatchUp.State.Done
        assertEquals("- Priya asks about dinner", d.text); assertEquals(1, d.count)
        assertNull(AiGate.holder)
    }

    /** Callbacks that arrive after cancel + restart must not change the new run or free its gate. */
    @Test fun lateCallbacksFromACancelledRunAreIgnored() {
        CatchUp.start(ctx); awaitCalls(1)
        val oldProgress = fake.progress
        val oldPartial = fake.partial
        val oldDone = fake.done
        val oldError = fake.error
        CatchUp.cancel()
        CatchUp.start(ctx); awaitCalls(2)
        assertEquals(2, fake.calls)

        oldProgress(Bundle().apply { putString(AiContract.P_STAGE, AiContract.STAGE_WRITING); putString(AiContract.P_MODEL, "Old Model") })
        oldPartial("stale text")
        oldDone("stale summary")
        oldError(AiContract.E_CANCELLED, "cancelled")

        val w = CatchUp.state as CatchUp.State.Working
        assertEquals(CatchUp.Step.READING, w.step)
        assertNull("no stale text in the new run", w.text)
        assertNull("no stale model in the new run", w.model)
        assertEquals("the new run still owns the AI gate", CatchUp.LABEL, AiGate.holder)

        fake.done("fresh summary")
        val d = CatchUp.state as CatchUp.State.Done
        assertEquals("fresh summary", d.text)
        assertNull(AiGate.holder)
    }
}
