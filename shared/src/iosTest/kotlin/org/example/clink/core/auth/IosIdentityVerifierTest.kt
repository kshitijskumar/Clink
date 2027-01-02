package org.example.clink.core.auth

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse

class IosIdentityVerifierTest {

    @Test
    fun isSetUpReturnsFalse() {
        assertFalse(IosIdentityVerifier().isSetUp())
    }

    @Test
    fun confirmReturnsFalse() = runTest {
        assertFalse(IosIdentityVerifier().confirm())
    }

    @Test
    fun openSettingsIsNoOp() {
        IosIdentityVerifier().openSettings()
    }
}
