package org.example.clink.feature.link

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import org.example.clink.core.mvi.MviViewModel
import org.example.clink.core.ui.INBOX_NAME
import org.example.clink.core.ui.LINK_COPIED_MESSAGE
import org.example.clink.core.ui.LINK_DELETED_MESSAGE
import org.example.clink.core.ui.OPEN_FAILED_MESSAGE
import org.example.clink.core.ui.letterOf
import org.example.clink.core.ui.savedDate
import org.example.clink.core.url.LinkActions
import org.example.clink.data.links.ObserveVisibleLibrary
import org.example.clink.data.links.SavedLinkStore
import org.example.clink.data.links.byId

class LinkDetailViewModel(
    private val url: String,
    private val store: SavedLinkStore,
    private val observeVisibleLibrary: ObserveVisibleLibrary,
    private val timeZone: TimeZone,
    private val actions: LinkActions,
) : MviViewModel<LinkDetailState, LinkDetailIntent, LinkDetailEffect>(LinkDetailState(url = url)) {
    private var baseline: String? = null
    private var resumed = false
    private var deleting = false
    private val noteSaves = Mutex()

    init {
        viewModelScope.launch {
            observeVisibleLibrary().collect { library ->
                if (library.hidesLink(url)) {
                    // Blank the page before the write, and don't close: the history is replaced as a whole.
                    val shown = state.value
                    setState { LinkDetailState(url = url) }
                    saveNoteIfChanged(shown)
                    return@collect
                }
                val link = library.links.firstOrNull { it.url == url }
                if (link == null) {
                    if (!deleting) sendEffect(LinkDetailEffect.Close)
                    return@collect
                }
                val untouched = !state.value.loaded || normalised(state.value.note) == baseline
                if (untouched) baseline = link.note
                val group = link.groupId?.let { library.groups.byId(it) }
                setState {
                    copy(
                        loaded = true,
                        letter = letterOf(link.domain),
                        title = link.title,
                        groupName = group?.name ?: INBOX_NAME,
                        isPrivate = group?.isPrivate == true,
                        sourceApp = link.senderApp,
                        read = link.isRead,
                        savedText = "${savedDate(link.savedAt, timeZone)} · ${if (link.isRead) "Read" else "Unread"}",
                        note = if (untouched) link.note.orEmpty() else note,
                    )
                }
            }
        }
    }

    override suspend fun handleIntent(intent: LinkDetailIntent) {
        when (intent) {
            LinkDetailIntent.OpenTapped -> if (resumed) {
                if (actions.open(url)) store.setRead(url, true) else sendEffect(LinkDetailEffect.ShowMessage(OPEN_FAILED_MESSAGE))
            }
            LinkDetailIntent.ShareTapped -> if (resumed) actions.share(url, state.value.title)
            LinkDetailIntent.GroupTapped -> if (resumed) sendEffect(LinkDetailEffect.OpenGroupPicker)
            LinkDetailIntent.DeleteTapped -> if (resumed && !deleting) {
                deleting = true
                store.delete(url)
                sendEffect(LinkDetailEffect.ShowMessage(LINK_DELETED_MESSAGE))
                sendEffect(LinkDetailEffect.Close)
            }
            LinkDetailIntent.BackTapped -> if (resumed) sendEffect(LinkDetailEffect.Close)
            LinkDetailIntent.CopyTapped -> {
                actions.copy(url)
                sendEffect(LinkDetailEffect.ShowMessage(LINK_COPIED_MESSAGE))
            }
            is LinkDetailIntent.NoteChanged -> setState { copy(note = intent.text) }
            LinkDetailIntent.Resumed -> resumed = true
            LinkDetailIntent.ScreenLeft -> {
                resumed = false
                saveNoteIfChanged(state.value)
            }
        }
    }

    private suspend fun saveNoteIfChanged(from: LinkDetailState) {
        if (!from.loaded) return
        val draft = normalised(from.note)
        // Saves run one at a time, and a waiting one outlives the view model.
        withContext(NonCancellable) {
            noteSaves.withLock {
                if (draft == baseline) return@withLock
                store.setNote(url, from.note)
                baseline = draft
            }
        }
    }

    private fun normalised(note: String): String? = note.takeIf { it.isNotBlank() }
}
