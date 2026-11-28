package org.example.clink.core.mvi

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

private data class CounterState(val count: Int = 0)

private sealed interface CounterIntent {
    data object Increment : CounterIntent
    data object Ping : CounterIntent
}

private sealed interface CounterEffect {
    data object Pinged : CounterEffect
}

private class CounterViewModel :
    MviViewModel<CounterState, CounterIntent, CounterEffect>(CounterState()) {
    override suspend fun handleIntent(intent: CounterIntent) {
        when (intent) {
            CounterIntent.Increment -> setState { copy(count = count + 1) }
            CounterIntent.Ping -> sendEffect(CounterEffect.Pinged)
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class MviViewModelTest {
    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun initialStateIsExposed() = runTest {
        val viewModel = CounterViewModel()

        assertEquals(CounterState(), viewModel.state.value)
    }

    @Test
    fun intentUpdatesState() = runTest {
        val viewModel = CounterViewModel()

        viewModel.onIntent(CounterIntent.Increment)
        advanceUntilIdle()

        assertEquals(1, viewModel.state.value.count)
    }

    @Test
    fun intentEmitsEffectToCollector() = runTest {
        val viewModel = CounterViewModel()
        val received = mutableListOf<CounterEffect>()
        val job = launch { viewModel.effects.collect { received += it } }
        advanceUntilIdle()

        viewModel.onIntent(CounterIntent.Ping)
        advanceUntilIdle()

        assertEquals(listOf<CounterEffect>(CounterEffect.Pinged), received)
        job.cancel()
    }

    @Test
    fun effectSentBeforeCollectionIsDelivered() = runTest {
        val viewModel = CounterViewModel()

        viewModel.onIntent(CounterIntent.Ping)
        advanceUntilIdle()

        assertEquals(CounterEffect.Pinged, viewModel.effects.first())
    }
}
