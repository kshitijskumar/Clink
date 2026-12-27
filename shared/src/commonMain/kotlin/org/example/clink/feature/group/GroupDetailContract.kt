package org.example.clink.feature.group

import org.example.clink.core.ui.LinkRow
import org.example.clink.data.links.GroupColour

enum class LinkFilter { All, Unread }

enum class GroupEmptyState { None, NoLinks, AllCaughtUp }

data class GroupHeader(
    val id: String,
    val name: String,
    val countText: String,
    val letter: Char,
    val colour: GroupColour,
    val linkCount: Int,
    val unreadCount: Int,
    val summary: String,
    val isPrivate: Boolean,
)

data class GroupDetailState(
    val header: GroupHeader? = null,
    val filter: LinkFilter = LinkFilter.All,
    val rows: List<LinkRow> = emptyList(),
    val empty: GroupEmptyState = GroupEmptyState.None,
)

sealed interface GroupDetailIntent {
    data class FilterPicked(val filter: LinkFilter) : GroupDetailIntent
    data class LinkTapped(val url: String) : GroupDetailIntent
    data class LinkOptionsRequested(val url: String) : GroupDetailIntent
    data object MoreTapped : GroupDetailIntent
    data object RenameTapped : GroupDetailIntent
    data object DeleteTapped : GroupDetailIntent
    data class PrivateSwitched(val on: Boolean) : GroupDetailIntent
    data object ScreenLockSettingsTapped : GroupDetailIntent
    data object Resumed : GroupDetailIntent
    data object Paused : GroupDetailIntent
}

sealed interface GroupDetailEffect {
    data class ShowMessage(val text: String) : GroupDetailEffect
    data class OpenLinkOptions(val url: String) : GroupDetailEffect
    data object OpenGroupOptions : GroupDetailEffect
    data class OpenEditGroup(val groupId: String) : GroupDetailEffect
    data object OpenDeleteGroup : GroupDetailEffect
    data object Close : GroupDetailEffect
    data object OpenSetUpLock : GroupDetailEffect
    data class ShowLongMessage(val text: String) : GroupDetailEffect
    data object GoHome : GroupDetailEffect
}
