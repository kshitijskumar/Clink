package org.example.clink.feature.home

data class HomeState(val count: Int = 0)

sealed interface HomeIntent {
    data object IncrementClicked : HomeIntent
}

sealed interface HomeEffect
