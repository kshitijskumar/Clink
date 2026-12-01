package org.example.clink.core.ui

import androidx.compose.ui.graphics.Color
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

private val SavedDateFormat = LocalDate.Format {
    day(Padding.NONE)
    char(' ')
    monthName(MonthNames.ENGLISH_ABBREVIATED)
    char(' ')
    year()
}

internal fun savedDate(at: Instant, zone: TimeZone): String =
    SavedDateFormat.format(at.toLocalDateTime(zone).date)

private val GroupTints = mapOf(
    "recipes" to Color(0xFFF6E3CF),
    "dev-reads" to Color(0xFFDDE3FA),
    "games" to Color(0xFFD5EEE7),
)

internal fun groupTint(groupId: String): Color = GroupTints[groupId] ?: TileBg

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
