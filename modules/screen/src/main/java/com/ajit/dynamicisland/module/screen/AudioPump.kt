package com.ajit.dynamicisland.module.screen

/**
 * Pure decisions for the audio thread. AudioRecord.read returns a negative error code when the capture
 * device dies (for example playback capture is revoked); treating that as "no samples yet" used to
 * spin at 100 % CPU and keep the muxer from ever starting, losing the video too.
 */
object AudioPump {
    /** What one pass of the audio loop should do. */
    enum class Step { ENCODE, FINISH, DROP_AUDIO }

    /**
     * Reads up to [n] samples into [buf] through [read] (an AudioRecord.read call), returning how many
     * were read, or -1 if the record failed. A blocking read returning 0 makes no progress, so before
     * any sample has arrived it counts as a failure rather than busy-looping forever.
     */
    fun readInto(buf: ShortArray, n: Int, isStopping: () -> Boolean, read: (ShortArray, Int, Int) -> Int): Int {
        var off = 0
        while (off < n && !isStopping()) {
            val k = read(buf, off, n - off)
            if (k < 0) return -1
            if (k == 0) {
                if (isStopping() || off == 0) return if (isStopping()) off else -1
                break // keep the samples already read; the next pass starts fresh
            }
            off += k
        }
        return off
    }

    /** Shortest count across the records; any failed record fails the whole read. */
    fun combine(counts: IntArray): Int {
        var got = Int.MAX_VALUE
        for (k in counts) {
            if (k < 0) return -1
            if (k < got) got = k
        }
        return if (counts.isEmpty()) 0 else got
    }

    /** Negative: the record failed, so finish the video without sound. Zero: recording is stopping. */
    fun step(got: Int): Step = when {
        got < 0 -> Step.DROP_AUDIO
        got == 0 -> Step.FINISH
        else -> Step.ENCODE
    }
}
