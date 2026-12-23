package org.example.clink.core.auth

import kotlin.test.Test
import kotlin.test.assertEquals

class HostDestroyGuardTest {

    @Test
    fun nonConfigDestroyEmitsOnceAndDetaches() {
        var detachCount = 0
        var destroyedCount = 0
        val guard = HostDestroyGuard(
            removeObserver = { detachCount++ },
            onHostDestroyed = { destroyedCount++ },
        )

        guard.onDestroy(isChangingConfigurations = false)
        guard.onDestroy(isChangingConfigurations = false)

        assertEquals(1, detachCount)
        assertEquals(1, destroyedCount)
    }

    @Test
    fun configChangeDestroyDetachesWithoutEmitting() {
        var detachCount = 0
        var destroyedCount = 0
        val guard = HostDestroyGuard(
            removeObserver = { detachCount++ },
            onHostDestroyed = { destroyedCount++ },
        )

        guard.onDestroy(isChangingConfigurations = true)

        assertEquals(1, detachCount)
        assertEquals(0, destroyedCount)
    }

    @Test
    fun alreadyDetachedGuardEmitsNothingOnDestroy() {
        var detachCount = 0
        var destroyedCount = 0
        val guard = HostDestroyGuard(
            removeObserver = { detachCount++ },
            onHostDestroyed = { destroyedCount++ },
        )

        guard.detach()
        guard.onDestroy(isChangingConfigurations = false)

        assertEquals(1, detachCount)
        assertEquals(0, destroyedCount)
    }
}
