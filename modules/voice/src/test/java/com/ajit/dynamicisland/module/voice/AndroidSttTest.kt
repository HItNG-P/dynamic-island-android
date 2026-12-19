package com.ajit.dynamicisland.module.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class AndroidSttTest {
    @Test fun oneShotLetsOnlyTheFirstAnswerThrough() {
        val once = OneShot()
        assertTrue(once.claim())
        assertFalse(once.claim())
        assertFalse(once.claim())
    }

    /** check() answers from the executor's callback and the main-thread timeout; only one may win. */
    @Test fun oneShotHasExactlyOneWinnerWhenAnswersRace() {
        repeat(50) {
            val once = OneShot()
            val winners = AtomicInteger()
            val start = CountDownLatch(1)
            val done = CountDownLatch(8)
            val pool = Executors.newFixedThreadPool(8)
            try {
                repeat(8) {
                    pool.execute {
                        start.await()
                        if (once.claim()) winners.incrementAndGet()
                        done.countDown()
                    }
                }
                start.countDown()
                assertTrue(done.await(5, TimeUnit.SECONDS))
            } finally { pool.shutdownNow() }
            assertEquals(1, winners.get())
        }
    }
}
