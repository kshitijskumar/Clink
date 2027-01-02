package org.example.clink.feature.deletegroup

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.example.clink.data.links.DeletedGroup
import org.example.clink.data.links.GroupUndo
import org.example.clink.data.links.GroupUndoHolder
import org.example.clink.data.links.FakeGroupStore
import org.example.clink.data.links.GroupStore
import org.example.clink.data.links.LinkGroup
import org.example.clink.data.links.LinksOnDelete
import org.example.clink.data.links.PrivacyLock
import org.example.clink.data.links.SavedLink
import org.example.clink.data.links.SavedLinkStore
import org.example.clink.data.links.TestGroups
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import org.example.clink.data.links.observeVisibleLibraryOf

private class LinksOnlyStore : SavedLinkStore {
    val links = MutableStateFlow<List<SavedLink>>(emptyList())
    override fun watchAll(): Flow<List<SavedLink>> = links
    override suspend fun findByUrl(url: String): SavedLink? = error("not used")
    override suspend fun setRead(url: String, read: Boolean) = error("not used")
    override suspend fun move(url: String, groupId: String?) = error("not used")
    override suspend fun delete(url: String) = error("not used")
    override suspend fun setNote(url: String, note: String?) = error("not used")
    override suspend fun save(
        url: String, title: String, domain: String, senderApp: String?, groupId: String?, note: String?,
        privateAsNew: Boolean,
    ) = error("not used")
}

@OptIn(ExperimentalCoroutinesApi::class)
class DeleteGroupViewModelTest {
    private val groupStore = FakeGroupStore()
    private val links = LinksOnlyStore()
    private val lock = PrivacyLock()
    private val holder = GroupUndoHolder(lock)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun link(url: String, groupId: String? = "recipes") =
        SavedLink(url, "t", "example.com", null, groupId, null, Instant.fromEpochMilliseconds(0), false)

    private fun TestScope.newViewModel(
        count: Int = 3,
        store: GroupStore = groupStore,
        groupId: String = "recipes",
    ): DeleteGroupViewModel {
        links.links.value = List(count) { link("u$it") } + link("other", "games")
        val vm = DeleteGroupViewModel(groupId, observeVisibleLibraryOf(links, groupStore, lock), store, holder)
        advanceUntilIdle()
        return vm
    }

    private fun TestScope.send(vm: DeleteGroupViewModel, intent: DeleteGroupIntent) {
        vm.onIntent(intent)
        advanceUntilIdle()
    }

    private fun TestScope.effectsOf(vm: DeleteGroupViewModel): List<DeleteGroupEffect> {
        val received = mutableListOf<DeleteGroupEffect>()
        val job = launch { vm.effects.collect { received += it } }
        advanceUntilIdle()
        job.cancel()
        return received
    }

    @Test
    fun groupWithLinksAsksWhatToDoWithThem() = runTest {
        val s = newViewModel(3).state.value
        assertTrue(s.loaded)
        assertEquals("Delete “Recipes”?", s.title)
        assertEquals("It has 3 links. What should happen to them?", s.question)
        assertEquals("Removes the group and all 3 links.", s.deleteLinksHint)
        assertEquals(LinksOnDelete.MoveToInbox, s.choice)
        assertEquals("Delete group", s.confirmLabel)
        assertFalse(s.busy)
    }

    @Test
    fun oneLinkIsSingular() = runTest {
        val s = newViewModel(1).state.value
        assertEquals("It has 1 link. What should happen to them?", s.question)
        assertEquals("Removes the group and 1 link.", s.deleteLinksHint)
    }

    @Test
    fun pickingChangesTheLabel() = runTest {
        val vm = newViewModel(3)
        send(vm, DeleteGroupIntent.ChoicePicked(LinksOnDelete.Delete))
        assertEquals("Delete all", vm.state.value.confirmLabel)
        assertEquals(LinksOnDelete.Delete, vm.state.value.choice)
        send(vm, DeleteGroupIntent.ChoicePicked(LinksOnDelete.MoveToInbox))
        assertEquals("Delete group", vm.state.value.confirmLabel)
    }

    @Test
    fun emptyGroupIsAPlainConfirm() = runTest {
        val s = newViewModel(0).state.value
        assertNull(s.question)
        assertNull(s.deleteLinksHint)
        assertEquals("Delete", s.confirmLabel)
    }

    @Test
    fun confirmDeletesWithEachChoiceAndHandsOffTheResult() = runTest {
        for (mode in LinksOnDelete.entries) {
            holder.take()
            groupStore.deleteCalls.clear()
            groupStore.groups.value = TestGroups
            val vm = newViewModel(3)
            send(vm, DeleteGroupIntent.ChoicePicked(mode))
            send(vm, DeleteGroupIntent.Confirm)
            assertEquals(listOf("recipes" to mode), groupStore.deleteCalls)
            assertEquals("recipes", holder.pending.first()?.group?.id)
            assertEquals(mode, (holder.pending.first() as? GroupUndo.Delete)?.deleted?.linksOnDelete)
            assertEquals(listOf<DeleteGroupEffect>(DeleteGroupEffect.Deleted), effectsOf(vm))
        }
    }

    @Test
    fun dismissClosesWithoutTouchingTheStore() = runTest {
        val vm = newViewModel()
        send(vm, DeleteGroupIntent.Dismiss)
        assertEquals(listOf<DeleteGroupEffect>(DeleteGroupEffect.Close), effectsOf(vm))
        assertEquals(emptyList(), groupStore.deleteCalls)
        assertNull(holder.pending.first())
    }

    @Test
    fun failedDeleteSendsNothingAndAllowsRetry() = runTest {
        val vm = newViewModel()
        groupStore.failWrites = true
        send(vm, DeleteGroupIntent.Confirm)
        assertEquals(emptyList(), effectsOf(vm))
        assertNull(holder.pending.first())
        assertFalse(vm.state.value.busy)
        groupStore.failWrites = false
        send(vm, DeleteGroupIntent.Confirm)
        assertEquals(2, groupStore.deleteCalls.size)
        assertEquals(listOf<DeleteGroupEffect>(DeleteGroupEffect.Deleted), effectsOf(vm))
    }

    private class GatedStore(val inner: FakeGroupStore) : GroupStore by inner {
        val gate = CompletableDeferred<Unit>()
        var fail = false
        override suspend fun delete(id: String, linksOnDelete: LinksOnDelete): DeletedGroup? {
            inner.deleteCalls += id to linksOnDelete
            gate.await()
            if (fail) error("write failed")
            val group = inner.groups.value.first { it.id == id }
            inner.groups.value = inner.groups.value.filterNot { it.id == id }
            return DeletedGroup(group, Instant.fromEpochMilliseconds(0), linksOnDelete, emptyList())
        }
    }

    @Test
    fun repeatDismissSendsOneClose() = runTest {
        val vm = newViewModel()
        send(vm, DeleteGroupIntent.Dismiss)
        send(vm, DeleteGroupIntent.Dismiss)
        assertEquals(listOf<DeleteGroupEffect>(DeleteGroupEffect.Close), effectsOf(vm))
    }

    @Test
    fun confirmAfterCloseMakesNoStoreCall() = runTest {
        val vm = newViewModel()
        send(vm, DeleteGroupIntent.Dismiss)
        send(vm, DeleteGroupIntent.Confirm)
        assertEquals(emptyList(), groupStore.deleteCalls)
        assertEquals(listOf<DeleteGroupEffect>(DeleteGroupEffect.Close), effectsOf(vm))
    }

    @Test
    fun confirmAfterDeletedMakesNoSecondStoreCall() = runTest {
        val vm = newViewModel()
        send(vm, DeleteGroupIntent.Confirm)
        send(vm, DeleteGroupIntent.Confirm)
        send(vm, DeleteGroupIntent.Dismiss)
        assertEquals(1, groupStore.deleteCalls.size)
        assertEquals(listOf<DeleteGroupEffect>(DeleteGroupEffect.Deleted), effectsOf(vm))
    }

    @Test
    fun confirmBeforeTheGroupLoadsMakesNoStoreCall() = runTest {
        val silent = object : GroupStore by groupStore {
            override fun watchAll(): Flow<List<LinkGroup>> = emptyFlow()
        }
        val vm = DeleteGroupViewModel("recipes", observeVisibleLibraryOf(links, silent, lock), groupStore, holder)
        send(vm, DeleteGroupIntent.Confirm)
        assertFalse(vm.state.value.loaded)
        assertEquals(emptyList(), groupStore.deleteCalls)
    }

    @Test
    fun emptyGroupConfirmDeletesAndSendsDeleted() = runTest {
        val vm = newViewModel(0)
        send(vm, DeleteGroupIntent.Confirm)
        assertEquals(1, groupStore.deleteCalls.size)
        assertEquals("recipes", holder.pending.first()?.group?.id)
        assertEquals(listOf<DeleteGroupEffect>(DeleteGroupEffect.Deleted), effectsOf(vm))
    }

    @Test
    fun choiceIsIgnoredWhileDeleting() = runTest {
        val gated = GatedStore(groupStore)
        val vm = newViewModel(store = gated)
        vm.onIntent(DeleteGroupIntent.Confirm)
        advanceUntilIdle()
        send(vm, DeleteGroupIntent.ChoicePicked(LinksOnDelete.Delete))
        assertEquals(LinksOnDelete.MoveToInbox, vm.state.value.choice)
        gated.gate.complete(Unit)
        advanceUntilIdle()
    }

    @Test
    fun clearedViewModelStillSetsTheHolderWhenTheDeleteCompletes() = runTest {
        val gated = GatedStore(groupStore)
        val vm = newViewModel(store = gated)
        vm.onIntent(DeleteGroupIntent.Confirm)
        advanceUntilIdle()
        vm.viewModelScope.cancel()
        gated.gate.complete(Unit)
        advanceUntilIdle()
        assertEquals("recipes", holder.pending.first()?.group?.id)
    }

    @Test
    fun dismissDuringDeleteThenSuccessSendsDeleted() = runTest {
        val gated = GatedStore(groupStore)
        val vm = newViewModel(store = gated)
        vm.onIntent(DeleteGroupIntent.Confirm)
        advanceUntilIdle()
        assertTrue(vm.state.value.busy)
        send(vm, DeleteGroupIntent.Dismiss)
        gated.gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf<DeleteGroupEffect>(DeleteGroupEffect.Deleted), effectsOf(vm))
    }

    @Test
    fun dismissDuringDeleteThenFailureSendsClose() = runTest {
        val gated = GatedStore(groupStore).also { it.fail = true }
        val vm = newViewModel(store = gated)
        vm.onIntent(DeleteGroupIntent.Confirm)
        advanceUntilIdle()
        send(vm, DeleteGroupIntent.Dismiss)
        gated.gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf<DeleteGroupEffect>(DeleteGroupEffect.Close), effectsOf(vm))
        assertNull(holder.pending.first())
    }

    @Test
    fun doubleConfirmMakesOneStoreCall() = runTest {
        val gated = GatedStore(groupStore)
        val vm = newViewModel(store = gated)
        vm.onIntent(DeleteGroupIntent.Confirm)
        vm.onIntent(DeleteGroupIntent.Confirm)
        advanceUntilIdle()
        gated.gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(1, groupStore.deleteCalls.size)
    }

    @Test
    fun arrivingLinkUpdatesTheCount() = runTest {
        val vm = newViewModel(3)
        links.links.value += link("new")
        advanceUntilIdle()
        assertEquals("It has 4 links. What should happen to them?", vm.state.value.question)
    }

    @Test
    fun groupLeavingTheFlowKeepsStateAndSendsOnlyDeleted() = runTest {
        val vm = newViewModel(3)
        send(vm, DeleteGroupIntent.Confirm)
        assertEquals(listOf<DeleteGroupEffect>(DeleteGroupEffect.Deleted), effectsOf(vm))
        assertEquals("Delete “Recipes”?", vm.state.value.title)
    }

    @Test
    fun privateDeleteFinishingAfterLockingLeavesNothingToUndo() = runTest {
        groupStore.setPrivate("recipes", true)
        lock.unlock()
        val gated = GatedStore(groupStore)
        val vm = newViewModel(store = gated)
        vm.onIntent(DeleteGroupIntent.Confirm)
        advanceUntilIdle()
        lock.lock()
        gated.gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(1, groupStore.deleteCalls.size)
        assertNull(holder.pending.first())
    }

    @Test
    fun theMoveToInboxHintSaysWhenPrivateLinksWillShow() = runTest {
        assertEquals("Only the group goes. You can re-sort the links later.", newViewModel().state.value.moveLinksHint)

        lock.unlock()
        groupStore.setPrivate("recipes", true)

        assertEquals(
            "Only the group goes. Its links will show in the Inbox, even while locked.",
            newViewModel().state.value.moveLinksHint,
        )
    }
}
