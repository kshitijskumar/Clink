package org.example.clink.data.links

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource
import kotlin.time.TimeSource
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.example.clink.core.url.AutoLockLinkActions
import org.example.clink.core.url.LinkActions

private class OpeningLinkActions(private val opens: Boolean = true) : LinkActions {
    override suspend fun open(url: String): Boolean = opens
    override fun share(url: String, title: String) = Unit
    override fun copy(url: String) = Unit
}

class AutoLockTest {
    private val lock = PrivacyLock().apply { unlock() }
    private val locked get() = lock.session.value == null

    private fun TestScope.autoLock(time: TimeSource = testScheduler.timeSource) =
        AutoLock(lock, backgroundScope, time)

    private fun TestScope.pass(duration: Duration) {
        advanceTimeBy(duration)
        runCurrent()
    }

    @Test
    fun leavingLocks() = runTest {
        autoLock().left()

        assertTrue(locked)
    }

    @Test
    fun returningBeforeFiveMinutesAfterALinkStaysUnlocked() = runTest {
        val autoLock = autoLock()
        autoLock.openedOtherApp()
        autoLock.left()

        pass(4.minutes + 59.seconds)
        autoLock.returned()

        assertFalse(locked)
        pass(10.minutes)
        assertFalse(locked)
    }

    @Test
    fun locksAtFiveMinutesWhileStillAway() = runTest {
        val autoLock = autoLock()
        autoLock.openedOtherApp()
        autoLock.left()

        pass(5.minutes)

        assertTrue(locked)
    }

    @Test
    fun returningAfterFiveMinutesFindsItLocked() = runTest {
        val autoLock = autoLock()
        autoLock.openedOtherApp()
        autoLock.left()

        pass(5.minutes + 1.seconds)
        autoLock.returned()

        assertTrue(locked)
    }

    @Test
    fun theFiveMinutesCountFromOpeningNotFromLeaving() = runTest {
        val autoLock = autoLock()
        autoLock.openedOtherApp()
        pass(1.minutes)
        autoLock.left()

        pass(4.minutes)

        assertTrue(locked)
    }

    @Test
    fun leavingAfterTheFiveMinutesLocksAtOnce() = runTest {
        val autoLock = autoLock()
        autoLock.openedOtherApp()
        pass(5.minutes)

        autoLock.left()

        assertTrue(locked)
    }

    @Test
    fun lockIfExpiredCoversALateTimer() = runTest {
        val time = TestTimeSource()
        val autoLock = autoLock(time)
        autoLock.openedOtherApp()
        autoLock.left()
        time += 5.minutes

        autoLock.lockIfExpired()

        assertTrue(locked)
    }

    @Test
    fun returningCoversALateTimer() = runTest {
        val time = TestTimeSource()
        val autoLock = autoLock(time)
        autoLock.openedOtherApp()
        autoLock.left()
        time += 5.minutes

        autoLock.returned()

        assertTrue(locked)
    }

    @Test
    fun leavingAgainAfterReturningLocksAtOnce() = runTest {
        val autoLock = autoLock()
        autoLock.openedOtherApp()
        autoLock.left()
        autoLock.returned()

        autoLock.left()

        assertTrue(locked)
    }

    @Test
    fun cancellingTheChooserThenLeavingLocks() = runTest {
        val autoLock = autoLock()
        autoLock.openedOtherApp()
        autoLock.returned()

        autoLock.left()

        assertTrue(locked)
    }

    @Test
    fun screenTurningOffLocks() = runTest {
        autoLock().screenTurnedOff()

        assertTrue(locked)
    }

    @Test
    fun screenTurningOffLocksDuringTheFiveMinutes() = runTest {
        val autoLock = autoLock()
        autoLock.openedOtherApp()
        autoLock.left()

        autoLock.screenTurnedOff()

        assertTrue(locked)
        lock.unlock()
        pass(5.minutes)
        assertFalse(locked)
    }

    // The PIN screen: Clink stops while still locked and the unlock arrives before it returns.
    @Test
    fun unlockingWhileAwayIsKeptOnReturn() = runTest {
        lock.lock()
        val autoLock = autoLock()

        autoLock.left()
        lock.unlock()
        autoLock.returned()

        assertFalse(locked)
    }

    @Test
    fun anExpiredTimeDoesNotLockWhileClinkStaysVisible() = runTest {
        val autoLock = autoLock()
        autoLock.openedOtherApp()
        pass(6.minutes)

        autoLock.lockIfExpired()

        assertFalse(locked)
    }

    @Test
    fun openingALinkKeepsItUnlocked() = runTest {
        val autoLock = autoLock()

        AutoLockLinkActions(OpeningLinkActions(), autoLock).open("https://a.com")
        autoLock.left()

        assertFalse(locked)
    }

    @Test
    fun aLinkThatDidNotOpenDoesNotKeepItUnlocked() = runTest {
        val autoLock = autoLock()

        AutoLockLinkActions(OpeningLinkActions(opens = false), autoLock).open("https://a.com")
        autoLock.left()

        assertTrue(locked)
    }

    @Test
    fun sharingALinkKeepsItUnlocked() = runTest {
        val autoLock = autoLock()

        AutoLockLinkActions(OpeningLinkActions(), autoLock).share("https://a.com", "A")
        autoLock.left()

        assertFalse(locked)
    }

    @Test
    fun copyingALinkDoesNotKeepItUnlocked() = runTest {
        val autoLock = autoLock()

        AutoLockLinkActions(OpeningLinkActions(), autoLock).copy("https://a.com")
        autoLock.left()

        assertTrue(locked)
    }

    @Test
    fun aLinkOpenedWhileLockedDoesNotKeepALaterUnlock() = runTest {
        lock.lock()
        val autoLock = autoLock()
        AutoLockLinkActions(OpeningLinkActions(), autoLock).open("https://a.com")
        lock.unlock()

        autoLock.left()

        assertTrue(locked)
    }
}
