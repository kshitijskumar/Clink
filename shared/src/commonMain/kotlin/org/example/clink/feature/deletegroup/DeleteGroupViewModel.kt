package org.example.clink.feature.deletegroup

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.example.clink.core.mvi.MviViewModel
import org.example.clink.core.ui.linksText
import org.example.clink.data.links.DeletedGroupHolder
import org.example.clink.data.links.GroupStore
import org.example.clink.data.links.LinksOnDelete
import org.example.clink.data.links.ObserveGroups
import org.example.clink.data.links.SavedLinkStore
import org.example.clink.data.links.byId

class DeleteGroupViewModel(
    private val groupId: String,
    savedLinkStore: SavedLinkStore,
    observeGroups: ObserveGroups,
    private val groupStore: GroupStore,
    private val deletedGroups: DeletedGroupHolder,
) : MviViewModel<DeleteGroupState, DeleteGroupIntent, DeleteGroupEffect>(DeleteGroupState()) {

    private var groupName: String? = null
    private var linkCount = 0
    private var dismissRequested = false
    private var closing = false

    init {
        viewModelScope.launch {
            combine(savedLinkStore.watchAll(), observeGroups()) { links, groups -> links to groups }
                .collect { (links, groups) ->
                    val found = groups.byId(groupId) ?: return@collect
                    val count = links.count { it.groupId == groupId }
                    groupName = found.name
                    linkCount = count
                    setState { stateFor(found.name, count, choice, busy) }
                }
        }
    }

    override suspend fun handleIntent(intent: DeleteGroupIntent) {
        when (intent) {
            is DeleteGroupIntent.ChoicePicked -> {
                val name = groupName
                if (name != null && !state.value.busy) {
                    setState { stateFor(name, linkCount, intent.choice, busy) }
                }
            }
            DeleteGroupIntent.Confirm -> confirm()
            DeleteGroupIntent.Dismiss -> when {
                closing -> Unit
                state.value.busy -> dismissRequested = true
                else -> close()
            }
        }
    }

    private suspend fun confirm() {
        val s = state.value
        if (closing || s.busy || !s.loaded) return
        setState { copy(busy = true) }
        try {
            withContext(NonCancellable) { groupStore.delete(groupId, s.choice)?.let(deletedGroups::offer) }
            closing = true
            sendEffect(DeleteGroupEffect.Deleted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            setState { copy(busy = false) }
            if (dismissRequested) close()
        }
    }

    private suspend fun close() {
        closing = true
        sendEffect(DeleteGroupEffect.Close)
    }

    private fun stateFor(name: String, count: Int, choice: LinksOnDelete, busy: Boolean) = DeleteGroupState(
        loaded = true,
        title = "Delete “$name”?",
        question = if (count > 0) "It has ${linksText(count)}. What should happen to them?" else null,
        deleteLinksHint = when (count) {
            0 -> null
            1 -> "Removes the group and 1 link."
            else -> "Removes the group and all $count links."
        },
        choice = choice,
        confirmLabel = when {
            count == 0 -> "Delete"
            choice == LinksOnDelete.Delete -> "Delete all"
            else -> "Delete group"
        },
        busy = busy,
    )
}
