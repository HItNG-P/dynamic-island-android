package com.ajit.dynamicisland.module.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class DiagTest {
    private val instant = Instant.parse("2025-01-03T04:05:06Z")

    @Test fun formatsTimestampInTheGivenZone() {
        assertEquals("01-03 04:05:06", diagStamp(instant, ZoneOffset.UTC))
        assertEquals("01-03 09:35:06", diagStamp(instant, ZoneId.of("Asia/Kolkata")))
    }

    /** One shared formatter used by log() and record() from several threads must never corrupt a timestamp. */
    @Test fun formatterIsSafeToShareAcrossThreads() {
        val expected = "01-03 04:05:06"
        val bad = AtomicInteger()
        val done = CountDownLatch(8)
        val pool = Executors.newFixedThreadPool(8)
        try {
            repeat(8) {
                pool.execute {
                    repeat(500) { if (diagStamp(instant, ZoneOffset.UTC) != expected) bad.incrementAndGet() }
                    done.countDown()
                }
            }
            assertTrue(done.await(10, TimeUnit.SECONDS))
        } finally { pool.shutdownNow() }
        assertEquals(0, bad.get())
    }
}
