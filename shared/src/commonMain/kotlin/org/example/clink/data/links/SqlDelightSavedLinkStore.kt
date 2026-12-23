package org.example.clink.data.links

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.example.clink.data.db.ClinkDatabase
import org.example.clink.data.db.SavedLinkEntity
import kotlin.time.Clock
import kotlin.time.Instant

class SqlDelightSavedLinkStore(
    database: ClinkDatabase,
    private val clock: Clock,
    private val io: CoroutineDispatcher,
) : SavedLinkStore {

    private val queries = database.savedLinkQueries
    private val groupQueries = database.groupQueries

    override suspend fun findByUrl(url: String): SavedLink? = withContext(io) {
        queries.selectByUrl(url).executeAsOneOrNull()?.toSavedLink()
    }

    override fun watchAll(): Flow<List<SavedLink>> =
        queries.selectAll().asFlow().mapToList(io).map { rows -> rows.map { it.toSavedLink() } }

    override suspend fun setRead(url: String, read: Boolean) {
        withContext(io) { queries.setReadByUrl(isRead = read, url = url) }
    }

    override suspend fun move(url: String, groupId: String?) {
        withContext(io) { queries.setGroupByUrl(groupId = groupId, url = url) }
    }

    override suspend fun delete(url: String) {
        withContext(io) { queries.deleteByUrl(url) }
    }

    override suspend fun setNote(url: String, note: String?) {
        withContext(io) { queries.setNoteByUrl(note = note?.takeIf { it.isNotBlank() }, url = url) }
    }

    override suspend fun save(
        url: String,
        title: String,
        domain: String,
        senderApp: String?,
        groupId: String?,
        note: String?,
        privateAsNew: Boolean,
    ) = withContext(io) {
        val storedNote = note?.takeIf { it.isNotBlank() }
        val savedAt = clock.now().toEpochMilliseconds()
        queries.transaction {
            val old = queries.selectByUrl(url).executeAsOneOrNull()
            val replace = privateAsNew &&
                old?.groupId?.let { groupQueries.selectById(it).executeAsOneOrNull() }?.isPrivate == true
            if (replace) queries.deleteByUrl(url)
            if (old == null || replace) {
                queries.insert(
                    url = url,
                    title = title,
                    domain = domain,
                    senderApp = senderApp,
                    groupId = groupId,
                    note = storedNote,
                    savedAtEpochMillis = savedAt,
                )
            } else {
                queries.updateByUrl(
                    title = title,
                    domain = domain,
                    senderApp = senderApp,
                    groupId = groupId,
                    note = storedNote,
                    savedAtEpochMillis = savedAt,
                    url = url,
                )
            }
        }
    }
}

internal fun SavedLinkEntity.toSavedLink() = SavedLink(
    url = url,
    title = title,
    domain = domain,
    senderApp = senderApp,
    groupId = groupId,
    note = note,
    savedAt = Instant.fromEpochMilliseconds(savedAtEpochMillis),
    isRead = isRead,
)
