package org.example.clink.feature.groupsheet

import org.example.clink.data.links.GroupColour
import org.example.clink.data.links.LinkGroup

/**
 * The editable fields of a group while its sheet is open, with the checks on them.
 * For a new editable property, this is the only place the sheet's validation and change checks need to change.
 */
data class GroupDraft(val name: String, val colour: GroupColour) {
    val trimmedName: String get() = name.trim()
    val isBlank: Boolean get() = trimmedName.isEmpty()

    fun clashIn(groups: List<LinkGroup>, exceptId: String?): LinkGroup? =
        groups.firstOrNull { it.id != exceptId && it.name.equals(trimmedName, ignoreCase = true) }

    fun normalised(): GroupDraft = copy(name = trimmedName)

    companion object {
        fun of(group: LinkGroup) = GroupDraft(group.name, group.colour)
    }
}
