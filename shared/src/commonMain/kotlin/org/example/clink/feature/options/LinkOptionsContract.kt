package org.example.clink.feature.options

data class LinkOptionsState(
    val loaded: Boolean = false,
    val groupName: String = "",
    val isPrivate: Boolean = false,
    val letter: Char = ' ',
    val title: String = "",
    val domain: String = "",
    val read: Boolean = false,
)

sealed interface LinkOptionsIntent {
    data object Open : LinkOptionsIntent
    data object Move : LinkOptionsIntent
    data object EditNote : LinkOptionsIntent
    data object Copy : LinkOptionsIntent
    data object Share : LinkOptionsIntent
    data object ToggleRead : LinkOptionsIntent
    data object Delete : LinkOptionsIntent
    data object Dismiss : LinkOptionsIntent
}

sealed interface LinkOptionsEffect {
    data object Hide : LinkOptionsEffect
    data class ShowMessage(val text: String) : LinkOptionsEffect
    data object Close : LinkOptionsEffect
    data object OpenMovePicker : LinkOptionsEffect
    data object OpenEditNote : LinkOptionsEffect
}
