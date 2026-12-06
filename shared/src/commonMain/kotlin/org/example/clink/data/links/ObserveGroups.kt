package org.example.clink.data.links

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ObserveGroups(private val store: GroupStore) {
    operator fun invoke(): Flow<List<LinkGroup>> =
        store.watchAll().map { it.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { g -> g.name }) }
}
