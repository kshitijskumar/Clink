package org.example.clink.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import org.example.clink.core.auth.UnlockPrivateGroups
import org.example.clink.core.auth.UnlockResult
import org.example.clink.data.links.PrivacyLock

class UnlockPrivateGroupsTest {
    private val lock = PrivacyLock()
    private val verifier = FakeIdentityVerifier()
    private val unlock = UnlockPrivateGroups(lock, verifier)

    @Test
    fun aYesUnlocks() = runTest {
        assertEquals(UnlockResult.Unlocked, unlock())

        assertNotNull(lock.session.value)
        assertEquals(1, verifier.confirmCalls)
    }

    @Test
    fun aNoChangesNothing() = runTest {
        verifier.answer = false

        assertEquals(UnlockResult.Refused, unlock())

        assertNull(lock.session.value)
    }

    @Test
    fun withoutAScreenLockNothingIsAsked() = runTest {
        verifier.setUp = false

        assertTrue(unlock.needsScreenLock())
        assertEquals(UnlockResult.NeedsScreenLock, unlock())

        assertNull(lock.session.value)
        assertEquals(0, verifier.confirmCalls)
    }

    @Test
    fun whileUnlockedNothingIsAsked() = runTest {
        lock.unlock()
        verifier.setUp = false

        assertFalse(unlock.needsScreenLock())
        assertEquals(UnlockResult.Unlocked, unlock())

        assertEquals(0, verifier.confirmCalls)
    }

    @Test
    fun openingSettingsAsksTheVerifier() {
        unlock.openScreenLockSettings()

        assertEquals(1, verifier.settingsCalls)
    }
}
