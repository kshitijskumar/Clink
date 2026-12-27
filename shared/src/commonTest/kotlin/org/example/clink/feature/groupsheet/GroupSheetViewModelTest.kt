package org.example.clink.feature.groupsheet

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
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
import org.example.clink.data.links.DeletedGroup
import org.example.clink.data.links.GroupStore
import org.example.clink.data.links.LinksOnDelete
import org.example.clink.data.links.PrivacyLock
import org.example.clink.data.links.TestGroups
import org.example.clink.data.links.LinkGroup
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.example.clink.data.links.observeVisibleLibraryOf

@OptIn(ExperimentalCoroutinesApi::class)
class GroupSheetViewModelTest {
    private val groupStore = FakeGroupStore()
    private val lock = PrivacyLock()
    private val seed = 7
    private val verifier = FakeIdentityVerifier()
    private val unlock = UnlockPrivateGroups(lock, verifier)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.newViewModel(mode: GroupSheetMode = GroupSheetMode.Create): GroupSheetViewModel {
        val vm = GroupSheetViewModel(mode, observeVisibleLibraryOf(groups = groupStore, lock = lock), groupStore, Random(seed), unlock)
        advanceUntilIdle()
        return vm
    }

    private fun TestScope.send(vm: GroupSheetViewModel, intent: GroupSheetIntent) {
        vm.onIntent(intent)
        advanceUntilIdle()
    }

    private fun TestScope.type(vm: GroupSheetViewModel, text: String) = send(vm, GroupSheetIntent.NameChanged(text))

    private fun TestScope.effectsOf(vm: GroupSheetViewModel): List<GroupSheetEffect> {
        val received = mutableListOf<GroupSheetEffect>()
        val job = launch { vm.effects.collect { received += it } }
        advanceUntilIdle()
        job.cancel()
        return received
    }

    @Test
    fun createStartsWithRandomColourAndCreateWording() = runTest {
        val vm = newViewModel()
        val s = vm.state.value
        assertEquals(GroupColour.entries.random(Random(seed)), s.draft.colour)
        assertEquals("New group", s.title)
        assertEquals("Create group", s.cta)
        assertEquals("", s.draft.name)
        assertTrue(s.loaded)
        assertFalse(s.canSubmit)
    }

    @Test
    fun defaultColourFollowsTheInjectedRandom() = runTest {
        (1..6).forEach { seed ->
            val vm = GroupSheetViewModel(GroupSheetMode.Create, observeVisibleLibraryOf(groups = groupStore), groupStore, Random(seed), unlock)
            advanceUntilIdle()
            assertEquals(GroupColour.entries.random(Random(seed)), vm.state.value.draft.colour, "seed $seed")
        }
    }

    @Test
    fun blankOrSpacesOnlyNamesDisableSubmit() = runTest {
        val vm = newViewModel()
        type(vm, "")
        assertFalse(vm.state.value.canSubmit)
        type(vm, "   ")
        assertFalse(vm.state.value.canSubmit)
        type(vm, "Books")
        assertTrue(vm.state.value.canSubmit)
    }

    @Test
    fun nameIsTrimmedWhenStored() = runTest {
        val vm = newViewModel()
        type(vm, " Books ")
        send(vm, GroupSheetIntent.Submit)
        assertEquals("Books", groupStore.createCalls.single().first)
    }

    @Test
    fun inputLongerThanFortyIsCutToForty() = runTest {
        val vm = newViewModel()
        type(vm, "x".repeat(55))
        assertEquals("x".repeat(40), vm.state.value.draft.name)
    }

    @Test
    fun capDoesNotSplitASurrogatePair() = runTest {
        val vm = newViewModel()
        type(vm, "a".repeat(39) + "\uD83D\uDE00")
        assertEquals("a".repeat(39), vm.state.value.draft.name)
    }

    @Test
    fun markFollowsFirstLetter() = runTest {
        val vm = newViewModel()
        listOf("games" to 'G', "2048 game" to 'G', "🎮" to '#', "" to '#', "élan" to 'É').forEach { (name, mark) ->
            type(vm, name)
            assertEquals(mark, vm.state.value.mark, name)
        }
    }

    @Test
    fun duplicateIgnoringCaseShowsErrorAndBlocksSubmit() = runTest {
        val vm = newViewModel()
        type(vm, "recipes")
        assertEquals("You already have a group called Recipes", vm.state.value.error)
        assertFalse(vm.state.value.canSubmit)
        type(vm, "recipes2")
        assertNull(vm.state.value.error)
        assertTrue(vm.state.value.canSubmit)
    }

    @Test
    fun createSuccessStoresTrimmedNameAndOpensGroup() = runTest {
        val vm = newViewModel()
        type(vm, "Books ")
        send(vm, GroupSheetIntent.ColourPicked(GroupColour.Rose))
        send(vm, GroupSheetIntent.Submit)
        assertEquals(listOf("Books" to GroupColour.Rose), groupStore.createCalls)
        assertNull(vm.state.value.error)
        assertEquals(listOf<GroupSheetEffect>(GroupSheetEffect.OpenGroup("new-group")), effectsOf(vm))
    }

    @Test
    fun createFailureKeepsSheetOpenWithoutMessage() = runTest {
        groupStore.failWrites = true
        val vm = newViewModel()
        type(vm, "Books")
        send(vm, GroupSheetIntent.Submit)
        assertEquals(emptyList(), effectsOf(vm))
        assertTrue(vm.state.value.canSubmit)
        assertNull(vm.state.value.error)
    }

    @Test
    fun editFailureKeepsSheetOpenWithoutMessage() = runTest {
        groupStore.failWrites = true
        val vm = newViewModel(GroupSheetMode.Edit("recipes"))
        type(vm, "Cooking")
        send(vm, GroupSheetIntent.Submit)
        assertEquals(1, groupStore.updateCalls.size)
        assertEquals(emptyList(), effectsOf(vm))
        assertTrue(vm.state.value.canSubmit)
        assertNull(vm.state.value.error)
    }

    @Test
    fun doubleSubmitCallsStoreOnce() = runTest {
        val vm = newViewModel()
        type(vm, "Books")
        vm.onIntent(GroupSheetIntent.Submit)
        vm.onIntent(GroupSheetIntent.Submit)
        advanceUntilIdle()
        assertEquals(1, groupStore.createCalls.size)
    }

    @Test
    fun editIsPrefilledAndNeedsAChange() = runTest {
        val vm = newViewModel(GroupSheetMode.Edit("recipes"))
        val s = vm.state.value
        assertEquals("Edit group", s.title)
        assertEquals("Save", s.cta)
        assertEquals("Recipes", s.draft.name)
        assertEquals(GroupColour.Peach, s.draft.colour)
        assertFalse(s.canSubmit)
        type(vm, "Recipes ")
        assertFalse(vm.state.value.canSubmit)
        type(vm, "Recipes!")
        assertTrue(vm.state.value.canSubmit)
        type(vm, "Recipes")
        send(vm, GroupSheetIntent.ColourPicked(GroupColour.Mint))
        assertTrue(vm.state.value.canSubmit)
    }

    @Test
    fun editAllowsCaseOnlyRenameAndBlocksOtherGroupsName() = runTest {
        val vm = newViewModel(GroupSheetMode.Edit("recipes"))
        type(vm, "RECIPES")
        assertNull(vm.state.value.error)
        assertTrue(vm.state.value.canSubmit)
        type(vm, "games")
        assertEquals("You already have a group called Games", vm.state.value.error)
        assertFalse(vm.state.value.canSubmit)
    }

    @Test
    fun editSuccessUpdatesAndCloses() = runTest {
        val vm = newViewModel(GroupSheetMode.Edit("recipes"))
        type(vm, " Cooking ")
        send(vm, GroupSheetIntent.ColourPicked(GroupColour.Lilac))
        send(vm, GroupSheetIntent.Submit)
        assertEquals(listOf(Triple("recipes", "Cooking", GroupColour.Lilac)), groupStore.updateCalls)
        assertEquals(listOf<GroupSheetEffect>(GroupSheetEffect.Close), effectsOf(vm))
    }

    @Test
    fun dismissClosesAndTouchesNothing() = runTest {
        val vm = newViewModel()
        type(vm, "Books")
        send(vm, GroupSheetIntent.Dismiss)
        assertEquals(listOf<GroupSheetEffect>(GroupSheetEffect.Close), effectsOf(vm))
        assertEquals(emptyList(), groupStore.createCalls)
        assertEquals(emptyList(), groupStore.updateCalls)
    }

    private class GatedGroupStore : GroupStore {
        val gate = CompletableDeferred<Unit>()
        var fail = false
        var createCalls = 0
        var updateCalls = 0

        override fun watchAll(): Flow<List<LinkGroup>> = flowOf(TestGroups)

        override suspend fun create(name: String, colour: GroupColour, isPrivate: Boolean): String {
            createCalls++
            gate.await()
            if (fail) error("write failed")
            return "made"
        }

        override suspend fun update(id: String, name: String, colour: GroupColour) {
            updateCalls++
            gate.await()
            if (fail) error("write failed")
        }

        override suspend fun setPrivate(id: String, isPrivate: Boolean) = error("not used")

        override suspend fun delete(id: String, linksOnDelete: LinksOnDelete): DeletedGroup? = error("not used")

        override suspend fun restore(deleted: DeletedGroup) = error("not used")
    }

    private fun TestScope.gatedViewModel(store: GatedGroupStore, mode: GroupSheetMode): GroupSheetViewModel {
        val vm = GroupSheetViewModel(mode, observeVisibleLibraryOf(groups = store), store, Random(seed), unlock)
        advanceUntilIdle()
        return vm
    }

    @Test
    fun dismissDuringCreateThenSuccessOpensTheGroup() = runTest {
        val store = GatedGroupStore()
        val vm = gatedViewModel(store, GroupSheetMode.Create)
        type(vm, "Books")
        send(vm, GroupSheetIntent.Submit)
        send(vm, GroupSheetIntent.Dismiss)
        store.gate.complete(Unit)
        assertEquals(listOf<GroupSheetEffect>(GroupSheetEffect.OpenGroup("made")), effectsOf(vm))
        assertEquals(1, store.createCalls)
    }

    @Test
    fun dismissDuringCreateThenFailureCloses() = runTest {
        val store = GatedGroupStore().apply { fail = true }
        val vm = gatedViewModel(store, GroupSheetMode.Create)
        type(vm, "Books")
        send(vm, GroupSheetIntent.Submit)
        send(vm, GroupSheetIntent.Dismiss)
        store.gate.complete(Unit)
        assertEquals(listOf<GroupSheetEffect>(GroupSheetEffect.Close), effectsOf(vm))
        assertEquals(1, store.createCalls)
    }

    @Test
    fun submitAfterDismissCreatesNothing() = runTest {
        val vm = newViewModel()
        type(vm, "Books")
        send(vm, GroupSheetIntent.Dismiss)
        send(vm, GroupSheetIntent.Submit)
        assertEquals(listOf<GroupSheetEffect>(GroupSheetEffect.Close), effectsOf(vm))
        assertEquals(emptyList(), groupStore.createCalls)
    }

    @Test
    fun submitAfterDismissedFailedCreateCreatesNothingMore() = runTest {
        val store = GatedGroupStore().apply { fail = true }
        val vm = gatedViewModel(store, GroupSheetMode.Create)
        type(vm, "Books")
        send(vm, GroupSheetIntent.Submit)
        send(vm, GroupSheetIntent.Dismiss)
        store.gate.complete(Unit)
        send(vm, GroupSheetIntent.NameChanged("Books 2"))
        send(vm, GroupSheetIntent.Submit)
        assertEquals(listOf<GroupSheetEffect>(GroupSheetEffect.Close), effectsOf(vm))
        assertEquals(1, store.createCalls)
    }

    @Test
    fun dismissDuringEditThenFailureCloses() = runTest {
        val store = GatedGroupStore().apply { fail = true }
        val vm = gatedViewModel(store, GroupSheetMode.Edit("recipes"))
        type(vm, "Cooking")
        send(vm, GroupSheetIntent.Submit)
        send(vm, GroupSheetIntent.Dismiss)
        store.gate.complete(Unit)
        assertEquals(listOf<GroupSheetEffect>(GroupSheetEffect.Close), effectsOf(vm))
        assertEquals(1, store.updateCalls)
    }

    @Test
    fun dismissDuringEditThenSuccessCloses() = runTest {
        val store = GatedGroupStore()
        val vm = gatedViewModel(store, GroupSheetMode.Edit("recipes"))
        type(vm, "Cooking")
        send(vm, GroupSheetIntent.Submit)
        send(vm, GroupSheetIntent.Dismiss)
        store.gate.complete(Unit)
        assertEquals(listOf<GroupSheetEffect>(GroupSheetEffect.Close), effectsOf(vm))
        assertEquals(1, store.updateCalls)
    }

    @Test
    fun groupCreatedElsewhereWhileOpenTriggersDuplicateCheck() = runTest {
        val vm = newViewModel()
        type(vm, "Books")
        assertTrue(vm.state.value.canSubmit)
        groupStore.groups.value += LinkGroup("x", "books", GroupColour.Stone)
        advanceUntilIdle()
        assertEquals("You already have a group called books", vm.state.value.error)
        assertFalse(vm.state.value.canSubmit)
    }

    @Test
    fun hiddenNameCanBeUsedForANewGroupAndARenameWhileLocked() = runTest {
        groupStore.setPrivate("games", true)
        for (mode in listOf(GroupSheetMode.Create, GroupSheetMode.Edit("recipes"))) {
            val vm = newViewModel(mode)
            type(vm, "games")
            assertNull(vm.state.value.error)
            assertTrue(vm.state.value.canSubmit)
        }
    }

    @Test
    fun privateNameIsBlockedWhileUnlockedAndTheErrorGoesOnLocking() = runTest {
        groupStore.setPrivate("games", true)
        lock.unlock()
        val vm = newViewModel()
        type(vm, "games")
        assertEquals("You already have a group called Games", vm.state.value.error)
        assertFalse(vm.state.value.canSubmit)
        lock.lock()
        advanceUntilIdle()
        assertNull(vm.state.value.error)
        assertTrue(vm.state.value.canSubmit)
    }

    @Test
    fun duplicateCanBeRecolouredWithoutRenaming() = runTest {
        groupStore.groups.value += LinkGroup("twin", "Recipes", GroupColour.Stone)
        for (name in listOf("Recipes", " recipes ")) {
            val vm = newViewModel(GroupSheetMode.Edit("recipes"))
            type(vm, name)
            send(vm, GroupSheetIntent.ColourPicked(GroupColour.Mint))
            assertNull(vm.state.value.error)
            assertTrue(vm.state.value.canSubmit)
        }
    }

    private val madePrivate = "Books is private. Pull down on Home to open it."

    private fun TestScope.privateDraft(name: String = "Books"): GroupSheetViewModel {
        val vm = newViewModel()
        type(vm, name)
        send(vm, GroupSheetIntent.PrivateSwitched(true))
        return vm
    }

    @Test
    fun theSwitchChangesTheButtonAndAsksNothingUntilCreate() = runTest {
        val vm = privateDraft()

        assertTrue(vm.state.value.showPrivateSwitch)
        assertTrue(vm.state.value.draft.isPrivate)
        assertEquals("Create private group", vm.state.value.cta)
        assertEquals(0, verifier.confirmCalls)
        send(vm, GroupSheetIntent.PrivateSwitched(false))
        assertEquals("Create group", vm.state.value.cta)
    }

    @Test
    fun aYesCreatesThePrivateGroupThenShowsTheMessageAndOpensIt() = runTest {
        val vm = privateDraft(" Books ")

        send(vm, GroupSheetIntent.Submit)

        assertTrue(groupStore.groups.value.last().isPrivate)
        assertEquals(1, verifier.confirmCalls)
        assertEquals(
            listOf(GroupSheetEffect.ShowLongMessage(madePrivate), GroupSheetEffect.OpenGroup("new-group")),
            effectsOf(vm),
        )
    }

    @Test
    fun aPublicGroupIsCreatedWithoutACheckOrMessage() = runTest {
        val vm = newViewModel()
        type(vm, "Books")

        send(vm, GroupSheetIntent.Submit)

        assertFalse(groupStore.groups.value.last().isPrivate)
        assertEquals(0, verifier.confirmCalls)
        assertEquals(listOf<GroupSheetEffect>(GroupSheetEffect.OpenGroup("new-group")), effectsOf(vm))
    }

    @Test
    fun aNoKeepsEveryField() = runTest {
        verifier.answer = false
        val vm = privateDraft()
        val before = vm.state.value

        send(vm, GroupSheetIntent.Submit)

        assertEquals(before, vm.state.value)
        assertEquals(emptyList(), groupStore.createCalls)
        assertEquals(emptyList(), effectsOf(vm))
        assertNull(lock.session.value)
    }

    @Test
    fun withoutAScreenLockTheSwitchStaysOffAndTheSetUpSheetOpens() = runTest {
        verifier.setUp = false

        val vm = privateDraft()

        assertFalse(vm.state.value.draft.isPrivate)
        assertEquals("Create group", vm.state.value.cta)
        assertEquals(listOf<GroupSheetEffect>(GroupSheetEffect.OpenSetUpLock), effectsOf(vm))
        send(vm, GroupSheetIntent.ScreenLockSettingsTapped)
        assertEquals(1, verifier.settingsCalls)
        assertEquals("Books", vm.state.value.draft.name)
    }

    @Test
    fun aScreenLockRemovedBeforeCreateOpensTheSetUpSheet() = runTest {
        val vm = privateDraft()
        verifier.setUp = false

        send(vm, GroupSheetIntent.Submit)

        assertEquals(listOf<GroupSheetEffect>(GroupSheetEffect.OpenSetUpLock), effectsOf(vm))
        assertEquals(emptyList(), groupStore.createCalls)
        assertEquals(0, verifier.confirmCalls)
        assertTrue(vm.state.value.draft.isPrivate)
        assertTrue(vm.state.value.canSubmit)
    }

    @Test
    fun whileUnlockedCreatingAPrivateGroupAsksNothing() = runTest {
        lock.unlock()
        val vm = privateDraft()

        send(vm, GroupSheetIntent.Submit)

        assertEquals(0, verifier.confirmCalls)
        assertTrue(groupStore.groups.value.last().isPrivate)
    }

    private fun hideRecipes() {
        groupStore.groups.value = TestGroups.map { if (it.id == "recipes") it.copy(isPrivate = true) else it }
    }

    @Test
    fun aHiddenNameRevealedByTheCheckDoesNotStopTheCreate() = runTest {
        hideRecipes()
        verifier.pending = CompletableDeferred()
        val vm = privateDraft("Recipes")
        send(vm, GroupSheetIntent.Submit)

        verifier.pending?.complete(true)
        advanceUntilIdle()

        assertEquals("Recipes", groupStore.createCalls.single().first)
        assertNull(vm.state.value.error)
    }

    @Test
    fun aHiddenNameIsBlockedOnceAlreadyUnlocked() = runTest {
        hideRecipes()
        lock.unlock()

        val vm = privateDraft("Recipes")

        assertEquals("You already have a group called Recipes", vm.state.value.error)
        assertFalse(vm.state.value.canSubmit)
    }

    @Test
    fun aCreateThatFailsAfterTheCheckKeepsTheSheet() = runTest {
        groupStore.failWrites = true
        val vm = privateDraft()

        send(vm, GroupSheetIntent.Submit)

        assertEquals("Books", vm.state.value.draft.name)
        assertTrue(vm.state.value.draft.isPrivate)
        assertTrue(vm.state.value.canSubmit)
        assertEquals(emptyList(), effectsOf(vm))
    }

    @Test
    fun whileTheCheckRunsNothingElseCanBeSubmittedOrSwitched() = runTest {
        verifier.pending = CompletableDeferred()
        val vm = privateDraft()

        send(vm, GroupSheetIntent.Submit)
        send(vm, GroupSheetIntent.Submit)
        send(vm, GroupSheetIntent.PrivateSwitched(false))

        assertEquals(1, verifier.confirmCalls)
        assertTrue(vm.state.value.draft.isPrivate)
    }

    @Test
    fun aDismissDuringARefusedCheckClosesTheSheet() = runTest {
        verifier.pending = CompletableDeferred()
        val vm = privateDraft()
        send(vm, GroupSheetIntent.Submit)
        send(vm, GroupSheetIntent.Dismiss)

        verifier.pending?.complete(false)
        advanceUntilIdle()

        assertEquals(listOf<GroupSheetEffect>(GroupSheetEffect.Close), effectsOf(vm))
    }

    @Test
    fun editingHasNoSwitchAndKeepsThePrivacy() = runTest {
        hideRecipes()
        lock.unlock()
        val vm = newViewModel(GroupSheetMode.Edit("recipes"))
        assertFalse(vm.state.value.showPrivateSwitch)
        assertTrue(vm.state.value.draft.isPrivate)
        assertEquals("Save", vm.state.value.cta)
        send(vm, GroupSheetIntent.PrivateSwitched(false))
        type(vm, "Food")

        send(vm, GroupSheetIntent.Submit)

        assertTrue(groupStore.groups.value.first { it.id == "recipes" }.isPrivate)
        assertEquals(0, verifier.confirmCalls)
    }
}
