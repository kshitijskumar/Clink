package org.example.clink.feature.link

data class LinkDetailState(
    val loaded: Boolean = false,
    val letter: Char = ' ',
    val title: String = "",
    val url: String,
    val groupName: String = "",
    val isPrivate: Boolean = false,
    val sourceApp: String? = null,
    val savedText: String = "",
    val read: Boolean = false,
    val note: String = "",
)

sealed interface LinkDetailIntent {
    data object OpenTapped : LinkDetailIntent
    data object CopyTapped : LinkDetailIntent
    data object ShareTapped : LinkDetailIntent
    data object GroupTapped : LinkDetailIntent
    data object DeleteTapped : LinkDetailIntent
    data object BackTapped : LinkDetailIntent
    data class NoteChanged(val text: String) : LinkDetailIntent
    data object Resumed : LinkDetailIntent
    data object ScreenLeft : LinkDetailIntent
}

sealed interface LinkDetailEffect {
    data class ShowMessage(val text: String) : LinkDetailEffect
    data object Close : LinkDetailEffect
    data object OpenGroupPicker : LinkDetailEffect
}
