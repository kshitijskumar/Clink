package org.example.clink.feature.move

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.example.clink.core.FakeIdentityVerifier
import org.example.clink.core.auth.UnlockPrivateGroups
import org.example.clink.data.links.FakeGroupStore
import org.example.clink.data.links.GroupColour
import org.example.clink.data.links.LinkGroup
import org.example.clink.data.links.ObserveVisibleLibrary
import org.example.clink.data.links.PrivacyLock
import org.example.clink.data.links.SavedLink
import org.example.clink.data.links.SavedLinkStore
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant
import org.example.clink.data.links.observeVisibleLibraryOf

private class FakeSavedLinkStore : SavedLinkStore {
    val links = MutableStateFlow<List<SavedLink>>(emptyList())
    var silent = false
    val moveCalls = mutableListOf<Pair<String, String?>>()

    override fun watchAll(): Flow<List<SavedLink>> = if (silent) emptyFlow() else links

    override suspend fun findByUrl(url: String): SavedLink? = links.value.firstOrNull { it.url == url }

    override suspend fun setRead(url: String, read: Boolean) = error("not used")

    override suspend fun move(url: String, groupId: String?) {
        moveCalls += url to groupId
        links.value = links.value.map { if (it.url == url) it.copy(groupId = groupId) else it }
    }

    override suspend fun delete(url: String) = error("not used")

    override suspend fun setNote(url: String, note: String?) = error("not used")

    override suspend fun save(
        url: String,
        title: String,
        domain: String,
        senderApp: String?,
        groupId: String?,
        note: String?,
        privateAsNew: Boolean,
    ) = error("not used")
}

@OptIn(ExperimentalCoroutinesApi::class)
class GroupPickerViewModelTest {
    private val url = "https://example.com/a"
    private val store = FakeSavedLinkStore()
    private val groupStore = FakeGroupStore()
    private val lock = PrivacyLock()
    private val verifier = FakeIdentityVerifier()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun link(u: String, groupId: String?) = SavedLink(
        u, "Some title", "blog.example.dev", null, groupId, null, Instant.parse("2026-11-24T10:00:00Z"), false,
    )

    private fun pickerOf(library: ObserveVisibleLibrary = observeVisibleLibraryOf(store, groupStore, lock)) =
        GroupPickerViewModel(url, store, library, UnlockPrivateGroups(lock, verifier))

    private fun TestScope.newViewModel(groupId: String? = "dev-reads"): GroupPickerViewModel {
        store.links.value = listOf(
            link(url, groupId),
            link("b", "dev-reads"),
            link("c", "recipes"),
            link("d", "recipes"),
        )
        val vm = pickerOf(observeVisibleLibraryOf(store))
        advanceUntilIdle()
        return vm
    }

    private fun TestScope.send(vm: GroupPickerViewModel, intent: GroupPickerIntent) {
        vm.onIntent(intent)
        advanceUntilIdle()
    }

    private fun TestScope.drainEffects(vm: GroupPickerViewModel): List<GroupPickerEffect> {
        val effects = mutableListOf<GroupPickerEffect>()
        val job = launch { vm.effects.collect { effects += it } }
        advanceUntilIdle()
        job.cancel()
        return effects
    }

    private fun GroupPickerViewModel.allRows() = state.value.rows + listOfNotNull(state.value.inbox)

    private fun GroupPickerViewModel.selectedId() = allRows().single { it.selected }.groupId

    @Test
    fun rowsAreGroupsInOrderThenInbox() = runTest {
        val vm = newViewModel()
        val s = vm.state.value
        assertEquals(listOf("Dev reads", "Games", "Recipes", "Inbox"), vm.allRows().map { it.name })
        assertEquals(listOf('D', 'G', 'R', 'I'), vm.allRows().map { it.letter })
        assertEquals(listOf(GroupColour.Blue, GroupColour.Mint, GroupColour.Peach, null), vm.allRows().map { it.colour })
        assertEquals("Some title", s.title)
        assertEquals("Keep in Dev reads", s.cta)
        assertEquals("Current group · 2 links", s.rows.single { it.name == "Dev reads" }.subtitle)
    }

    @Test
    fun letterFollowsGroupMark() = runTest {
        val groupStore = FakeGroupStore(
            listOf(
                LinkGroup("a", "2048 game", GroupColour.Blue),
                LinkGroup("b", "🎮", GroupColour.Rose),
            ),
        )
        store.links.value = listOf(link(url, "a"))
        val vm = pickerOf(observeVisibleLibraryOf(store, groupStore))
        advanceUntilIdle()
        assertEquals(listOf('G', '#', 'I'), vm.allRows().map { it.letter })
    }

    @Test
    fun subtitlesShowCurrentCountsAndNoGroup() = runTest {
        val vm = newViewModel()
        assertEquals(
            listOf("Current group · 2 links", "0 links", "2 links", "No group"),
            vm.allRows().map { it.subtitle },
        )
    }

    @Test
    fun singularLinkCount() = runTest {
        store.links.value = listOf(link(url, "games"))
        val vm = pickerOf(observeVisibleLibraryOf(store))
        advanceUntilIdle()
        assertEquals("Current group · 1 link", vm.state.value.rows.single { it.groupId == "games" }.subtitle)
    }

    @Test
    fun inboxLinkKeepsNoGroupSubtitleAndIsSelected() = runTest {
        val vm = newViewModel(groupId = null)
        val inbox = vm.state.value.inbox!!
        assertEquals("No group", inbox.subtitle)
        assertEquals(true, inbox.selected)
        assertEquals("Keep in Inbox", vm.state.value.cta)
    }

    @Test
    fun unknownGroupIsTreatedAsInbox() = runTest {
        val vm = newViewModel(groupId = "nope")
        assertEquals(null, vm.selectedId())
        assertEquals("Keep in Inbox", vm.state.value.cta)
    }

    @Test
    fun preselectsCurrentGroup() = runTest {
        val vm = newViewModel()
        assertEquals("dev-reads", vm.selectedId())
        assertEquals("Keep in Dev reads", vm.state.value.cta)
    }

    @Test
    fun pickAndConfirmDoNothingBeforeFirstEmission() = runTest {
        store.silent = true
        val vm = pickerOf(observeVisibleLibraryOf(store))
        advanceUntilIdle()
        send(vm, GroupPickerIntent.Pick("games"))
        send(vm, GroupPickerIntent.Confirm)
        assertEquals(emptyList(), store.moveCalls)
        assertEquals(emptyList(), drainEffects(vm))
    }

    @Test
    fun pickChangesCtaAndPickingCurrentRestoresKeep() = runTest {
        val vm = newViewModel()
        send(vm, GroupPickerIntent.Pick("games"))
        assertEquals("games", vm.selectedId())
        assertEquals("Move to Games", vm.state.value.cta)
        send(vm, GroupPickerIntent.Pick("dev-reads"))
        assertEquals("Keep in Dev reads", vm.state.value.cta)
    }

    @Test
    fun confirmOnCurrentGroupDoesNotMove() = runTest {
        val vm = newViewModel()
        send(vm, GroupPickerIntent.Confirm)
        assertEquals(emptyList(), store.moveCalls)
        assertEquals(listOf(GroupPickerEffect.Hide, GroupPickerEffect.Close), drainEffects(vm))
    }

    @Test
    fun confirmOnOtherGroupMovesAndShowsMessage() = runTest {
        val vm = newViewModel()
        send(vm, GroupPickerIntent.Pick("games"))
        send(vm, GroupPickerIntent.Confirm)
        assertEquals(listOf<Pair<String, String?>>(url to "games"), store.moveCalls)
        assertEquals(
            listOf(GroupPickerEffect.Hide, GroupPickerEffect.ShowMessage("Moved to Games"), GroupPickerEffect.Close),
            drainEffects(vm),
        )
    }

    @Test
    fun confirmOnInboxMovesToNull() = runTest {
        val vm = newViewModel()
        send(vm, GroupPickerIntent.Pick(null))
        assertEquals("Move to Inbox", vm.state.value.cta)
        send(vm, GroupPickerIntent.Confirm)
        assertEquals(listOf<Pair<String, String?>>(url to null), store.moveCalls)
        assertEquals(
            listOf(GroupPickerEffect.Hide, GroupPickerEffect.ShowMessage("Moved to Inbox"), GroupPickerEffect.Close),
            drainEffects(vm),
        )
    }

    @Test
    fun countsUpdateOnEmissionAndSelectionIsKept() = runTest {
        val vm = newViewModel()
        send(vm, GroupPickerIntent.Pick("games"))
        store.links.value = store.links.value + link("e", "games")
        advanceUntilIdle()
        assertEquals("games", vm.selectedId())
        assertEquals("1 link", vm.state.value.rows.single { it.groupId == "games" }.subtitle)
    }

    @Test
    fun linkRemovedWhileOpenCloses() = runTest {
        val vm = newViewModel()
        store.links.value = emptyList()
        advanceUntilIdle()
        assertEquals(listOf(GroupPickerEffect.Close), drainEffects(vm))
    }

    @Test
    fun dismissCloses() = runTest {
        val vm = newViewModel()
        send(vm, GroupPickerIntent.Dismiss)
        assertEquals(listOf(GroupPickerEffect.Close), drainEffects(vm))
    }

    private suspend fun TestScope.privateGames(id: String = "games"): GroupPickerViewModel {
        groupStore.setPrivate(id, true)
        store.links.value = listOf(link(url, "dev-reads"))
        val vm = pickerOf()
        advanceUntilIdle()
        return vm
    }

    private fun GroupPickerViewModel.rowIds() = allRows().map { it.groupId }

    @Test
    fun lockedPickerLeavesOutPrivateGroups() = runTest {
        assertEquals(listOf("dev-reads", "recipes", null), privateGames().rowIds())
    }

    @Test
    fun unlockedPickerListsPrivateGroups() = runTest {
        lock.unlock()
        assertEquals(listOf("dev-reads", "recipes", "games", null), privateGames().rowIds())
    }

    @Test
    fun lockingWithAPrivateSelectionReturnsToTheCurrentGroup() = runTest {
        lock.unlock()
        val vm = privateGames()
        send(vm, GroupPickerIntent.Pick("games"))
        lock.lock()
        advanceUntilIdle()
        assertEquals(listOf("dev-reads", "recipes", null), vm.rowIds())
        assertEquals("dev-reads", vm.selectedId())
        assertEquals("Keep in Dev reads", vm.state.value.cta)
        send(vm, GroupPickerIntent.Confirm)
        assertEquals(emptyList(), store.moveCalls)
    }

    @Test
    fun inboxSelectionSurvivesLockingAndOtherUpdates() = runTest {
        lock.unlock()
        val vm = privateGames()
        send(vm, GroupPickerIntent.Pick(null))
        lock.lock()
        advanceUntilIdle()
        store.links.value += link("e", "recipes")
        advanceUntilIdle()
        assertEquals(null, vm.selectedId())
        assertEquals("Move to Inbox", vm.state.value.cta)
    }

    @Test
    fun privateGroupsFollowPublicOnesByName() = runTest {
        groupStore.setPrivate("recipes", true)
        lock.unlock()
        val vm = privateGames("dev-reads")
        assertEquals(listOf("games", "dev-reads", "recipes", null), vm.rowIds())
        assertEquals(listOf(false, true, true, false), vm.allRows().map { it.isPrivate })
        assertFalse(vm.state.value.showLockedRow)
    }

    @Test
    fun lockedRowShowsOnlyWhileLockedWithAPrivateGroup() = runTest {
        assertFalse(newViewModel().state.value.showLockedRow)
        val vm = privateGames()
        assertTrue(vm.state.value.showLockedRow)
        groupStore.setPrivate("games", false)
        advanceUntilIdle()
        assertFalse(vm.state.value.showLockedRow)
    }

    @Test
    fun unlockingShowsPrivateGroupsAndKeepsThePick() = runTest {
        val vm = privateGames()
        send(vm, GroupPickerIntent.Pick("recipes"))
        send(vm, GroupPickerIntent.UnlockTapped)
        assertEquals(1, verifier.confirmCalls)
        assertFalse(vm.state.value.showLockedRow)
        assertEquals(listOf("dev-reads", "recipes", "games", null), vm.rowIds())
        assertEquals("recipes", vm.selectedId())
        assertEquals(emptyList(), drainEffects(vm))
    }

    @Test
    fun refusedCheckChangesNothingAndCanBeAskedAgain() = runTest {
        verifier.answer = false
        val vm = privateGames()
        val before = vm.state.value
        send(vm, GroupPickerIntent.UnlockTapped)
        assertEquals(before, vm.state.value)
        assertEquals(emptyList(), drainEffects(vm))
        send(vm, GroupPickerIntent.UnlockTapped)
        assertEquals(2, verifier.confirmCalls)
    }

    @Test
    fun noScreenLockOpensSetUpWithoutAsking() = runTest {
        verifier.setUp = false
        val vm = privateGames()
        send(vm, GroupPickerIntent.UnlockTapped)
        assertEquals(listOf(GroupPickerEffect.OpenSetUpLock), drainEffects(vm))
        assertEquals(0, verifier.confirmCalls)
        assertTrue(vm.state.value.showLockedRow)
        send(vm, GroupPickerIntent.ScreenLockSettingsTapped)
        assertEquals(1, verifier.settingsCalls)
    }

    @Test
    fun secondTapWhileCheckingDoesNotAskAgain() = runTest {
        val answer = CompletableDeferred<Boolean>()
        verifier.pending = answer
        val vm = privateGames()
        send(vm, GroupPickerIntent.UnlockTapped)
        send(vm, GroupPickerIntent.UnlockTapped)
        assertEquals(1, verifier.confirmCalls)
        answer.complete(true)
        advanceUntilIdle()
        assertFalse(vm.state.value.showLockedRow)
    }

    @Test
    fun movingToAPrivateGroupOnlyClosesThePicker() = runTest {
        val vm = privateGames()
        send(vm, GroupPickerIntent.UnlockTapped)
        send(vm, GroupPickerIntent.Pick("games"))
        send(vm, GroupPickerIntent.Confirm)
        assertEquals(listOf<Pair<String, String?>>(url to "games"), store.moveCalls)
        assertEquals(
            listOf(GroupPickerEffect.Hide, GroupPickerEffect.ShowMessage("Moved to Games"), GroupPickerEffect.Close),
            drainEffects(vm),
        )
    }
}
