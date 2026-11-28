package org.example.clink.feature.home

import org.example.clink.core.mvi.MviViewModel

class HomeViewModel : MviViewModel<HomeState, HomeIntent, HomeEffect>(HomeState()) {
    override suspend fun handleIntent(intent: HomeIntent) {
        when (intent) {
            HomeIntent.IncrementClicked -> setState { copy(count = count + 1) }
        }
    }
}
