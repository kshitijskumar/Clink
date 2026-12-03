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

    suspend fun markRead(url: String)

    /** Writes the note as given; empty or blank is stored as null. Unknown url: no-op. */
    suspend fun setNote(url: String, note: String?)

    suspend fun save(
        url: String,
        title: String,
        domain: String,
        senderApp: String?,
        groupId: String?,
        note: String?,
    )
}
