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
    /** Locked, with a private group to show. */
    val showLockedChip: Boolean = false,
    /** The phone is being asked to confirm its owner. */
    val checking: Boolean = false,
    /** The phone's settings were opened and the sheet has not come back yet. */
    val awaitingSettings: Boolean = false,
) {
    /** True while the sheet covering itself with another screen is not the user leaving it. */
    val staysWhenHidden: Boolean get() = checking || awaitingSettings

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
    data object UnlockTapped : ShareSheetIntent
    data object ScreenLockSettingsTapped : ShareSheetIntent
    data object ScreenTurnedOff : ShareSheetIntent
    data object Resumed : ShareSheetIntent

    /** Another share arrived while this sheet was still open. */
    data class Reshared(val content: SharedContent) : ShareSheetIntent
}

sealed interface ShareSheetEffect {
    data class Saved(val destinationName: String) : ShareSheetEffect {
        val message: String get() = "Saved to $destinationName"
    }

    data object Close : ShareSheetEffect
    data object OpenSetUpLock : ShareSheetEffect
}
