package org.example.clink.feature.home

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PullCueTest {
    private val cue = PullCue()

    // Test 1: progress is linear
    @Test
    fun progressIsLinear() {
        assertEquals(0f, cue.progress(0f))
        assertEquals(0.25f, cue.progress(0.25f))
        assertEquals(0.5f, cue.progress(0.5f))
        assertEquals(1f, cue.progress(1f))
    }

    // Test 2: progress is clamped
    @Test
    fun progressIsClamped() {
        assertEquals(1f, cue.progress(1.4f))
        assertEquals(0f, cue.progress(-0.1f))
    }

    // Test 3: silent at every step below 100%
    @Test
    fun silentBelowThreshold() {
        assertFalse(cue.onPull(0f))
        assertFalse(cue.onPull(0.5f))
        assertFalse(cue.onPull(0.99f))
    }

    // Test 4a: fires once on reaching exactly 1f
    @Test
    fun firesOnceAtExactlyOne() {
        cue.onPull(0f)
        assertTrue(cue.onPull(1f))
    }

    // Test 4b: fires once when a step jumps from 0.5 to 1.2
    @Test
    fun firesOnJumpPastThreshold() {
        cue.onPull(0.5f)
        assertTrue(cue.onPull(1.2f))
    }

    // Test 5: silent while holding and over-pulling after firing
    @Test
    fun silentWhileHoldingAfterFiring() {
        cue.onPull(0f)
        cue.onPull(1f) // fires
        assertFalse(cue.onPull(1f))
        assertFalse(cue.onPull(1.5f))
    }

    // Test 6: silent while retracting from 1.2 to 0
    @Test
    fun silentWhileRetracting() {
        cue.onPull(0f)
        cue.onPull(1.2f) // fires
        assertFalse(cue.onPull(0.95f))
        assertFalse(cue.onPull(0.5f))
        assertFalse(cue.onPull(0f))
    }

    // Test 7: jitter — after firing, 0.95 then 1.0 stays silent; 0.9 then 1.0 stays silent
    @Test
    fun jitterStaysSilent() {
        cue.onPull(0f)
        cue.onPull(1f) // fires
        // drop to 0.95 (above rearm floor) and back up: silent
        assertFalse(cue.onPull(0.95f))
        assertFalse(cue.onPull(1f))
        // drop to exactly 0.9 (not strictly below rearm floor) and back up: silent
        assertFalse(cue.onPull(0.9f))
        assertFalse(cue.onPull(1f))
    }

    // Test 8: re-arms after dropping strictly below 0.9 (e.g. 0.89)
    @Test
    fun rearmsAfterDroppingBelowFloor() {
        cue.onPull(0f)
        cue.onPull(1f) // fires
        cue.onPull(0.89f) // re-arms
        assertTrue(cue.onPull(1f))
    }

    // Test 9: a new pull after reset to 0 fires again
    @Test
    fun firesAgainAfterReset() {
        cue.onPull(0f)
        cue.onPull(1f) // fires
        cue.onPull(0f) // reset re-arms
        assertTrue(cue.onPull(1f))
    }

    // Test 10: a first value already past the threshold is silent
    @Test
    fun silentIfFirstValuePastThreshold() {
        assertFalse(cue.onPull(1f))
        assertFalse(cue.onPull(1.5f))
    }

    // Test 11a: release backstop — 0.95 then 1f fires once
    @Test
    fun releaseBackstopFiresOnce() {
        cue.onPull(0f)
        cue.onPull(0.95f) // below threshold, but above re-arm floor — armed stays true
        assertTrue(cue.onPull(1f))
    }

    // Test 11b: if already fired, the 1f sent on release is silent
    @Test
    fun releaseBackstopSilentIfAlreadyFired() {
        cue.onPull(0f)
        cue.onPull(1f) // fires
        assertFalse(cue.onPull(1f)) // release backstop: silent
    }
}
