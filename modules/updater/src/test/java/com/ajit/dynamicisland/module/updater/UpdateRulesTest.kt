package com.ajit.dynamicisland.module.updater

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateRulesTest {
    // B38: a check request must always get an answer so CheckJob can call jobFinished.
    @Test fun checkRequestsNeverHang() {
        assertEquals(UpdateRules.CheckGate.START, UpdateRules.checkGate(checking = false, installing = false))
        assertEquals(UpdateRules.CheckGate.JOIN_RUNNING, UpdateRules.checkGate(checking = true, installing = false))
        assertEquals(UpdateRules.CheckGate.BUSY_INSTALLING, UpdateRules.checkGate(checking = false, installing = true))
        assertEquals(UpdateRules.CheckGate.BUSY_INSTALLING, UpdateRules.checkGate(checking = true, installing = true))
    }

    // B12: the install prompt is launched directly when the screen is up, else via a notification, else fails.
    @Test fun installPromptRoute() {
        assertEquals(UpdateRules.ConfirmRoute.LAUNCH, UpdateRules.confirmRoute(screenVisible = true, canNotify = false))
        assertEquals(UpdateRules.ConfirmRoute.LAUNCH, UpdateRules.confirmRoute(screenVisible = true, canNotify = true))
        assertEquals(UpdateRules.ConfirmRoute.NOTIFY, UpdateRules.confirmRoute(screenVisible = false, canNotify = true))
        assertEquals(UpdateRules.ConfirmRoute.FAIL, UpdateRules.confirmRoute(screenVisible = false, canNotify = false))
    }

    // B10: a KeyMismatch failure (not actionable, retryable = false) is not "up to date" and not advertised.
    @Test fun keyMismatchKeepsTheErrorAndStopsBeingAdvertised() {
        val done = listOf(true, false, false)        // module updated, island failed (KeyMismatch), updater waiting
        val actionable = listOf(false, false, true)  // the failed island item can't be retried
        assertFalse(UpdateRules.allInstalled(done))
        assertEquals(listOf(2), UpdateRules.advertised(done, actionable))
        assertEquals(2, UpdateRules.remaining(done))
    }

    @Test fun upToDateOnlyWhenEveryItemInstalled() {
        assertTrue(UpdateRules.allInstalled(listOf(true, true)))
        assertFalse(UpdateRules.allInstalled(listOf(true, false)))
        assertFalse(UpdateRules.allInstalled(listOf(false)))
        assertEquals(0, UpdateRules.remaining(listOf(true, true)))
        assertEquals(1, UpdateRules.remaining(listOf(true, false)))
    }

    @Test fun retryableFailureIsStillAdvertised() {
        val done = listOf(false, false, true)
        val actionable = listOf(true, true, false)   // waiting + failed-but-retryable, DONE
        assertEquals(listOf(0, 1), UpdateRules.advertised(done, actionable))
    }

    // B17: the release is remembered only when the island card or the notification really went out.
    @Test fun announcementIsRememberedOnlyAfterADelivery() {
        assertTrue(UpdateRules.announceDelivered(card = true, notification = false))
        assertTrue(UpdateRules.announceDelivered(card = false, notification = true))
        assertTrue(UpdateRules.announceDelivered(card = true, notification = true))
        assertFalse(UpdateRules.announceDelivered(card = false, notification = false))
    }
}
