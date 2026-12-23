package org.example.clink.data.links

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.example.clink.data.db.ClinkDatabase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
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

    private class Fixture(val links: SavedLinkStore, val groups: GroupStore)

    private fun TestScope.newFixture(clock: Clock): Fixture {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        ClinkDatabase.Schema.create(driver)
        val database = ClinkDatabase(driver)
        val io = StandardTestDispatcher(testScheduler)
        return Fixture(SqlDelightSavedLinkStore(database, clock, io), SqlDelightGroupStore(database, clock, io))
    }

    private fun TestScope.newStore(clock: Clock): SavedLinkStore = newFixture(clock).links

    private suspend fun SavedLinkStore.saveLink(
        url: String = "https://example.com/a",
        title: String = "Title",
        domain: String = "example.com",
        senderApp: String? = "Chrome",
        groupId: String? = "recipes",
        note: String? = "note",
        privateAsNew: Boolean = true,
    ) = save(
        url = url,
        title = title,
        domain = domain,
        senderApp = senderApp,
        groupId = groupId,
        note = note,
        privateAsNew = privateAsNew,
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
            SavedLink(url, "Title", "example.com", "Chrome", "recipes", "note", t1, isRead = false),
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

    private fun TestScope.collectAll(store: SavedLinkStore): List<List<SavedLink>> {
        val emissions = mutableListOf<List<SavedLink>>()
        backgroundScope.launch { store.watchAll().collect { emissions += it } }
        return emissions
    }

    @Test
    fun watchAllEmitsEmptyThenSavedLink() = runTest {
        val store = newStore(MutableClock(t1))
        val emissions = collectAll(store)
        runCurrent()
        assertEquals(listOf(emptyList()), emissions)
        store.saveLink()
        runCurrent()
        assertEquals(2, emissions.size)
        assertEquals(listOf(SavedLink(url, "Title", "example.com", "Chrome", "recipes", "note", t1, isRead = false)), emissions.last())
    }

    @Test
    fun watchAllReemitsAfterResave() = runTest {
        val clock = MutableClock(t1)
        val store = newStore(clock)
        val emissions = collectAll(store)
        store.saveLink(groupId = "recipes")
        runCurrent()
        clock.current = t2
        store.saveLink(groupId = "games")
        runCurrent()
        val last = emissions.last().single()
        assertEquals("games", last.groupId)
        assertEquals(t2, last.savedAt)
    }

    @Test
    fun watchAllOrdersNewestFirst() = runTest {
        val clock = MutableClock(t1)
        val store = newStore(clock)
        val emissions = collectAll(store)
        store.saveLink(url = "$url?a=1")
        clock.current = t2
        store.saveLink(url = "$url?a=2")
        runCurrent()
        assertEquals(listOf("$url?a=2", "$url?a=1"), emissions.last().map { it.url })
    }

    @Test
    fun newSaveIsUnread() = runTest {
        val store = newStore(MutableClock(t1))
        store.saveLink()
        assertFalse(store.findByUrl(url)!!.isRead)
    }

    @Test
    fun setReadTrueSetsFlagAndWatchAllEmits() = runTest {
        val store = newStore(MutableClock(t1))
        val emissions = collectAll(store)
        store.saveLink()
        runCurrent()
        store.setRead(url, true)
        runCurrent()
        assertTrue(emissions.last().single().isRead)
        assertTrue(store.findByUrl(url)!!.isRead)
    }

    @Test
    fun setReadFalseClearsFlagAndWatchAllEmits() = runTest {
        val store = newStore(MutableClock(t1))
        val emissions = collectAll(store)
        store.saveLink()
        store.setRead(url, true)
        runCurrent()
        store.setRead(url, false)
        runCurrent()
        assertFalse(emissions.last().single().isRead)
        assertFalse(store.findByUrl(url)!!.isRead)
    }

    @Test
    fun moveChangesOnlyGroupAndEmits() = runTest {
        val store = newStore(MutableClock(t1))
        val emissions = collectAll(store)
        store.saveLink(groupId = "recipes", note = "keep me")
        store.setRead(url, true)
        runCurrent()
        val before = store.findByUrl(url)!!
        store.move(url, "games")
        runCurrent()
        val after = store.findByUrl(url)!!
        assertEquals(before.copy(groupId = "games"), after)
        assertEquals("games", emissions.last().single().groupId)
    }

    @Test
    fun moveToNullClearsGroup() = runTest {
        val store = newStore(MutableClock(t1))
        store.saveLink(groupId = "recipes")
        store.move(url, null)
        assertNull(store.findByUrl(url)!!.groupId)
    }

    @Test
    fun deleteRemovesRowAndEmits() = runTest {
        val store = newStore(MutableClock(t1))
        val emissions = collectAll(store)
        store.saveLink()
        runCurrent()
        store.delete(url)
        runCurrent()
        assertTrue(emissions.last().isEmpty())
        assertNull(store.findByUrl(url))
    }

    @Test
    fun writesOnUnknownUrlAreNoOps() = runTest {
        val store = newStore(MutableClock(t1))
        store.saveLink()
        val before = store.findByUrl(url)
        store.setRead("https://nope", true)
        store.move("https://nope", "games")
        store.delete("https://nope")
        assertEquals(before, store.findByUrl(url))
        assertNull(store.findByUrl("https://nope"))
    }

    @Test
    fun resaveKeepsReadState() = runTest {
        val store = newStore(MutableClock(t1))
        store.saveLink()
        store.setRead(url, true)
        store.saveLink(title = "New title", groupId = "games")
        val found = store.findByUrl(url)!!
        assertTrue(found.isRead)
        assertEquals("New title", found.title)
    }

    @Test
    fun migrationFromV1KeepsRowsAsUnread() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        driver.execute(
            null,
            """CREATE TABLE SavedLinkEntity (
                url TEXT NOT NULL PRIMARY KEY,
                title TEXT NOT NULL,
                domain TEXT NOT NULL,
                senderApp TEXT,
                groupId TEXT,
                note TEXT,
                savedAtEpochMillis INTEGER NOT NULL
            )""",
            0,
        )
        driver.execute(
            null,
            "INSERT INTO SavedLinkEntity VALUES ('$url', 'Title', 'example.com', 'Chrome', 'recipes', 'note', 1000)",
            0,
        )
        ClinkDatabase.Schema.migrate(driver, 1, 2)
        val store = SqlDelightSavedLinkStore(ClinkDatabase(driver), MutableClock(t1), StandardTestDispatcher(testScheduler))
        assertEquals(
            SavedLink(url, "Title", "example.com", "Chrome", "recipes", "note", t1, isRead = false),
            store.findByUrl(url),
        )
    }

    @Test
    fun setNoteReplacesExistingNote() = runTest {
        val store = newStore(MutableClock(t1))
        store.saveLink(note = "old")
        store.setNote(url, "new")
        assertEquals("new", store.findByUrl(url)?.note)
    }

    @Test
    fun setNoteWithEmptyBlankOrNullStoresNull() = runTest {
        val store = newStore(MutableClock(t1))
        for (empty in listOf("", "   ", null)) {
            store.saveLink(note = "old")
            store.setNote(url, empty)
            assertNull(store.findByUrl(url)?.note)
        }
    }

    @Test
    fun setNoteOnUnknownUrlDoesNothing() = runTest {
        val store = newStore(MutableClock(t1))
        store.setNote(url, "x")
        assertNull(store.findByUrl(url))
    }

    @Test
    fun watchAllReEmitsAfterSetNote() = runTest {
        val store = newStore(MutableClock(t1))
        store.saveLink(note = "old")
        val seen = mutableListOf<String?>()
        val job = launch { store.watchAll().collect { seen += it.single().note } }
        runCurrent()
        store.setNote(url, "new")
        runCurrent()
        job.cancel()
        assertEquals(listOf<String?>("old", "new"), seen)
    }

    @Test
    fun privateLinkSavedAsNewLosesOldNoteAndReadStatus() = runTest {
        val clock = MutableClock(t1)
        val fixture = newFixture(clock)
        val hidden = fixture.groups.create("Hidden", GroupColour.Rose, isPrivate = true)
        for (target in listOf("games", null, hidden)) {
            fixture.links.delete(url)
            clock.current = t1
            fixture.links.saveLink(groupId = hidden, note = "secret")
            fixture.links.setRead(url, true)
            clock.current = t2
            fixture.links.saveLink(title = "New", domain = "new.com", senderApp = "Slack", groupId = target, note = "")
            assertEquals(
                SavedLink(url, "New", "new.com", "Slack", target, null, t2, isRead = false),
                fixture.links.findByUrl(url),
            )
        }
    }

    @Test
    fun publicAndInboxLinksKeepNoteAndReadStatusWithEitherFlag() = runTest {
        val fixture = newFixture(MutableClock(t1))
        val public = fixture.groups.create("Open", GroupColour.Mint)
        for (from in listOf(public, null)) {
            for (privateAsNew in listOf(true, false)) {
                fixture.links.delete(url)
                fixture.links.saveLink(groupId = from, note = "keep")
                fixture.links.setRead(url, true)
                fixture.links.saveLink(groupId = "games", note = "", privateAsNew = privateAsNew)
                val found = fixture.links.findByUrl(url)!!
                assertEquals("keep", found.note, "from=$from privateAsNew=$privateAsNew")
                assertTrue(found.isRead, "from=$from privateAsNew=$privateAsNew")
            }
        }
    }

    @Test
    fun privateLinkKeepsNoteAndReadStatusWhenNotSavedAsNew() = runTest {
        val fixture = newFixture(MutableClock(t1))
        val hidden = fixture.groups.create("Hidden", GroupColour.Rose, isPrivate = true)
        fixture.links.saveLink(groupId = hidden, note = "keep")
        fixture.links.setRead(url, true)
        fixture.links.saveLink(groupId = hidden, note = "", privateAsNew = false)
        val found = fixture.links.findByUrl(url)!!
        assertEquals("keep", found.note)
        assertTrue(found.isRead)
    }
}
