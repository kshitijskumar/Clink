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
import org.example.clink.data.links.LinkGroup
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

    private var group: LinkGroup? = null
    private var linkCount = 0
    private var choice = LinksOnDelete.MoveToInbox
    private var deleting = false
    private var dismissRequested = false
    private var closing = false

    init {
        viewModelScope.launch {
            combine(savedLinkStore.watchAll(), observeGroups()) { links, groups -> links to groups }
                .collect { (links, groups) ->
                    val found = groups.byId(groupId) ?: return@collect
                    group = found
                    linkCount = links.count { it.groupId == groupId }
                    recompute()
                }
        }
    }

    override suspend fun handleIntent(intent: DeleteGroupIntent) {
        when (intent) {
            is DeleteGroupIntent.ChoicePicked -> if (!deleting) {
                choice = intent.choice
                recompute()
            }
            DeleteGroupIntent.Confirm -> confirm()
            DeleteGroupIntent.Dismiss -> when {
                closing -> Unit
                deleting -> dismissRequested = true
                else -> close()
            }
        }
    }

    private suspend fun confirm() {
        if (closing || deleting || !state.value.loaded) return
        deleting = true
        recompute()
        try {
            withContext(NonCancellable) { groupStore.delete(groupId, choice)?.let(deletedGroups::offer) }
            closing = true
            sendEffect(DeleteGroupEffect.Deleted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            deleting = false
            if (dismissRequested) close() else recompute()
        }
    }

    private suspend fun close() {
        closing = true
        sendEffect(DeleteGroupEffect.Close)
    }

    private fun recompute() {
        val current = group ?: return
        val count = linkCount
        val picked = choice
        val isBusy = deleting
        setState {
            copy(
                loaded = true,
                title = "Delete “${current.name}”?",
                question = if (count > 0) "It has ${linksText(count)}. What should happen to them?" else null,
                deleteLinksHint = when (count) {
                    0 -> null
                    1 -> "Removes the group and 1 link."
                    else -> "Removes the group and all $count links."
                },
                choice = picked,
                confirmLabel = when {
                    count == 0 -> "Delete"
                    picked == LinksOnDelete.Delete -> "Delete all"
                    else -> "Delete group"
                },
                busy = isBusy,
            )
        }
    }
}
