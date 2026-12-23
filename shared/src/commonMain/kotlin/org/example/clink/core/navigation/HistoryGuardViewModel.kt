package org.example.clink.core.navigation

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import org.example.clink.core.mvi.MviViewModel
import org.example.clink.data.links.Library
import org.example.clink.data.links.ObserveVisibleLibrary

/** [checked]: the history has been seen to hold nothing private, so its screens may be shown. */
data class HistoryGuardState(val checked: Boolean = false)

sealed interface HistoryGuardIntent {
    /** The groups and links that have a screen anywhere in the back history. */
    data class HistoryChanged(val groupIds: Set<String>, val linkUrls: Set<String>) : HistoryGuardIntent
}

sealed interface HistoryGuardEffect {
    data object OpenFreshHome : HistoryGuardEffect
}

/** Asks for a fresh Home when the app is locked and a private screen is in the back history. */
class HistoryGuardViewModel(observeVisibleLibrary: ObserveVisibleLibrary) :
    MviViewModel<HistoryGuardState, HistoryGuardIntent, HistoryGuardEffect>(HistoryGuardState()) {

    private val history = MutableStateFlow<HistoryGuardIntent.HistoryChanged?>(null)

    // Remembered, so that a private group deleted just before locking still counts.
    private val privateGroupIds = mutableSetOf<String>()
    private var requested = false

    init {
        viewModelScope.launch {
            combine(observeVisibleLibrary(), history.filterNotNull()) { library, latest -> library to latest }
                .collect { (library, latest) -> check(library, latest) }
        }
    }

    override suspend fun handleIntent(intent: HistoryGuardIntent) {
        when (intent) {
            is HistoryGuardIntent.HistoryChanged -> history.value = intent
        }
    }

    private suspend fun check(library: Library, latest: HistoryGuardIntent.HistoryChanged) {
        privateGroupIds += library.privateGroupIds
        privateGroupIds -= library.groups.filterNot { it.isPrivate }.map { it.id }.toSet()
        val privateScreen = library.locked && latest.groupIds.any { it in privateGroupIds } ||
            latest.linkUrls.any(library::hidesLink)
        if (!privateScreen) {
            requested = false
            setState { copy(checked = true) }
        } else if (!requested) {
            requested = true
            sendEffect(HistoryGuardEffect.OpenFreshHome)
        }
    }
}
