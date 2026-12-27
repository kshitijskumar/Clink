package org.example.clink.feature.options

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
import kotlin.time.Instant
import org.example.clink.data.links.observeVisibleLibraryOf

private class FakeSavedLinkStore : SavedLinkStore {
    val links = MutableStateFlow<List<SavedLink>>(emptyList())
    var silent = false
    val readCalls = mutableListOf<Pair<String, Boolean>>()
    val moveCalls = mutableListOf<Pair<String, String?>>()
    val deleteCalls = mutableListOf<String>()

    override fun watchAll(): Flow<List<SavedLink>> = if (silent) emptyFlow() else links

    override suspend fun findByUrl(url: String): SavedLink? = links.value.firstOrNull { it.url == url }

    override suspend fun setRead(url: String, read: Boolean) {
        readCalls += url to read
        links.value = links.value.map { if (it.url == url) it.copy(isRead = read) else it }
    }

    override suspend fun move(url: String, groupId: String?) {
        moveCalls += url to groupId
    }

    override suspend fun delete(url: String) {
        deleteCalls += url
        links.value = links.value.filterNot { it.url == url }
    }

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
class LinkOptionsViewModelTest {
    private val url = "https://example.com/a"
    private val store = FakeSavedLinkStore()
    private val actions = FakeLinkActions()
    private val groupStore = FakeGroupStore()
    private val lock = PrivacyLock()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun link(groupId: String? = "recipes", isRead: Boolean = false) = SavedLink(
        url, "Some title", "blog.example.dev", null, groupId, null, Instant.parse("2026-11-24T10:00:00Z"), isRead,
    )

    private fun TestScope.newViewModel(vararg links: SavedLink): LinkOptionsViewModel {
        store.links.value = links.toList()
        val vm = LinkOptionsViewModel(url, store, observeVisibleLibraryOf(store), actions)
        advanceUntilIdle()
        return vm
    }

    private fun TestScope.send(vm: LinkOptionsViewModel, intent: LinkOptionsIntent) {
        vm.onIntent(intent)
        advanceUntilIdle()
    }

    private fun TestScope.drainEffects(vm: LinkOptionsViewModel): List<LinkOptionsEffect> {
        val effects = mutableListOf<LinkOptionsEffect>()
        val job = launch { vm.effects.collect { effects += it } }
        advanceUntilIdle()
        job.cancel()
        return effects
    }

    @Test
    fun showsGroupNameLetterTitleAndDomain() = runTest {
        val s = newViewModel(link()).state.value
        assertEquals(true, s.loaded)
        assertEquals("Recipes", s.groupName)
        assertEquals('B', s.letter)
        assertEquals("Some title", s.title)
        assertEquals("blog.example.dev", s.domain)
    }

    @Test
    fun missingOrUnknownGroupShowsInbox() = runTest {
        assertEquals("Inbox", newViewModel(link(groupId = null)).state.value.groupName)
        assertEquals("Inbox", newViewModel(link(groupId = "nope")).state.value.groupName)
    }

    @Test
    fun toggleReadOnReadLinkMarksUnread() = runTest {
        val vm = newViewModel(link(isRead = true))
        assertEquals(true, vm.state.value.read)
        send(vm, LinkOptionsIntent.ToggleRead)
        assertEquals(listOf(url to false), store.readCalls)
        assertEquals(listOf(LinkOptionsEffect.Hide, LinkOptionsEffect.Close), drainEffects(vm))
    }

    @Test
    fun toggleReadOnUnreadLinkMarksRead() = runTest {
        val vm = newViewModel(link(isRead = false))
        send(vm, LinkOptionsIntent.ToggleRead)
        assertEquals(listOf(url to true), store.readCalls)
        assertEquals(listOf(LinkOptionsEffect.Hide, LinkOptionsEffect.Close), drainEffects(vm))
    }

    @Test
    fun openAcceptedMarksRead() = runTest {
        val vm = newViewModel(link())
        send(vm, LinkOptionsIntent.Open)
        assertEquals(listOf(url), actions.opened)
        assertEquals(listOf(url to true), store.readCalls)
        assertEquals(listOf(LinkOptionsEffect.Hide, LinkOptionsEffect.Close), drainEffects(vm))
    }

    @Test
    fun openFailedShowsMessageAndKeepsUnread() = runTest {
        actions.accept = false
        val vm = newViewModel(link())
        send(vm, LinkOptionsIntent.Open)
        assertEquals(emptyList(), store.readCalls)
        assertEquals(
            listOf(
                LinkOptionsEffect.Hide,
                LinkOptionsEffect.ShowMessage("Couldn't open this link"),
                LinkOptionsEffect.Close,
            ),
            drainEffects(vm),
        )
    }

    @Test
    fun copyCopiesAndShowsMessage() = runTest {
        val vm = newViewModel(link())
        send(vm, LinkOptionsIntent.Copy)
        assertEquals(listOf(url), actions.copied)
        assertEquals(
            listOf(LinkOptionsEffect.Hide, LinkOptionsEffect.ShowMessage("Link copied"), LinkOptionsEffect.Close),
            drainEffects(vm),
        )
    }

    @Test
    fun shareSharesUrlAndTitle() = runTest {
        val vm = newViewModel(link())
        send(vm, LinkOptionsIntent.Share)
        assertEquals(listOf(url to "Some title"), actions.shared)
        assertEquals(listOf(LinkOptionsEffect.Hide, LinkOptionsEffect.Close), drainEffects(vm))
    }

    @Test
    fun deleteRemovesLinkAndClosesOnce() = runTest {
        val vm = newViewModel(link())
        send(vm, LinkOptionsIntent.Delete)
        assertEquals(listOf(url), store.deleteCalls)
        assertEquals(
            listOf(LinkOptionsEffect.Hide, LinkOptionsEffect.ShowMessage("Link deleted"), LinkOptionsEffect.Close),
            drainEffects(vm),
        )
    }

    @Test
    fun moveAndEditNoteHandOffWithoutStoreCalls() = runTest {
        val move = newViewModel(link())
        send(move, LinkOptionsIntent.Move)
        assertEquals(listOf(LinkOptionsEffect.Hide, LinkOptionsEffect.OpenMovePicker), drainEffects(move))
        val edit = newViewModel(link())
        send(edit, LinkOptionsIntent.EditNote)
        assertEquals(listOf(LinkOptionsEffect.Hide, LinkOptionsEffect.OpenEditNote), drainEffects(edit))
        assertEquals(emptyList(), store.readCalls)
        assertEquals(emptyList(), store.moveCalls)
        assertEquals(emptyList(), store.deleteCalls)
    }

    @Test
    fun secondIntentIsIgnored() = runTest {
        val vm = newViewModel(link())
        vm.onIntent(LinkOptionsIntent.Copy)
        vm.onIntent(LinkOptionsIntent.Delete)
        advanceUntilIdle()
        assertEquals(emptyList(), store.deleteCalls)
        assertEquals(
            listOf(LinkOptionsEffect.Hide, LinkOptionsEffect.ShowMessage("Link copied"), LinkOptionsEffect.Close),
            drainEffects(vm),
        )
    }

    @Test
    fun dismissClosesEvenBeforeLoaded() = runTest {
        store.silent = true
        val vm = LinkOptionsViewModel(url, store, observeVisibleLibraryOf(store), actions)
        send(vm, LinkOptionsIntent.Dismiss)
        assertEquals(listOf(LinkOptionsEffect.Close), drainEffects(vm))
    }

    @Test
    fun otherIntentsAreIgnoredBeforeLoaded() = runTest {
        store.silent = true
        val vm = LinkOptionsViewModel(url, store, observeVisibleLibraryOf(store), actions)
        send(vm, LinkOptionsIntent.Delete)
        assertEquals(emptyList(), store.deleteCalls)
        assertEquals(emptyList<LinkOptionsEffect>(), drainEffects(vm))
    }

    @Test
    fun linkRemovedWhileOpenCloses() = runTest {
        val vm = newViewModel(link())
        store.links.value = emptyList()
        advanceUntilIdle()
        assertEquals(listOf(LinkOptionsEffect.Close), drainEffects(vm))
    }

    @Test
    fun privateLinkIsShownUnlockedAndClosesOnLocking() = runTest {
        groupStore.setPrivate("recipes", true)
        lock.unlock()
        store.links.value = listOf(link())
        val vm = LinkOptionsViewModel(url, store, observeVisibleLibraryOf(store, groupStore, lock), actions)
        advanceUntilIdle()
        assertEquals("Recipes", vm.state.value.groupName)
        assertTrue(vm.state.value.isPrivate)
        lock.lock()
        advanceUntilIdle()
        assertEquals(listOf<LinkOptionsEffect>(LinkOptionsEffect.Close), drainEffects(vm))
    }

    @Test
    fun privateLinkOpenedWhileLockedClosesWithoutShowingIt() = runTest {
        groupStore.setPrivate("recipes", true)
        store.links.value = listOf(link())
        val vm = LinkOptionsViewModel(url, store, observeVisibleLibraryOf(store, groupStore, lock), actions)
        advanceUntilIdle()
        assertEquals(LinkOptionsState(), vm.state.value)
        assertEquals(listOf<LinkOptionsEffect>(LinkOptionsEffect.Close), drainEffects(vm))
    }

    @Test
    fun publicGroupAndInboxAreNotMarkedPrivate() = runTest {
        assertFalse(newViewModel(link()).state.value.isPrivate)
        assertFalse(newViewModel(link(groupId = null)).state.value.isPrivate)
    }
}
