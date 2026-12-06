package org.example.clink.feature.link

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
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
import org.example.clink.data.links.ObserveGroups
import org.example.clink.data.links.SavedLinkStore
import org.example.clink.data.links.byId

class LinkDetailViewModel(
    private val url: String,
    private val store: SavedLinkStore,
    private val observeGroups: ObserveGroups,
    private val timeZone: TimeZone,
    private val actions: LinkActions,
) : MviViewModel<LinkDetailState, LinkDetailIntent, LinkDetailEffect>(LinkDetailState(url = url)) {
    private var baseline: String? = null
    private var resumed = false
    private var deleting = false

    init {
        viewModelScope.launch {
            combine(store.watchAll(), observeGroups()) { l, g -> l to g }.collect { (all, groups) ->
                val link = all.firstOrNull { it.url == url }
                if (link == null) {
                    if (!deleting) sendEffect(LinkDetailEffect.Close)
                    return@collect
                }
                val untouched = !state.value.loaded || normalised(state.value.note) == baseline
                if (untouched) baseline = link.note
                setState {
                    copy(
                        loaded = true,
                        letter = letterOf(link.domain),
                        title = link.title,
                        groupName = link.groupId?.let { groups.byId(it) }?.name ?: INBOX_NAME,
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
                saveNoteIfChanged()
            }
        }
    }

    private suspend fun saveNoteIfChanged() {
        if (!state.value.loaded) return
        val draft = normalised(state.value.note)
        if (draft == baseline) return
        withContext(NonCancellable) { store.setNote(url, state.value.note) }
        baseline = draft
    }

    private fun normalised(note: String): String? = note.takeIf { it.isNotBlank() }
}
