package org.example.clink.feature.link

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import androidx.lifecycle.viewModelScope
import kotlinx.datetime.TimeZone
import org.example.clink.core.url.LinkActions
import org.example.clink.data.links.FakeGroupStore
import org.example.clink.data.links.PrivacyLock
import org.example.clink.data.links.SavedLink
import org.example.clink.data.links.SavedLinkStore
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.time.Instant
import org.example.clink.data.links.observeVisibleLibraryOf

private class FakeSavedLinkStore : SavedLinkStore {
    val links = MutableStateFlow<List<SavedLink>>(emptyList())
    val readCalls = mutableListOf<Pair<String, Boolean>>()
    val moveCalls = mutableListOf<Pair<String, String?>>()
    val deleteCalls = mutableListOf<String>()
    val noteCalls = mutableListOf<Pair<String, String?>>()

    override fun watchAll(): Flow<List<SavedLink>> = links

    override suspend fun findByUrl(url: String): SavedLink? = links.value.firstOrNull { it.url == url }

    override suspend fun setRead(url: String, read: Boolean) {
        readCalls += url to read
        links.value = links.value.map { if (it.url == url) it.copy(isRead = read) else it }
    }

    override suspend fun move(url: String, groupId: String?) {
        moveCalls += url to groupId
        links.value = links.value.map { if (it.url == url) it.copy(groupId = groupId) else it }
    }

    override suspend fun delete(url: String) {
        deleteCalls += url
        links.value = links.value.filterNot { it.url == url }
    }

    var setNoteGate: CompletableDeferred<Unit>? = null

    override suspend fun setNote(url: String, note: String?) {
        setNoteGate?.await()
        noteCalls += url to note
        val stored = note?.takeIf { it.isNotBlank() }
        links.value = links.value.map { if (it.url == url) it.copy(note = stored) else it }
    }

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

private class FakeLinkActions : LinkActions {
    var accept = true
    val opened = mutableListOf<String>()
    val shared = mutableListOf<Pair<String, String>>()
    val copied = mutableListOf<String>()

    override suspend fun open(url: String): Boolean {
        opened += url
        return accept
    }

    override fun share(url: String, title: String) {
        shared += url to title
    }

    override fun copy(url: String) {
        copied += url
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class LinkDetailViewModelTest {
    private val url = "https://example.com/a?x=1#f"
    private val store = FakeSavedLinkStore()
    private val actions = FakeLinkActions()
    private val groupStore = FakeGroupStore()
    private val lock = PrivacyLock()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun link(
        groupId: String? = "recipes",
        senderApp: String? = "Chrome",
        note: String? = "my note",
        isRead: Boolean = false,
    ) = SavedLink(
        url, "Some title", "blog.example.dev", senderApp, groupId, note,
        Instant.parse("2026-11-24T10:00:00Z"), isRead,
    )

    private fun TestScope.newViewModel(
        vararg links: SavedLink,
        timeZone: TimeZone = TimeZone.UTC,
    ): LinkDetailViewModel {
        store.links.value = links.toList()
        val vm = LinkDetailViewModel(url, store, observeVisibleLibraryOf(store), timeZone, actions)
        advanceUntilIdle()
        return vm
    }

    private fun TestScope.send(vm: LinkDetailViewModel, intent: LinkDetailIntent) {
        vm.onIntent(intent)
        advanceUntilIdle()
    }

    private fun TestScope.drainEffects(vm: LinkDetailViewModel): List<LinkDetailEffect> {
        val effects = mutableListOf<LinkDetailEffect>()
        val job = launch { vm.effects.collect { effects += it } }
        advanceUntilIdle()
        job.cancel()
        return effects
    }

    @Test
    fun showsAllFields() = runTest {
        val s = newViewModel(link()).state.value
        assertEquals(true, s.loaded)
        assertEquals('B', s.letter)
        assertEquals("Some title", s.title)
        assertEquals(url, s.url)
        assertEquals("Recipes", s.groupName)
        assertEquals("Chrome", s.sourceApp)
        assertEquals("24 Nov 2026 · Unread", s.savedText)
        assertEquals("my note", s.note)
    }

    @Test
    fun notLoadedBeforeFirstEmission() = runTest {
        val vm = LinkDetailViewModel(url, store, observeVisibleLibraryOf(store), TimeZone.UTC, actions)
        assertEquals(false, vm.state.value.loaded)
    }

    @Test
    fun missingSenderAppHidesSourceApp() = runTest {
        assertNull(newViewModel(link(senderApp = null)).state.value.sourceApp)
    }

    @Test
    fun missingOrUnknownGroupShowsInbox() = runTest {
        assertEquals("Inbox", newViewModel(link(groupId = null)).state.value.groupName)
        assertEquals("Inbox", newViewModel(link(groupId = "nope")).state.value.groupName)
    }

    @Test
    fun groupNameFollowsStoreAfterMove() = runTest {
        val vm = newViewModel(link())
        store.move(url, "games")
        advanceUntilIdle()
        assertEquals("Games", vm.state.value.groupName)
        store.move(url, null)
        advanceUntilIdle()
        assertEquals("Inbox", vm.state.value.groupName)
    }

    @Test
    fun groupTappedOpensPickerOnlyWhenResumed() = runTest {
        val vm = newViewModel(link())
        send(vm, LinkDetailIntent.GroupTapped)
        assertEquals(emptyList(), drainEffects(vm))
        send(vm, LinkDetailIntent.Resumed)
        send(vm, LinkDetailIntent.GroupTapped)
        assertEquals(listOf<LinkDetailEffect>(LinkDetailEffect.OpenGroupPicker), drainEffects(vm))
    }

    @Test
    fun deleteRemovesLinkThenShowsMessageAndClosesOnce() = runTest {
        val vm = newViewModel(link())
        send(vm, LinkDetailIntent.Resumed)
        send(vm, LinkDetailIntent.DeleteTapped)
        send(vm, LinkDetailIntent.DeleteTapped)
        assertEquals(listOf(url), store.deleteCalls)
        assertEquals(
            listOf(LinkDetailEffect.ShowMessage("Link deleted"), LinkDetailEffect.Close),
            drainEffects(vm),
        )
    }

    @Test
    fun deleteIgnoredBeforeResumed() = runTest {
        val vm = newViewModel(link())
        send(vm, LinkDetailIntent.DeleteTapped)
        assertEquals(emptyList(), store.deleteCalls)
    }

    @Test
    fun readLinkShowsRead() = runTest {
        assertEquals("24 Nov 2026 · Read", newViewModel(link(isRead = true)).state.value.savedText)
    }

    @Test
    fun openSuccessMarksRead() = runTest {
        val vm = newViewModel(link())
        send(vm, LinkDetailIntent.Resumed)
        send(vm, LinkDetailIntent.OpenTapped)
        assertEquals(listOf(url), actions.opened)
        assertEquals(listOf(url to true), store.readCalls)
        assertEquals("24 Nov 2026 · Read", vm.state.value.savedText)
        assertEquals(true, vm.state.value.read)
    }

    @Test
    fun openFailureShowsMessageAndDoesNotMarkRead() = runTest {
        val vm = newViewModel(link())
        actions.accept = false
        send(vm, LinkDetailIntent.Resumed)
        send(vm, LinkDetailIntent.OpenTapped)
        assertEquals(listOf<LinkDetailEffect>(LinkDetailEffect.ShowMessage("Couldn't open this link")), drainEffects(vm))
        assertEquals(emptyList(), store.readCalls)
    }

    @Test
    fun openAndShareIgnoredBeforeResumed() = runTest {
        val vm = newViewModel(link())
        send(vm, LinkDetailIntent.OpenTapped)
        send(vm, LinkDetailIntent.ShareTapped)
        assertEquals(emptyList(), actions.opened)
        assertEquals(emptyList(), actions.shared)
    }

    @Test
    fun openAndShareIgnoredAfterScreenLeft() = runTest {
        val vm = newViewModel(link())
        send(vm, LinkDetailIntent.Resumed)
        send(vm, LinkDetailIntent.ScreenLeft)
        send(vm, LinkDetailIntent.OpenTapped)
        send(vm, LinkDetailIntent.ShareTapped)
        assertEquals(emptyList(), actions.opened)
        assertEquals(emptyList(), actions.shared)
    }

    @Test
    fun copyCopiesAndShowsMessage() = runTest {
        val vm = newViewModel(link())
        send(vm, LinkDetailIntent.CopyTapped)
        assertEquals(listOf(url), actions.copied)
        assertEquals(listOf<LinkDetailEffect>(LinkDetailEffect.ShowMessage("Link copied")), drainEffects(vm))
    }

    @Test
    fun shareSendsUrlAndTitle() = runTest {
        val vm = newViewModel(link())
        send(vm, LinkDetailIntent.Resumed)
        send(vm, LinkDetailIntent.ShareTapped)
        assertEquals(listOf(url to "Some title"), actions.shared)
    }

    @Test
    fun screenLeftWithUnchangedNoteDoesNotSave() = runTest {
        val vm = newViewModel(link())
        send(vm, LinkDetailIntent.ScreenLeft)
        assertEquals(emptyList(), store.noteCalls)
    }

    @Test
    fun screenLeftWithEditedNoteSavesOnce() = runTest {
        val vm = newViewModel(link())
        send(vm, LinkDetailIntent.NoteChanged("edited"))
        send(vm, LinkDetailIntent.ScreenLeft)
        send(vm, LinkDetailIntent.ScreenLeft)
        assertEquals(listOf<Pair<String, String?>>(url to "edited"), store.noteCalls)
    }

    @Test
    fun screenLeftWithClearedNoteSavesNull() = runTest {
        for (cleared in listOf("", "   ")) {
            store.noteCalls.clear()
            val vm = newViewModel(link())
            send(vm, LinkDetailIntent.NoteChanged(cleared))
            send(vm, LinkDetailIntent.ScreenLeft)
            assertEquals(1, store.noteCalls.size)
            assertNull(store.links.value.single().note)
        }
    }

    @Test
    fun screenLeftWithBlankDraftOverNoNoteDoesNotSave() = runTest {
        val vm = newViewModel(link(note = null))
        send(vm, LinkDetailIntent.NoteChanged("  "))
        send(vm, LinkDetailIntent.ScreenLeft)
        assertEquals(emptyList(), store.noteCalls)
    }

    @Test
    fun storeEmissionAfterLoadDoesNotOverwriteEditedDraft() = runTest {
        val vm = newViewModel(link())
        send(vm, LinkDetailIntent.NoteChanged("typing"))
        store.links.value = listOf(link(isRead = true, note = "other"))
        advanceUntilIdle()
        assertEquals("typing", vm.state.value.note)
        assertEquals(true, vm.state.value.read)
    }

    @Test
    fun missingLinkOnFirstEmissionCloses() = runTest {
        store.links.value = emptyList()
        val vm = LinkDetailViewModel(url, store, observeVisibleLibraryOf(store), TimeZone.UTC, actions)
        advanceUntilIdle()
        assertEquals(listOf<LinkDetailEffect>(LinkDetailEffect.Close), drainEffects(vm))
    }

    @Test
    fun linkRemovedLaterCloses() = runTest {
        val vm = newViewModel(link())
        store.links.value = emptyList()
        advanceUntilIdle()
        assertEquals(listOf<LinkDetailEffect>(LinkDetailEffect.Close), drainEffects(vm))
    }

    @Test
    fun noteSaveSurvivesScopeCancellation() = runTest {
        val vm = newViewModel(link())
        send(vm, LinkDetailIntent.NoteChanged("edited"))
        val gate = CompletableDeferred<Unit>()
        store.setNoteGate = gate
        vm.onIntent(LinkDetailIntent.ScreenLeft)
        runCurrent()
        vm.viewModelScope.cancel()
        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf<Pair<String, String?>>(url to "edited"), store.noteCalls)
    }

    @Test
    fun savedDateUsesGivenTimeZone() = runTest {
        val late = link().copy(savedAt = Instant.parse("2026-11-24T23:30:00Z"))
        val vm = newViewModel(late, timeZone = TimeZone.of("Asia/Kolkata"))
        assertEquals("25 Nov 2026 · Unread", vm.state.value.savedText)
    }

    @Test
    fun untouchedDraftFollowsStoreAndLeavingWritesNothing() = runTest {
        val vm = newViewModel(link(note = "A"))
        send(vm, LinkDetailIntent.Resumed)
        send(vm, LinkDetailIntent.ScreenLeft)
        store.links.value = listOf(link(note = "B"))
        advanceUntilIdle()
        assertEquals("B", vm.state.value.note)
        send(vm, LinkDetailIntent.Resumed)
        send(vm, LinkDetailIntent.ScreenLeft)
        assertEquals(emptyList(), store.noteCalls)
        assertEquals("B", store.links.value.single().note)
    }

    @Test
    fun editedDraftWinsWhenStoreNoteChanges() = runTest {
        val vm = newViewModel(link(note = "A"))
        send(vm, LinkDetailIntent.NoteChanged("C"))
        store.links.value = listOf(link(note = "B"))
        advanceUntilIdle()
        assertEquals("C", vm.state.value.note)
        send(vm, LinkDetailIntent.ScreenLeft)
        assertEquals(listOf<Pair<String, String?>>(url to "C"), store.noteCalls)
    }

    @Test
    fun backWhenResumedCloses() = runTest {
        val vm = newViewModel(link())
        send(vm, LinkDetailIntent.Resumed)
        send(vm, LinkDetailIntent.BackTapped)
        assertEquals(listOf<LinkDetailEffect>(LinkDetailEffect.Close), drainEffects(vm))
    }

    @Test
    fun backBeforeResumedOrAfterScreenLeftDoesNothing() = runTest {
        val vm = newViewModel(link())
        send(vm, LinkDetailIntent.BackTapped)
        send(vm, LinkDetailIntent.Resumed)
        send(vm, LinkDetailIntent.ScreenLeft)
        send(vm, LinkDetailIntent.BackTapped)
        assertEquals(emptyList(), drainEffects(vm))
    }

    private suspend fun TestScope.privatePage(): LinkDetailViewModel {
        groupStore.setPrivate("recipes", true)
        lock.unlock()
        store.links.value = listOf(link())
        val vm = LinkDetailViewModel(url, store, observeVisibleLibraryOf(store, groupStore, lock), TimeZone.UTC, actions)
        advanceUntilIdle()
        return vm
    }

    private fun TestScope.lockNow() {
        lock.lock()
        advanceUntilIdle()
    }

    private fun edited(note: String) = listOf<Pair<String, String?>>(url to note)

    @Test
    fun unlockedPrivatePageShowsTheLink() = runTest {
        val vm = privatePage()
        assertEquals("Some title", vm.state.value.title)
        assertEquals("Recipes", vm.state.value.groupName)
        assertTrue(vm.state.value.isPrivate)
    }

    @Test
    fun lockingBlanksThePageSavesTheNoteOnceAndSendsNoClose() = runTest {
        val vm = privatePage()
        send(vm, LinkDetailIntent.NoteChanged("edited"))
        lockNow()
        assertEquals(LinkDetailState(url = url), vm.state.value)
        send(vm, LinkDetailIntent.ScreenLeft)
        assertEquals(edited("edited"), store.noteCalls)
        assertEquals(emptyList(), drainEffects(vm))
    }

    @Test
    fun lockingWithAnUnchangedNoteWritesNothing() = runTest {
        privatePage()
        lockNow()
        assertEquals(emptyList(), store.noteCalls)
    }

    @Test
    fun pageIsBlankBeforeASlowWriteFinishes() = runTest {
        val vm = privatePage()
        send(vm, LinkDetailIntent.NoteChanged("edited"))
        store.setNoteGate = CompletableDeferred()
        lockNow()
        assertEquals(LinkDetailState(url = url), vm.state.value)
        assertEquals(emptyList(), store.noteCalls)
        store.setNoteGate!!.complete(Unit)
        advanceUntilIdle()
        assertEquals(edited("edited"), store.noteCalls)
    }

    @Test
    fun lockingDuringAHeldSaveWritesOnce() = runTest {
        val vm = privatePage()
        send(vm, LinkDetailIntent.NoteChanged("edited"))
        store.setNoteGate = CompletableDeferred()
        send(vm, LinkDetailIntent.ScreenLeft)
        lockNow()
        store.setNoteGate!!.complete(Unit)
        advanceUntilIdle()
        assertEquals(edited("edited"), store.noteCalls)
    }

    @Test
    fun newerDraftIsWrittenAfterAHeldSaveEvenIfCleared() = runTest {
        val vm = privatePage()
        send(vm, LinkDetailIntent.NoteChanged("first"))
        store.setNoteGate = CompletableDeferred()
        send(vm, LinkDetailIntent.ScreenLeft)
        send(vm, LinkDetailIntent.NoteChanged("second"))
        send(vm, LinkDetailIntent.ScreenLeft)
        vm.viewModelScope.cancel()
        store.setNoteGate!!.complete(Unit)
        advanceUntilIdle()
        assertEquals(edited("first") + edited("second"), store.noteCalls)
    }

    @Test
    fun updateDuringAHeldSaveKeepsTheDraftOnScreen() = runTest {
        val vm = privatePage()
        send(vm, LinkDetailIntent.NoteChanged("edited"))
        store.setNoteGate = CompletableDeferred()
        send(vm, LinkDetailIntent.ScreenLeft)
        store.links.value = listOf(link(isRead = true))
        advanceUntilIdle()
        assertEquals("edited", vm.state.value.note)
        store.setNoteGate!!.complete(Unit)
        advanceUntilIdle()
    }

    @Test
    fun publicPageIsUnchangedByLocking() = runTest {
        lock.unlock()
        store.links.value = listOf(link())
        val vm = LinkDetailViewModel(url, store, observeVisibleLibraryOf(store, groupStore, lock), TimeZone.UTC, actions)
        advanceUntilIdle()
        val before = vm.state.value
        lockNow()
        assertEquals(before, vm.state.value)
    }

    @Test
    fun movingToAPrivateGroupWhileUnlockedKeepsThePage() = runTest {
        groupStore.setPrivate("games", true)
        lock.unlock()
        store.links.value = listOf(link())
        val vm = LinkDetailViewModel(url, store, observeVisibleLibraryOf(store, groupStore, lock), TimeZone.UTC, actions)
        advanceUntilIdle()
        assertFalse(vm.state.value.isPrivate)
        store.move(url, "games")
        advanceUntilIdle()
        assertEquals("Games", vm.state.value.groupName)
        assertTrue(vm.state.value.isPrivate)
        assertEquals("Some title", vm.state.value.title)
        assertEquals(emptyList(), drainEffects(vm))
    }

    @Test
    fun privatePageOpenedWhileLockedStaysBlankAndSendsNoClose() = runTest {
        groupStore.setPrivate("recipes", true)
        store.links.value = listOf(link())
        val vm = LinkDetailViewModel(url, store, observeVisibleLibraryOf(store, groupStore, lock), TimeZone.UTC, actions)
        advanceUntilIdle()
        assertEquals(LinkDetailState(url = url), vm.state.value)
        assertEquals(emptyList(), drainEffects(vm))
    }
}
