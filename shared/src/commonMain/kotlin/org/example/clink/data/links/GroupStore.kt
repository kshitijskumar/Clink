package org.example.clink.data.links

import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

enum class LinksOnDelete { MoveToInbox, Delete }

/** What a delete removed or changed. links = the group's links as they were before the delete. */
data class DeletedGroup(
    val group: LinkGroup,
    val createdAt: Instant,
    val linksOnDelete: LinksOnDelete,
    val links: List<SavedLink>,
)

interface GroupStore {
    fun watchAll(): Flow<List<LinkGroup>>

    /** Stores name as given; returns the generated id. */
    suspend fun create(name: String, colour: GroupColour, isPrivate: Boolean = false): String

    /** Unknown id: no-op. */
    suspend fun update(id: String, name: String, colour: GroupColour)

    /** Changes only privacy. Unknown id: no-op. */
    suspend fun setPrivate(id: String, isPrivate: Boolean)

    /** One transaction. Unknown id: no-op, returns null. */
    suspend fun delete(id: String, linksOnDelete: LinksOnDelete): DeletedGroup?

    /**
     * One transaction. Recreates the group with the same id, name, colour, privacy and createdAt.
     * MoveToInbox: puts links back in the group unless they were moved elsewhere since.
     * Delete: re-inserts them with every field, skipping any url that exists again.
     */
    suspend fun restore(deleted: DeletedGroup)
}
