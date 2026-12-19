package com.ajit.dynamicisland.module.screen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioPumpTest {
    private val n = 1024

    private fun script(vararg results: Int): (ShortArray, Int, Int) -> Int {
        var i = 0
        return { _, _, _ -> results[i++] }
    }

    @Test fun readsUntilTheBufferIsFull() {
        val buf = ShortArray(n)
        val calls = mutableListOf<Triple<Int, Int, Int>>()
        val got = AudioPump.readInto(buf, n, { false }) { _, off, count -> calls += Triple(0, off, count); minOf(count, 400) }
        assertEquals(n, got)                             // 400 + 400 + 224
        assertEquals(listOf(0 to 1024, 400 to 624, 800 to 224), calls.map { it.second to it.third })
        assertFalse(calls.any { it.second == n })        // no zero-length read
    }

    @Test fun negativeReadIsAnAudioFailureNotAnEmptyRead() {
        // AudioRecord.ERROR_DEAD_OBJECT (-6) / ERROR_INVALID_OPERATION (-3): report failure immediately,
        // so the loop drops sound and the video can still be muxed instead of spinning forever.
        val buf = ShortArray(n)
        var calls = 0
        val got = AudioPump.readInto(buf, n, { false }) { _, _, _ -> calls++; -3 }
        assertEquals(-1, got)
        assertEquals(1, calls)
    }

    @Test fun failureAfterSomeSamplesStillFails() {
        val r = script(300, -6)
        assertEquals(-1, AudioPump.readInto(ShortArray(n), n, { false }) { b, o, c -> r(b, o, c) })
    }

    @Test fun zeroReadsNeverSpin() {
        val buf = ShortArray(n)
        var calls = 0
        val got = AudioPump.readInto(buf, n, { false }) { _, _, _ -> calls++; 0 }
        assertEquals(-1, got)
        assertEquals(1, calls)

        val afterPartial = mutableListOf(300, 0)
        var i = 0
        assertEquals(300, AudioPump.readInto(ShortArray(n), n, { false }) { _, _, _ -> afterPartial[i++] })
        assertEquals(2, i)
    }

    @Test fun stoppingEndsTheRead() {
        assertEquals(0, AudioPump.readInto(ShortArray(n), n, { true }) { _, _, _ -> error("must not read while stopping") })

        var stop = false
        var calls = 0
        val got = AudioPump.readInto(ShortArray(n), n, { stop }) { _, _, count ->
            calls++
            if (calls == 2) stop = true
            minOf(count, 300)
        }
        assertEquals(600, got)                           // second read finished before the flag was seen
        assertEquals(2, calls)
    }

    @Test fun combinesRecordsAndFailsIfAnyDied() {
        assertEquals(1024, AudioPump.combine(intArrayOf(1024, 1024)))
        assertEquals(500, AudioPump.combine(intArrayOf(1024, 500)))
        assertEquals(-1, AudioPump.combine(intArrayOf(1024, -3)))
        assertEquals(-1, AudioPump.combine(intArrayOf(-2, 1024)))
    }

    @Test fun stepsTurnReadCountsIntoActions() {
        assertEquals(AudioPump.Step.ENCODE, AudioPump.step(1))
        assertEquals(AudioPump.Step.ENCODE, AudioPump.step(1024))
        assertEquals(AudioPump.Step.FINISH, AudioPump.step(0))
        assertEquals(AudioPump.Step.DROP_AUDIO, AudioPump.step(-1))
        assertEquals(AudioPump.Step.DROP_AUDIO, AudioPump.step(-6))
        assertTrue(AudioPump.Step.values().contains(AudioPump.Step.DROP_AUDIO))
    }
}
