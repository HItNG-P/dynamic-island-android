package com.ajit.dynamicisland.module.calendar

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract

data class Meeting(
    val eventId: Long,
    val title: String,
    val begin: Long,
    val end: Long,
    val location: String?,
    val joinUrl: String?,
    val calendar: String?,
) {
    val provider: String? get() = joinUrl?.let { MeetingLinks.provider(it) }
    val eventUri: String get() = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId).toString()
}

/** Pure helpers (unit-tested). */
object MeetingLinks {
    private val CANDIDATE = Regex("https://[^\\s<>\"']+", RegexOption.IGNORE_CASE)
    private val MEET_PATH = Regex("^/[a-z]{3,4}-[a-z]{4}-[a-z]{3,4}/?$", RegexOption.IGNORE_CASE)
    private val ZOOM_PATH = Regex("^/(?:j|my|w)/[^\\s<>\"]+$", RegexOption.IGNORE_CASE)
    private val TEAMS_MEETUP_PATH = Regex("^/l/meetup-join/[^\\s<>\"]+$", RegexOption.IGNORE_CASE)
    private val TEAMS_LIVE_PATH = Regex("^/meet/[^\\s<>\"]+$", RegexOption.IGNORE_CASE)

    /**
     * First real join link in [texts]. The host is parsed and must be the provider's own domain (or a
     * subdomain of it), so look-alikes such as evilzoom.us or evil-webex.com are never offered as Join.
     */
    fun find(vararg texts: String?): String? = texts.firstNotNullOfOrNull { t ->
        t?.let { text ->
            CANDIDATE.findAll(text).firstNotNullOfOrNull { m ->
                m.value.trimEnd('.', ',', ')', ']', '>').takeIf { isJoinUrl(it) }
            }
        }
    }

    fun provider(url: String): String = host(url)?.let { providerForHost(it) } ?: "Online meeting"

    private fun host(url: String): String? = runCatching { java.net.URI(url).host }.getOrNull()?.lowercase()

    private fun providerForHost(host: String): String? = when {
        host == "meet.google.com" -> "Google Meet"
        host == "zoom.us" || host.endsWith(".zoom.us") -> "Zoom"
        host == "teams.microsoft.com" || host == "teams.live.com" -> "Microsoft Teams"
        host == "webex.com" || host.endsWith(".webex.com") -> "Webex"
        else -> null
    }

    private fun isJoinUrl(url: String): Boolean {
        val uri = runCatching { java.net.URI(url) }.getOrNull() ?: return false
        val host = uri.host?.lowercase() ?: return false
        val path = uri.rawPath ?: return false
        return when (providerForHost(host)) {
            "Google Meet" -> MEET_PATH.matches(path)
            "Zoom" -> ZOOM_PATH.matches(path)
            "Microsoft Teams" -> (if (host == "teams.live.com") TEAMS_LIVE_PATH else TEAMS_MEETUP_PATH).matches(path)
            "Webex" -> path.length > 1
            else -> false
        }
    }
}

object Calendars {
    fun hasPermission(ctx: Context) = ctx.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    /** Meetings overlapping [from, from + windowMs], earliest first. Skips all-day and declined events. */
    fun upcoming(ctx: Context, from: Long = System.currentTimeMillis(), windowMs: Long = 24 * 3600_000L): List<Meeting> {
        if (!hasPermission(ctx)) return emptyList()
        val proj = arrayOf(
            CalendarContract.Instances.EVENT_ID, CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END, CalendarContract.Instances.ALL_DAY, CalendarContract.Instances.EVENT_LOCATION,
            CalendarContract.Instances.DESCRIPTION, CalendarContract.Instances.SELF_ATTENDEE_STATUS,
            CalendarContract.Instances.CALENDAR_DISPLAY_NAME,
        )
        val out = ArrayList<Meeting>()
        try {
            CalendarContract.Instances.query(ctx.contentResolver, proj, from - 6 * 3600_000L, from + windowMs)?.use { c ->
                while (c.moveToNext()) {
                    if (c.getInt(4) == 1) continue
                    if (c.getInt(7) == CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED) continue
                    val end = c.getLong(3)
                    if (end <= from) continue
                    val loc = c.getString(5); val desc = c.getString(6)
                    out += Meeting(c.getLong(0), c.getString(1)?.ifBlank { null } ?: "(No title)", c.getLong(2), end, loc, MeetingLinks.find(loc, desc), c.getString(8))
                }
            }
        } catch (_: SecurityException) {
        }
        return out.sortedBy { it.begin }
    }
}
