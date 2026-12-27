package org.example.clink.data.links

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryTest {
    private val groups = FakeGroupStore(
        listOf(
            LinkGroup("c", "cherry", GroupColour.Rose),
            LinkGroup("b", "Banana", GroupColour.Mint, isPrivate = true),
            LinkGroup("a", "apple", GroupColour.Blue),
        ),
    )
    private val lock = PrivacyLock()
    private val links = MutableStateFlow(
        listOf(link("public", "a"), link("private", "b"), link("inbox", null), link("unknown", "gone")),
    )
    private val observe = observeVisibleLibraryOf(
        object : SavedLinkStore by NoLinksStore {
            override fun watchAll() = links
        },
        groups,
        lock,
    )

    private fun link(url: String, groupId: String?) =
        SavedLink(url, "t", "d", null, groupId, null, Instant.fromEpochMilliseconds(0), false)

    @Test
    fun startsLocked() = runTest {
        assertTrue(PrivacyLock().locked.first())
    }

    @Test
    fun lockedLeavesOutPrivateGroupsAndTheirLinksTogether() = runTest {
        val library = observe().first()
        assertEquals(listOf("a", "c"), library.groups.map { it.id })
        assertEquals(listOf("public", "inbox", "unknown"), library.links.map { it.url })
        assertEquals(setOf("b"), library.privateGroupIds)
        assertTrue(library.hidesGroup("b"))
        assertFalse(library.hidesGroup("gone"))
        assertFalse(library.hidesGroup(null))
        assertTrue(library.hidesLink("private"))
        assertFalse(library.hidesLink("public"))
        assertFalse(library.hidesLink("unknown"))
        assertFalse(library.hidesLink("not saved"))
    }

    @Test
    fun unlockedHoldsEverything() = runTest {
        lock.unlock()
        val library = observe().first()
        assertEquals(listOf("a", "b", "c"), library.groups.map { it.id })
        assertEquals(listOf("public", "private", "inbox", "unknown"), library.links.map { it.url })
        assertFalse(library.hidesGroup("b"))
        assertFalse(library.hidesLink("private"))
    }

    @Test
    fun offersUnlockOnlyWhileLockedWithAPrivateGroup() = runTest {
        assertTrue(observe().first().offersUnlock)
        lock.unlock()
        assertFalse(observe().first().offersUnlock)
        lock.lock()
        groups.setPrivate("b", false)
        assertFalse(observe().first().offersUnlock)
    }

    @Test
    fun aDeletedPrivateGroupStillHidesItsLinksButOffersNoUnlock() = runTest {
        observe().first()
        groups.delete("b", LinksOnDelete.Delete)
        val library = observe().first()
        assertTrue(library.hidesLink("private"))
        assertFalse(library.offersUnlock)
    }

    @Test
    fun switchingTheLockEmitsAgain() = runTest {
        val seen = mutableListOf<Boolean>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            observe().collect { library -> seen += library.links.any { it.url == "private" } }
        }
        lock.unlock()
        lock.lock()
        assertEquals(listOf(false, true, false), seen)
    }

    @Test
    fun sortsGroupsByNameIgnoringCase() = runTest {
        lock.unlock()
        assertEquals(listOf("apple", "Banana", "cherry"), observe().first().groups.map { it.name })
    }

    private fun Library.urls() = links.map { it.url }

    @Test
    fun privateGroupRemovedBeforeItsLinksKeepsThemHidden() = runTest {
        val seen = mutableListOf<List<String>>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { observe().collect { seen += it.urls() } }
        groups.delete("b", LinksOnDelete.Delete)
        assertEquals(List(seen.size) { listOf("public", "inbox", "unknown") }, seen)
        // A collector started after the group went never saw it itself.
        val later = observe().first()
        assertEquals(listOf("public", "inbox", "unknown"), later.urls())
        assertEquals(listOf("a", "c"), later.groups.map { it.id })
        assertTrue(later.hidesLink("private"))
    }

    @Test
    fun linksMovedToTheInboxAppearAfterTheirPrivateGroupIsDeleted() = runTest {
        observe().first()
        groups.delete("b", LinksOnDelete.MoveToInbox)
        links.value = links.value.map { if (it.url == "private") it.copy(groupId = null) else it }
        assertEquals(listOf("public", "private", "inbox", "unknown"), observe().first().urls())
    }

    @Test
    fun groupMadePublicAndThenDeletedIsNotRememberedAsPrivate() = runTest {
        observe().first()
        groups.setPrivate("b", false)
        observe().first()
        groups.delete("b", LinksOnDelete.Delete)
        val library = observe().first()
        assertEquals(emptySet(), library.privateGroupIds)
        assertEquals(listOf("public", "private", "inbox", "unknown"), library.urls())
    }
}
