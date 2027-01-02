package org.example.clink.data.links

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.example.clink.data.db.ClinkDatabase
import org.example.clink.data.db.GroupEntity
import org.example.clink.data.db.SavedLinkEntity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Instant

private class FixedClock(var current: Instant) : Clock {
    override fun now(): Instant = current
}

@OptIn(ExperimentalCoroutinesApi::class)
class GroupStoreTest {
    private val clock = FixedClock(Instant.fromEpochMilliseconds(5_000))

    private class Fixture(val store: GroupStore, val database: ClinkDatabase)

    private fun TestScope.newFixture(): Fixture {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        ClinkDatabase.Schema.create(driver)
        val database = ClinkDatabase(driver)
        return Fixture(SqlDelightGroupStore(database, clock, StandardTestDispatcher(testScheduler)), database)
    }

    @Test
    fun createEmitsGroupWithNameColourAndDistinctIds() = runTest {
        val store = newFixture().store
        val a = store.create("Books", GroupColour.Rose)
        val b = store.create("Books", GroupColour.Rose)
        assertNotEquals(a, b)
        val groups = store.watchAll().first()
        assertEquals(setOf(LinkGroup(a, "Books", GroupColour.Rose), LinkGroup(b, "Books", GroupColour.Rose)), groups.toSet())
    }

    @Test
    fun createStoresCreatedAtFromClock() = runTest {
        val fixture = newFixture()
        val id = fixture.store.create("Books", GroupColour.Blue)
        val stored = fixture.database.groupQueries.selectAll().executeAsList().single { it.id == id }
        assertEquals(5_000L, stored.createdAtEpochMillis)
    }

    @Test
    fun updateChangesNameAndColour() = runTest {
        val store = newFixture().store
        val id = store.create("Books", GroupColour.Blue)
        store.update(id, "Reading", GroupColour.Mint)
        assertEquals(listOf(LinkGroup(id, "Reading", GroupColour.Mint)), store.watchAll().first())
    }

    @Test
    fun updateOfUnknownIdChangesNothing() = runTest {
        val store = newFixture().store
        val id = store.create("Books", GroupColour.Blue)
        store.update("missing", "Other", GroupColour.Rose)
        assertEquals(listOf(LinkGroup(id, "Books", GroupColour.Blue)), store.watchAll().first())
    }

    @Test
    fun createAndUpdateReEmitOnTheLiveList() = runTest {
        val store = newFixture().store
        val emissions = mutableListOf<List<LinkGroup>>()
        backgroundScope.launch { store.watchAll().collect { emissions += it } }
        runCurrent()
        assertEquals(listOf(emptyList()), emissions)
        val id = store.create("Books", GroupColour.Blue)
        runCurrent()
        assertEquals(listOf(LinkGroup(id, "Books", GroupColour.Blue)), emissions.last())
        store.update(id, "Reading", GroupColour.Mint)
        runCurrent()
        assertEquals(listOf(LinkGroup(id, "Reading", GroupColour.Mint)), emissions.last())
    }

    private fun Fixture.addLink(
        url: String,
        groupId: String?,
        isRead: Boolean = false,
        note: String? = "note",
        savedAt: Long = 1_000,
    ) {
        database.savedLinkQueries.restore(url, "Title $url", "example.com", "Chrome", groupId, note, savedAt, isRead)
    }

    private fun Fixture.links() = database.savedLinkQueries.selectAll().executeAsList().associateBy { it.url }

    private fun Fixture.rows() = database.groupQueries.selectAll().executeAsList().associateBy { it.id }

    @Test
    fun deleteMoveToInboxRemovesGroupAndClearsLinkGroupOnly() = runTest {
        val f = newFixture()
        val id = f.store.create("Books", GroupColour.Rose)
        val other = f.store.create("Other", GroupColour.Blue)
        f.addLink("a", id, isRead = true)
        f.addLink("b", other)
        val before = f.links().getValue("a")
        f.store.delete(id, LinksOnDelete.MoveToInbox)
        assertEquals(listOf(other), f.store.watchAll().first().map { it.id })
        assertEquals(before.copy(groupId = null), f.links().getValue("a"))
        assertEquals(other, f.links().getValue("b").groupId)
    }

    @Test
    fun deleteWithDeleteRemovesGroupAndItsLinksOnly() = runTest {
        val f = newFixture()
        val id = f.store.create("Books", GroupColour.Rose)
        val other = f.store.create("Other", GroupColour.Blue)
        f.addLink("a", id)
        f.addLink("b", other)
        f.addLink("c", null)
        f.store.delete(id, LinksOnDelete.Delete)
        assertEquals(listOf(other), f.store.watchAll().first().map { it.id })
        assertEquals(setOf("b", "c"), f.links().keys)
    }

    @Test
    fun deleteReturnsTheSnapshot() = runTest {
        val f = newFixture()
        val id = f.store.create("Books", GroupColour.Rose)
        f.addLink("a", id, isRead = true, savedAt = 7_000)
        val deleted = f.store.delete(id, LinksOnDelete.MoveToInbox)!!
        assertEquals(LinkGroup(id, "Books", GroupColour.Rose), deleted.group)
        assertEquals(Instant.fromEpochMilliseconds(5_000), deleted.createdAt)
        assertEquals(LinksOnDelete.MoveToInbox, deleted.linksOnDelete)
        assertEquals(
            listOf(SavedLink("a", "Title a", "example.com", "Chrome", id, "note", Instant.fromEpochMilliseconds(7_000), true)),
            deleted.links,
        )
    }

    @Test
    fun deleteOfUnknownIdReturnsNullAndChangesNothing() = runTest {
        val f = newFixture()
        val id = f.store.create("Books", GroupColour.Rose)
        f.addLink("a", id)
        assertNull(f.store.delete("missing", LinksOnDelete.Delete))
        assertEquals(listOf(id), f.store.watchAll().first().map { it.id })
        assertEquals(setOf("a"), f.links().keys)
    }

    @Test
    fun restoreAfterMoveToInboxBringsBackGroupAndLinks() = runTest {
        val f = newFixture()
        val id = f.store.create("Books", GroupColour.Rose)
        f.addLink("a", id)
        f.addLink("b", id)
        val before = f.links()
        val createdAt = f.database.groupQueries.selectById(id).executeAsOne().createdAtEpochMillis
        val deleted = f.store.delete(id, LinksOnDelete.MoveToInbox)!!
        f.store.restore(deleted)
        val row = f.database.groupQueries.selectById(id).executeAsOne()
        assertEquals(listOf("Books", "Rose", createdAt), listOf(row.name, row.colour, row.createdAtEpochMillis))
        assertEquals(before, f.links())
    }

    @Test
    fun restoreAfterDeleteBringsBackLinksWithEveryField() = runTest {
        val f = newFixture()
        val id = f.store.create("Books", GroupColour.Rose)
        f.addLink("a", id, isRead = true, note = "keep me", savedAt = 9_000)
        f.addLink("b", id, note = null)
        val before = f.links()
        val deleted = f.store.delete(id, LinksOnDelete.Delete)!!
        assertEquals(emptyMap(), f.links())
        f.store.restore(deleted)
        assertEquals(before, f.links())
        assertEquals(listOf(LinkGroup(id, "Books", GroupColour.Rose)), f.store.watchAll().first())
        assertEquals(5_000L, f.database.groupQueries.selectById(id).executeAsOne().createdAtEpochMillis)
    }

    @Test
    fun restoreAfterDeleteKeepsANewerCopyOfASavedAgainUrl() = runTest {
        val f = newFixture()
        val id = f.store.create("Books", GroupColour.Rose)
        f.addLink("a", id)
        f.addLink("b", id)
        val deleted = f.store.delete(id, LinksOnDelete.Delete)!!
        f.addLink("a", null, note = "newer", savedAt = 8_000)
        f.store.restore(deleted)
        assertEquals("newer", f.links().getValue("a").note)
        assertNull(f.links().getValue("a").groupId)
        assertEquals(id, f.links().getValue("b").groupId)
    }

    @Test
    fun restoreAfterMoveToInboxLeavesLinksMovedElsewhere() = runTest {
        val f = newFixture()
        val id = f.store.create("Books", GroupColour.Rose)
        val other = f.store.create("Other", GroupColour.Blue)
        f.addLink("a", id)
        f.addLink("b", id)
        val deleted = f.store.delete(id, LinksOnDelete.MoveToInbox)!!
        f.database.savedLinkQueries.setGroupByUrl(other, "a")
        f.store.restore(deleted)
        assertEquals(other, f.links().getValue("a").groupId)
        assertEquals(id, f.links().getValue("b").groupId)
    }

    @Test
    fun deleteAndRestoreReEmitOnGroupsAndLinks() = runTest {
        for (mode in LinksOnDelete.entries) checkReEmits(mode)
    }

    private suspend fun TestScope.checkReEmits(mode: LinksOnDelete) {
        val f = newFixture()
        val id = f.store.create("Books", GroupColour.Rose)
        f.addLink("a", id)
        val groupEmissions = mutableListOf<List<LinkGroup>>()
        val linkEmissions = mutableListOf<Int>()
        backgroundScope.launch { f.store.watchAll().collect { groupEmissions += it } }
        backgroundScope.launch {
            f.database.savedLinkQueries.selectAll().asFlow().mapToList(StandardTestDispatcher(testScheduler))
                .collect { rows -> linkEmissions += rows.count { it.groupId == id } }
        }
        runCurrent()
        val deleted = f.store.delete(id, mode)!!
        runCurrent()
        assertEquals(emptyList(), groupEmissions.last())
        assertEquals(0, linkEmissions.last())
        f.store.restore(deleted)
        runCurrent()
        assertEquals(listOf(id), groupEmissions.last().map { it.id })
        assertEquals(1, linkEmissions.last())
    }

    @Test
    fun createIsPublicUnlessAskedPrivate() = runTest {
        val store = newFixture().store
        val public = store.create("Books", GroupColour.Rose)
        val private = store.create("Diary", GroupColour.Blue, isPrivate = true)
        assertEquals(
            setOf(
                LinkGroup(public, "Books", GroupColour.Rose, isPrivate = false),
                LinkGroup(private, "Diary", GroupColour.Blue, isPrivate = true),
            ),
            store.watchAll().first().toSet(),
        )
    }

    @Test
    fun setPrivateChangesOnlyThatGroupsPrivacyAndReEmits() = runTest {
        val f = newFixture()
        val id = f.store.create("Books", GroupColour.Rose)
        val other = f.store.create("Other", GroupColour.Blue)
        f.addLink("a", id, isRead = true)
        f.addLink("b", other)
        val rows = f.rows()
        val links = f.links()
        val emissions = mutableListOf<Map<String, LinkGroup>>()
        backgroundScope.launch { f.store.watchAll().collect { groups -> emissions += groups.associateBy { it.id } } }
        runCurrent()

        for (isPrivate in listOf(true, false)) {
            val emitted = emissions.size
            f.store.setPrivate(id, isPrivate)
            runCurrent()
            assertEquals(emitted + 1, emissions.size)
            assertEquals(
                mapOf(
                    id to LinkGroup(id, "Books", GroupColour.Rose, isPrivate),
                    other to LinkGroup(other, "Other", GroupColour.Blue),
                ),
                emissions.last(),
            )
            assertEquals(rows + (id to rows.getValue(id).copy(isPrivate = isPrivate)), f.rows())
            assertEquals(links, f.links())
        }
    }

    @Test
    fun setPrivateOfUnknownIdChangesNothing() = runTest {
        val f = newFixture()
        f.store.create("Books", GroupColour.Rose)
        f.store.create("Diary", GroupColour.Blue, isPrivate = true)
        val rows = f.rows()
        for (isPrivate in listOf(true, false)) {
            f.store.setPrivate("missing", isPrivate)
            assertEquals(rows, f.rows())
        }
    }

    @Test
    fun updateKeepsPrivacy() = runTest {
        for (isPrivate in listOf(true, false)) {
            val store = newFixture().store
            val id = store.create("Books", GroupColour.Blue, isPrivate)
            store.update(id, "Reading", GroupColour.Mint)
            assertEquals(listOf(LinkGroup(id, "Reading", GroupColour.Mint, isPrivate)), store.watchAll().first())
        }
    }

    @Test
    fun deleteAndRestoreKeepPrivacyInBothModes() = runTest {
        for (mode in LinksOnDelete.entries) {
            for (isPrivate in listOf(true, false)) {
                val store = newFixture().store
                val id = store.create("Books", GroupColour.Rose, isPrivate)
                val expected = LinkGroup(id, "Books", GroupColour.Rose, isPrivate)
                val deleted = store.delete(id, mode)!!
                assertEquals(expected, deleted.group)
                store.restore(deleted)
                assertEquals(listOf(expected), store.watchAll().first())
            }
        }
    }

    @Test
    fun migrationFromV2KeepsGroupsAsPublicAndLinksUnchanged() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        listOf(
            """CREATE TABLE GroupEntity (
                id TEXT NOT NULL PRIMARY KEY,
                name TEXT NOT NULL,
                colour TEXT NOT NULL,
                createdAtEpochMillis INTEGER NOT NULL
            )""",
            """CREATE TABLE SavedLinkEntity (
                url TEXT NOT NULL PRIMARY KEY,
                title TEXT NOT NULL,
                domain TEXT NOT NULL,
                senderApp TEXT,
                groupId TEXT,
                note TEXT,
                savedAtEpochMillis INTEGER NOT NULL,
                isRead INTEGER NOT NULL DEFAULT 0
            )""",
            "INSERT INTO GroupEntity VALUES ('g1', 'Books', 'Rose', 100)",
            "INSERT INTO GroupEntity VALUES ('g2', 'Games', 'Mint', 200)",
            "INSERT INTO SavedLinkEntity VALUES ('a', 'Title a', 'a.com', 'Chrome', 'g1', 'note', 1000, 1)",
            "INSERT INTO SavedLinkEntity VALUES ('b', 'Title b', 'b.com', NULL, NULL, NULL, 2000, 0)",
        ).forEach { driver.execute(null, it, 0) }

        ClinkDatabase.Schema.migrate(driver, 2, 3)

        assertEquals(3L, ClinkDatabase.Schema.version)
        val database = ClinkDatabase(driver)
        val f = Fixture(SqlDelightGroupStore(database, clock, StandardTestDispatcher(testScheduler)), database)
        assertEquals(
            mapOf(
                "g1" to GroupEntity("g1", "Books", "Rose", 100, isPrivate = false),
                "g2" to GroupEntity("g2", "Games", "Mint", 200, isPrivate = false),
            ),
            f.rows(),
        )
        assertEquals(
            mapOf(
                "a" to SavedLinkEntity("a", "Title a", "a.com", "Chrome", "g1", "note", 1_000, true),
                "b" to SavedLinkEntity("b", "Title b", "b.com", null, null, null, 2_000, false),
            ),
            f.links(),
        )
        f.store.setPrivate("g1", true)
        assertEquals(
            LinkGroup("g1", "Books", GroupColour.Rose, isPrivate = true),
            f.store.watchAll().first().byId("g1"),
        )
    }
}
