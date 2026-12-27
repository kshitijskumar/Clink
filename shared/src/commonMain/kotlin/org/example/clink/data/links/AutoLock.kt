package org.example.clink.data.links

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeMark
import kotlin.time.TimeSource

private val OtherAppGrace = 5.minutes

/** Locks private groups when the user leaves Clink. Call from the main thread only. */
class AutoLock(
    private val lock: PrivacyLock,
    private val scope: CoroutineScope,
    private val time: TimeSource = TimeSource.Monotonic,
) {
    private var awayUntil: TimeMark? = null
    private var away = false
    private var timer: Job? = null

    /** Clink opened or shared a link: leaving now keeps it unlocked until 5 minutes from this call. */
    fun openedOtherApp() {
        if (lock.session.value == null) return
        awayUntil = time.markNow() + OtherAppGrace
    }

    /** Clink is no longer visible. */
    fun left() {
        val until = awayUntil
        if (until == null || until.hasPassedNow()) {
            lock.lock()
            return
        }
        away = true
        timer?.cancel()
        timer = scope.launch {
            delay(-until.elapsedNow())
            lock.lock()
        }
    }

    /** Clink is visible again. Safe to call twice. */
    fun returned() {
        lockIfExpired()
        clear()
    }

    /** Locks if the user is away and the 5 minutes have passed. For a timer that ran late. */
    fun lockIfExpired() {
        if (away && awayUntil?.hasPassedNow() == true) lock.lock()
    }

    fun screenTurnedOff() {
        lock.lock()
        clear()
    }

    private fun clear() {
        awayUntil = null
        away = false
        timer?.cancel()
        timer = null
    }
}
