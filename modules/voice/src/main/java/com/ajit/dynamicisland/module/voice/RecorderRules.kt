package com.ajit.dynamicisland.module.voice

/** Pure rules for meeting titles and busy recording requests. Unit-tested, no Android. */

/**
 * The title AI notes may give this meeting, or null when the person already chose one. Only the title
 * the app gave it at creation (the default "Meeting · …" or the imported file's name) is replaced, so a
 * renamed meeting keeps its name. Recordings saved before [Recording.autoTitle] existed fall back to the
 * default title prefix (recordings) or are left alone (imports: their original file name isn't known).
 */
internal fun adoptAiTitle(rec: Recording, aiTitle: String?): String? {
    val title = aiTitle?.trim().orEmpty()
    if (title.isEmpty() || title == rec.title) return null
    val auto = rec.autoTitle.ifEmpty { if (!rec.imported && rec.title.startsWith("Meeting · ")) rec.title else return null }
    return if (rec.title == auto) title.take(80) else null
}

/** What to tell the person when a start / summarise / import request arrives while the recorder is busy. */
internal object RecorderRequests {
    /**
     * A short explanation for a request that can't run in [state], or null when there's nothing to
     * report: the recorder is idle, or a start request is simply already recording.
     */
    fun busyMessage(action: String, state: RecorderService.State): String? = when (state) {
        RecorderService.State.IDLE -> null
        RecorderService.State.RECORDING, RecorderService.State.PAUSED, RecorderService.State.STARTING ->
            if (action == RecorderService.ACTION_START) null else "Finish the current recording first."
        RecorderService.State.SAVING -> "Wait for the current recording to finish saving."
        RecorderService.State.TRANSCRIBING -> "Wait for the current transcript to finish, or cancel it first."
        RecorderService.State.SUMMARIZING -> "Wait for the notes being written to finish, or cancel them first."
    }
}
