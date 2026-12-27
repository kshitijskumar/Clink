package org.example.clink.feature.move

import org.example.clink.data.links.GroupColour

data class PickerRow(
    val groupId: String?,
    val name: String,
    val letter: Char,
    val colour: GroupColour?,
    val subtitle: String,
    val selected: Boolean,
    val isPrivate: Boolean = false,
)

data class GroupPickerState(
    val loaded: Boolean = false,
    val title: String = "",
    /** The groups that can be picked: public ones first, then private ones. */
    val rows: List<PickerRow> = emptyList(),
    /** Stands in for the private groups while they are hidden. */
    val showLockedRow: Boolean = false,
    /** Null until loaded. */
    val inbox: PickerRow? = null,
    val cta: String = "",
)

sealed interface GroupPickerIntent {
    data class Pick(val groupId: String?) : GroupPickerIntent
    data object Confirm : GroupPickerIntent
    data object UnlockTapped : GroupPickerIntent
    data object ScreenLockSettingsTapped : GroupPickerIntent
    data object Dismiss : GroupPickerIntent
}

sealed interface GroupPickerEffect {
    data object Hide : GroupPickerEffect
    data class ShowMessage(val text: String) : GroupPickerEffect
    data object Close : GroupPickerEffect
    data object OpenSetUpLock : GroupPickerEffect
}
