package com.ajit.dynamicisland.module.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecorderRulesTest {
    private fun rec(title: String, autoTitle: String = "", imported: Boolean = false) =
        Recording("1", title, 1_000L, 60_000L, emptyList(), "small", imported = imported, autoTitle = autoTitle)

    private val defaultTitle = "Meeting · Thu 2 Jan, 10:00"

    @Test fun aiTitleAdoptedWhileRecordingHasTheDefaultTitle() {
        assertEquals("Budget review", adoptAiTitle(rec(defaultTitle, autoTitle = defaultTitle), "Budget review"))
    }

    @Test fun aiTitleAdoptedForUnrenamedImport() {
        assertEquals("Client call", adoptAiTitle(rec("client-call", autoTitle = "client-call", imported = true), "Client call"))
    }

    @Test fun userRenamedImportKeepsItsTitle() {
        // It came in as "client-call"; the person renamed it to "Board prep".
        assertNull(adoptAiTitle(rec("Board prep", autoTitle = "client-call", imported = true), "Client call"))
    }

    @Test fun userRenamedRecordingKeepsItsTitle() {
        assertNull(adoptAiTitle(rec("Budget review", autoTitle = defaultTitle), "Something else"))
    }

    @Test fun legacyRecordingAdoptsWhileDefaultAndNotAfterRename() {
        assertEquals("Budget review", adoptAiTitle(rec(defaultTitle), "Budget review"))
        assertNull(adoptAiTitle(rec("Budget review"), "Something else"))
    }

    @Test fun legacyImportWithUnknownOriginalNameIsLeftAlone() {
        assertNull(adoptAiTitle(rec("client-call", imported = true), "Client call"))
    }

    @Test fun noAdoptForMissingOrUnchangedTitle() {
        assertNull(adoptAiTitle(rec(defaultTitle, autoTitle = defaultTitle), null))
        assertNull(adoptAiTitle(rec(defaultTitle, autoTitle = defaultTitle), "   "))
        assertNull(adoptAiTitle(rec(defaultTitle, autoTitle = defaultTitle), defaultTitle))
    }

    @Test fun aiTitleIsTrimmedAndLimitedTo80Chars() {
        val long = "  " + "T".repeat(120) + "  "
        assertEquals("T".repeat(80), adoptAiTitle(rec(defaultTitle, autoTitle = defaultTitle), long))
    }

    @Test fun busyRequestsGetAnExplanationExceptWhenAlreadyRecording() {
        assertNull(RecorderRequests.busyMessage(RecorderService.ACTION_START, RecorderService.State.IDLE))
        assertNull(RecorderRequests.busyMessage(RecorderService.ACTION_START, RecorderService.State.RECORDING))
        assertNull(RecorderRequests.busyMessage(RecorderService.ACTION_START, RecorderService.State.PAUSED))
        assertNull(RecorderRequests.busyMessage(RecorderService.ACTION_START, RecorderService.State.STARTING))
        assertNotNull(RecorderRequests.busyMessage(RecorderService.ACTION_START, RecorderService.State.TRANSCRIBING))
        assertNotNull(RecorderRequests.busyMessage(RecorderService.ACTION_START, RecorderService.State.SUMMARIZING))
        assertNotNull(RecorderRequests.busyMessage(RecorderService.ACTION_SUMMARIZE, RecorderService.State.RECORDING))
        assertNotNull(RecorderRequests.busyMessage(RecorderService.ACTION_IMPORT, RecorderService.State.SAVING))
        assertNotNull(RecorderRequests.busyMessage(RecorderService.ACTION_SUMMARIZE, RecorderService.State.SUMMARIZING))
        assertNull(RecorderRequests.busyMessage(RecorderService.ACTION_IMPORT, RecorderService.State.IDLE))
    }

    @Test fun asksForEveryMissingPermissionAndStartsAfterTheMicrophoneIsGranted() {
        val mic = android.Manifest.permission.RECORD_AUDIO
        val notifications = android.Manifest.permission.POST_NOTIFICATIONS
        val needed = listOf(mic, notifications)
        assertEquals(needed, missingPermissions(needed) { false })
        assertEquals(listOf(notifications), missingPermissions(needed) { it == mic })
        assertTrue(missingPermissions(needed) { true }.isEmpty())

        // Microphone granted in this prompt, even with notifications denied.
        assertTrue(startAfterPermission(mapOf(mic to true, notifications to false), micAlreadyGranted = false))
        // Microphone was already granted (the prompt was only about notifications).
        assertTrue(startAfterPermission(mapOf(notifications to false), micAlreadyGranted = true))
        assertTrue(startAfterPermission(emptyMap(), micAlreadyGranted = true))
        // Microphone denied: don't start, even if notifications were allowed.
        assertFalse(startAfterPermission(mapOf(mic to false, notifications to true), micAlreadyGranted = false))
        assertFalse(startAfterPermission(emptyMap(), micAlreadyGranted = false))
    }
}
