package com.ajit.dynamicisland

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** B21: a slow search/filter query must never overwrite the list a newer one already showed. */
class InboxReloadTest {
    @Test fun onlyTheNewestLoadIsCurrent() {
        val loads = LatestLoad()
        val first = loads.start()
        val second = loads.start()
        assertFalse("the first query is stale once a second one starts", loads.isCurrent(first))
        assertTrue(loads.isCurrent(second))
    }

    @Test fun slowOldResultIsDroppedAfterTheNewOneLanded() {
        val loads = LatestLoad()
        val shown = mutableListOf<String>()
        val old = loads.start()
        val fresh = loads.start()
        // The newer query finishes first…
        if (loads.isCurrent(fresh)) shown += "fresh"
        // …and the older one comes back later.
        if (loads.isCurrent(old)) shown += "old"
        assertEquals(listOf("fresh"), shown)
    }

    @Test fun aResultIsCurrentRightUpUntilTheNextLoadStarts() {
        val loads = LatestLoad()
        val shown = mutableListOf<String>()
        val first = loads.start()
        if (loads.isCurrent(first)) shown += "first"
        val second = loads.start()
        if (loads.isCurrent(second)) shown += "second"
        assertEquals(listOf("first", "second"), shown)
    }
}
