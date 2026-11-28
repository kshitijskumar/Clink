package org.example.clink.data.links

import kotlinx.coroutines.CoroutineDispatcher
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

    override suspend fun findByUrl(url: String): SavedLink? = withContext(io) {
        queries.selectByUrl(url).executeAsOneOrNull()?.toSavedLink()
    }

    override suspend fun save(
        url: String,
        title: String,
        domain: String,
        senderApp: String?,
        groupId: String?,
        note: String?,
    ) = withContext(io) {
        val storedNote = note?.takeIf { it.isNotBlank() }
        val savedAt = clock.now().toEpochMilliseconds()
        queries.transaction {
            if (queries.selectByUrl(url).executeAsOneOrNull() == null) {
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

    private fun SavedLinkEntity.toSavedLink() = SavedLink(
        url = url,
        title = title,
        domain = domain,
        senderApp = senderApp,
        groupId = groupId,
        note = note,
        savedAt = Instant.fromEpochMilliseconds(savedAtEpochMillis),
    )
}
