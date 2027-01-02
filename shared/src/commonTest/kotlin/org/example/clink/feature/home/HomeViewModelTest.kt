package org.example.clink.feature.home

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.CompletableDeferred
import org.example.clink.core.FakeIdentityVerifier
import org.example.clink.core.auth.UnlockPrivateGroups
import org.example.clink.core.url.LinkActions
import org.example.clink.data.links.DeletedGroup
import org.example.clink.data.links.GroupUndo
import org.example.clink.data.links.GroupUndoHolder
import org.example.clink.data.links.FakeGroupStore
import org.example.clink.data.links.LinksOnDelete
import org.example.clink.data.links.GroupColour
import org.example.clink.data.links.GroupStore
import org.example.clink.data.links.LinkGroup
import org.example.clink.data.links.PrivacyLock
import org.example.clink.data.links.TestGroups
import org.example.clink.data.links.SavedLink
import org.example.clink.data.links.SavedLinkStore
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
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
class HomeViewModelTest {
    private val now = Instant.fromEpochMilliseconds(1_000_000_000_000)
    private val clock = MutableClock(now)
    private val store = FakeSavedLinkStore()
    private val actions = FakeLinkActions()
    private val groupStore = FakeGroupStore()
    private val lock = PrivacyLock()
    private val groupUndos = GroupUndoHolder(lock)
    private val verifier = FakeIdentityVerifier()
    private val unlock = UnlockPrivateGroups(lock, verifier)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun link(
        url: String,
        groupId: String? = "recipes",
        ago: Duration = Duration.ZERO,
        title: String = "Title",
        domain: String = "example.com",
        senderApp: String? = null,
        note: String? = null,
        isRead: Boolean = false,
    ) = SavedLink(url, title, domain, senderApp, groupId, note, now - ago, isRead)

    private fun TestScope.newViewModel(vararg links: SavedLink): HomeViewModel {
        store.links.value = links.toList()
        val vm = HomeViewModel(store, groupStore, groupUndos, observeVisibleLibraryOf(store, groupStore, lock), clock, actions, lock, unlock)
        advanceUntilIdle()
        return vm
    }

    private fun TestScope.send(vm: HomeViewModel, intent: HomeIntent) {
        vm.onIntent(intent)
        advanceUntilIdle()
    }

    private fun HomeViewModel.addedFor(id: String) = state.value.groups.first { it.id == id }.addedText

    @Test
    fun loadingBeforeFirstEmission() = runTest {
        store.silent = true
        val vm = HomeViewModel(store, groupStore, groupUndos, observeVisibleLibraryOf(store, groupStore, lock), clock, actions, lock, unlock)
        advanceUntilIdle()
        assertEquals(HomeLibrary.Loading, vm.state.value.library)
    }

    @Test
    fun resumedBeforeFirstEmissionStaysLoading() = runTest {
        store.silent = true
        val vm = HomeViewModel(store, groupStore, groupUndos, observeVisibleLibraryOf(store, groupStore, lock), clock, actions, lock, unlock)
        send(vm, HomeIntent.Resumed)
        assertEquals(HomeLibrary.Loading, vm.state.value.library)
    }

    @Test
    fun noLinksAndNoGroupsIsEmpty() = runTest {
        groupStore.groups.value = emptyList()
        val vm = newViewModel()
        assertEquals(HomeLibrary.Empty, vm.state.value.library)
    }

    @Test
    fun oneLinkIsLinks() = runTest {
        val vm = newViewModel(link("a"))
        assertEquals(HomeLibrary.Links, vm.state.value.library)
    }

    @Test
    fun firstSaveSwitchesEmptyToLinksLive() = runTest {
        groupStore.groups.value = emptyList()
        val vm = newViewModel()
        assertEquals(HomeLibrary.Empty, vm.state.value.library)
        store.links.value = listOf(link("a"))
        advanceUntilIdle()
        assertEquals(HomeLibrary.Links, vm.state.value.library)
    }

    @Test
    fun removingAllLinksSwitchesBackToEmpty() = runTest {
        groupStore.groups.value = emptyList()
        val vm = newViewModel(link("a"))
        assertEquals(HomeLibrary.Links, vm.state.value.library)
        store.links.value = emptyList()
        advanceUntilIdle()
        assertEquals(HomeLibrary.Empty, vm.state.value.library)
    }

    @Test
    fun emptyGroupsShowNoLinksYet() = runTest {
        val vm = newViewModel(link("a", groupId = null))
        val groups = vm.state.value.groups
        assertEquals(listOf("dev-reads", "games", "recipes"), groups.map { it.id })
        assertEquals(listOf("Dev reads", "Games", "Recipes"), groups.map { it.name })
        assertEquals(listOf(0, 0, 0), groups.map { it.count })
        assertEquals(listOf("No links yet", "No links yet", "No links yet"), groups.map { it.addedText })
        assertEquals(listOf(emptyList(), emptyList(), emptyList()), groups.map { it.sources })
    }

    @Test
    fun countsPerGroupAndUnknownGroupCountsAsInbox() = runTest {
        val vm = newViewModel(
            link("a", "recipes"), link("b", "recipes"), link("c", "games"),
            link("d", null), link("e", "removed-group"),
        )
        val counts = vm.state.value.groups.associate { it.id to it.count }
        assertEquals(mapOf("recipes" to 2, "dev-reads" to 0, "games" to 1), counts)
        assertEquals(2, vm.state.value.inboxCount)
    }

    @Test
    fun inboxCountIsNullAtZeroAndNAbove() = runTest {
        val vm = newViewModel(link("a", "recipes"))
        assertNull(vm.state.value.inboxCount)
        store.links.value = listOf(link("a", "recipes"), link("b", null), link("c", null), link("d", null))
        advanceUntilIdle()
        assertEquals(3, vm.state.value.inboxCount)
    }

    @Test
    fun groupsOrderedByNewestLinkWithEmptyLast() = runTest {
        val vm = newViewModel(
            link("a", "games", ago = 1.hours),
            link("b", "recipes", ago = 5.hours),
        )
        assertEquals(listOf("games", "recipes", "dev-reads"), vm.state.value.groups.map { it.id })
    }

    @Test
    fun tiedNewestKeepAlphabeticalOrder() = runTest {
        val vm = newViewModel(
            link("a", "games", ago = 1.hours),
            link("b", "dev-reads", ago = 1.hours),
            link("c", "recipes", ago = 1.hours),
        )
        assertEquals(listOf("dev-reads", "games", "recipes"), vm.state.value.groups.map { it.id })
    }

    @Test
    fun letterAndTintPerGroup() = runTest {
        val vm = newViewModel(link("a"))
        val byId = vm.state.value.groups.associateBy { it.id }
        assertEquals('R', byId.getValue("recipes").letter)
        assertEquals('D', byId.getValue("dev-reads").letter)
        assertEquals('G', byId.getValue("games").letter)
        assertEquals(GroupColour.Peach, byId.getValue("recipes").colour)
        assertEquals(GroupColour.Blue, byId.getValue("dev-reads").colour)
        assertEquals(GroupColour.Mint, byId.getValue("games").colour)
    }

    @Test
    fun addedTextAtBoundaries() = runTest {
        val cases = listOf(
            0.seconds to "just now",
            59.seconds to "just now",
            1.minutes to "1m ago",
            59.minutes to "59m ago",
            1.hours to "1h ago",
            (23.hours + 59.minutes) to "23h ago",
            24.hours to "yesterday",
            (47.hours + 59.minutes) to "yesterday",
            48.hours to "2d ago",
            6.days to "6d ago",
            7.days to "1w ago",
            34.days to "4w ago",
            35.days to "1mo ago",
            60.days to "2mo ago",
            (-5).minutes to "just now",
        )
        for ((ago, expected) in cases) {
            store.links.value = listOf(link("a", ago = ago))
            val vm = HomeViewModel(store, groupStore, groupUndos, observeVisibleLibraryOf(store, groupStore, lock), clock, actions, lock, unlock)
            advanceUntilIdle()
            assertEquals("Added $expected", vm.addedFor("recipes"), "ago=$ago")
        }
    }

    @Test
    fun chipsAreDistinctNewestFirstSkippingNullSenders() = runTest {
        val vm = newViewModel(
            link("a", ago = 3.hours, senderApp = "Chrome"),
            link("b", ago = 1.hours, senderApp = "Slack"),
            link("c", ago = 2.hours, senderApp = null),
            link("d", ago = 4.hours, senderApp = "Slack"),
        )
        assertEquals(listOf("Slack", "Chrome"), vm.state.value.groups.first { it.id == "recipes" }.sources)
    }

    @Test
    fun placeholderCountIncludesInboxLinks() = runTest {
        val vm = newViewModel(link("a", "recipes"), link("b", null), link("c", "games"))
        assertEquals("Search 3 saved links", vm.state.value.placeholder)
    }

    @Test
    fun searchMatchesEachFieldIgnoringCaseNewestFirst() = runTest {
        val vm = newViewModel(
            link("https://x.com/1", "recipes", ago = 4.hours, title = "Needle in title"),
            link("https://x.com/2", "games", ago = 3.hours, domain = "needle.dev"),
            link("https://x.com/needle", null, ago = 2.hours),
            link("https://x.com/4", "dev-reads", ago = 1.hours, note = "a NEEDLE here"),
            link("https://x.com/5", "dev-reads", ago = 5.hours, title = "Other"),
        )
        send(vm, HomeIntent.QueryChanged("needle"))
        val results = vm.state.value.results!!
        assertEquals(
            listOf("https://x.com/4", "https://x.com/needle", "https://x.com/2", "https://x.com/1"),
            results.map { it.url },
        )
        assertEquals(listOf("Dev reads", "Inbox", "Games", "Recipes"), results.map { it.groupLabel })
        assertEquals('N', results[2].letter)
        assertEquals("needle.dev", results[2].domain)
    }

    @Test
    fun queryIsTrimmedAndWhitespaceOnlyIsNotSearching() = runTest {
        val vm = newViewModel(link("a", title = "Pasta"))
        send(vm, HomeIntent.QueryChanged("  pasta "))
        assertEquals(1, vm.state.value.results?.size)
        assertEquals("  pasta ", vm.state.value.query)
        send(vm, HomeIntent.QueryChanged("   "))
        assertNull(vm.state.value.results)
    }

    @Test
    fun queryWithNoHitsGivesEmptyResults() = runTest {
        val vm = newViewModel(link("a", title = "Pasta"))
        send(vm, HomeIntent.QueryChanged("zzz"))
        assertEquals(emptyList(), vm.state.value.results)
    }

    @Test
    fun clearingQueryRestoresGroups() = runTest {
        val vm = newViewModel(link("a", title = "Pasta"), link("b", null))
        val before = vm.state.value
        send(vm, HomeIntent.QueryChanged("pasta"))
        send(vm, HomeIntent.QueryCleared)
        assertEquals("", vm.state.value.query)
        assertNull(vm.state.value.results)
        assertEquals(before.groups, vm.state.value.groups)
        assertEquals(before.inboxCount, vm.state.value.inboxCount)
    }

    @Test
    fun storeEmissionWhileSearchingUpdatesResults() = runTest {
        val vm = newViewModel(link("a", title = "Pasta"))
        send(vm, HomeIntent.QueryChanged("pasta"))
        assertEquals(listOf("a"), vm.state.value.results?.map { it.url })
        store.links.value = listOf(link("a", title = "Pasta"), link("b", "games", title = "More pasta"))
        advanceUntilIdle()
        assertEquals(setOf("a", "b"), vm.state.value.results?.map { it.url }?.toSet())
        assertEquals("pasta", vm.state.value.query)
    }

    @Test
    fun newStoreEmissionUpdatesCountsAndOrder() = runTest {
        val vm = newViewModel(link("a", "recipes", ago = 1.hours))
        assertEquals("recipes", vm.state.value.groups.first().id)
        store.links.value = listOf(link("a", "recipes", ago = 1.hours), link("b", "games"))
        advanceUntilIdle()
        assertEquals(listOf("games", "recipes", "dev-reads"), vm.state.value.groups.map { it.id })
        assertEquals(1, vm.state.value.groups.first().count)
    }

    @Test
    fun groupsWithoutLinksFollowGroupsWithLinksInAlphabeticalOrder() = runTest {
        groupStore.groups.value = TestGroups + listOf(LinkGroup("art", "art", GroupColour.Rose))
        val vm = newViewModel(link("a", "recipes"))
        assertEquals(listOf("recipes", "art", "dev-reads", "games"), vm.state.value.groups.map { it.id })
    }

    @Test
    fun groupsWithoutLinksShowLinksLibraryWithCards() = runTest {
        val vm = newViewModel()
        assertEquals(HomeLibrary.Links, vm.state.value.library)
        assertEquals(3, vm.state.value.groups.size)
    }

    @Test
    fun stateStaysLoadingUntilGroupsEmit() = runTest {
        val vm = HomeViewModel(
            store, groupStore, groupUndos,
            observeVisibleLibraryOf(store, object : GroupStore by groupStore {
                override fun watchAll() = kotlinx.coroutines.flow.emptyFlow<List<LinkGroup>>()
            }),
            clock, actions, lock, unlock,
        )
        store.links.value = listOf(link("a"))
        advanceUntilIdle()
        assertEquals(HomeLibrary.Loading, vm.state.value.library)
    }

    @Test
    fun renamedGroupCardShowsNewNameMarkAndTint() = runTest {
        val vm = newViewModel(link("a"))
        groupStore.update("recipes", "Zeta", GroupColour.Rose)
        advanceUntilIdle()
        val card = vm.state.value.groups.first { it.id == "recipes" }
        assertEquals("Zeta", card.name)
        assertEquals('Z', card.letter)
        assertEquals(GroupColour.Rose, card.colour)
    }

    @Test
    fun newGroupTappedWhenResumedSendsEffect() = runTest {
        val vm = newViewModel(link("a"))
        send(vm, HomeIntent.Resumed)
        send(vm, HomeIntent.NewGroupTapped)
        val effects = mutableListOf<HomeEffect>()
        val job = launch { vm.effects.collect { effects += it } }
        advanceUntilIdle()
        job.cancel()
        assertEquals(listOf<HomeEffect>(HomeEffect.OpenNewGroup), effects)
    }

    @Test
    fun newGroupTappedWhenNotResumedSendsNothing() = runTest {
        val vm = newViewModel(link("a"))
        send(vm, HomeIntent.NewGroupTapped)
        val effects = mutableListOf<HomeEffect>()
        val job = launch { vm.effects.collect { effects += it } }
        advanceUntilIdle()
        job.cancel()
        assertEquals(emptyList(), effects)
    }

    @Test
    fun resumeRecomputesAddedText() = runTest {
        val vm = newViewModel(link("a"))
        assertEquals("Added just now", vm.addedFor("recipes"))
        clock.current = now + 2.hours
        send(vm, HomeIntent.Resumed)
        assertEquals("Added 2h ago", vm.addedFor("recipes"))
    }

    @Test
    fun tappingResultOpensAndMarksRead() = runTest {
        val vm = newViewModel(link("a", title = "Pasta"))
        send(vm, HomeIntent.Resumed)
        send(vm, HomeIntent.ResultTapped("a"))
        assertEquals(listOf("a"), actions.opened)
        assertEquals(listOf("a" to true), store.readCalls)
    }

    @Test
    fun failedOpenSendsEffectAndDoesNotMarkRead() = runTest {
        val vm = newViewModel(link("a"))
        actions.accept = false
        send(vm, HomeIntent.Resumed)
        send(vm, HomeIntent.ResultTapped("a"))
        val effects = mutableListOf<HomeEffect>()
        val job = launch { vm.effects.collect { effects += it } }
        advanceUntilIdle()
        job.cancel()
        assertEquals(listOf<HomeEffect>(HomeEffect.ShowMessage("Couldn't open this link")), effects)
        assertEquals(emptyList(), store.readCalls)
    }

    @Test
    fun tapBeforeResumedIsIgnored() = runTest {
        val vm = newViewModel(link("a"))
        send(vm, HomeIntent.ResultTapped("a"))
        assertEquals(emptyList(), actions.opened)
        assertEquals(emptyList(), store.readCalls)
    }

    @Test
    fun tapAfterPausedIsIgnored() = runTest {
        val vm = newViewModel(link("a"))
        send(vm, HomeIntent.Resumed)
        send(vm, HomeIntent.Paused)
        send(vm, HomeIntent.ResultTapped("a"))
        assertEquals(emptyList(), actions.opened)
    }

    @Test
    fun tapAfterPausedThenResumedOpens() = runTest {
        val vm = newViewModel(link("a"))
        send(vm, HomeIntent.Resumed)
        send(vm, HomeIntent.Paused)
        send(vm, HomeIntent.Resumed)
        send(vm, HomeIntent.ResultTapped("a"))
        assertEquals(listOf("a"), actions.opened)
    }

    @Test
    fun inboxTappedWhenResumedOpensInbox() = runTest {
        val vm = newViewModel(link("a", groupId = null))
        send(vm, HomeIntent.Resumed)
        send(vm, HomeIntent.InboxTapped)
        val effects = mutableListOf<HomeEffect>()
        val job = launch { vm.effects.collect { effects += it } }
        advanceUntilIdle()
        job.cancel()
        assertEquals(listOf<HomeEffect>(HomeEffect.OpenInbox), effects)
    }

    @Test
    fun inboxTappedWhenNotResumedIsIgnored() = runTest {
        val vm = newViewModel(link("a", groupId = null))
        send(vm, HomeIntent.InboxTapped)
        send(vm, HomeIntent.Resumed)
        send(vm, HomeIntent.Paused)
        send(vm, HomeIntent.InboxTapped)
        val effects = mutableListOf<HomeEffect>()
        val job = launch { vm.effects.collect { effects += it } }
        advanceUntilIdle()
        job.cancel()
        assertEquals(emptyList(), effects)
    }

    private fun deleted(mode: LinksOnDelete, count: Int, name: String = "Recipes") = DeletedGroup(
        LinkGroup("recipes", name, GroupColour.Peach),
        Instant.fromEpochMilliseconds(0),
        mode,
        List(count) { link("u$it") },
    )

    private fun TestScope.resumedWith(d: DeletedGroup?): HomeViewModel {
        val vm = newViewModel(link("a", groupId = null))
        d?.let { groupUndos.offer(GroupUndo.Delete(it)) }
        send(vm, HomeIntent.Resumed)
        return vm
    }

    @Test
    fun resumedWithDeletedGroupShowsTextForEachCase() = runTest {
        val cases = listOf(
            deleted(LinksOnDelete.MoveToInbox, 41, "Dev reads") to "Dev reads deleted · 41 links moved to Inbox",
            deleted(LinksOnDelete.MoveToInbox, 1) to "Recipes deleted · 1 link moved to Inbox",
            deleted(LinksOnDelete.Delete, 3) to "Recipes deleted · 3 links deleted",
            deleted(LinksOnDelete.Delete, 1) to "Recipes deleted · 1 link deleted",
            deleted(LinksOnDelete.MoveToInbox, 0) to "Recipes deleted",
            deleted(LinksOnDelete.Delete, 0) to "Recipes deleted",
        )
        for ((d, text) in cases) {
            val vm = resumedWith(d)
            assertEquals(text, vm.state.value.undoMessage)
            assertNull(groupUndos.pending.first())
        }
    }

    @Test
    fun undoTappedRestoresOnceAndClearsMessage() = runTest {
        val d = deleted(LinksOnDelete.MoveToInbox, 2)
        val vm = resumedWith(d)
        send(vm, HomeIntent.UndoTapped)
        assertEquals(listOf(d), groupStore.restoreCalls)
        assertNull(vm.state.value.undoMessage)
        send(vm, HomeIntent.UndoTapped)
        assertEquals(1, groupStore.restoreCalls.size)
    }

    @Test
    fun undoDismissedClearsMessageWithoutRestore() = runTest {
        val vm = resumedWith(deleted(LinksOnDelete.Delete, 2))
        send(vm, HomeIntent.UndoDismissed)
        assertNull(vm.state.value.undoMessage)
        send(vm, HomeIntent.UndoTapped)
        assertEquals(emptyList(), groupStore.restoreCalls)
    }

    @Test
    fun pausedEndsUndo() = runTest {
        val vm = resumedWith(deleted(LinksOnDelete.MoveToInbox, 2))
        send(vm, HomeIntent.Paused)
        assertNull(vm.state.value.undoMessage)
        send(vm, HomeIntent.Resumed)
        assertNull(vm.state.value.undoMessage)
        send(vm, HomeIntent.UndoTapped)
        assertEquals(emptyList(), groupStore.restoreCalls)
    }

    @Test
    fun emissionsKeepUndoMessage() = runTest {
        val vm = resumedWith(deleted(LinksOnDelete.MoveToInbox, 2))
        val message = vm.state.value.undoMessage
        store.links.value = store.links.value + link("b")
        groupStore.groups.value += LinkGroup("new", "New", GroupColour.Blue)
        advanceUntilIdle()
        assertEquals(message, vm.state.value.undoMessage)
    }

    @Test
    fun restoreFailureClearsMessageAndDoesNotCrash() = runTest {
        val vm = resumedWith(deleted(LinksOnDelete.MoveToInbox, 2))
        groupStore.failWrites = true
        send(vm, HomeIntent.UndoTapped)
        assertNull(vm.state.value.undoMessage)
        assertEquals(1, groupStore.restoreCalls.size)
    }

    private suspend fun makePrivate(id: String) = groupStore.setPrivate(id, true)

    private fun privateLibrary() = arrayOf(
        link("pub", "games", title = "Pasta"),
        link("inbox", null, title = "Pasta"),
        link("priv", "recipes", title = "Pasta"),
        link("noted", "recipes", note = "secret sauce"),
    )

    @Test
    fun lockedHomeLeavesOutPrivateCardsCountsAndSearchHits() = runTest {
        makePrivate("recipes")
        val vm = newViewModel(*privateLibrary())
        assertEquals(listOf("games", "dev-reads"), vm.state.value.groups.map { it.id })
        assertEquals(1, vm.state.value.inboxCount)
        assertEquals("Search 2 saved links", vm.state.value.placeholder)
        send(vm, HomeIntent.QueryChanged("pasta"))
        assertEquals(setOf("pub", "inbox"), vm.state.value.results?.map { it.url }?.toSet())
        send(vm, HomeIntent.QueryChanged("secret"))
        assertEquals(emptyList(), vm.state.value.results)
    }

    @Test
    fun unlockedHomeShowsPrivateContent() = runTest {
        makePrivate("recipes")
        lock.unlock()
        val vm = newViewModel(*privateLibrary())
        assertEquals(listOf("games", "dev-reads"), vm.state.value.groups.map { it.id })
        assertEquals(listOf("recipes"), vm.state.value.privateGroups.map { it.id })
        assertEquals("Search all links, private too", vm.state.value.placeholder)
        send(vm, HomeIntent.QueryChanged("secret"))
        assertEquals(listOf("noted"), vm.state.value.results?.map { it.url })
    }

    @Test
    fun lockingWhileHomeIsOpenHidesPrivateContent() = runTest {
        makePrivate("recipes")
        lock.unlock()
        val vm = newViewModel(*privateLibrary())
        send(vm, HomeIntent.QueryChanged("secret"))
        lock.lock()
        advanceUntilIdle()
        assertEquals(emptyList(), vm.state.value.results)
        assertEquals(listOf("games", "dev-reads"), vm.state.value.groups.map { it.id })
        assertEquals("Search 2 saved links", vm.state.value.placeholder)
    }

    @Test
    fun onlyPrivateContentIsEmptyWhileLocked() = runTest {
        groupStore.groups.value = listOf(LinkGroup("p", "Hidden", GroupColour.Rose, isPrivate = true))
        val vm = newViewModel(link("a", "p"))
        assertEquals(HomeLibrary.Empty, vm.state.value.library)
        lock.unlock()
        advanceUntilIdle()
        assertEquals(HomeLibrary.Links, vm.state.value.library)
    }

    @Test
    fun lockingRemovesAPrivateUndo() = runTest {
        lock.unlock()
        val d = deleted(LinksOnDelete.MoveToInbox, 2)
        val vm = resumedWith(d.copy(group = d.group.copy(isPrivate = true)))
        assertEquals("Recipes deleted · 2 links moved to Inbox", vm.state.value.undoMessage)
        lock.lock()
        advanceUntilIdle()
        assertNull(vm.state.value.undoMessage)
        send(vm, HomeIntent.UndoTapped)
        assertEquals(emptyList(), groupStore.restoreCalls)
    }

    @Test
    fun lockingKeepsAPublicUndo() = runTest {
        lock.unlock()
        val vm = resumedWith(deleted(LinksOnDelete.MoveToInbox, 2))
        lock.lock()
        advanceUntilIdle()
        assertEquals("Recipes deleted · 2 links moved to Inbox", vm.state.value.undoMessage)
    }

    private fun TestScope.resumedWithPrivateLibrary(): HomeViewModel {
        groupStore.groups.value = TestGroups.map { if (it.id == "recipes") it.copy(isPrivate = true) else it }
        val vm = newViewModel(*privateLibrary())
        send(vm, HomeIntent.Resumed)
        return vm
    }

    @Test
    fun unlockingAddsPrivateResultsAndKeepsTheQuery() = runTest {
        val vm = resumedWithPrivateLibrary()
        send(vm, HomeIntent.QueryChanged("pasta"))
        assertTrue(vm.state.value.canUnlock)
        assertFalse(vm.state.value.unlocked)

        send(vm, HomeIntent.UnlockRequested)

        assertEquals("pasta", vm.state.value.query)
        assertEquals(
            mapOf("pub" to false, "inbox" to false, "priv" to true),
            vm.state.value.results?.associate { it.url to it.isPrivate },
        )
        assertTrue(vm.state.value.unlocked)
        assertFalse(vm.state.value.canUnlock)
    }

    @Test
    fun aRefusedCheckChangesNothing() = runTest {
        val vm = resumedWithPrivateLibrary()
        verifier.answer = false
        val before = vm.state.value

        send(vm, HomeIntent.UnlockRequested)

        assertEquals(before, vm.state.value)
        assertNull(lock.session.value)
        assertEquals(1, verifier.confirmCalls)
    }

    @Test
    fun withoutAScreenLockTheSetUpSheetOpensAndNothingIsAsked() = runTest {
        val vm = resumedWithPrivateLibrary()
        verifier.setUp = false
        val effects = mutableListOf<HomeEffect>()
        val job = launch { vm.effects.collect { effects += it } }

        send(vm, HomeIntent.UnlockRequested)

        assertEquals(listOf<HomeEffect>(HomeEffect.OpenSetUpLock), effects)
        assertEquals(0, verifier.confirmCalls)
        assertEquals(0, verifier.settingsCalls)
        assertNull(lock.session.value)
        job.cancel()
    }

    @Test
    fun tappingScreenLockSettingsOpensThem() = runTest {
        val vm = resumedWithPrivateLibrary()

        send(vm, HomeIntent.ScreenLockSettingsTapped)

        assertEquals(1, verifier.settingsCalls)
    }

    @Test
    fun unlockIsIgnoredWhileUnlocked() = runTest {
        lock.unlock()
        val vm = resumedWithPrivateLibrary()

        send(vm, HomeIntent.UnlockRequested)

        assertEquals(0, verifier.confirmCalls)
    }

    @Test
    fun unlockIsIgnoredWithoutPrivateGroups() = runTest {
        val vm = newViewModel(link("a"))
        send(vm, HomeIntent.Resumed)
        assertFalse(vm.state.value.canUnlock)

        send(vm, HomeIntent.UnlockRequested)

        assertEquals(0, verifier.confirmCalls)
    }

    @Test
    fun unlockIsIgnoredAfterTheLastPrivateGroupIsDeleted() = runTest {
        val vm = resumedWithPrivateLibrary()

        groupStore.delete("recipes", LinksOnDelete.Delete)
        advanceUntilIdle()
        send(vm, HomeIntent.UnlockRequested)

        assertFalse(vm.state.value.canUnlock)
        assertEquals(0, verifier.confirmCalls)
    }

    @Test
    fun aSecondRequestWhileTheCheckRunsIsIgnored() = runTest {
        val vm = resumedWithPrivateLibrary()
        verifier.pending = CompletableDeferred()

        send(vm, HomeIntent.UnlockRequested)
        send(vm, HomeIntent.UnlockRequested)

        assertEquals(1, verifier.confirmCalls)
        verifier.pending?.complete(false)
        advanceUntilIdle()
        send(vm, HomeIntent.UnlockRequested)
        assertEquals(2, verifier.confirmCalls)
    }

    @Test
    fun unlockIsIgnoredWhilePaused() = runTest {
        val vm = resumedWithPrivateLibrary()
        send(vm, HomeIntent.Paused)

        send(vm, HomeIntent.UnlockRequested)

        assertEquals(0, verifier.confirmCalls)
    }

    @Test
    fun unlockingWorksFromAnEmptyHome() = runTest {
        groupStore.groups.value = listOf(LinkGroup("p", "Hidden", GroupColour.Rose, isPrivate = true))
        val vm = newViewModel(link("a", "p"))
        send(vm, HomeIntent.Resumed)
        assertEquals(HomeLibrary.Empty, vm.state.value.library)
        assertTrue(vm.state.value.canUnlock)

        send(vm, HomeIntent.UnlockRequested)

        assertEquals(HomeLibrary.Links, vm.state.value.library)
        assertEquals(listOf("p"), vm.state.value.privateGroups.map { it.id })
        assertEquals(emptyList(), vm.state.value.groups)
    }

    @Test
    fun privateAndPublicGroupsAreSortedTheSameWay() = runTest {
        lock.unlock()
        groupStore.groups.value = listOf("art", "bikes", "cars", "dogs", "eggs", "figs").mapIndexed { i, id ->
            LinkGroup(id, id, GroupColour.Rose, isPrivate = i % 2 == 0)
        }
        val vm = newViewModel(link("a", "cars", ago = 1.hours), link("b", "eggs"), link("c", "dogs"))

        assertEquals(listOf("eggs", "cars", "art"), vm.state.value.privateGroups.map { it.id })
        assertEquals(listOf("dogs", "bikes", "figs"), vm.state.value.groups.map { it.id })
    }

    @Test
    fun lockNowLocksWithoutAMessage() = runTest {
        lock.unlock()
        val vm = resumedWithPrivateLibrary()
        val effects = mutableListOf<HomeEffect>()
        val job = launch { vm.effects.collect { effects += it } }

        send(vm, HomeIntent.LockNowTapped)

        assertNull(lock.session.value)
        assertFalse(vm.state.value.unlocked)
        assertEquals(emptyList(), vm.state.value.privateGroups)
        assertEquals(emptyList(), effects)
        job.cancel()
    }

    @Test
    fun staysUnlockedWithNoPrivateGroupsLeft() = runTest {
        lock.unlock()
        val vm = resumedWithPrivateLibrary()

        groupStore.delete("recipes", LinksOnDelete.Delete)
        advanceUntilIdle()

        assertTrue(vm.state.value.unlocked)
        assertEquals(emptyList(), vm.state.value.privateGroups)
    }

    private fun TestScope.resumedAfterTurningPrivateOff(): HomeViewModel {
        lock.unlock()
        val vm = newViewModel(link("a"))
        groupUndos.offer(GroupUndo.MakePublic(LinkGroup("recipes", "Recipes", GroupColour.Peach, isPrivate = true)))
        send(vm, HomeIntent.Resumed)
        return vm
    }

    private fun recipesArePrivate() = groupStore.groups.value.first { it.id == "recipes" }.isPrivate

    @Test
    fun undoAfterTurningPrivateOffMakesTheGroupPrivateWithoutACheck() = runTest {
        val vm = resumedAfterTurningPrivateOff()
        assertEquals("Recipes is back on Home", vm.state.value.undoMessage)

        send(vm, HomeIntent.UndoTapped)

        assertTrue(recipesArePrivate())
        assertNull(vm.state.value.undoMessage)
        assertEquals(0, verifier.confirmCalls)
    }

    private fun TestScope.assertUndoEndedBy(end: (HomeViewModel) -> Unit) {
        val vm = resumedAfterTurningPrivateOff()

        end(vm)
        advanceUntilIdle()

        assertNull(vm.state.value.undoMessage)
        send(vm, HomeIntent.UndoTapped)
        assertFalse(recipesArePrivate())
    }

    @Test
    fun undoAfterTurningPrivateOffIsGoneOnLock() = runTest { assertUndoEndedBy { lock.lock() } }

    @Test
    fun undoAfterTurningPrivateOffIsGoneOnPause() = runTest { assertUndoEndedBy { it.onIntent(HomeIntent.Paused) } }

    @Test
    fun undoAfterTurningPrivateOffIsGoneOnDismiss() = runTest { assertUndoEndedBy { it.onIntent(HomeIntent.UndoDismissed) } }
}
