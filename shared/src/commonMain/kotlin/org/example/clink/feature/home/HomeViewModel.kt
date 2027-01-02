package org.example.clink.feature.home

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.example.clink.core.auth.UnlockPrivateGroups
import org.example.clink.core.auth.UnlockResult
import org.example.clink.core.mvi.MviViewModel
import org.example.clink.core.url.LinkActions
import org.example.clink.core.ui.INBOX_NAME
import org.example.clink.core.ui.OPEN_FAILED_MESSAGE
import org.example.clink.core.ui.groupMark
import org.example.clink.core.ui.letterOf
import org.example.clink.core.ui.relativeTime
import org.example.clink.core.ui.linksText
import org.example.clink.data.links.GroupStore
import org.example.clink.data.links.GroupUndo
import org.example.clink.data.links.GroupUndoHolder
import org.example.clink.data.links.Library
import org.example.clink.data.links.LinkGroup
import org.example.clink.data.links.LinksOnDelete
import org.example.clink.data.links.ObserveVisibleLibrary
import org.example.clink.data.links.PrivacyLock
import org.example.clink.data.links.SavedLink
import org.example.clink.data.links.SavedLinkStore
import kotlin.time.Clock
import kotlin.time.Instant

class HomeViewModel(
    private val store: SavedLinkStore,
    private val groupStore: GroupStore,
    private val groupUndos: GroupUndoHolder,
    private val observeVisibleLibrary: ObserveVisibleLibrary,
    private val clock: Clock,
    private val actions: LinkActions,
    private val lock: PrivacyLock,
    private val unlock: UnlockPrivateGroups,
) : MviViewModel<HomeState, HomeIntent, HomeEffect>(
    HomeState.DEFAULT,
) {

    private var library: Library? = null
    private var resumed = false
    private var pending: GroupUndo? = null
    private var checking = false

    init {
        viewModelScope.launch {
            observeVisibleLibrary().collect { latest ->
                library = latest
                if (latest.locked && pending?.group?.isPrivate == true) endUndo()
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
                groupUndos.take()?.let { undo ->
                    pending = undo
                    setState { copy(undoMessage = undoText(undo)) }
                }
                refresh()
            }
            HomeIntent.Paused -> {
                resumed = false
                endUndo()
            }
            HomeIntent.UndoDismissed -> endUndo()
            HomeIntent.UnlockRequested -> if (resumed && state.value.canUnlock && !checking) unlockPrivateGroups()
            HomeIntent.LockNowTapped -> lock.lock()
            HomeIntent.ScreenLockSettingsTapped -> unlock.openScreenLockSettings()
            HomeIntent.UndoTapped -> {
                val undo = pending ?: return
                endUndo()
                try {
                    when (undo) {
                        is GroupUndo.Delete -> groupStore.restore(undo.deleted)
                        is GroupUndo.MakePublic -> groupStore.setPrivate(undo.group.id, true)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // A failed Undo leaves the change in place.
                }
            }
        }
    }

    private suspend fun unlockPrivateGroups() {
        checking = true
        try {
            if (unlock() == UnlockResult.NeedsScreenLock) sendEffect(HomeEffect.OpenSetUpLock)
        } finally {
            checking = false
        }
    }

    private fun refresh(query: String = state.value.query) {
        val library = library ?: return
        setState { deriveState(library, query, clock.now()).copy(undoMessage = undoMessage) }
    }

    private fun endUndo() {
        pending = null
        setState { copy(undoMessage = null) }
    }

    private fun undoText(undo: GroupUndo): String {
        val name = undo.group.name
        return when (undo) {
            is GroupUndo.MakePublic -> "$name is back on Home"
            is GroupUndo.Delete -> {
                val count = undo.deleted.links.size
                when {
                    count == 0 -> "$name deleted"
                    undo.deleted.linksOnDelete == LinksOnDelete.MoveToInbox -> "$name deleted · ${linksText(count)} moved to Inbox"
                    else -> "$name deleted · ${linksText(count)} deleted"
                }
            }
        }
    }

    private fun deriveState(library: Library, query: String, now: Instant): HomeState {
        val all = library.links
        val groups = library.groups
        val links = all.sortedByDescending { it.savedAt }
        val known = groups.associateBy { it.id }
        val byGroup = links.groupBy { it.groupId?.takeIf(known::containsKey) }
        val inbox = byGroup[null].orEmpty().size

        val cards = groups.map { g -> g to byGroup[g.id].orEmpty() }
        val (filled, empty) = cards.partition { it.second.isNotEmpty() }
        val ordered = filled.sortedByDescending { it.second.first().savedAt } + empty
        val (privateCards, publicCards) = ordered.partition { it.first.isPrivate }

        val q = query.trim()
        val results = if (q.isEmpty()) null else links
            .filter { l -> listOf(l.title, l.domain, l.url, l.note).any { it?.contains(q, ignoreCase = true) == true } }
            .map { l ->
                val group = l.groupId?.let(known::get)
                ResultRow(l.url, l.title, l.domain, letterOf(l.domain), group?.name ?: INBOX_NAME, group?.isPrivate == true)
            }

        return HomeState(
            library = if (all.isEmpty() && groups.isEmpty()) HomeLibrary.Empty else HomeLibrary.Links,
            query = query,
            placeholder = when {
                !library.locked -> "Search all links, private too"
                links.isEmpty() -> "Search saved links"
                else -> "Search ${links.size} saved links"
            },
            inboxCount = inbox.takeIf { it > 0 },
            groups = publicCards.map { (g, ls) -> card(g, ls, now) },
            results = results,
            privateGroups = privateCards.map { (g, ls) -> card(g, ls, now) },
            unlocked = !library.locked,
            canUnlock = library.offersUnlock,
        )
    }

    private fun card(group: LinkGroup, links: List<SavedLink>, now: Instant) = GroupCard(
        group.id, group.name, groupMark(group.name), group.colour, links.size,
        links.firstOrNull()?.let { "Added " + relativeTime(it.savedAt, now) } ?: "No links yet",
        links.mapNotNull { it.senderApp }.distinct(),
    )
}
