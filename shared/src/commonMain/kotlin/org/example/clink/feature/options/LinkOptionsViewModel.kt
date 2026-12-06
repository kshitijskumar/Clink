package org.example.clink.feature.options

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import org.example.clink.core.mvi.MviViewModel
import org.example.clink.core.ui.INBOX_NAME
import org.example.clink.core.ui.LINK_COPIED_MESSAGE
import org.example.clink.core.ui.LINK_DELETED_MESSAGE
import org.example.clink.core.ui.OPEN_FAILED_MESSAGE
import org.example.clink.core.ui.letterOf
import org.example.clink.core.url.LinkActions
import org.example.clink.data.links.ObserveGroups
import org.example.clink.data.links.SavedLinkStore
import org.example.clink.data.links.byId

class LinkOptionsViewModel(
    private val url: String,
    private val store: SavedLinkStore,
    private val observeGroups: ObserveGroups,
    private val actions: LinkActions,
) : MviViewModel<LinkOptionsState, LinkOptionsIntent, LinkOptionsEffect>(LinkOptionsState()) {
    private var closing = false

    init {
        viewModelScope.launch {
            combine(store.watchAll(), observeGroups()) { l, g -> l to g }.collect { (all, groups) ->
                val link = all.firstOrNull { it.url == url }
                if (link == null) {
                    if (!closing) {
                        closing = true
                        sendEffect(LinkOptionsEffect.Close)
                    }
                    return@collect
                }
                if (closing) return@collect
                setState {
                    copy(
                        loaded = true,
                        groupName = link.groupId?.let { groups.byId(it) }?.name ?: INBOX_NAME,
                        letter = letterOf(link.domain),
                        title = link.title,
                        domain = link.domain,
                        read = link.isRead,
                    )
                }
            }
        }
    }

    override suspend fun handleIntent(intent: LinkOptionsIntent) {
        if (closing || (!state.value.loaded && intent != LinkOptionsIntent.Dismiss)) return
        closing = true
        when (intent) {
            LinkOptionsIntent.Move -> {
                sendEffect(LinkOptionsEffect.Hide)
                sendEffect(LinkOptionsEffect.OpenMovePicker)
                return
            }
            LinkOptionsIntent.EditNote -> {
                sendEffect(LinkOptionsEffect.Hide)
                sendEffect(LinkOptionsEffect.OpenEditNote)
                return
            }
            LinkOptionsIntent.Dismiss -> Unit
            else -> sendEffect(LinkOptionsEffect.Hide)
        }
        when (intent) {
            LinkOptionsIntent.Open ->
                if (actions.open(url)) store.setRead(url, true) else sendEffect(LinkOptionsEffect.ShowMessage(OPEN_FAILED_MESSAGE))
            LinkOptionsIntent.Copy -> {
                actions.copy(url)
                sendEffect(LinkOptionsEffect.ShowMessage(LINK_COPIED_MESSAGE))
            }
            LinkOptionsIntent.Share -> actions.share(url, state.value.title)
            LinkOptionsIntent.ToggleRead -> store.setRead(url, !state.value.read)
            LinkOptionsIntent.Delete -> {
                store.delete(url)
                sendEffect(LinkOptionsEffect.ShowMessage(LINK_DELETED_MESSAGE))
            }
            else -> Unit
        }
        sendEffect(LinkOptionsEffect.Close)
    }
}
