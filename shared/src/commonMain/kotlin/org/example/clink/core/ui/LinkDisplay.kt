package org.example.clink.core.ui

import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.format.MonthNames
import kotlinx.datetime.format.Padding
import kotlinx.datetime.format.char
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

internal const val OPEN_FAILED_MESSAGE = "Couldn't open this link"
internal const val LINK_COPIED_MESSAGE = "Link copied"
internal const val LINK_DELETED_MESSAGE = "Link deleted"
internal const val INBOX_NAME = "Inbox"

internal fun movedMessage(name: String) = "Moved to $name"

internal fun privateMessage(name: String) = "$name is private. Pull down on Home to open it."

internal fun linksText(count: Int) = if (count == 1) "1 link" else "$count links"

private val SavedDateFormat = LocalDate.Format {
    day(Padding.NONE)
    char(' ')
    monthName(MonthNames.ENGLISH_ABBREVIATED)
    char(' ')
    year()
}

internal fun savedDate(at: Instant, zone: TimeZone): String =
    SavedDateFormat.format(at.toLocalDateTime(zone).date)

internal fun groupMark(name: String): Char = name.firstOrNull { it.isLetter() }?.uppercaseChar() ?: '#'

internal fun letterOf(domain: String): Char = domain.firstOrNull()?.uppercaseChar() ?: '?'

internal fun relativeTime(then: Instant, now: Instant): String {
    val d = now - then
    val days = d.inWholeDays
    return when {
        d < 1.minutes -> "just now"
        d < 1.hours -> "${d.inWholeMinutes}m ago"
        d < 24.hours -> "${d.inWholeHours}h ago"
        d < 48.hours -> "yesterday"
        days < 7 -> "${days}d ago"
        days < 35 -> "${days / 7}w ago"
        else -> "${maxOf(1L, days / 30)}mo ago"
    }
}
