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
        val holder = DeletedGroupHolder(PrivacyLock())
        assertNull(holder.pending.value)
        assertNull(holder.take())
    }

    @Test
    fun offerMakesPendingEmit() {
        val holder = DeletedGroupHolder(PrivacyLock())
        val d = deleted("a")
        holder.offer(d)
        assertEquals(d, holder.pending.value)
    }

    @Test
    fun takeReturnsAndClears() {
        val holder = DeletedGroupHolder(PrivacyLock())
        val d = deleted("a")
        holder.offer(d)
        assertEquals(d, holder.take())
        assertNull(holder.pending.value)
        assertNull(holder.take())
    }

    @Test
    fun secondOfferReplacesFirst() {
        val holder = DeletedGroupHolder(PrivacyLock())
        holder.offer(deleted("a"))
        val e = deleted("b")
        holder.offer(e)
        assertEquals(e, holder.pending.value)
    }

    private fun privateGroup() = deleted("p").let { it.copy(group = it.group.copy(isPrivate = true)) }

    @Test
    fun lockingEmptiesAPendingPrivateGroupAtOnce() {
        val lock = PrivacyLock().apply { unlock() }
        val holder = DeletedGroupHolder(lock)
        holder.offer(privateGroup())
        lock.lock()
        assertNull(holder.pending.value)
        lock.unlock()
        assertNull(holder.take())
    }

    @Test
    fun privateGroupOfferedWhileLockedIsIgnored() {
        val holder = DeletedGroupHolder(PrivacyLock())
        holder.offer(privateGroup())
        assertNull(holder.pending.value)
    }

    @Test
    fun privateGroupCanBeOfferedAndTakenWhileUnlocked() {
        val holder = DeletedGroupHolder(PrivacyLock().apply { unlock() })
        val d = privateGroup()
        holder.offer(d)
        assertEquals(d, holder.take())
    }

    @Test
    fun publicGroupSurvivesLocking() {
        val lock = PrivacyLock().apply { unlock() }
        val holder = DeletedGroupHolder(lock)
        val d = deleted("a")
        holder.offer(d)
        lock.lock()
        assertEquals(d, holder.pending.value)
    }
}
