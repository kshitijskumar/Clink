package org.example.clink.data.links

import java.util.concurrent.CyclicBarrier
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertNull

class GroupUndoHolderThreadTest {
    @Test
    fun privateOfferRacingLockNeverComesBack() {
        val undo = GroupUndo.MakePublic(LinkGroup("p", "p", GroupColour.Blue, isPrivate = true))
        repeat(5_000) { attempt ->
            val lock = PrivacyLock().apply { unlock() }
            val holder = GroupUndoHolder(lock)
            val start = CyclicBarrier(2)
            val offering = thread { start.await(); holder.offer(undo) }
            val locking = thread { start.await(); lock.lock() }
            offering.join()
            locking.join()
            lock.unlock()
            assertNull(holder.take(), "attempt $attempt")
        }
    }
}
