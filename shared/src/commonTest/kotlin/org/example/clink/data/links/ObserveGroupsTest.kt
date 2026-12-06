package org.example.clink.data.links

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ObserveGroupsTest {
    @Test
    fun sortsAlphabeticallyIgnoringCase() = runTest {
        val store = FakeGroupStore(
            listOf(
                LinkGroup("c", "cherry", GroupColour.Rose),
                LinkGroup("b", "Banana", GroupColour.Mint),
                LinkGroup("a", "apple", GroupColour.Blue),
            ),
        )
        assertEquals(listOf("apple", "Banana", "cherry"), ObserveGroups(store)().first().map { it.name })
    }
}
