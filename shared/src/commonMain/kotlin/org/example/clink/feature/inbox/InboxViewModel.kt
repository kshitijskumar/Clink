package org.example.clink.feature.inbox

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import org.example.clink.core.mvi.MviViewModel
import org.example.clink.core.ui.OPEN_FAILED_MESSAGE
import org.example.clink.core.ui.linkRow
import org.example.clink.core.ui.movedMessage
import org.example.clink.core.ui.tint
import org.example.clink.core.url.LinkActions
import org.example.clink.data.links.LinkGroup
import org.example.clink.data.links.ObserveGroups
import org.example.clink.data.links.SavedLink
import org.example.clink.data.links.SavedLinkStore
import org.example.clink.data.links.byId
import kotlin.time.Clock

class InboxViewModel(
    private val store: SavedLinkStore,
    private val observeGroups: ObserveGroups,
    private val clock: Clock,
    private val actions: LinkActions,
) : MviViewModel<InboxState, InboxIntent, InboxEffect>(InboxState()) {
    private var links: List<SavedLink>? = null
    private var groups: List<LinkGroup>? = null
    private var resumed = false
    private val filing = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            combine(store.watchAll(), observeGroups()) { l, g -> l to g }.collect { (latestLinks, latestGroups) ->
                links = latestLinks
                groups = latestGroups
                refresh()
            }
        }
    }

    override suspend fun handleIntent(intent: InboxIntent) {
        when (intent) {
            InboxIntent.Resumed -> {
                resumed = true
                refresh()
            }
            InboxIntent.Paused -> resumed = false
            is InboxIntent.LinkTapped -> if (resumed) {
                if (actions.open(intent.url)) store.setRead(intent.url, true) else sendEffect(InboxEffect.ShowMessage(OPEN_FAILED_MESSAGE))
            }
            is InboxIntent.LinkOptionsRequested -> if (resumed) sendEffect(InboxEffect.OpenLinkOptions(intent.url))
            is InboxIntent.ChooseGroupRequested -> if (resumed) sendEffect(InboxEffect.OpenGroupPicker(intent.url))
            InboxIntent.BackTapped -> if (resumed) sendEffect(InboxEffect.Close)
            is InboxIntent.SuggestionAccepted -> if (resumed) accept(intent.url)
        }
    }

    private suspend fun accept(url: String) {
        if (url in filing) return
        val suggestion = state.value.rows.firstOrNull { it.link.url == url }?.suggestion ?: return
        filing += url
        store.move(url, suggestion.groupId)
        sendEffect(InboxEffect.ShowMessage(movedMessage(suggestion.name)))
    }

    private fun refresh() {
        val all = links ?: return
        val groups = groups ?: return
        val now = clock.now()
        val (grouped, unsorted) = all.partition { l -> l.groupId?.let(groups::byId) != null }
        val inbox = unsorted.sortedByDescending { it.savedAt }
        filing.retainAll(inbox.map { it.url }.toSet())
        setState {
            InboxState(
                countText = if (inbox.size == 1) "1 link without a group" else "${inbox.size} links without a group",
                rows = inbox.map { InboxRow(linkRow(it, now), suggestionFor(it.domain, grouped, groups)) },
                empty = inbox.isEmpty(),
            )
        }
    }

    private fun suggestionFor(domain: String, grouped: List<SavedLink>, groups: List<LinkGroup>): InboxSuggestion? {
        val byGroup = grouped.filter { it.domain == domain }.groupBy { it.groupId!! }
        val best = groups.filter { it.id in byGroup }
            .maxWithOrNull(compareBy({ byGroup.getValue(it.id).size }, { byGroup.getValue(it.id).maxOf { l -> l.savedAt } }))
            ?: return null
        return InboxSuggestion(best.id, best.name, best.colour.tint)
    }
}
