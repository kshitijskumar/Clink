package org.example.clink.data.links

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.time.Instant
import kotlinx.coroutines.flow.flowOf

internal val TestGroups: List<LinkGroup> = listOf(
    LinkGroup("recipes", "Recipes", GroupColour.Peach),
    LinkGroup("dev-reads", "Dev reads", GroupColour.Blue),
    LinkGroup("games", "Games", GroupColour.Mint),
)

internal class FakeGroupStore(initial: List<LinkGroup> = TestGroups) : GroupStore {
    val groups = MutableStateFlow(initial)
    val createCalls = mutableListOf<Pair<String, GroupColour>>()
    val updateCalls = mutableListOf<Triple<String, String, GroupColour>>()
    val deleteCalls = mutableListOf<Pair<String, LinksOnDelete>>()
    val restoreCalls = mutableListOf<DeletedGroup>()
    var deleteResult: DeletedGroup? = null
    var nextId = "new-group"
    var failWrites = false

    override fun watchAll(): Flow<List<LinkGroup>> = groups

    override suspend fun create(name: String, colour: GroupColour, isPrivate: Boolean): String {
        createCalls += name to colour
        if (failWrites) error("write failed")
        groups.value += LinkGroup(nextId, name, colour, isPrivate)
        return nextId
    }

    override suspend fun update(id: String, name: String, colour: GroupColour) {
        updateCalls += Triple(id, name, colour)
        if (failWrites) error("write failed")
        groups.value = groups.value.map { if (it.id == id) it.copy(name = name, colour = colour) else it }
    }

    override suspend fun setPrivate(id: String, isPrivate: Boolean) {
        if (failWrites) error("write failed")
        groups.value = groups.value.map { if (it.id == id) it.copy(isPrivate = isPrivate) else it }
    }

    override suspend fun delete(id: String, linksOnDelete: LinksOnDelete): DeletedGroup? {
        deleteCalls += id to linksOnDelete
        if (failWrites) error("write failed")
        val group = groups.value.byId(id) ?: return null
        groups.value = groups.value.filterNot { it.id == id }
        return deleteResult ?: DeletedGroup(group, Instant.fromEpochMilliseconds(0), linksOnDelete, emptyList())
    }

    override suspend fun restore(deleted: DeletedGroup) {
        restoreCalls += deleted
        if (failWrites) error("write failed")
        groups.value += deleted.group
    }
}

/** For view models whose own concern is groups alone. */
internal object NoLinksStore : SavedLinkStore {
    override fun watchAll(): Flow<List<SavedLink>> = flowOf(emptyList())
    override suspend fun findByUrl(url: String): SavedLink? = error("not used")
    override suspend fun setRead(url: String, read: Boolean) = error("not used")
    override suspend fun move(url: String, groupId: String?) = error("not used")
    override suspend fun delete(url: String) = error("not used")
    override suspend fun setNote(url: String, note: String?) = error("not used")
    override suspend fun save(
        url: String, title: String, domain: String, senderApp: String?, groupId: String?, note: String?,
        privateAsNew: Boolean,
    ) = error("not used")
}

internal fun observeVisibleLibraryOf(
    links: SavedLinkStore = NoLinksStore,
    groups: GroupStore = FakeGroupStore(),
    lock: PrivacyLock = PrivacyLock(),
) = ObserveVisibleLibrary(links, groups, lock)
