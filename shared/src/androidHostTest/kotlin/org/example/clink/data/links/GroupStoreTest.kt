package org.example.clink.data.links

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.example.clink.data.db.ClinkDatabase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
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
}
