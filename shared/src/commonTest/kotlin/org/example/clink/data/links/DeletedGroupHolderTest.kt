package org.example.clink.data.links

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class DeletedGroupHolderTest {
    private fun deleted(id: String) = DeletedGroup(
        LinkGroup(id, id, GroupColour.Blue), Instant.fromEpochMilliseconds(0), LinksOnDelete.MoveToInbox, emptyList(),
    )

    @Test
    fun startsEmpty() = runTest {
        val holder = DeletedGroupHolder(PrivacyLock())
        assertNull(holder.pending.first())
        assertNull(holder.take())
    }

    @Test
    fun offerMakesPendingEmit() = runTest {
        val holder = DeletedGroupHolder(PrivacyLock())
        val d = deleted("a")
        holder.offer(d)
        assertEquals(d, holder.pending.first())
    }

    @Test
    fun takeReturnsAndClears() = runTest {
        val holder = DeletedGroupHolder(PrivacyLock())
        val d = deleted("a")
        holder.offer(d)
        assertEquals(d, holder.take())
        assertNull(holder.pending.first())
        assertNull(holder.take())
    }

    @Test
    fun secondOfferReplacesFirst() = runTest {
        val holder = DeletedGroupHolder(PrivacyLock())
        holder.offer(deleted("a"))
        val e = deleted("b")
        holder.offer(e)
        assertEquals(e, holder.pending.first())
    }

    private fun privateGroup() = deleted("p").let { it.copy(group = it.group.copy(isPrivate = true)) }

    @Test
    fun lockingDropsAPendingPrivateGroupForGood() = runTest {
        val lock = PrivacyLock().apply { unlock() }
        val holder = DeletedGroupHolder(lock)
        holder.offer(privateGroup())
        lock.lock()
        assertNull(holder.pending.first())
        lock.unlock()
        assertNull(holder.pending.first())
        assertNull(holder.take())
    }

    @Test
    fun privateGroupOfferedWhileLockedIsNeverGiven() = runTest {
        val lock = PrivacyLock()
        val holder = DeletedGroupHolder(lock)
        holder.offer(privateGroup())
        assertNull(holder.pending.first())
        lock.unlock()
        assertNull(holder.take())
    }

    @Test
    fun privateGroupCanBeOfferedAndTakenWhileUnlocked() = runTest {
        val holder = DeletedGroupHolder(PrivacyLock().apply { unlock() })
        val d = privateGroup()
        holder.offer(d)
        assertEquals(d, holder.pending.first())
        assertEquals(d, holder.take())
    }

    @Test
    fun unlockingAgainWhileUnlockedKeepsTheOffer() = runTest {
        val lock = PrivacyLock().apply { unlock() }
        val holder = DeletedGroupHolder(lock)
        val d = privateGroup()
        holder.offer(d)
        lock.unlock()
        assertEquals(d, holder.take())
    }

    @Test
    fun publicGroupSurvivesLocking() = runTest {
        val lock = PrivacyLock().apply { unlock() }
        val holder = DeletedGroupHolder(lock)
        val d = deleted("a")
        holder.offer(d)
        lock.lock()
        assertEquals(d, holder.pending.first())
        assertEquals(d, holder.take())
    }
}
