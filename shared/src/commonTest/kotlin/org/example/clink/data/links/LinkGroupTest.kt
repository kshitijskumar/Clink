package org.example.clink.data.links

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LinkGroupTest {
    @Test
    fun byIdResolvesKnownIdAndReturnsNullForUnknown() {
        assertEquals(LinkGroup("dev-reads", "Dev reads", GroupColour.Blue), TestGroups.byId("dev-reads"))
        assertNull(TestGroups.byId("unknown"))
    }
}
