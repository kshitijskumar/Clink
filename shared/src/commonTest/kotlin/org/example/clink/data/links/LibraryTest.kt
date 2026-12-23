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
    fun startsLocked() {
        assertTrue(PrivacyLock().locked.value)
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
}
