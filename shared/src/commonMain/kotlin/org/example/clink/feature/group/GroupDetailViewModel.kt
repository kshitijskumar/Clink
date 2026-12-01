package org.example.clink.feature.group

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import org.example.clink.core.mvi.MviViewModel
import org.example.clink.core.ui.OPEN_FAILED_MESSAGE
import org.example.clink.core.ui.groupTint
import org.example.clink.core.ui.letterOf
import org.example.clink.core.ui.relativeTime
import org.example.clink.core.url.LinkActions
import org.example.clink.data.links.LinkGroup
import org.example.clink.data.links.SavedLink
import org.example.clink.data.links.SavedLinkStore
import org.example.clink.data.links.byId
import kotlin.time.Clock
import kotlin.time.Instant

class GroupDetailViewModel(
    groupId: String,
    private val store: SavedLinkStore,
    groups: List<LinkGroup>,
    private val clock: Clock,
    private val actions: LinkActions,
) : MviViewModel<GroupDetailState, GroupDetailIntent, GroupDetailEffect>(
    initialState(requireNotNull(groups.byId(groupId)) { "Unknown group $groupId" }),
) {
    private var links: List<SavedLink>? = null
    private var resumed = false

    init {
        viewModelScope.launch { store.watchAll().collect { links = it; refresh() } }
    }

    override suspend fun handleIntent(intent: GroupDetailIntent) {
        when (intent) {
            is GroupDetailIntent.FilterPicked -> refresh(intent.filter)
            is GroupDetailIntent.LinkTapped -> if (resumed) {
                if (actions.open(intent.url)) store.setRead(intent.url, true) else sendEffect(GroupDetailEffect.ShowMessage(OPEN_FAILED_MESSAGE))
            }
            is GroupDetailIntent.LinkOptionsRequested -> if (resumed) sendEffect(GroupDetailEffect.OpenLinkOptions(intent.url))
            GroupDetailIntent.Resumed -> {
                resumed = true
                refresh()
            }
            GroupDetailIntent.Paused -> resumed = false
        }
    }

    private fun refresh(filter: LinkFilter = state.value.filter) {
        val all = links ?: return
        setState { derive(all, filter, clock.now()) }
    }

    private fun derive(all: List<SavedLink>, filter: LinkFilter, now: Instant): GroupDetailState {
        val header = state.value.header
        val mine = all.filter { it.groupId == header.id }.sortedByDescending { it.savedAt }
        val unread = mine.count { !it.isRead }
        val summary = (if (mine.size == 1) "1 link" else "${mine.size} links") +
            (if (unread > 0) " · $unread unread" else "")
        val visible = if (filter == LinkFilter.Unread) mine.filter { !it.isRead } else mine
        val empty = when {
            mine.isEmpty() -> GroupEmptyState.NoLinks
            visible.isEmpty() -> GroupEmptyState.AllCaughtUp
            else -> GroupEmptyState.None
        }
        return GroupDetailState(
            header = header.copy(linkCount = mine.size, unreadCount = unread, summary = summary),
            filter = filter,
            rows = visible.map { l ->
                val meta = listOfNotNull(l.domain, l.senderApp?.let { "from $it" }, relativeTime(l.savedAt, now))
                    .joinToString(" · ")
                LinkRow(l.url, l.title, meta, letterOf(l.domain), l.note, unread = !l.isRead)
            },
            empty = empty,
        )
    }
}

private fun initialState(group: LinkGroup) = GroupDetailState(
    GroupHeader(group.id, group.name, group.name.first(), groupTint(group.id), 0, 0, ""),
)
