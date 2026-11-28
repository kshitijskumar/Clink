package org.example.clink.data.links

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LinkGroupTest {
    @Test
    fun fixedGroupsAreRecipesDevReadsAndGames() {
        assertEquals(
            listOf(
                LinkGroup("recipes", "Recipes"),
                LinkGroup("dev-reads", "Dev reads"),
                LinkGroup("games", "Games"),
            ),
            FixedGroups,
        )
    }

    @Test
    fun byIdResolvesKnownIdAndReturnsNullForUnknown() {
        assertEquals(LinkGroup("dev-reads", "Dev reads"), FixedGroups.byId("dev-reads"))
        assertNull(FixedGroups.byId("unknown"))
    }
}
