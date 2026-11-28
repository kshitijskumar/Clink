package org.example.clink.data.links

import kotlin.time.Instant

data class SavedLink(
    val url: String,
    val title: String,
    val domain: String,
    val senderApp: String?,
    val groupId: String?,
    val note: String?,
    val savedAt: Instant,
)

interface SavedLinkStore {
    suspend fun findByUrl(url: String): SavedLink?

    suspend fun save(
        url: String,
        title: String,
        domain: String,
        senderApp: String?,
        groupId: String?,
        note: String?,
    )
}
