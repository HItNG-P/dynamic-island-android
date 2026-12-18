package com.ajit.dynamicisland.module.calendar

/**
 * Which meeting occurrences have already popped the island open. Keyed by event id and start time,
 * so a recurring meeting pops up again on each occurrence instead of only the first one ever.
 * Old entries are pruned on every check so the set can't grow forever.
 */
class MeetingPeeks(private val keepMs: Long = 24 * 3600_000L) {
    private val seen = HashMap<Pair<Long, Long>, Long>()

    /** True the first time this occurrence is seen; false on later refreshes of the same occurrence. */
    fun firstTime(eventId: Long, begin: Long, now: Long): Boolean {
        seen.entries.removeAll { it.value < now - keepMs }
        return seen.put(eventId to begin, begin) == null
    }

    /** Occurrences remembered right now (tests). */
    val size: Int get() = seen.size
}
