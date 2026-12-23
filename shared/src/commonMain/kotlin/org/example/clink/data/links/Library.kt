package org.example.clink.data.links

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** What the app may show now. [groups] and [links] leave out private content while locked. */
class Library(private val allLinks: List<SavedLink>, allGroups: List<LinkGroup>, val locked: Boolean) {
    /** Every private group, locked or not. */
    val privateGroupIds: Set<String> = allGroups.filter { it.isPrivate }.map { it.id }.toSet()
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
    operator fun invoke(): Flow<Library> =
        combine(links.watchAll(), groups.watchAll(), lock.locked) { allLinks, allGroups, locked ->
            val sorted = allGroups.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { g -> g.name })
            Library(allLinks, sorted, locked)
        }
}
