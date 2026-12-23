package org.example.clink.feature.share

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.example.clink.core.mvi.MviViewModel
import org.example.clink.core.ui.INBOX_NAME
import org.example.clink.core.url.domainOf
import org.example.clink.core.url.firstUrlIn
import org.example.clink.data.links.Library
import org.example.clink.data.links.ObserveVisibleLibrary
import org.example.clink.data.links.SavedLink
import org.example.clink.data.links.SavedLinkStore
import org.example.clink.data.links.byId

class ShareSheetViewModel(
    content: SharedContent,
    private val store: SavedLinkStore,
    private val observeVisibleLibrary: ObserveVisibleLibrary,
) : MviViewModel<ShareSheetState, ShareSheetIntent, ShareSheetEffect>(
    ShareSheetState(
        link = content.toLinkPreview(),
        senderAppName = content.senderAppName,
        groups = emptyList(),
    ),
) {
    private var library: Library? = null
    private var existing: SavedLink? = null

    init {
        viewModelScope.launch {
            observeVisibleLibrary().collect {
                library = it
                refresh()
            }
        }
        state.value.link?.let { viewModelScope.launch { lookUpExisting(it.url) } }
    }

    override suspend fun handleIntent(intent: ShareSheetIntent) {
        when (intent) {
            is ShareSheetIntent.SelectGroup -> setState { copy(selectedGroupId = intent.groupId) }
            is ShareSheetIntent.NoteChanged -> setState { copy(note = intent.note) }
            ShareSheetIntent.SaveToInbox -> save(null)
            ShareSheetIntent.SaveToGroup -> state.value.selectedGroup?.let { save(it.id) }
            ShareSheetIntent.Dismiss -> sendEffect(ShareSheetEffect.Close)
        }
    }

    private suspend fun lookUpExisting(url: String) {
        existing = try {
            store.findByUrl(url)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
        refresh()
    }

    private fun refresh() {
        val library = library ?: return
        val saved = existing
        val hidden = library.hidesGroup(saved?.groupId)
        val group = saved?.groupId?.let(library.groups::byId)
        setState {
            copy(
                groups = library.groups,
                alreadySavedIn = if (saved == null || hidden) null else group?.name ?: INBOX_NAME,
                selectedGroupId = selectedGroupId?.takeUnless(library::hidesGroup) ?: group?.id,
            )
        }
    }

    private suspend fun save(groupId: String?) {
        val s = state.value
        val link = s.link ?: return
        if (s.isSaving) return
        setState { copy(isSaving = true, saveError = false) }
        try {
            store.save(
                link.url, link.title, link.domain, s.senderAppName, groupId, s.note,
                privateAsNew = library?.locked ?: true,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            setState { copy(isSaving = false, saveError = true) }
            return
        }
        sendEffect(ShareSheetEffect.Saved(groupId?.let(s.groups::byId)?.name ?: "Inbox"))
        sendEffect(ShareSheetEffect.Close)
    }
}

private fun SharedContent.toLinkPreview(): LinkPreview? {
    val url = text?.let(::firstUrlIn) ?: return null
    val domain = domainOf(url) ?: return null
    val title = subject?.trim()?.takeIf { it.isNotEmpty() } ?: domain
    return LinkPreview(url, title, domain, domain.first().uppercaseChar())
}
