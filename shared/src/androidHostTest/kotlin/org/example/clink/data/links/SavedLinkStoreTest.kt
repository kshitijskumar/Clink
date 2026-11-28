package org.example.clink.data.links

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.example.clink.data.db.ClinkDatabase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Instant

private class MutableClock(var current: Instant) : Clock {
    override fun now(): Instant = current
}

@OptIn(ExperimentalCoroutinesApi::class)
class SavedLinkStoreTest {
    private val url = "https://example.com/a"
    private val t1 = Instant.fromEpochMilliseconds(1_000)
    private val t2 = Instant.fromEpochMilliseconds(2_000)

    private fun TestScope.newStore(clock: Clock): SavedLinkStore {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        ClinkDatabase.Schema.create(driver)
        return SqlDelightSavedLinkStore(
            database = ClinkDatabase(driver),
            clock = clock,
            io = StandardTestDispatcher(testScheduler),
        )
    }

    private suspend fun SavedLinkStore.saveLink(
        url: String = "https://example.com/a",
        title: String = "Title",
        domain: String = "example.com",
        senderApp: String? = "Chrome",
        groupId: String? = "recipes",
        note: String? = "note",
    ) = save(
        url = url,
        title = title,
        domain = domain,
        senderApp = senderApp,
        groupId = groupId,
        note = note,
    )

    @Test
    fun unknownUrlReturnsNull() = runTest {
        val store = newStore(MutableClock(t1))
        assertNull(store.findByUrl(url))
    }

    @Test
    fun saveToGroupReturnsAllFields() = runTest {
        val store = newStore(MutableClock(t1))
        store.saveLink()
        assertEquals(
            SavedLink(url, "Title", "example.com", "Chrome", "recipes", "note", t1),
            store.findByUrl(url),
        )
    }

    @Test
    fun saveToInboxHasNoGroup() = runTest {
        val store = newStore(MutableClock(t1))
        store.saveLink(groupId = null)
        assertNull(store.findByUrl(url)?.groupId)
    }

    @Test
    fun resaveMovesGroupAndUpdatesTime() = runTest {
        val clock = MutableClock(t1)
        val store = newStore(clock)
        store.saveLink(groupId = "recipes")
        clock.current = t2
        store.saveLink(groupId = "games")
        val found = store.findByUrl(url)
        assertEquals("games", found?.groupId)
        assertEquals(t2, found?.savedAt)
    }

    @Test
    fun resaveToInboxClearsGroup() = runTest {
        val store = newStore(MutableClock(t1))
        store.saveLink(groupId = "recipes")
        store.saveLink(groupId = null)
        assertNull(store.findByUrl(url)?.groupId)
    }

    @Test
    fun resaveWithoutNoteKeepsOldNote() = runTest {
        val store = newStore(MutableClock(t1))
        store.saveLink(note = "keep me")
        for (empty in listOf(null, "", "  ")) {
            store.saveLink(note = empty)
            assertEquals("keep me", store.findByUrl(url)?.note)
        }
    }

    @Test
    fun resaveWithNewNoteReplacesIt() = runTest {
        val store = newStore(MutableClock(t1))
        store.saveLink(note = "old")
        store.saveLink(note = " new ")
        assertEquals(" new ", store.findByUrl(url)?.note)
    }

    @Test
    fun resaveOverwritesTitleDomainAndClearsSender() = runTest {
        val store = newStore(MutableClock(t1))
        store.saveLink(title = "Old", domain = "old.com", senderApp = "Chrome")
        store.saveLink(title = "New", domain = "new.com", senderApp = null)
        val found = store.findByUrl(url)
        assertEquals("New", found?.title)
        assertEquals("new.com", found?.domain)
        assertNull(found?.senderApp)
    }

    @Test
    fun blankNoteOnFirstSaveIsStoredAsNull() = runTest {
        val store = newStore(MutableClock(t1))
        store.saveLink(note = "   ")
        assertNull(store.findByUrl(url)?.note)
    }

    @Test
    fun urlsDifferingByQueryAreSeparateEntries() = runTest {
        val store = newStore(MutableClock(t1))
        store.saveLink(url = "$url?a=1", title = "One")
        store.saveLink(url = "$url?a=2", title = "Two")
        assertEquals("One", store.findByUrl("$url?a=1")?.title)
        assertEquals("Two", store.findByUrl("$url?a=2")?.title)
        store.saveLink(url = "$url?a=2", title = "Two again")
        assertEquals("One", store.findByUrl("$url?a=1")?.title)
    }
}
