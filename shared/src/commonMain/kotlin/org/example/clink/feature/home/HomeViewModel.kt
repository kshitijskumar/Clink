package org.example.clink.feature.home

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.launch
import org.example.clink.core.mvi.MviViewModel
import org.example.clink.core.url.LinkActions
import org.example.clink.core.ui.INBOX_NAME
import org.example.clink.core.ui.OPEN_FAILED_MESSAGE
import org.example.clink.core.ui.groupMark
import org.example.clink.core.ui.letterOf
import org.example.clink.core.ui.relativeTime
import org.example.clink.core.ui.tint
import org.example.clink.core.ui.linksText
import org.example.clink.data.links.DeletedGroup
import org.example.clink.data.links.GroupStore
import org.example.clink.data.links.LinkGroup
import org.example.clink.data.links.LinksOnDelete
import org.example.clink.data.links.ObserveGroups
import org.example.clink.data.links.SavedLink
import org.example.clink.data.links.SavedLinkStore
import kotlin.time.Clock
import kotlin.time.Instant

class HomeViewModel(
    private val store: SavedLinkStore,
    private val groupStore: GroupStore,
    private val deletedGroup: MutableStateFlow<DeletedGroup?>,
    private val observeGroups: ObserveGroups,
    private val clock: Clock,
    private val actions: LinkActions,
) : MviViewModel<HomeState, HomeIntent, HomeEffect>(
    HomeState.DEFAULT,
) {

    private var links: List<SavedLink>? = null
    private var groups: List<LinkGroup>? = null
    private var resumed = false
    private var pending: DeletedGroup? = null

    init {
        viewModelScope.launch {
            combine(store.watchAll(), observeGroups()) { l, g -> l to g }.collect { (latestLinks, latestGroups) ->
                links = latestLinks
                groups = latestGroups
                refresh()
            }
        }
    }

    override suspend fun handleIntent(intent: HomeIntent) {
        when (intent) {
            is HomeIntent.QueryChanged -> refresh(intent.text)
            HomeIntent.QueryCleared -> refresh("")
            is HomeIntent.ResultTapped -> if (resumed) {
                if (actions.open(intent.url)) store.setRead(intent.url, true) else sendEffect(HomeEffect.ShowMessage(OPEN_FAILED_MESSAGE))
            }
            HomeIntent.InboxTapped -> if (resumed) sendEffect(HomeEffect.OpenInbox)
            HomeIntent.NewGroupTapped -> if (resumed) sendEffect(HomeEffect.OpenNewGroup)
            HomeIntent.Resumed -> {
                resumed = true
                deletedGroup.getAndUpdate { null }?.let { deleted ->
                    pending = deleted
                    setState { copy(undoMessage = undoText(deleted)) }
                }
                refresh()
            }
            HomeIntent.Paused -> {
                resumed = false
                endUndo()
            }
            HomeIntent.UndoDismissed -> endUndo()
            HomeIntent.UndoTapped -> {
                val deleted = pending ?: return
                endUndo()
                try {
                    groupStore.restore(deleted)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // A failed Undo leaves the delete in place.
                }
            }
        }
    }

    private fun refresh(query: String = state.value.query) {
        val all = links ?: return
        val groups = groups ?: return
        setState { deriveState(all, groups, query, clock.now()).copy(undoMessage = undoMessage) }
    }

    private fun endUndo() {
        pending = null
        setState { copy(undoMessage = null) }
    }

    private fun undoText(deleted: DeletedGroup): String {
        val name = deleted.group.name
        val count = deleted.links.size
        return when {
            count == 0 -> "$name deleted"
            deleted.linksOnDelete == LinksOnDelete.MoveToInbox -> "$name deleted · ${linksText(count)} moved to Inbox"
            else -> "$name deleted · ${linksText(count)} deleted"
        }
    }

    private fun deriveState(all: List<SavedLink>, groups: List<LinkGroup>, query: String, now: Instant): HomeState {
        val links = all.sortedByDescending { it.savedAt }
        val known = groups.associateBy { it.id }
        val byGroup = links.groupBy { it.groupId?.takeIf(known::containsKey) }
        val inbox = byGroup[null].orEmpty().size

        val cards = groups.map { g -> g to byGroup[g.id].orEmpty() }
        val (filled, empty) = cards.partition { it.second.isNotEmpty() }
        val ordered = filled.sortedByDescending { it.second.first().savedAt } + empty

        val q = query.trim()
        val results = if (q.isEmpty()) null else links
            .filter { l -> listOf(l.title, l.domain, l.url, l.note).any { it?.contains(q, ignoreCase = true) == true } }
            .map { l -> ResultRow(l.url, l.title, l.domain, letterOf(l.domain), l.groupId?.let(known::get)?.name ?: INBOX_NAME) }

        return HomeState(
            library = if (all.isEmpty() && groups.isEmpty()) HomeLibrary.Empty else HomeLibrary.Links,
            query = query,
            placeholder = if (links.isEmpty()) "Search saved links" else "Search ${links.size} saved links",
            inboxCount = inbox.takeIf { it > 0 },
            groups = ordered.map { (g, ls) ->
                GroupCard(
                    g.id, g.name, groupMark(g.name), g.colour.tint, ls.size,
                    ls.firstOrNull()?.let { "Added " + relativeTime(it.savedAt, now) } ?: "No links yet",
                    ls.mapNotNull { it.senderApp }.distinct(),
                )
            },
            results = results,
        )
    }
}
