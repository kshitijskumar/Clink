package org.example.clink.data.links

import java.util.concurrent.CyclicBarrier
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.time.Instant

class DeletedGroupHolderThreadTest {
    @Test
    fun privateOfferRacingLockNeverComesBack() {
        val deleted = DeletedGroup(
            LinkGroup("p", "p", GroupColour.Blue, isPrivate = true),
            Instant.fromEpochMilliseconds(0),
            LinksOnDelete.MoveToInbox,
            emptyList(),
        )
        repeat(5_000) { attempt ->
            val lock = PrivacyLock().apply { unlock() }
            val holder = DeletedGroupHolder(lock)
            val start = CyclicBarrier(2)
            val offering = thread { start.await(); holder.offer(deleted) }
            val locking = thread { start.await(); lock.lock() }
            offering.join()
            locking.join()
            lock.unlock()
            assertNull(holder.take(), "attempt $attempt")
        }
    }
}
