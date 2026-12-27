package org.example.clink.feature.group

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import org.example.clink.core.FakeIdentityVerifier
import org.example.clink.core.auth.UnlockPrivateGroups
import org.example.clink.core.url.LinkActions
import org.example.clink.data.links.DeletedGroup
import org.example.clink.data.links.GroupStore
import org.example.clink.data.links.GroupUndo
import org.example.clink.data.links.GroupUndoHolder
import org.example.clink.data.links.FakeGroupStore
import org.example.clink.data.links.LinkGroup
import org.example.clink.data.links.LinksOnDelete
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
class GroupDetailViewModelTest {
    private val now = Instant.fromEpochMilliseconds(1_000_000_000_000)
    private val clock = MutableClock(now)
    private val store = FakeSavedLinkStore()
    private val groupStore = FakeGroupStore()
    private val actions = FakeLinkActions()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private val lock = PrivacyLock()
    private val groupUndos = GroupUndoHolder(lock)
    private val verifier = FakeIdentityVerifier()
    private val unlock = UnlockPrivateGroups(lock, verifier)

    private fun deletedOf(id: String) = DeletedGroup(
        LinkGroup(id, id, GroupColour.Blue), Instant.fromEpochMilliseconds(0), LinksOnDelete.MoveToInbox, emptyList(),
    )

    private fun TestScope.effectsOf(vm: GroupDetailViewModel): List<GroupDetailEffect> {
        val effects = mutableListOf<GroupDetailEffect>()
        val job = launch { vm.effects.collect { effects += it } }
        advanceUntilIdle()
        job.cancel()
        return effects
    }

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

    private fun TestScope.newViewModel(vararg links: SavedLink, groupId: String = "recipes"): GroupDetailViewModel {
        store.links.value = links.toList()
        val vm = GroupDetailViewModel(groupId, store, observeVisibleLibraryOf(store, groupStore, lock), groupUndos, clock, actions, groupStore, unlock)
        advanceUntilIdle()
        return vm
    }

    private fun TestScope.send(vm: GroupDetailViewModel, intent: GroupDetailIntent) {
        vm.onIntent(intent)
        advanceUntilIdle()
    }

    @Test
    fun headerShowsNameLetterAndTint() = runTest {
        val vm = newViewModel(link("a"))
        val header = vm.state.value.header!!
        assertEquals("Recipes", header.name)
        assertEquals('R', header.letter)
        assertEquals(GroupColour.Peach, header.colour)
    }

    @Test
    fun summaryCountsLinksAndUnread() = runTest {
        val vm = newViewModel(link("a"), link("b"), link("c", isRead = true))
        assertEquals("3 links · 2 unread", vm.state.value.header!!.summary)
        assertEquals(3, vm.state.value.header!!.linkCount)
        assertEquals(2, vm.state.value.header!!.unreadCount)
    }

    @Test
    fun summaryForSingleLinkAndAllRead() = runTest {
        assertEquals("1 link · 1 unread", newViewModel(link("a")).state.value.header!!.summary)
        assertEquals("1 link", newViewModel(link("a", isRead = true)).state.value.header!!.summary)
        assertEquals("2 links", newViewModel(link("a", isRead = true), link("b", isRead = true)).state.value.header!!.summary)
    }

    @Test
    fun summaryIsZeroLinksForEmptyGroup() = runTest {
        assertEquals("0 links", newViewModel(link("a", groupId = "games")).state.value.header!!.summary)
    }

    @Test
    fun headerIsNullBeforeFirstEmission() = runTest {
        val silent = object : SavedLinkStore by store {
            override fun watchAll(): Flow<List<SavedLink>> = kotlinx.coroutines.flow.emptyFlow()
        }
        val vm = GroupDetailViewModel("recipes", silent, observeVisibleLibraryOf(silent), groupUndos, clock, actions, groupStore, unlock)
        advanceUntilIdle()
        assertNull(vm.state.value.header)
    }

    @Test
    fun moreTappedWhenResumedSendsOpenGroupOptions() = runTest {
        val vm = newViewModel(link("a"))
        send(vm, GroupDetailIntent.Resumed)
        send(vm, GroupDetailIntent.MoreTapped)
        val effects = mutableListOf<GroupDetailEffect>()
        val job = launch { vm.effects.collect { effects += it } }
        advanceUntilIdle()
        job.cancel()
        assertEquals(listOf<GroupDetailEffect>(GroupDetailEffect.OpenGroupOptions), effects)
        assertEquals("Recipes", vm.state.value.header!!.name)
        assertEquals(1, vm.state.value.header!!.linkCount)
        assertEquals("1 link", vm.state.value.header!!.countText)
    }

    @Test
    fun moreTappedWhenNotResumedSendsNothing() = runTest {
        val vm = newViewModel(link("a"))
        send(vm, GroupDetailIntent.MoreTapped)
        val effects = mutableListOf<GroupDetailEffect>()
        val job = launch { vm.effects.collect { effects += it } }
        advanceUntilIdle()
        job.cancel()
        assertEquals(emptyList(), effects)
    }

    @Test
    fun renameTappedOpensEditor() = runTest {
        val vm = newViewModel(link("a"))
        send(vm, GroupDetailIntent.RenameTapped)
        val effects = mutableListOf<GroupDetailEffect>()
        val job = launch { vm.effects.collect { effects += it } }
        advanceUntilIdle()
        job.cancel()
        assertEquals(listOf<GroupDetailEffect>(GroupDetailEffect.OpenEditGroup("recipes")), effects)
    }

    @Test
    fun deleteTappedOpensDeleteGroup() = runTest {
        val vm = newViewModel(link("a"))
        send(vm, GroupDetailIntent.DeleteTapped)
        val effects = mutableListOf<GroupDetailEffect>()
        val job = launch { vm.effects.collect { effects += it } }
        advanceUntilIdle()
        job.cancel()
        assertEquals(listOf<GroupDetailEffect>(GroupDetailEffect.OpenDeleteGroup), effects)
    }

    @Test
    fun holderNamingThisGroupWhileResumedSendsCloseOnce() = runTest {
        val vm = newViewModel(link("a"))
        send(vm, GroupDetailIntent.Resumed)
        groupUndos.offer(GroupUndo.Delete(deletedOf("recipes")))
        advanceUntilIdle()
        send(vm, GroupDetailIntent.Resumed)
        assertEquals(listOf<GroupDetailEffect>(GroupDetailEffect.Close), effectsOf(vm))
    }

    @Test
    fun holderNamingThisGroupWhilePausedWaitsForResume() = runTest {
        val vm = newViewModel(link("a"))
        groupUndos.offer(GroupUndo.Delete(deletedOf("recipes")))
        advanceUntilIdle()
        assertEquals(emptyList(), effectsOf(vm))
        send(vm, GroupDetailIntent.Resumed)
        assertEquals(listOf<GroupDetailEffect>(GroupDetailEffect.Close), effectsOf(vm))
    }

    @Test
    fun holderNamingAnotherGroupOrNullSendsNoClose() = runTest {
        val vm = newViewModel(link("a"))
        send(vm, GroupDetailIntent.Resumed)
        groupUndos.offer(GroupUndo.Delete(deletedOf("games")))
        advanceUntilIdle()
        groupUndos.take()
        advanceUntilIdle()
        assertEquals(emptyList(), effectsOf(vm))
    }

    @Test
    fun unknownGroupLeavesHeaderNullAfterEmission() = runTest {
        val vm = newViewModel(link("a"), groupId = "missing")
        assertNull(vm.state.value.header)
        assertEquals(emptyList(), vm.state.value.rows)
    }

    @Test
    fun headerFollowsRenameAndRecolour() = runTest {
        val vm = newViewModel(link("a"))
        groupStore.update("recipes", "Zeta", GroupColour.Rose)
        advanceUntilIdle()
        val header = vm.state.value.header!!
        assertEquals("Zeta", header.name)
        assertEquals('Z', header.letter)
        assertEquals(GroupColour.Rose, header.colour)
    }

    @Test
    fun onlyThisGroupsLinksAreListedNewestFirst() = runTest {
        val vm = newViewModel(
            link("old", ago = 3.hours),
            link("new", ago = 1.hours),
            link("other", groupId = "games"),
            link("inbox", groupId = null),
            link("unknown", groupId = "removed"),
        )
        assertEquals(listOf("new", "old"), vm.state.value.rows.map { it.url })
        assertEquals(2, vm.state.value.header!!.linkCount)
    }

    @Test
    fun metaLineIncludesSenderAppWhenKnown() = runTest {
        val vm = newViewModel(
            link("a", ago = 2.hours, senderApp = "Chrome", domain = "site.com"),
            link("b", ago = 3.hours, senderApp = null, domain = "other.com"),
        )
        assertEquals(listOf("site.com · from Chrome · 2h ago", "other.com · 3h ago"), vm.state.value.rows.map { it.meta })
    }

    @Test
    fun rowCarriesNoteLetterAndUnreadFlag() = runTest {
        val vm = newViewModel(
            link("a", ago = 1.hours, note = "for dinner", domain = "site.com"),
            link("b", ago = 2.hours, isRead = true),
        )
        val (a, b) = vm.state.value.rows
        assertEquals("for dinner", a.note)
        assertEquals('S', a.letter)
        assertTrue(a.unread)
        assertEquals(null, b.note)
        assertFalse(b.unread)
    }

    @Test
    fun unreadFilterShowsOnlyUnreadAndAllShowsEverything() = runTest {
        val vm = newViewModel(link("a", ago = 1.hours), link("b", ago = 2.hours, isRead = true))
        send(vm, GroupDetailIntent.FilterPicked(LinkFilter.Unread))
        assertEquals(LinkFilter.Unread, vm.state.value.filter)
        assertEquals(listOf("a"), vm.state.value.rows.map { it.url })
        send(vm, GroupDetailIntent.FilterPicked(LinkFilter.All))
        assertEquals(listOf("a", "b"), vm.state.value.rows.map { it.url })
    }

    @Test
    fun emptyGroupShowsNoLinks() = runTest {
        val vm = newViewModel(link("a", groupId = "games"))
        assertEquals(GroupEmptyState.NoLinks, vm.state.value.empty)
        assertEquals(emptyList(), vm.state.value.rows)
    }

    @Test
    fun unreadFilterWithEverythingReadShowsAllCaughtUp() = runTest {
        val vm = newViewModel(link("a", isRead = true))
        assertEquals(GroupEmptyState.None, vm.state.value.empty)
        send(vm, GroupDetailIntent.FilterPicked(LinkFilter.Unread))
        assertEquals(GroupEmptyState.AllCaughtUp, vm.state.value.empty)
    }

    @Test
    fun newSaveToGroupAddsRowAndUpdatesCounts() = runTest {
        val vm = newViewModel(link("a", ago = 1.hours))
        store.links.value = listOf(link("a", ago = 1.hours), link("b"))
        advanceUntilIdle()
        assertEquals(listOf("b", "a"), vm.state.value.rows.map { it.url })
        assertEquals("2 links · 2 unread", vm.state.value.header!!.summary)
    }

    @Test
    fun tappingLinkOpensItMarksReadAndClearsDot() = runTest {
        val vm = newViewModel(link("a"), link("b", ago = 1.hours))
        send(vm, GroupDetailIntent.Resumed)
        send(vm, GroupDetailIntent.LinkTapped("a"))
        assertEquals(listOf("a"), actions.opened)
        assertEquals(listOf("a" to true), store.readCalls)
        assertFalse(vm.state.value.rows.first { it.url == "a" }.unread)
        assertEquals(1, vm.state.value.header!!.unreadCount)
    }

    @Test
    fun openedLinkDropsOutOfUnreadFilter() = runTest {
        val vm = newViewModel(link("a"))
        send(vm, GroupDetailIntent.Resumed)
        send(vm, GroupDetailIntent.FilterPicked(LinkFilter.Unread))
        send(vm, GroupDetailIntent.LinkTapped("a"))
        assertEquals(GroupEmptyState.AllCaughtUp, vm.state.value.empty)
    }

    @Test
    fun failedOpenKeepsLinkUnreadAndSendsEffect() = runTest {
        val vm = newViewModel(link("a"))
        actions.accept = false
        send(vm, GroupDetailIntent.Resumed)
        send(vm, GroupDetailIntent.LinkTapped("a"))
        val effects = mutableListOf<GroupDetailEffect>()
        val job = launch { vm.effects.collect { effects += it } }
        advanceUntilIdle()
        job.cancel()
        assertEquals(listOf<GroupDetailEffect>(GroupDetailEffect.ShowMessage("Couldn't open this link")), effects)
        assertEquals(emptyList(), store.readCalls)
        assertTrue(vm.state.value.rows.single().unread)
    }

    @Test
    fun resumedRefreshesTimeAgo() = runTest {
        val vm = newViewModel(link("a", domain = "site.com"))
        assertEquals("site.com · just now", vm.state.value.rows.single().meta)
        clock.current = now + 2.hours
        send(vm, GroupDetailIntent.Resumed)
        assertEquals("site.com · 2h ago", vm.state.value.rows.single().meta)
    }

    @Test
    fun tapBeforeResumedIsIgnored() = runTest {
        val vm = newViewModel(link("a"))
        send(vm, GroupDetailIntent.LinkTapped("a"))
        assertEquals(emptyList(), actions.opened)
        assertEquals(emptyList(), store.readCalls)
    }

    @Test
    fun tapAfterPausedIsIgnored() = runTest {
        val vm = newViewModel(link("a"))
        send(vm, GroupDetailIntent.Resumed)
        send(vm, GroupDetailIntent.Paused)
        send(vm, GroupDetailIntent.LinkTapped("a"))
        assertEquals(emptyList(), actions.opened)
    }

    @Test
    fun tapAfterPausedThenResumedOpens() = runTest {
        val vm = newViewModel(link("a"))
        send(vm, GroupDetailIntent.Resumed)
        send(vm, GroupDetailIntent.Paused)
        send(vm, GroupDetailIntent.Resumed)
        send(vm, GroupDetailIntent.LinkTapped("a"))
        assertEquals(listOf("a"), actions.opened)
    }

    @Test
    fun linkOptionsWhenResumedOpensOptions() = runTest {
        val vm = newViewModel(link("a"))
        send(vm, GroupDetailIntent.Resumed)
        send(vm, GroupDetailIntent.LinkOptionsRequested("a"))
        val effects = mutableListOf<GroupDetailEffect>()
        val job = launch { vm.effects.collect { effects += it } }
        advanceUntilIdle()
        job.cancel()
        assertEquals(listOf<GroupDetailEffect>(GroupDetailEffect.OpenLinkOptions("a")), effects)
    }

    @Test
    fun linkOptionsWhenNotResumedDoesNothing() = runTest {
        val vm = newViewModel(link("a"))
        send(vm, GroupDetailIntent.LinkOptionsRequested("a"))
        val effects = mutableListOf<GroupDetailEffect>()
        val job = launch { vm.effects.collect { effects += it } }
        advanceUntilIdle()
        job.cancel()
        assertEquals(emptyList(), effects)
    }

    @Test
    fun movedLinkLeavesRowsAndCountsDrop() = runTest {
        val vm = newViewModel(link("a"), link("b", isRead = true))
        assertEquals(2, vm.state.value.header!!.linkCount)
        assertEquals(1, vm.state.value.header!!.unreadCount)
        store.move("a", "games")
        advanceUntilIdle()
        assertEquals(listOf("b"), vm.state.value.rows.map { it.url })
        assertEquals(1, vm.state.value.header!!.linkCount)
        assertEquals(0, vm.state.value.header!!.unreadCount)
    }

    @Test
    fun deletedLinkLeavesRowsAndCountsDrop() = runTest {
        val vm = newViewModel(link("a"), link("b", isRead = true))
        store.delete("a")
        advanceUntilIdle()
        assertEquals(listOf("b"), vm.state.value.rows.map { it.url })
        assertEquals(1, vm.state.value.header!!.linkCount)
        assertEquals(0, vm.state.value.header!!.unreadCount)
    }

    @Test
    fun privateGroupIsShownUnlockedAndGoneAfterLocking() = runTest {
        groupStore.setPrivate("recipes", true)
        lock.unlock()
        val vm = newViewModel(link("a"))
        assertEquals("Recipes", vm.state.value.header?.name)
        assertEquals(listOf("a"), vm.state.value.rows.map { it.url })
        lock.lock()
        advanceUntilIdle()
        assertNull(vm.state.value.header)
        assertEquals(emptyList(), vm.state.value.rows)
    }

    @Test
    fun privateGroupOpenedWhileLockedShowsNothing() = runTest {
        groupStore.setPrivate("recipes", true)
        val vm = newViewModel(link("a"))
        assertNull(vm.state.value.header)
        assertEquals(emptyList(), vm.state.value.rows)
    }

    private val recipes get() = groupStore.groups.value.first { it.id == "recipes" }

    private fun TestScope.privatePage(store: GroupStore = groupStore): GroupDetailViewModel {
        lock.unlock()
        groupStore.groups.value = groupStore.groups.value.map { if (it.id == "recipes") it.copy(isPrivate = true) else it }
        return switchingPage(store)
    }

    private fun TestScope.switchingPage(store: GroupStore = groupStore): GroupDetailViewModel {
        val vm = GroupDetailViewModel(
            "recipes", this@GroupDetailViewModelTest.store, observeVisibleLibraryOf(this@GroupDetailViewModelTest.store, groupStore, lock),
            groupUndos, clock, actions, store, unlock,
        )
        advanceUntilIdle()
        return vm
    }

    private val madePrivate = listOf(
        GroupDetailEffect.ShowLongMessage("Recipes is private. Pull down on Home to open it."),
        GroupDetailEffect.GoHome,
    )

    @Test
    fun turningPrivateOnUnlocksThenWritesAndGoesHome() = runTest {
        var unlockedAtWrite = false
        val vm = switchingPage(object : GroupStore by groupStore {
            override suspend fun setPrivate(id: String, isPrivate: Boolean) {
                unlockedAtWrite = lock.session.value != null
                groupStore.setPrivate(id, isPrivate)
            }
        })

        send(vm, GroupDetailIntent.PrivateSwitched(true))

        assertTrue(unlockedAtWrite)
        assertTrue(recipes.isPrivate)
        assertTrue(vm.state.value.header!!.isPrivate)
        assertEquals(madePrivate, effectsOf(vm))
        assertEquals(1, verifier.confirmCalls)
        assertNull(groupUndos.take())
    }

    @Test
    fun aRefusedCheckLeavesTheGroupPublic() = runTest {
        verifier.answer = false
        val vm = switchingPage()

        send(vm, GroupDetailIntent.PrivateSwitched(true))

        assertFalse(recipes.isPrivate)
        assertNull(lock.session.value)
        assertEquals(emptyList(), effectsOf(vm))
        verifier.answer = true
        send(vm, GroupDetailIntent.PrivateSwitched(true))
        assertTrue(recipes.isPrivate)
    }

    @Test
    fun turningPrivateOnWithoutAScreenLockOpensTheSetUpSheet() = runTest {
        verifier.setUp = false
        val vm = switchingPage()

        send(vm, GroupDetailIntent.PrivateSwitched(true))

        assertEquals(listOf<GroupDetailEffect>(GroupDetailEffect.OpenSetUpLock), effectsOf(vm))
        assertFalse(recipes.isPrivate)
        assertEquals(0, verifier.confirmCalls)
        send(vm, GroupDetailIntent.ScreenLockSettingsTapped)
        assertEquals(1, verifier.settingsCalls)
    }

    @Test
    fun turningPrivateOnWhileUnlockedAsksNothing() = runTest {
        lock.unlock()
        val vm = switchingPage()

        send(vm, GroupDetailIntent.PrivateSwitched(true))

        assertEquals(0, verifier.confirmCalls)
        assertEquals(madePrivate, effectsOf(vm))
    }

    @Test
    fun aFailedSwitchOnSendsNothingAndCanBeTriedAgain() = runTest {
        groupStore.failWrites = true
        val vm = switchingPage()

        send(vm, GroupDetailIntent.PrivateSwitched(true))

        assertFalse(vm.state.value.header!!.isPrivate)
        assertEquals(emptyList(), effectsOf(vm))
        groupStore.failWrites = false
        send(vm, GroupDetailIntent.PrivateSwitched(true))
        assertEquals(madePrivate, effectsOf(vm))
    }

    @Test
    fun turningPrivateOffAsksNothingOffersUndoAndGoesHome() = runTest {
        val vm = privatePage()
        val before = recipes

        send(vm, GroupDetailIntent.PrivateSwitched(false))

        assertFalse(recipes.isPrivate)
        assertEquals(0, verifier.confirmCalls)
        assertEquals(GroupUndo.MakePublic(before), groupUndos.pending.first())
        assertEquals(listOf<GroupDetailEffect>(GroupDetailEffect.GoHome), effectsOf(vm))
    }

    @Test
    fun aFailedSwitchOffOffersNoUndoAndCanBeTriedAgain() = runTest {
        val vm = privatePage()
        groupStore.failWrites = true

        send(vm, GroupDetailIntent.PrivateSwitched(false))

        assertNull(groupUndos.pending.first())
        assertEquals(emptyList(), effectsOf(vm))
        groupStore.failWrites = false
        send(vm, GroupDetailIntent.PrivateSwitched(false))
        assertEquals(listOf<GroupDetailEffect>(GroupDetailEffect.GoHome), effectsOf(vm))
    }

    @Test
    fun aSecondTapWritesOnceAndGoesHomeOnce() = runTest {
        verifier.pending = CompletableDeferred()
        var writes = 0
        val vm = switchingPage(object : GroupStore by groupStore {
            override suspend fun setPrivate(id: String, isPrivate: Boolean) {
                writes++
                groupStore.setPrivate(id, isPrivate)
            }
        })

        send(vm, GroupDetailIntent.PrivateSwitched(true))
        send(vm, GroupDetailIntent.PrivateSwitched(true))
        verifier.pending?.complete(true)
        advanceUntilIdle()
        send(vm, GroupDetailIntent.PrivateSwitched(false))

        assertEquals(1, writes)
        assertEquals(1, verifier.confirmCalls)
        assertEquals(madePrivate, effectsOf(vm))
    }

    @Test
    fun renameAndDeleteAreIgnoredWhileSwitchingAndAfterwards() = runTest {
        verifier.pending = CompletableDeferred()
        val vm = switchingPage()
        send(vm, GroupDetailIntent.PrivateSwitched(true))

        send(vm, GroupDetailIntent.RenameTapped)
        send(vm, GroupDetailIntent.DeleteTapped)
        verifier.pending?.complete(true)
        advanceUntilIdle()
        send(vm, GroupDetailIntent.RenameTapped)
        send(vm, GroupDetailIntent.DeleteTapped)

        assertEquals(madePrivate, effectsOf(vm))
    }

    @Test
    fun turningPrivateOffDoesNotCloseThePage() = runTest {
        val vm = privatePage()
        send(vm, GroupDetailIntent.Resumed)

        send(vm, GroupDetailIntent.PrivateSwitched(false))

        assertEquals(listOf<GroupDetailEffect>(GroupDetailEffect.GoHome), effectsOf(vm))
    }

    @Test
    fun anUndoOfferedAsClinkLocksIsNotShown() = runTest {
        val vm = privatePage(object : GroupStore by groupStore {
            override suspend fun setPrivate(id: String, isPrivate: Boolean) {
                lock.lock()
                groupStore.setPrivate(id, isPrivate)
            }
        })

        send(vm, GroupDetailIntent.PrivateSwitched(false))

        assertNull(groupUndos.take())
    }
}
