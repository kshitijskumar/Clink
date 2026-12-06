package org.example.clink.data.links

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

internal val TestGroups: List<LinkGroup> = listOf(
    LinkGroup("recipes", "Recipes", GroupColour.Peach),
    LinkGroup("dev-reads", "Dev reads", GroupColour.Blue),
    LinkGroup("games", "Games", GroupColour.Mint),
)

internal class FakeGroupStore(initial: List<LinkGroup> = TestGroups) : GroupStore {
    val groups = MutableStateFlow(initial)
    val createCalls = mutableListOf<Pair<String, GroupColour>>()
    val updateCalls = mutableListOf<Triple<String, String, GroupColour>>()
    var nextId = "new-group"
    var failWrites = false

    override fun watchAll(): Flow<List<LinkGroup>> = groups

    override suspend fun create(name: String, colour: GroupColour): String {
        createCalls += name to colour
        if (failWrites) error("write failed")
        groups.value += LinkGroup(nextId, name, colour)
        return nextId
    }

    override suspend fun update(id: String, name: String, colour: GroupColour) {
        updateCalls += Triple(id, name, colour)
        if (failWrites) error("write failed")
        groups.value = groups.value.map { if (it.id == id) it.copy(name = name, colour = colour) else it }
    }
}

internal fun observeGroupsOf(store: FakeGroupStore = FakeGroupStore()) = ObserveGroups(store)
