package org.example.clink.feature.inbox

import org.example.clink.core.ui.LinkRow
import org.example.clink.data.links.GroupColour

data class InboxSuggestion(val groupId: String, val name: String, val colour: GroupColour, val isPrivate: Boolean = false)

data class InboxRow(val link: LinkRow, val suggestion: InboxSuggestion?)

data class InboxState(
    val countText: String = "",
    val rows: List<InboxRow> = emptyList(),
    val empty: Boolean = false,
)

sealed interface InboxIntent {
    data class LinkTapped(val url: String) : InboxIntent
    data class LinkOptionsRequested(val url: String) : InboxIntent
    data class SuggestionAccepted(val url: String) : InboxIntent
    data class ChooseGroupRequested(val url: String) : InboxIntent
    data object BackTapped : InboxIntent
    data object Resumed : InboxIntent
    data object Paused : InboxIntent
}

sealed interface InboxEffect {
    data class ShowMessage(val text: String) : InboxEffect
    data class OpenLinkOptions(val url: String) : InboxEffect
    data class OpenGroupPicker(val url: String) : InboxEffect
    data object Close : InboxEffect
}
