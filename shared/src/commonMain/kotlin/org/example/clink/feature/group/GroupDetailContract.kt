package org.example.clink.feature.group

import androidx.compose.ui.graphics.Color

enum class LinkFilter { All, Unread }

enum class GroupEmptyState { None, NoLinks, AllCaughtUp }

data class GroupHeader(
    val id: String,
    val name: String,
    val letter: Char,
    val tint: Color,
    val linkCount: Int,
    val unreadCount: Int,
    val summary: String,
)

data class LinkRow(
    val url: String,
    val title: String,
    val meta: String,
    val letter: Char,
    val note: String?,
    val unread: Boolean,
)

data class GroupDetailState(
    val header: GroupHeader,
    val filter: LinkFilter = LinkFilter.All,
    val rows: List<LinkRow> = emptyList(),
    val empty: GroupEmptyState = GroupEmptyState.None,
)

sealed interface GroupDetailIntent {
    data class FilterPicked(val filter: LinkFilter) : GroupDetailIntent
    data class LinkTapped(val url: String) : GroupDetailIntent
    data class LinkOptionsRequested(val url: String) : GroupDetailIntent
    data object Resumed : GroupDetailIntent
    data object Paused : GroupDetailIntent
}

sealed interface GroupDetailEffect {
    data class ShowMessage(val text: String) : GroupDetailEffect
    data class OpenLinkDetails(val url: String) : GroupDetailEffect
}
