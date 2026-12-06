package org.example.clink.data.links

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.example.clink.data.db.ClinkDatabase
import org.example.clink.data.db.GroupEntity
import kotlin.time.Clock
import kotlin.uuid.Uuid

class SqlDelightGroupStore(
    database: ClinkDatabase,
    private val clock: Clock,
    private val io: CoroutineDispatcher,
) : GroupStore {

    private val queries = database.groupQueries

    override fun watchAll(): Flow<List<LinkGroup>> =
        queries.selectAll().asFlow().mapToList(io).map { rows -> rows.map { it.toLinkGroup() } }

    override suspend fun create(name: String, colour: GroupColour): String = withContext(io) {
        val id = Uuid.random().toString()
        queries.insert(id, name, colour.name, clock.now().toEpochMilliseconds())
        id
    }

    override suspend fun update(id: String, name: String, colour: GroupColour) {
        withContext(io) { queries.update(name = name, colour = colour.name, id = id) }
    }

    private fun GroupEntity.toLinkGroup() = LinkGroup(id, name, GroupColour.valueOf(colour))
}
