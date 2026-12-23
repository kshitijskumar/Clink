package org.example.clink.feature.move

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import org.example.clink.core.mvi.MviViewModel
import org.example.clink.core.ui.INBOX_NAME
import org.example.clink.core.ui.groupMark
import org.example.clink.core.ui.movedMessage
import org.example.clink.data.links.LinkGroup
import org.example.clink.data.links.ObserveVisibleLibrary
import org.example.clink.data.links.SavedLink
import org.example.clink.data.links.SavedLinkStore
import org.example.clink.data.links.byId

class GroupPickerViewModel(
    private val url: String,
    private val store: SavedLinkStore,
    private val observeVisibleLibrary: ObserveVisibleLibrary,
) : MviViewModel<GroupPickerState, GroupPickerIntent, GroupPickerEffect>(GroupPickerState()) {
    private var closing = false
    private var all: List<SavedLink> = emptyList()
    private var groups: List<LinkGroup> = emptyList()
    private var current: String? = null
    private var selected: String? = null

    init {
        viewModelScope.launch {
            observeVisibleLibrary().collect { library ->
                val link = library.links.firstOrNull { it.url == url }
                if (link == null) {
                    if (!closing) {
                        closing = true
                        sendEffect(GroupPickerEffect.Close)
                    }
                    return@collect
                }
                if (closing) return@collect
                val first = !state.value.loaded
                all = library.links
                groups = library.groups
                current = link.groupId?.takeIf { groups.byId(it) != null }
                if (first) selected = current
                // A picked group that is gone or hidden falls back to the current one; Inbox stays picked.
                selected?.let { if (groups.byId(it) == null) selected = current }
                publish(link.title)
            }
        }
    }

    override suspend fun handleIntent(intent: GroupPickerIntent) {
        when (intent) {
            is GroupPickerIntent.Pick -> if (!closing && state.value.loaded) {
                selected = intent.groupId
                publish(state.value.title)
            }
            GroupPickerIntent.Confirm -> {
                if (closing || !state.value.loaded) return
                closing = true
                sendEffect(GroupPickerEffect.Hide)
                if (selected != current) {
                    store.move(url, selected)
                    sendEffect(GroupPickerEffect.ShowMessage(movedMessage(nameOf(selected))))
                }
                sendEffect(GroupPickerEffect.Close)
            }
            GroupPickerIntent.Dismiss -> {
                if (closing) return
                closing = true
                sendEffect(GroupPickerEffect.Close)
            }
        }
    }

    private fun publish(title: String) {
        val rows = groups.map { g ->
            val n = all.count { it.groupId == g.id }
            val links = if (n == 1) "1 link" else "$n links"
            PickerRow(
                groupId = g.id,
                name = g.name,
                letter = groupMark(g.name),
                colour = g.colour,
                subtitle = if (g.id == current) "Current group · $links" else links,
                selected = g.id == selected,
            )
        } + PickerRow(null, INBOX_NAME, INBOX_NAME.first(), null, "No group", selected == null)
        setState {
            GroupPickerState(
                loaded = true,
                title = title,
                rows = rows,
                cta = if (selected == current) "Keep in ${nameOf(current)}" else "Move to ${nameOf(selected)}",
            )
        }
    }

    private fun nameOf(groupId: String?): String = groupId?.let { groups.byId(it) }?.name ?: INBOX_NAME
}
