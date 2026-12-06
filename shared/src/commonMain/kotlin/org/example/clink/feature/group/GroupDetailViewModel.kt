package org.example.clink.feature.group

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import org.example.clink.core.mvi.MviViewModel
import org.example.clink.core.ui.OPEN_FAILED_MESSAGE
import org.example.clink.core.ui.groupMark
import org.example.clink.core.ui.linkRow
import org.example.clink.core.ui.tint
import org.example.clink.core.url.LinkActions
import org.example.clink.data.links.LinkGroup
import org.example.clink.data.links.ObserveGroups
import org.example.clink.data.links.SavedLink
import org.example.clink.data.links.SavedLinkStore
import org.example.clink.data.links.byId
import kotlin.time.Clock
import kotlin.time.Instant

class GroupDetailViewModel(
    private val groupId: String,
    private val store: SavedLinkStore,
    private val observeGroups: ObserveGroups,
    private val clock: Clock,
    private val actions: LinkActions,
) : MviViewModel<GroupDetailState, GroupDetailIntent, GroupDetailEffect>(GroupDetailState()) {
    private var links: List<SavedLink>? = null
    private var groups: List<LinkGroup>? = null
    private var resumed = false

    init {
        viewModelScope.launch {
            combine(store.watchAll(), observeGroups()) { l, g -> l to g }.collect { (l, g) ->
                links = l
                groups = g
                refresh()
            }
        }
    }

    override suspend fun handleIntent(intent: GroupDetailIntent) {
        when (intent) {
            is GroupDetailIntent.FilterPicked -> refresh(intent.filter)
            is GroupDetailIntent.LinkTapped -> if (resumed) {
                if (actions.open(intent.url)) store.setRead(intent.url, true) else sendEffect(GroupDetailEffect.ShowMessage(OPEN_FAILED_MESSAGE))
            }
            is GroupDetailIntent.LinkOptionsRequested -> if (resumed) sendEffect(GroupDetailEffect.OpenLinkOptions(intent.url))
            GroupDetailIntent.MoreTapped -> if (resumed) setState { copy(optionsOpen = true) }
            GroupDetailIntent.OptionsDismissed -> setState { copy(optionsOpen = false) }
            GroupDetailIntent.RenameTapped -> {
                setState { copy(optionsOpen = false) }
                sendEffect(GroupDetailEffect.OpenEditGroup(groupId))
            }
            GroupDetailIntent.Resumed -> {
                resumed = true
                refresh()
            }
            GroupDetailIntent.Paused -> resumed = false
        }
    }

    private fun refresh(filter: LinkFilter = state.value.filter) {
        val all = links ?: return
        val groups = groups ?: return
        setState { derive(all, groups, filter, clock.now()) }
    }

    private fun derive(all: List<SavedLink>, groups: List<LinkGroup>, filter: LinkFilter, now: Instant): GroupDetailState {
        val group = groups.byId(groupId) ?: return GroupDetailState(filter = filter, optionsOpen = state.value.optionsOpen)
        val mine = all.filter { it.groupId == group.id }.sortedByDescending { it.savedAt }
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
            header = GroupHeader(
                group.id, group.name, groupMark(group.name), group.colour.tint, mine.size, unread, summary,
            ),
            filter = filter,
            rows = visible.map { linkRow(it, now) },
            empty = empty,
            optionsOpen = state.value.optionsOpen,
        )
    }
}
