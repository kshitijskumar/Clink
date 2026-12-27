package org.example.clink.feature.group

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.example.clink.core.auth.UnlockPrivateGroups
import org.example.clink.core.auth.UnlockResult
import org.example.clink.core.mvi.MviViewModel
import org.example.clink.core.ui.OPEN_FAILED_MESSAGE
import org.example.clink.core.ui.groupMark
import org.example.clink.core.ui.linkRow
import org.example.clink.core.ui.linksText
import org.example.clink.core.ui.privateMessage
import org.example.clink.core.url.LinkActions
import org.example.clink.data.links.GroupStore
import org.example.clink.data.links.GroupUndo
import org.example.clink.data.links.GroupUndoHolder
import org.example.clink.data.links.Library
import org.example.clink.data.links.LinkGroup
import org.example.clink.data.links.ObserveVisibleLibrary
import org.example.clink.data.links.SavedLink
import org.example.clink.data.links.SavedLinkStore
import org.example.clink.data.links.byId
import kotlin.time.Clock
import kotlin.time.Instant

class GroupDetailViewModel(
    private val groupId: String,
    private val store: SavedLinkStore,
    private val observeVisibleLibrary: ObserveVisibleLibrary,
    private val groupUndos: GroupUndoHolder,
    private val clock: Clock,
    private val actions: LinkActions,
    private val groupStore: GroupStore,
    private val unlock: UnlockPrivateGroups,
) : MviViewModel<GroupDetailState, GroupDetailIntent, GroupDetailEffect>(GroupDetailState()) {
    private var library: Library? = null
    private var resumed = false
    private var gone = false
    private var closed = false

    /** A switch of Private is running, or has succeeded and this page is on its way out. */
    private var switching = false

    init {
        viewModelScope.launch {
            observeVisibleLibrary().collect {
                library = it
                refresh()
            }
        }
        viewModelScope.launch {
            groupUndos.pending.collect {
                gone = it is GroupUndo.Delete && it.group.id == groupId
                closeIfGone()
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
            GroupDetailIntent.MoreTapped -> if (resumed) sendEffect(GroupDetailEffect.OpenGroupOptions)
            GroupDetailIntent.RenameTapped -> if (!switching) sendEffect(GroupDetailEffect.OpenEditGroup(groupId))
            GroupDetailIntent.DeleteTapped -> if (!switching) sendEffect(GroupDetailEffect.OpenDeleteGroup)
            // Not limited to a resumed page: the phone's PIN screen pauses it.
            is GroupDetailIntent.PrivateSwitched -> switchPrivate(intent.on)
            GroupDetailIntent.ScreenLockSettingsTapped -> unlock.openScreenLockSettings()
            GroupDetailIntent.Resumed -> {
                resumed = true
                refresh()
                closeIfGone()
            }
            GroupDetailIntent.Paused -> resumed = false
        }
    }

    private suspend fun switchPrivate(on: Boolean) {
        val group = library?.groups?.byId(groupId) ?: return
        if (switching || group.isPrivate == on) return
        switching = true
        // Unlock before writing: a private page while locked would be taken off the history.
        if (on) {
            when (unlock()) {
                UnlockResult.Unlocked -> Unit
                UnlockResult.Refused -> {
                    switching = false
                    return
                }
                UnlockResult.NeedsScreenLock -> {
                    switching = false
                    sendEffect(GroupDetailEffect.OpenSetUpLock)
                    return
                }
            }
        }
        try {
            withContext(NonCancellable) {
                groupStore.setPrivate(groupId, on)
                if (!on) groupUndos.offer(GroupUndo.MakePublic(group))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            switching = false
            return
        }
        if (on) sendEffect(GroupDetailEffect.ShowLongMessage(privateMessage(group.name)))
        sendEffect(GroupDetailEffect.GoHome)
    }

    private suspend fun closeIfGone() {
        if (resumed && gone && !closed) {
            closed = true
            sendEffect(GroupDetailEffect.Close)
        }
    }

    private fun refresh(filter: LinkFilter = state.value.filter) {
        val library = library ?: return
        setState { derive(library.links, library.groups, filter, clock.now()) }
    }

    private fun derive(all: List<SavedLink>, groups: List<LinkGroup>, filter: LinkFilter, now: Instant): GroupDetailState {
        val group = groups.byId(groupId) ?: return GroupDetailState(filter = filter)
        val mine = all.filter { it.groupId == group.id }.sortedByDescending { it.savedAt }
        val unread = mine.count { !it.isRead }
        val countText = linksText(mine.size)
        val summary = countText +
            (if (unread > 0) " · $unread unread" else "")
        val visible = if (filter == LinkFilter.Unread) mine.filter { !it.isRead } else mine
        val empty = when {
            mine.isEmpty() -> GroupEmptyState.NoLinks
            visible.isEmpty() -> GroupEmptyState.AllCaughtUp
            else -> GroupEmptyState.None
        }
        return GroupDetailState(
            header = GroupHeader(
                group.id, group.name, countText, groupMark(group.name), group.colour, mine.size, unread, summary, group.isPrivate,
            ),
            filter = filter,
            rows = visible.map { linkRow(it, now) },
            empty = empty,
        )
    }
}
