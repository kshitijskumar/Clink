package org.example.clink.feature.move

import androidx.compose.ui.graphics.Color

data class PickerRow(
    val groupId: String?,
    val name: String,
    val letter: Char,
    val tint: Color,
    val subtitle: String,
    val selected: Boolean,
)

data class GroupPickerState(
    val loaded: Boolean = false,
    val title: String = "",
    val currentName: String = "",
    val rows: List<PickerRow> = emptyList(),
    val cta: String = "",
)

sealed interface GroupPickerIntent {
    data class Pick(val groupId: String?) : GroupPickerIntent
    data object Confirm : GroupPickerIntent
    data object Dismiss : GroupPickerIntent
}

sealed interface GroupPickerEffect {
    data object Hide : GroupPickerEffect
    data class ShowMessage(val text: String) : GroupPickerEffect
    data object Close : GroupPickerEffect
}
