package org.example.clink.feature.inbox

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import org.example.clink.core.mvi.MviViewModel
import org.example.clink.core.ui.OPEN_FAILED_MESSAGE
import org.example.clink.core.ui.groupTint
import org.example.clink.core.ui.linkRow
import org.example.clink.core.ui.movedMessage
import org.example.clink.core.url.LinkActions
import org.example.clink.data.links.LinkGroup
import org.example.clink.data.links.SavedLink
import org.example.clink.data.links.SavedLinkStore
import org.example.clink.data.links.byId
import kotlin.time.Clock

class InboxViewModel(
    private val store: SavedLinkStore,
    private val groups: List<LinkGroup>,
    private val clock: Clock,
    private val actions: LinkActions,
) : MviViewModel<InboxState, InboxIntent, InboxEffect>(InboxState()) {
    private var links: List<SavedLink>? = null
    private var resumed = false
    private val filing = mutableSetOf<String>()

    init {
        viewModelScope.launch { store.watchAll().collect { links = it; refresh() } }
    }

    override suspend fun handleIntent(intent: InboxIntent) {
        when (intent) {
            InboxIntent.Resumed -> {
                resumed = true
                refresh()
            }
            InboxIntent.Paused -> resumed = false
            else -> if (resumed) handleResumed(intent)
        }
    }

    private suspend fun handleResumed(intent: InboxIntent) {
        when (intent) {
            is InboxIntent.LinkTapped ->
                if (actions.open(intent.url)) store.setRead(intent.url, true) else sendEffect(InboxEffect.ShowMessage(OPEN_FAILED_MESSAGE))
            is InboxIntent.LinkOptionsRequested -> sendEffect(InboxEffect.OpenLinkOptions(intent.url))
            is InboxIntent.ChooseGroupRequested -> sendEffect(InboxEffect.OpenGroupPicker(intent.url))
            InboxIntent.BackTapped -> sendEffect(InboxEffect.Close)
            is InboxIntent.SuggestionAccepted -> {
                if (intent.url in filing) return
                val s = state.value.rows.firstOrNull { it.link.url == intent.url }?.suggestion ?: return
                filing += intent.url
                store.move(intent.url, s.groupId)
                sendEffect(InboxEffect.ShowMessage(movedMessage(s.name)))
            }
            InboxIntent.Resumed, InboxIntent.Paused -> Unit
        }
    }

    private fun refresh() {
        val all = links ?: return
        val now = clock.now()
        val (grouped, unsorted) = all.partition { l -> l.groupId?.let(groups::byId) != null }
        val inbox = unsorted.sortedByDescending { it.savedAt }
        filing.retainAll(inbox.map { it.url }.toSet())
        setState {
            InboxState(
                countText = if (inbox.size == 1) "1 link without a group" else "${inbox.size} links without a group",
                rows = inbox.map { InboxRow(linkRow(it, now), suggestionFor(it.domain, grouped)) },
                empty = inbox.isEmpty(),
            )
        }
    }

    private fun suggestionFor(domain: String, grouped: List<SavedLink>): InboxSuggestion? {
        val byGroup = grouped.filter { it.domain == domain }.groupBy { it.groupId!! }
        val best = groups.filter { it.id in byGroup }
            .maxWithOrNull(compareBy({ byGroup.getValue(it.id).size }, { byGroup.getValue(it.id).maxOf { l -> l.savedAt } }))
            ?: return null
        return InboxSuggestion(best.id, best.name, groupTint(best.id))
    }
}
