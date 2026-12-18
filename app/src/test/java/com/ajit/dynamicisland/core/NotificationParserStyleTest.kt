package com.ajit.dynamicisland.core

import org.junit.Assert.assertEquals
import org.junit.Test

/** B22: action colours follow whole labels, so "Send" is not styled as "End". */
class NotificationParserStyleTest {
    @Test fun sendIsNotEnd() {
        assertEquals(ActionStyle.NORMAL, ActionStyles.of("Send"))
        assertEquals(ActionStyle.NORMAL, ActionStyles.of("Send message"))
        assertEquals(ActionStyle.NORMAL, ActionStyles.of("Reply"))
        assertEquals(ActionStyle.NORMAL, ActionStyles.of("Open"))
    }

    @Test fun wordsThatOnlyContainAnActionWordStayNormal() {
        assertEquals(ActionStyle.NORMAL, ActionStyles.of("Append"))
        assertEquals(ActionStyle.NORMAL, ActionStyles.of("Friend request"))
        assertEquals(ActionStyle.NORMAL, ActionStyles.of("Weekend plans"))
        assertEquals(ActionStyle.NORMAL, ActionStyles.of("Unacceptable"))
        assertEquals(ActionStyle.NORMAL, ActionStyles.of("Dismissed"))
    }

    @Test fun callActionsStillGetTheirColours() {
        assertEquals(ActionStyle.POSITIVE, ActionStyles.of("Answer"))
        assertEquals(ActionStyle.POSITIVE, ActionStyles.of("Answer call"))
        assertEquals(ActionStyle.POSITIVE, ActionStyles.of("Accept"))
        assertEquals(ActionStyle.POSITIVE, ActionStyles.of("Accept and open"))
        assertEquals(ActionStyle.POSITIVE, ActionStyles.of("Pick up"))
        assertEquals(ActionStyle.POSITIVE, ActionStyles.of("Pickup"))
        assertEquals(ActionStyle.POSITIVE, ActionStyles.of("Pick-up"))

        assertEquals(ActionStyle.NEGATIVE, ActionStyles.of("Decline"))
        assertEquals(ActionStyle.NEGATIVE, ActionStyles.of("Decline call"))
        assertEquals(ActionStyle.NEGATIVE, ActionStyles.of("Reject"))
        assertEquals(ActionStyle.NEGATIVE, ActionStyles.of("Hang up"))
        assertEquals(ActionStyle.NEGATIVE, ActionStyles.of("Hangup"))
        assertEquals(ActionStyle.NEGATIVE, ActionStyles.of("End"))
        assertEquals(ActionStyle.NEGATIVE, ActionStyles.of("End call"))
        assertEquals(ActionStyle.NEGATIVE, ActionStyles.of("END CALL"))
        assertEquals(ActionStyle.NEGATIVE, ActionStyles.of("Dismiss"))
        assertEquals(ActionStyle.NEGATIVE, ActionStyles.of("Dismiss all"))
    }

    @Test fun sendInsideADeclineActionDoesNotHideTheDecline() {
        assertEquals(ActionStyle.NEGATIVE, ActionStyles.of("Decline and send message"))
    }
}
