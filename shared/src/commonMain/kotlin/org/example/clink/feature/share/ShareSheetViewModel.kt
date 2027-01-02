package org.example.clink.feature.share

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.example.clink.core.auth.IdentityVerifier
import org.example.clink.core.auth.UnlockPrivateGroups
import org.example.clink.core.auth.UnlockResult
import org.example.clink.core.mvi.MviViewModel
import org.example.clink.core.ui.INBOX_NAME
import org.example.clink.core.url.domainOf
import org.example.clink.core.url.firstUrlIn
import org.example.clink.data.links.Library
import org.example.clink.data.links.ObserveVisibleLibrary
import org.example.clink.data.links.PrivacyLock
import org.example.clink.data.links.SavedLink
import org.example.clink.data.links.SavedLinkStore
import org.example.clink.data.links.byId

class ShareSheetViewModel(
    content: SharedContent,
    private val store: SavedLinkStore,
    private val observeVisibleLibrary: ObserveVisibleLibrary,
    verifier: IdentityVerifier,
) : MviViewModel<ShareSheetState, ShareSheetIntent, ShareSheetEffect>(content.toState()) {
    // This sheet's own lock, so an unlock here ends with the sheet and leaves the app locked.
    private val sheetLock = PrivacyLock()
    private val unlock = UnlockPrivateGroups(sheetLock, verifier)

    private var library: Library? = null
    private var existing: SavedLink? = null
    private var libraryJob: Job? = null
    private var lookupJob: Job? = null
    private var checkJob: Job? = null

    init {
        load()
    }

    override suspend fun handleIntent(intent: ShareSheetIntent) {
        when (intent) {
            is ShareSheetIntent.SelectGroup -> setState { copy(selectedGroupId = intent.groupId) }
            is ShareSheetIntent.NoteChanged -> setState { copy(note = intent.note) }
            ShareSheetIntent.SaveToInbox -> save(null)
            ShareSheetIntent.SaveToGroup -> state.value.selectedGroup?.let { save(it.id) }
            ShareSheetIntent.Dismiss -> sendEffect(ShareSheetEffect.Close)
            ShareSheetIntent.UnlockTapped -> if (state.value.showLockedChip && !state.value.checking) askToUnlock()
            ShareSheetIntent.ScreenLockSettingsTapped -> {
                setState { copy(awaitingSettings = true) }
                unlock.openScreenLockSettings()
            }
            ShareSheetIntent.ScreenTurnedOff -> {
                // A yes still on its way must not unlock the sheet after this.
                checkJob?.cancel()
                sheetLock.lock()
                setState { copy(checking = false) }
            }
            ShareSheetIntent.Resumed -> setState { copy(awaitingSettings = false) }
            is ShareSheetIntent.Reshared -> startOver(intent.content)
        }
    }

    private fun load() {
        libraryJob = viewModelScope.launch {
            observeVisibleLibrary(sheetLock).collect {
                library = it
                refresh()
            }
        }
        lookupJob = state.value.link?.let { viewModelScope.launch { lookUpExisting(it.url) } }
    }

    private fun askToUnlock() {
        setState { copy(checking = true) }
        checkJob = viewModelScope.launch {
            val result = unlock()
            setState { copy(checking = false) }
            if (result == UnlockResult.NeedsScreenLock) sendEffect(ShareSheetEffect.OpenSetUpLock)
        }
    }

    private fun startOver(content: SharedContent) {
        checkJob?.cancel()
        lookupJob?.cancel()
        // Collected again, so no group list from before the lock is shown for the new link.
        libraryJob?.cancel()
        library = null
        existing = null
        sheetLock.lock()
        setState { content.toState() }
        load()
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
                groups = library.groups.sortedBy { it.isPrivate },
                showLockedChip = library.offersUnlock,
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

private fun SharedContent.toState() = ShareSheetState(
    link = toLinkPreview(),
    senderAppName = senderAppName,
    groups = emptyList(),
)

private fun SharedContent.toLinkPreview(): LinkPreview? {
    val url = text?.let(::firstUrlIn) ?: return null
    val domain = domainOf(url) ?: return null
    val title = subject?.trim()?.takeIf { it.isNotEmpty() } ?: domain
    return LinkPreview(url, title, domain, domain.first().uppercaseChar())
}
