package org.example.clink.feature.home

import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import org.example.clink.core.mvi.MviViewModel
import org.example.clink.core.ui.TileBg
import org.example.clink.data.links.LinkGroup
import org.example.clink.data.links.SavedLink
import org.example.clink.data.links.SavedLinkStore
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class HomeViewModel(
    store: SavedLinkStore,
    private val groups: List<LinkGroup>,
    private val clock: Clock,
) : MviViewModel<HomeState, HomeIntent, HomeEffect>(
    HomeState(
        library = HomeLibrary.Loading, placeholder = "Search saved links", inboxCount = null,
        groups = emptyList(), results = null,
    ),
) {

    private val GroupTints = mapOf(
        "recipes" to Color(0xFFF6E3CF),
        "dev-reads" to Color(0xFFDDE3FA),
        "games" to Color(0xFFD5EEE7),
    )

    private var links: List<SavedLink>? = null

    init {
        viewModelScope.launch { store.watchAll().collect { links = it; refresh() } }
    }

    override suspend fun handleIntent(intent: HomeIntent) {
        when (intent) {
            is HomeIntent.QueryChanged -> refresh(intent.text)
            HomeIntent.QueryCleared -> refresh("")
            HomeIntent.Resumed -> refresh()
        }
    }

    private fun refresh(query: String = state.value.query) {
        val all = links ?: return
        setState { deriveState(all, query, clock.now()) }
    }

    private fun letterOf(domain: String): Char = domain.firstOrNull()?.uppercaseChar() ?: '?'

    private fun deriveState(all: List<SavedLink>, query: String, now: Instant): HomeState {
        val links = all.sortedByDescending { it.savedAt }
        val known = groups.associateBy { it.id }
        val byGroup = links.groupBy { it.groupId?.takeIf(known::containsKey) }
        val inbox = byGroup[null].orEmpty().size

        val cards = groups.map { g -> g to byGroup[g.id].orEmpty() }
        val (filled, empty) = cards.partition { it.second.isNotEmpty() }
        val ordered = filled.sortedByDescending { it.second.first().savedAt } + empty

        val q = query.trim()
        val results = if (q.isEmpty()) null else links
            .filter { l -> listOf(l.title, l.domain, l.url, l.note).any { it?.contains(q, ignoreCase = true) == true } }
            .map { l -> ResultRow(l.url, l.title, l.domain, letterOf(l.domain), l.groupId?.let(known::get)?.name ?: "Inbox") }

        return HomeState(
            library = if (all.isEmpty()) HomeLibrary.Empty else HomeLibrary.Links,
            query = query,
            placeholder = if (links.isEmpty()) "Search saved links" else "Search ${links.size} saved links",
            inboxCount = inbox.takeIf { it > 0 },
            groups = ordered.map { (g, ls) ->
                GroupCard(
                    g.id, g.name, g.name.first(), GroupTints[g.id] ?: TileBg, ls.size,
                    ls.firstOrNull()?.let { "Added " + addedText(it.savedAt, now) } ?: "No links yet",
                    ls.mapNotNull { it.senderApp }.distinct(),
                )
            },
            results = results,
        )
    }

    private fun addedText(savedAt: Instant, now: Instant): String {
        val d = now - savedAt
        val days = d.inWholeDays
        return when {
            d < 1.minutes -> "just now"
            d < 1.hours -> "${d.inWholeMinutes}m ago"
            d < 24.hours -> "${d.inWholeHours}h ago"
            d < 48.hours -> "yesterday"
            days < 7 -> "${days}d ago"
            days < 35 -> "${days / 7}w ago"
            else -> "${maxOf(1L, days / 30)}mo ago"
        }
    }
}
