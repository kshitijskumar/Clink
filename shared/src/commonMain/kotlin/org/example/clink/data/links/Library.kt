package org.example.clink.data.links

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update

/** What the app may show now. [groups] and [links] leave out private content while locked. */
class Library(
    private val allLinks: List<SavedLink>,
    allGroups: List<LinkGroup>,
    val locked: Boolean,
    deletedPrivateIds: Set<String> = emptySet(),
) {
    /** Every private group, and the deleted ones in [deletedPrivateIds]. */
    val privateGroupIds: Set<String> = allGroups.filter { it.isPrivate }.map { it.id }.toSet() + deletedPrivateIds

    /** There is something to unlock: locked, with at least one private group. */
    val offersUnlock: Boolean = locked && allGroups.any { it.isPrivate }
    val groups: List<LinkGroup> = allGroups.filterNot { hidesGroup(it.id) }
    val links: List<SavedLink> = allLinks.filterNot { hidesGroup(it.groupId) }

    fun hidesGroup(id: String?): Boolean = locked && id in privateGroupIds

    /** True for a saved link whose group is hidden. */
    fun hidesLink(url: String): Boolean = allLinks.any { it.url == url && hidesGroup(it.groupId) }
}

/** Links, groups sorted by name and the lock, as one value, so a hidden group never leaves its links behind. */
class ObserveVisibleLibrary(
    private val links: SavedLinkStore,
    private val groups: GroupStore,
    private val lock: PrivacyLock,
) {
    // Links and groups are separate queries, so a deleted group can go an update before its links do.
    // Kept per instance: a collector started after the group went must still know it was private.
    private val seenPrivate = MutableStateFlow<Set<String>>(emptySet())

    /** [sheetLock]: a second lock that also shows private groups when it is unlocked. */
    operator fun invoke(sheetLock: PrivacyLock? = null): Flow<Library> =
        combine(links.watchAll(), groups.watchAll(), lockedWith(sheetLock)) { allLinks, allGroups, locked ->
            val present = allGroups.map { it.id }.toSet()
            seenPrivate.update { it - present + allGroups.filter { g -> g.isPrivate }.map { g -> g.id } }
            val sorted = allGroups.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { g -> g.name })
            val deletedPrivate = if (locked) seenPrivate.value - present else emptySet()
            Library(allLinks, sorted, locked, deletedPrivate)
        }

    private fun lockedWith(sheetLock: PrivacyLock?): Flow<Boolean> =
        if (sheetLock == null) lock.locked else combine(lock.locked, sheetLock.locked) { app, sheet -> app && sheet }
}
