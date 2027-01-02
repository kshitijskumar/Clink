package org.example.clink.feature.groupsheet

import org.example.clink.data.links.GroupColour

sealed interface GroupSheetMode {
    data object Create : GroupSheetMode
    data class Edit(val groupId: String) : GroupSheetMode
}

data class GroupSheetState(
    val loaded: Boolean = false,
    val title: String,
    val cta: String,
    val draft: GroupDraft,
    val mark: Char = '#',
    val error: String? = null,
    val canSubmit: Boolean = false,
    /** Only a new group can be made private from this sheet. */
    val showPrivateSwitch: Boolean = false,
)

sealed interface GroupSheetIntent {
    data class NameChanged(val text: String) : GroupSheetIntent
    data class ColourPicked(val colour: GroupColour) : GroupSheetIntent
    data class PrivateSwitched(val on: Boolean) : GroupSheetIntent
    data object ScreenLockSettingsTapped : GroupSheetIntent
    data object Submit : GroupSheetIntent
    data object Dismiss : GroupSheetIntent
}

sealed interface GroupSheetEffect {
    data object Close : GroupSheetEffect
    data class OpenGroup(val groupId: String) : GroupSheetEffect
    data object OpenSetUpLock : GroupSheetEffect
    data class ShowLongMessage(val text: String) : GroupSheetEffect
}
