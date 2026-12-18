package com.ajit.dynamicisland.module.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MeetingLinksTest {
    @Test fun findsCommonProviders() {
        assertEquals("https://meet.google.com/abc-defg-hij", MeetingLinks.find(null, "Join with Google Meet: https://meet.google.com/abc-defg-hij\nOr dial…"))
        assertEquals("https://us02web.zoom.us/j/8123456789?pwd=xyz", MeetingLinks.find("https://us02web.zoom.us/j/8123456789?pwd=xyz.", null))
        assertEquals("Zoom", MeetingLinks.provider("https://us02web.zoom.us/j/1"))
        assertEquals("Microsoft Teams", MeetingLinks.provider(MeetingLinks.find("<https://teams.microsoft.com/l/meetup-join/19%3ameeting_x/0?context=1>")!!))
    }

    @Test fun acceptsProviderOwnDomainsAndSubdomains() {
        assertEquals("https://zoom.us/j/8123456789", MeetingLinks.find("Join https://zoom.us/j/8123456789"))
        assertEquals("Zoom", MeetingLinks.provider("https://zoom.us/j/1"))
        assertEquals("https://company.webex.com/meet/alice", MeetingLinks.find("https://company.webex.com/meet/alice"))
        assertEquals("https://webex.com/meet/alice", MeetingLinks.find("https://webex.com/meet/alice"))
        assertEquals("Webex", MeetingLinks.provider("https://company.webex.com/meet/alice"))
        assertEquals("Microsoft Teams", MeetingLinks.provider("https://teams.live.com/meet/123456789"))
        assertEquals("https://teams.live.com/meet/123456789", MeetingLinks.find("https://teams.live.com/meet/123456789"))
        assertEquals("Google Meet", MeetingLinks.provider("https://meet.google.com/abc-defg-hij"))
    }

    @Test fun ignoresOtherLinks() {
        assertNull(MeetingLinks.find("Agenda: https://docs.google.com/document/d/123", "Room 4B"))
        assertNull(MeetingLinks.find(null, null))
    }

    @Test fun lookAlikeHostsAreNotJoinLinks() {
        // Phishing look-alikes: the old substring match offered a Join button for these.
        assertNull(MeetingLinks.find("Join https://evilzoom.us/j/8123456789"))
        assertNull(MeetingLinks.find("Join https://evil-webex.com/meet/alice"))
        assertNull(MeetingLinks.find("Join https://notwebex.com/meet/alice"))
        assertNull(MeetingLinks.find("Join https://zoom.us.evil.com/j/8123456789"))
        assertNull(MeetingLinks.find("Join https://webex.com.evil.com/meet/alice"))
        assertNull(MeetingLinks.find("Join https://meet.google.com.evil.com/abc-defg-hij"))
        assertNull(MeetingLinks.find("Join https://teams.evil.com/l/meetup-join/19%3ameeting_x/0"))
        assertNull(MeetingLinks.find("Join https://teams.microsoft.com.evil.com/l/meetup-join/19%3ameeting_x/0"))
        assertEquals("Online meeting", MeetingLinks.provider("https://evilzoom.us/j/8123456789"))
        assertEquals("Online meeting", MeetingLinks.provider("https://evil-webex.com/meet/alice"))
        assertEquals("Online meeting", MeetingLinks.provider("https://teams.evil.com/meet/1"))
    }

    @Test fun aRealLinkAfterALookAlikeIsStillFound() {
        assertEquals("https://zoom.us/j/2222222222", MeetingLinks.find("Fake https://evilzoom.us/j/1111111111 or real https://zoom.us/j/2222222222"))
        assertEquals("https://meet.google.com/abc-defg-hij", MeetingLinks.find("https://evil-webex.com/meet/x and https://meet.google.com/abc-defg-hij"))
    }

    @Test fun hostMustMatchTheProviderPath() {
        assertNull(MeetingLinks.find("https://zoom.us/not-a-meeting"))                  // Zoom needs /j/, /my/ or /w/
        assertNull(MeetingLinks.find("https://teams.microsoft.com/meet/1"))             // teams.microsoft.com needs /l/meetup-join/
        assertNull(MeetingLinks.find("https://teams.live.com/l/meetup-join/1"))         // teams.live.com needs /meet/
        assertNull(MeetingLinks.find("https://meet.google.com/not-a-code"))
        assertNull(MeetingLinks.find("https://webex.com/"))
    }
}
