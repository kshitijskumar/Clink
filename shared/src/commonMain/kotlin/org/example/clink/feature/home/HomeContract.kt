package org.example.clink.feature.home

import org.example.clink.data.links.GroupColour

enum class HomeLibrary { Loading, Empty, Links }

data class HomeState(
    val query: String = "",
    val library: HomeLibrary,
    val placeholder: String,
    val inboxCount: Int?,
    val groups: List<GroupCard>,
    val results: List<ResultRow>?,
    val undoMessage: String? = null,
    val privateGroups: List<GroupCard> = emptyList(),
    val unlocked: Boolean = false,
    /** Locked, with a private group to show. */
    val canUnlock: Boolean = false,
    val setUpLock: Boolean = false,
) {
    companion object {
        val DEFAULT = HomeState(
            library = HomeLibrary.Loading, placeholder = "Search saved links", inboxCount = null,
            groups = emptyList(), results = null,
        )
    }
}

data class GroupCard(
    val id: String,
    val name: String,
    val letter: Char,
    val colour: GroupColour,
    val count: Int,
    val addedText: String,
    val sources: List<String>,
)

data class ResultRow(
    val url: String,
    val title: String,
    val domain: String,
    val letter: Char,
    val groupLabel: String,
    val isPrivate: Boolean,
)

sealed interface HomeIntent {
    data class QueryChanged(val text: String) : HomeIntent
    data object QueryCleared : HomeIntent
    data class ResultTapped(val url: String) : HomeIntent
    data object InboxTapped : HomeIntent
    data object NewGroupTapped : HomeIntent
    data object Resumed : HomeIntent
    data object Paused : HomeIntent
    data object UndoTapped : HomeIntent
    data object UndoDismissed : HomeIntent
    data object UnlockRequested : HomeIntent
    data object LockNowTapped : HomeIntent
    data class SetUpLockClosed(val openSettings: Boolean) : HomeIntent
}

sealed interface HomeEffect {
    data class ShowMessage(val text: String) : HomeEffect
    data object OpenInbox : HomeEffect
    data object OpenNewGroup : HomeEffect
}
