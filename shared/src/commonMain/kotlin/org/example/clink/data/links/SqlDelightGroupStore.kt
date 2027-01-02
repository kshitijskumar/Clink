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
import kotlin.time.Instant
import kotlin.uuid.Uuid

class SqlDelightGroupStore(
    private val database: ClinkDatabase,
    private val clock: Clock,
    private val io: CoroutineDispatcher,
) : GroupStore {

    private val queries = database.groupQueries
    private val linkQueries = database.savedLinkQueries

    override fun watchAll(): Flow<List<LinkGroup>> =
        queries.selectAll().asFlow().mapToList(io).map { rows -> rows.map { it.toLinkGroup() } }

    override suspend fun create(name: String, colour: GroupColour, isPrivate: Boolean): String = withContext(io) {
        val id = Uuid.random().toString()
        queries.insert(id, name, colour.name, clock.now().toEpochMilliseconds(), isPrivate)
        id
    }

    override suspend fun update(id: String, name: String, colour: GroupColour) {
        withContext(io) { queries.update(name = name, colour = colour.name, id = id) }
    }

    override suspend fun setPrivate(id: String, isPrivate: Boolean) {
        withContext(io) { queries.setPrivateById(isPrivate = isPrivate, id = id) }
    }

    override suspend fun delete(id: String, linksOnDelete: LinksOnDelete): DeletedGroup? = withContext(io) {
        database.transactionWithResult {
            val row = queries.selectById(id).executeAsOneOrNull() ?: return@transactionWithResult null
            val links = linkQueries.selectByGroupId(id).executeAsList().map { it.toSavedLink() }
            when (linksOnDelete) {
                LinksOnDelete.MoveToInbox -> linkQueries.clearGroup(id)
                LinksOnDelete.Delete -> linkQueries.deleteByGroupId(id)
            }
            queries.deleteById(id)
            DeletedGroup(row.toLinkGroup(), Instant.fromEpochMilliseconds(row.createdAtEpochMillis), linksOnDelete, links)
        }
    }

    override suspend fun restore(deleted: DeletedGroup) {
        withContext(io) {
            database.transaction {
                val group = deleted.group
                queries.insert(
                    group.id, group.name, group.colour.name, deleted.createdAt.toEpochMilliseconds(), group.isPrivate,
                )
                when (deleted.linksOnDelete) {
                    LinksOnDelete.MoveToInbox -> deleted.links.forEach {
                        linkQueries.regroup(groupId = group.id, url = it.url)
                    }
                    LinksOnDelete.Delete -> deleted.links.forEach {
                        linkQueries.restore(
                            it.url, it.title, it.domain, it.senderApp, it.groupId, it.note,
                            it.savedAt.toEpochMilliseconds(), it.isRead,
                        )
                    }
                }
            }
        }
    }

    private fun GroupEntity.toLinkGroup() = LinkGroup(id, name, GroupColour.valueOf(colour), isPrivate)
}
