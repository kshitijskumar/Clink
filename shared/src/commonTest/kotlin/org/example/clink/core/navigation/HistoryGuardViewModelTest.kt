package org.example.clink.core.navigation

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.example.clink.data.links.FakeGroupStore
import org.example.clink.data.links.LinksOnDelete
import org.example.clink.data.links.NoLinksStore
import org.example.clink.data.links.PrivacyLock
import org.example.clink.data.links.SavedLink
import org.example.clink.data.links.SavedLinkStore
import org.example.clink.data.links.observeVisibleLibraryOf
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

/** "recipes" is the private group; "secret" is its link. */
@OptIn(ExperimentalCoroutinesApi::class)
class HistoryGuardViewModelTest {
    private val groupStore = FakeGroupStore()
    private val lock = PrivacyLock()
    private val links = MutableStateFlow(listOf(link("secret", "recipes"), link("open", "games")))
    private val linkStore = object : SavedLinkStore by NoLinksStore {
        override fun watchAll() = links
    }
    private val effects = mutableListOf<HistoryGuardEffect>()
    private val fresh = HistoryGuardEffect.OpenFreshHome

    @BeforeTest
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun link(url: String, groupId: String?) =
        SavedLink(url, "t", "d", null, groupId, null, Instant.fromEpochMilliseconds(0), false)

    private fun TestScope.guard(unlocked: Boolean = false): HistoryGuardViewModel {
        if (unlocked) lock.unlock()
        val vm = HistoryGuardViewModel(observeVisibleLibraryOf(linkStore, groupStore, lock))
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.effects.collect { effects += it } }
        advanceUntilIdle()
        return vm
    }

    private suspend fun privateRecipes() = groupStore.setPrivate("recipes", true)

    private fun TestScope.history(
        vm: HistoryGuardViewModel,
        groups: Set<String> = emptySet(),
        urls: Set<String> = emptySet(),
    ) {
        vm.onIntent(HistoryGuardIntent.HistoryChanged(groups, urls))
        advanceUntilIdle()
    }

    private fun TestScope.lockNow() {
        lock.lock()
        advanceUntilIdle()
    }

    @Test
    fun uncheckedUntilTheHistoryArrives() = runTest {
        assertFalse(guard().state.value.checked)
    }

    @Test
    fun privateScreenAnywhereInTheHistoryRequestsOneFreshHome() = runTest {
        privateRecipes()
        val histories = listOf(
            setOf("recipes") to emptySet(),
            setOf("recipes", "games") to emptySet<String>(),
            emptySet<String>() to setOf("secret"),
            setOf("games") to setOf("open", "secret"),
        )
        for ((groups, urls) in histories) {
            effects.clear()
            val vm = guard(unlocked = true)
            history(vm, groups, urls)
            lockNow()
            history(vm, groups, urls)
            assertEquals(listOf<HistoryGuardEffect>(fresh), effects, "$groups $urls")
            vm.viewModelScope.cancel()
        }
    }

    @Test
    fun publicHistoryStays() = runTest {
        privateRecipes()
        val vm = guard(unlocked = true)
        history(vm, setOf("games"), setOf("open"))
        lockNow()
        assertTrue(vm.state.value.checked)
        assertEquals(emptyList(), effects)
    }

    @Test
    fun restoredOnAPrivateScreenStaysUncheckedUntilTheHistoryIsClean() = runTest {
        privateRecipes()
        val vm = guard()
        history(vm, setOf("recipes"))
        assertFalse(vm.state.value.checked)
        assertEquals(listOf<HistoryGuardEffect>(fresh), effects)
        history(vm)
        assertTrue(vm.state.value.checked)
    }

    @Test
    fun nothingHappensWhileUnlocked() = runTest {
        privateRecipes()
        val vm = guard(unlocked = true)
        history(vm, setOf("recipes"), setOf("secret"))
        assertTrue(vm.state.value.checked)
        assertEquals(emptyList(), effects)
    }

    @Test
    fun linkMovedToAPrivateGroupCountsOnlyOnceLocked() = runTest {
        privateRecipes()
        val vm = guard(unlocked = true)
        history(vm, urls = setOf("open"))
        links.value = listOf(link("open", "recipes"))
        advanceUntilIdle()
        assertEquals(emptyList(), effects)
        lockNow()
        assertEquals(listOf<HistoryGuardEffect>(fresh), effects)
    }

    @Test
    fun linkMovedToAPublicGroupNoLongerCounts() = runTest {
        privateRecipes()
        val vm = guard(unlocked = true)
        history(vm, urls = setOf("secret"))
        links.value = listOf(link("secret", "games"))
        advanceUntilIdle()
        lockNow()
        assertEquals(emptyList(), effects)
    }

    @Test
    fun privateGroupDeletedJustBeforeLockingStillCounts() = runTest {
        privateRecipes()
        val vm = guard(unlocked = true)
        history(vm, setOf("recipes"))
        groupStore.delete("recipes", LinksOnDelete.MoveToInbox)
        advanceUntilIdle()
        lockNow()
        assertEquals(listOf<HistoryGuardEffect>(fresh), effects)
    }

    @Test
    fun groupMadePublicNoLongerCounts() = runTest {
        privateRecipes()
        val vm = guard(unlocked = true)
        history(vm, setOf("recipes"))
        groupStore.setPrivate("recipes", false)
        advanceUntilIdle()
        lockNow()
        assertEquals(emptyList(), effects)
    }

    @Test
    fun aLaterLockRequestsAgainAfterACleanHistory() = runTest {
        privateRecipes()
        val vm = guard(unlocked = true)
        history(vm, setOf("recipes"))
        lockNow()
        history(vm)
        lock.unlock()
        history(vm, setOf("recipes"))
        lockNow()
        assertEquals(listOf<HistoryGuardEffect>(fresh, fresh), effects)
    }
}
