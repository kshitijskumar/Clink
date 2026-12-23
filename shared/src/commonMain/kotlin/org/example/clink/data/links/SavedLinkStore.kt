package org.example.clink.data.links

import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

data class SavedLink(
    val url: String,
    val title: String,
    val domain: String,
    val senderApp: String?,
    val groupId: String?,
    val note: String?,
    val savedAt: Instant,
    val isRead: Boolean,
)

interface SavedLinkStore {
    suspend fun findByUrl(url: String): SavedLink?

    fun watchAll(): Flow<List<SavedLink>>

    /** Unknown url: no-op. */
    suspend fun setRead(url: String, read: Boolean)

    /** Changes only groupId; null = Inbox. Unknown url: no-op. */
    suspend fun move(url: String, groupId: String?)

    /** Hard delete. Unknown url: no-op. */
    suspend fun delete(url: String)

    /** Writes the note as given; empty or blank is stored as null. Unknown url: no-op. */
    suspend fun setNote(url: String, note: String?)

    suspend fun save(
        url: String,
        title: String,
        domain: String,
        senderApp: String?,
        groupId: String?,
        note: String?,
        /** true: a link now in a private group is replaced, as if it had never been saved. */
        privateAsNew: Boolean,
    )
}
