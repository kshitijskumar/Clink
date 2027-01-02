package org.example.clink.feature.deletegroup

import org.example.clink.data.links.LinksOnDelete

data class DeleteGroupState(
    val loaded: Boolean = false,
    val title: String = "",
    /** null = the group is empty, so there is nothing to ask. */
    val question: String? = null,
    val deleteLinksHint: String? = null,
    val moveLinksHint: String = "",
    val choice: LinksOnDelete = LinksOnDelete.MoveToInbox,
    val confirmLabel: String = "Delete",
    /** The delete is running: the buttons are disabled. */
    val busy: Boolean = false,
)

sealed interface DeleteGroupIntent {
    data class ChoicePicked(val choice: LinksOnDelete) : DeleteGroupIntent
    data object Confirm : DeleteGroupIntent
    data object Dismiss : DeleteGroupIntent
}

sealed interface DeleteGroupEffect {
    data object Close : DeleteGroupEffect
    data object Deleted : DeleteGroupEffect
}
