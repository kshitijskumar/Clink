package org.example.clink.data.links

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant

class DeletedGroupHolderTest {
    private fun deleted(id: String) = DeletedGroup(
        LinkGroup(id, id, GroupColour.Blue), Instant.fromEpochMilliseconds(0), LinksOnDelete.MoveToInbox, emptyList(),
    )

    @Test
    fun startsEmpty() {
        val holder = DeletedGroupHolder()
        assertNull(holder.pending.value)
        assertNull(holder.take())
    }

    @Test
    fun offerMakesPendingEmit() {
        val holder = DeletedGroupHolder()
        val d = deleted("a")
        holder.offer(d)
        assertEquals(d, holder.pending.value)
    }

    @Test
    fun takeReturnsAndClears() {
        val holder = DeletedGroupHolder()
        val d = deleted("a")
        holder.offer(d)
        assertEquals(d, holder.take())
        assertNull(holder.pending.value)
        assertNull(holder.take())
    }

    @Test
    fun secondOfferReplacesFirst() {
        val holder = DeletedGroupHolder()
        holder.offer(deleted("a"))
        val e = deleted("b")
        holder.offer(e)
        assertEquals(e, holder.pending.value)
    }
}
