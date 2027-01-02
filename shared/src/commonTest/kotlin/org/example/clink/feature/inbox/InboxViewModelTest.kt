package org.example.clink.feature.inbox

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
import org.example.clink.data.links.GroupColour
import org.example.clink.data.links.PrivacyLock
import org.example.clink.data.links.SavedLink
import org.example.clink.data.links.SavedLinkStore
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import org.example.clink.data.links.observeVisibleLibraryOf

private class FakeSavedLinkStore : SavedLinkStore {
    val links = MutableStateFlow<List<SavedLink>>(emptyList())
    val readCalls = mutableListOf<Pair<String, Boolean>>()
    val moveCalls = mutableListOf<Pair<String, String?>>()
    val deleteCalls = mutableListOf<String>()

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

    override suspend fun open(url: String): Boolean {
        opened += url
        return accept
    }

    override fun share(url: String, title: String) = error("not used")

    override fun copy(url: String) = error("not used")
}

private class MutableClock(var current: Instant) : Clock {
    override fun now(): Instant = current
}

@OptIn(ExperimentalCoroutinesApi::class)
class InboxViewModelTest {
    private val now = Instant.fromEpochMilliseconds(1_000_000_000_000)
    private val clock = MutableClock(now)
    private val store = FakeSavedLinkStore()
    private val actions = FakeLinkActions()
    private val groupStore = FakeGroupStore()
    private val lock = PrivacyLock()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun link(
        url: String,
        groupId: String? = null,
        ago: Duration = Duration.ZERO,
        title: String = "Title",
        domain: String = "example.com",
        senderApp: String? = null,
        note: String? = null,
        isRead: Boolean = false,
    ) = SavedLink(url, title, domain, senderApp, groupId, note, now - ago, isRead)

    private fun TestScope.newViewModel(vararg links: SavedLink, resumed: Boolean = true): InboxViewModel {
        store.links.value = links.toList()
        val vm = InboxViewModel(store, observeVisibleLibraryOf(store), clock, actions)
        advanceUntilIdle()
        if (resumed) send(vm, InboxIntent.Resumed)
        return vm
    }

    private fun TestScope.send(vm: InboxViewModel, intent: InboxIntent) {
        vm.onIntent(intent)
        advanceUntilIdle()
    }

    private fun TestScope.effectsOf(vm: InboxViewModel): List<InboxEffect> {
        val effects = mutableListOf<InboxEffect>()
        val job = launch { vm.effects.collect { effects += it } }
        advanceUntilIdle()
        job.cancel()
        return effects
    }

    private fun InboxViewModel.suggestionFor(url: String) = state.value.rows.first { it.link.url == url }.suggestion

    @Test
    fun listsOnlyUngroupedLinksNewestFirst() = runTest {
        val vm = newViewModel(
            link("old", ago = 3.hours),
            link("new", ago = 1.hours),
            link("unknown", groupId = "removed", ago = 2.hours),
            link("grouped", groupId = "recipes"),
        )
        assertEquals(listOf("new", "unknown", "old"), vm.state.value.rows.map { it.link.url })
    }

    @Test
    fun countText() = runTest {
        val four = newViewModel(link("a"), link("b"), link("c"), link("d"))
        assertEquals("4 links without a group", four.state.value.countText)
        assertEquals("1 link without a group", newViewModel(link("a")).state.value.countText)
    }

    @Test
    fun metaNoteAndUnreadCarriedToRow() = runTest {
        val vm = newViewModel(
            link("a", ago = 1.hours, senderApp = "Chrome", domain = "site.com", note = "for later"),
            link("b", ago = 2.hours, domain = "other.com", isRead = true),
        )
        val (a, b) = vm.state.value.rows.map { it.link }
        assertEquals("site.com · from Chrome · 1h ago", a.meta)
        assertEquals("for later", a.note)
        assertTrue(a.unread)
        assertEquals("other.com · 2h ago", b.meta)
        assertNull(b.note)
        assertFalse(b.unread)
    }

    @Test
    fun emptyInboxAndBeforeFirstEmission() = runTest {
        val silentStore = object : SavedLinkStore by store {
            override fun watchAll(): Flow<List<SavedLink>> = emptyFlow()
        }
        val silent = InboxViewModel(silentStore, observeVisibleLibraryOf(silentStore), clock, actions)
        advanceUntilIdle()
        assertFalse(silent.state.value.empty)
        assertEquals("", silent.state.value.countText)

        val vm = newViewModel(link("g", groupId = "recipes"))
        assertTrue(vm.state.value.empty)
        assertEquals(emptyList(), vm.state.value.rows)
        assertEquals("0 links without a group", vm.state.value.countText)
    }

    @Test
    fun newlySavedInboxLinkAppearsWithoutIntent() = runTest {
        val vm = newViewModel(link("a", ago = 1.hours))
        store.links.value = listOf(link("a", ago = 1.hours), link("b"))
        advanceUntilIdle()
        assertEquals(listOf("b", "a"), vm.state.value.rows.map { it.link.url })
    }

    @Test
    fun tapOpensAndMarksRead() = runTest {
        val vm = newViewModel(link("a"))
        send(vm, InboxIntent.LinkTapped("a"))
        assertEquals(listOf("a"), actions.opened)
        assertEquals(listOf("a" to true), store.readCalls)
    }

    @Test
    fun failedOpenSendsMessageAndDoesNotMarkRead() = runTest {
        val vm = newViewModel(link("a"))
        actions.accept = false
        send(vm, InboxIntent.LinkTapped("a"))
        assertEquals(listOf<InboxEffect>(InboxEffect.ShowMessage("Couldn't open this link")), effectsOf(vm))
        assertEquals(emptyList(), store.readCalls)
    }

    @Test
    fun intentsWhileNotResumedAreIgnored() = runTest {
        val vm = newViewModel(link("a"), link("g", groupId = "recipes"), resumed = false)
        val all = listOf(
            InboxIntent.LinkTapped("a"), InboxIntent.LinkOptionsRequested("a"), InboxIntent.ChooseGroupRequested("a"),
            InboxIntent.BackTapped, InboxIntent.SuggestionAccepted("a"),
        )
        all.forEach { send(vm, it) }
        send(vm, InboxIntent.Resumed)
        send(vm, InboxIntent.Paused)
        all.forEach { send(vm, it) }
        assertEquals(emptyList(), actions.opened)
        assertEquals(emptyList(), store.readCalls)
        assertEquals(emptyList(), store.moveCalls)
        assertEquals(emptyList<InboxEffect>(), effectsOf(vm))
    }

    @Test
    fun navigationIntentsSendEffects() = runTest {
        val vm = newViewModel(link("a"))
        send(vm, InboxIntent.LinkOptionsRequested("a"))
        send(vm, InboxIntent.ChooseGroupRequested("a"))
        send(vm, InboxIntent.BackTapped)
        assertEquals(
            listOf(InboxEffect.OpenLinkOptions("a"), InboxEffect.OpenGroupPicker("a"), InboxEffect.Close),
            effectsOf(vm),
        )
    }

    @Test
    fun suggestionFromSameDomainInGroup() = runTest {
        val vm = newViewModel(link("a", domain = "site.com"), link("g", groupId = "recipes", domain = "site.com"))
        assertEquals(InboxSuggestion("recipes", "Recipes", GroupColour.Peach), vm.suggestionFor("a"))
    }

    @Test
    fun subdomainDoesNotMatch() = runTest {
        val vm = newViewModel(link("a", domain = "www.example.com"), link("g", groupId = "recipes", domain = "example.com"))
        assertNull(vm.suggestionFor("a"))
    }

    @Test
    fun inboxLinksNeverProduceSuggestion() = runTest {
        val vm = newViewModel(link("a"), link("b"))
        assertNull(vm.suggestionFor("a"))
        assertNull(vm.suggestionFor("b"))
    }

    @Test
    fun majorityGroupWins() = runTest {
        val vm = newViewModel(
            link("a"),
            link("r1", groupId = "recipes", ago = 5.hours), link("r2", groupId = "recipes", ago = 6.hours),
            link("d1", groupId = "dev-reads", ago = 1.hours),
        )
        assertEquals("recipes", vm.suggestionFor("a")?.groupId)
    }

    @Test
    fun tieGoesToGroupWithNewestMatchingLink() = runTest {
        val vm = newViewModel(
            link("a"),
            link("r1", groupId = "recipes", ago = 5.hours), link("d1", groupId = "dev-reads", ago = 1.hours),
        )
        assertEquals("dev-reads", vm.suggestionFor("a")?.groupId)
    }

    @Test
    fun noMatchMeansNoSuggestion() = runTest {
        val vm = newViewModel(link("a", domain = "site.com"), link("g", groupId = "recipes", domain = "other.com"))
        assertNull(vm.suggestionFor("a"))
    }

    @Test
    fun acceptMovesAndConfirms() = runTest {
        val vm = newViewModel(
            link("a", domain = "site.com", note = "n", isRead = true, ago = 2.hours),
            link("g", groupId = "recipes", domain = "site.com"),
        )
        send(vm, InboxIntent.SuggestionAccepted("a"))
        assertEquals(listOf<Pair<String, String?>>("a" to "recipes"), store.moveCalls)
        assertEquals(listOf<InboxEffect>(InboxEffect.ShowMessage("Moved to Recipes")), effectsOf(vm))
        assertEquals(emptyList(), vm.state.value.rows)
        val saved = store.links.value.first { it.url == "a" }
        assertEquals(now - 2.hours, saved.savedAt)
        assertTrue(saved.isRead)
        assertEquals("n", saved.note)
    }

    @Test
    fun acceptTwiceQuicklyMovesOnce() = runTest {
        val vm = newViewModel(link("a", domain = "site.com"), link("g", groupId = "recipes", domain = "site.com"))
        vm.onIntent(InboxIntent.SuggestionAccepted("a"))
        vm.onIntent(InboxIntent.SuggestionAccepted("a"))
        advanceUntilIdle()
        assertEquals(listOf<Pair<String, String?>>("a" to "recipes"), store.moveCalls)
        assertEquals(listOf<InboxEffect>(InboxEffect.ShowMessage("Moved to Recipes")), effectsOf(vm))
    }

    @Test
    fun acceptAgainAfterLinkReturnsToInboxMovesAgain() = runTest {
        val vm = newViewModel(link("a", domain = "site.com"), link("g", groupId = "recipes", domain = "site.com"))
        send(vm, InboxIntent.SuggestionAccepted("a"))
        store.move("a", null)
        advanceUntilIdle()
        send(vm, InboxIntent.SuggestionAccepted("a"))
        assertEquals(listOf<Pair<String, String?>>("a" to "recipes", "a" to null, "a" to "recipes"), store.moveCalls)
        assertEquals(
            listOf<InboxEffect>(InboxEffect.ShowMessage("Moved to Recipes"), InboxEffect.ShowMessage("Moved to Recipes")),
            effectsOf(vm),
        )
    }

    @Test
    fun acceptWithoutSuggestionOrUnknownUrlDoesNothing() = runTest {
        val vm = newViewModel(link("a", domain = "site.com"))
        send(vm, InboxIntent.SuggestionAccepted("a"))
        send(vm, InboxIntent.SuggestionAccepted("missing"))
        assertEquals(emptyList(), store.moveCalls)
        assertEquals(emptyList<InboxEffect>(), effectsOf(vm))
    }

    @Test
    fun filingALinkUpdatesOtherRowsSuggestions() = runTest {
        val vm = newViewModel(
            link("a", domain = "site.com", ago = 1.hours),
            link("b", domain = "site.com", ago = 2.hours),
            link("g", groupId = "recipes", domain = "site.com", ago = 9.hours),
            link("h", groupId = "dev-reads", domain = "site.com", ago = 8.hours),
            link("i", groupId = "dev-reads", domain = "site.com", ago = 7.hours),
        )
        assertEquals("dev-reads", vm.suggestionFor("b")?.groupId)
        store.links.value = store.links.value.map { if (it.url == "a") it.copy(groupId = "recipes") else it }
        advanceUntilIdle()
        assertEquals("recipes", vm.suggestionFor("b")?.groupId)
    }

    private suspend fun TestScope.privateRecipes(): InboxViewModel {
        groupStore.setPrivate("recipes", true)
        store.links.value = listOf(link("a", domain = "site.com"), link("p", groupId = "recipes", domain = "site.com"))
        val vm = InboxViewModel(store, observeVisibleLibraryOf(store, groupStore, lock), clock, actions)
        advanceUntilIdle()
        send(vm, InboxIntent.Resumed)
        return vm
    }

    @Test
    fun lockedInboxNeitherListsNorSuggestsPrivateContent() = runTest {
        val vm = privateRecipes()
        assertEquals(listOf("a"), vm.state.value.rows.map { it.link.url })
        assertEquals("1 link without a group", vm.state.value.countText)
        assertNull(vm.suggestionFor("a"))
    }

    @Test
    fun unlockedInboxSuggestsAPrivateGroup() = runTest {
        lock.unlock()
        val vm = privateRecipes()
        assertEquals("recipes", vm.suggestionFor("a")?.groupId)
        assertEquals(true, vm.suggestionFor("a")?.isPrivate)
    }

    @Test
    fun lockingWhileInboxIsOpenRemovesTheSuggestionAndKeepsPrivateLinksOut() = runTest {
        lock.unlock()
        val vm = privateRecipes()
        lock.lock()
        advanceUntilIdle()
        assertEquals(listOf("a"), vm.state.value.rows.map { it.link.url })
        assertEquals("1 link without a group", vm.state.value.countText)
        assertNull(vm.suggestionFor("a"))
    }
}
