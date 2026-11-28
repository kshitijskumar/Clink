package org.example.clink.feature.share

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.example.clink.core.mvi.MviViewModel
import org.example.clink.data.links.LinkGroup
import org.example.clink.data.links.SavedLinkStore
import org.example.clink.data.links.byId

class ShareSheetViewModel(
    content: SharedContent,
    private val store: SavedLinkStore,
    groups: List<LinkGroup>,
) : MviViewModel<ShareSheetState, ShareSheetIntent, ShareSheetEffect>(
    ShareSheetState(
        link = content.toLinkPreview(),
        senderAppName = content.senderAppName,
        groups = groups,
    ),
) {
    init {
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
        val saved = try {
            store.findByUrl(url)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
        saved ?: return
        val group = saved.groupId?.let(state.value.groups::byId)
        setState {
            copy(
                alreadySavedIn = group?.name ?: "Inbox",
                selectedGroupId = selectedGroupId ?: group?.id,
            )
        }
    }

    private suspend fun save(groupId: String?) {
        val s = state.value
        val link = s.link ?: return
        if (s.isSaving) return
        setState { copy(isSaving = true, saveError = false) }
        try {
            store.save(link.url, link.title, link.domain, s.senderAppName, groupId, s.note)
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

private val UrlCandidate = Regex("""(?i)https?://\S+""")
private const val TrailingPunctuation = ".,;:!?)]}'\""

private fun extractFirstUrl(text: String): Pair<String, String>? =
    UrlCandidate.findAll(text).firstNotNullOfOrNull { m ->
        val url = m.value.trimEnd { it in TrailingPunctuation }
        val host = url.substringAfter("://").substringBefore('/').substringBefore('?')
            .substringBefore('#').substringAfterLast('@').substringBefore(':')
        val domain = if (host.startsWith("www.", ignoreCase = true)) host.drop(4) else host
        if (domain.isBlank()) null else url to domain
    }

private fun SharedContent.toLinkPreview(): LinkPreview? {
    val (url, domain) = text?.let(::extractFirstUrl) ?: return null
    val title = subject?.trim()?.takeIf { it.isNotEmpty() } ?: domain
    return LinkPreview(url, title, domain, domain.first().uppercaseChar())
}
