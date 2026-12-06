package org.example.clink.data.links

import kotlinx.coroutines.flow.Flow

interface GroupStore {
    fun watchAll(): Flow<List<LinkGroup>>

    /** Stores name as given; returns the generated id. */
    suspend fun create(name: String, colour: GroupColour): String

    /** Unknown id: no-op. */
    suspend fun update(id: String, name: String, colour: GroupColour)
}
