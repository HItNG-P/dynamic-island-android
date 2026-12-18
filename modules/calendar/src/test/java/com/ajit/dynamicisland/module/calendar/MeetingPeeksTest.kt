package com.ajit.dynamicisland.module.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MeetingPeeksTest {
    private val hour = 3600_000L
    private val day = 24 * hour
    private val now = 1_800_000_000_000L

    @Test fun recurringMeetingPeeksOnEveryOccurrence() {
        val p = MeetingPeeks()
        val first = now + hour
        val nextWeek = first + 7 * day
        // Same eventId, new start time: a weekly stand-up must pop up again next week.
        assertTrue(p.firstTime(42, first, now))
        assertFalse(p.firstTime(42, first, now + 30_000))            // same occurrence: only once
        assertTrue(p.firstTime(42, nextWeek, now + 7 * day))
        assertFalse(p.firstTime(42, nextWeek, now + 7 * day + 30_000))
    }

    @Test fun differentEventsDoNotShareAPeek() {
        val p = MeetingPeeks()
        assertTrue(p.firstTime(1, now + hour, now))
        assertTrue(p.firstTime(2, now + hour, now))
        assertFalse(p.firstTime(1, now + hour, now))
    }

    @Test fun oldOccurrencesArePruned() {
        val p = MeetingPeeks()
        assertTrue(p.firstTime(1, now, now))
        assertTrue(p.firstTime(2, now + 30 * hour, now + 30 * hour))
        assertEquals(1, p.size)                                       // yesterday's occurrence was dropped
    }

    @Test fun aMeetingJustFinishedStillCountsForADay() {
        val p = MeetingPeeks()
        assertTrue(p.firstTime(7, now - 2 * hour, now))
        assertFalse(p.firstTime(7, now - 2 * hour, now + 20 * hour))
        assertEquals(1, p.size)
    }
}
