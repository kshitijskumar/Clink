package org.example.clink.feature.share

import org.example.clink.data.links.LinkGroup
import org.example.clink.data.links.byId

data class SharedContent(val text: String?, val subject: String?, val senderAppName: String?)

data class LinkPreview(val url: String, val title: String, val domain: String, val letter: Char)

data class ShareSheetState(
    val link: LinkPreview?,
    val senderAppName: String?,
    val groups: List<LinkGroup>,
    val selectedGroupId: String? = null,
    val note: String = "",
    val alreadySavedIn: String? = null,
    val isSaving: Boolean = false,
    val saveError: Boolean = false,
) {
    val selectedGroup: LinkGroup? get() = selectedGroupId?.let(groups::byId)
    val canSaveToInbox: Boolean get() = link != null && !isSaving
    val canSaveToGroup: Boolean get() = canSaveToInbox && selectedGroup != null
    val primaryButtonLabel: String
        get() = selectedGroup?.let { "Save to ${it.name}" } ?: "Save to group"
}

sealed interface ShareSheetIntent {
    data class SelectGroup(val groupId: String) : ShareSheetIntent
    data class NoteChanged(val note: String) : ShareSheetIntent
    data object SaveToInbox : ShareSheetIntent
    data object SaveToGroup : ShareSheetIntent
    data object Dismiss : ShareSheetIntent
}

sealed interface ShareSheetEffect {
    data class Saved(val destinationName: String) : ShareSheetEffect {
        val message: String get() = "Saved to $destinationName"
    }

    data object Close : ShareSheetEffect
}
