package org.example.clink.core.auth

import androidx.biometric.BiometricManager
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AndroidIdentityVerifierTest {

    private class FakeAndroidIdentityDriver(
        override var sdkInt: Int = 34,
    ) : AndroidIdentityDriver {
        var hasScreenLock: Boolean = false
        var hasBiometrics: Boolean = false
        var forceCanAuthenticateResult: Int? = null
        var showPromptReturnsNull: Boolean = false
        var showPromptThrows: Exception? = null
        var synchronousEvent: PromptEvent? = null

        var showPromptCount: Int = 0
            private set
        var lastTitle: String? = null
            private set
        var lastSubtitle: String? = null
            private set
        var lastAuthenticators: Int? = null
            private set
        var cancelCount: Int = 0
            private set
        var openSettingsCalls: MutableList<Int> = mutableListOf()
            private set

        private var activeCallback: ((PromptEvent) -> Unit)? = null

        override fun canAuthenticate(authenticators: Int): Int {
            forceCanAuthenticateResult?.let { return it }
            val credentialReady =
                (authenticators and BiometricManager.Authenticators.DEVICE_CREDENTIAL) != 0 && hasScreenLock
            val biometricReady =
                (authenticators and BiometricManager.Authenticators.BIOMETRIC_WEAK) != 0 && hasBiometrics
            return if (credentialReady || biometricReady) {
                BiometricManager.BIOMETRIC_SUCCESS
            } else {
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED
            }
        }

        override fun isDeviceSecure(): Boolean = hasScreenLock

        override fun showPrompt(
            title: String,
            subtitle: String,
            authenticators: Int,
            onEvent: (PromptEvent) -> Unit,
        ): PromptCancelHandle? {
            showPromptCount++
            lastTitle = title
            lastSubtitle = subtitle
            lastAuthenticators = authenticators
            showPromptThrows?.let { throw it }
            if (showPromptReturnsNull) return null
            // Mirrors BiometricPrompt 1.1.0: a new prompt replaces the shared client callback.
            activeCallback = onEvent
            synchronousEvent?.let { event ->
                synchronousEvent = null
                onEvent(event)
            }
            return PromptCancelHandle {
                cancelCount++
            }
        }

        override fun openSecuritySettings(authenticators: Int) {
            openSettingsCalls.add(authenticators)
        }

        fun emit(event: PromptEvent) {
            activeCallback?.invoke(event)
        }
    }

    private fun TestScope.createVerifier(driver: FakeAndroidIdentityDriver): AndroidIdentityVerifier =
        AndroidIdentityVerifier(
            driver = driver,
            mainDispatcher = UnconfinedTestDispatcher(testScheduler),
            postDispatcher = StandardTestDispatcher(testScheduler),
        )

    private fun TestScope.asyncMain(block: suspend () -> Boolean) =
        async(UnconfinedTestDispatcher(testScheduler)) { block() }

    @Test
    fun confirmReturnsTrueOnSuccessAndPassesExactPromptDetails() = runTest {
        val driver = FakeAndroidIdentityDriver()
        val verifier = createVerifier(driver)

        val result = asyncMain { verifier.confirm() }

        assertEquals(1, driver.showPromptCount)
        assertEquals("Confirm it's you", driver.lastTitle)
        assertEquals("Use your fingerprint, face or screen lock", driver.lastSubtitle)
        assertEquals(
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL,
            driver.lastAuthenticators,
        )
        assertFalse(result.isCompleted)

        driver.emit(PromptEvent.Succeeded)
        assertTrue(result.await())
    }

    @Test
    fun confirmReturnsFalseOnError() = runTest {
        val driver = FakeAndroidIdentityDriver()
        val verifier = createVerifier(driver)

        val result = asyncMain { verifier.confirm() }
        driver.emit(PromptEvent.Error)

        assertFalse(result.await())
    }

    @Test
    fun failedAttemptDoesNotFinishPromptAndSubsequentSuccessReturnsTrue() = runTest {
        val driver = FakeAndroidIdentityDriver()
        val verifier = createVerifier(driver)

        val result = asyncMain { verifier.confirm() }

        driver.emit(PromptEvent.FailedAttempt)
        assertFalse(result.isCompleted)

        driver.emit(PromptEvent.Succeeded)
        assertTrue(result.await())
    }

    @Test
    fun failedAttemptFollowedByErrorReturnsFalse() = runTest {
        val driver = FakeAndroidIdentityDriver()
        val verifier = createVerifier(driver)

        val result = asyncMain { verifier.confirm() }

        driver.emit(PromptEvent.FailedAttempt)
        assertFalse(result.isCompleted)

        driver.emit(PromptEvent.Error)
        assertFalse(result.await())
    }

    @Test
    fun concurrentConfirmSharesSinglePromptAndDeliversSuccessToBoth() = runTest {
        val driver = FakeAndroidIdentityDriver()
        val verifier = createVerifier(driver)

        val first = asyncMain { verifier.confirm() }
        val second = asyncMain { verifier.confirm() }

        assertEquals(1, driver.showPromptCount)

        driver.emit(PromptEvent.Succeeded)

        assertTrue(first.await())
        assertTrue(second.await())
    }

    @Test
    fun concurrentConfirmSharesSinglePromptAndDeliversErrorToBoth() = runTest {
        val driver = FakeAndroidIdentityDriver()
        val verifier = createVerifier(driver)

        val first = asyncMain { verifier.confirm() }
        val second = asyncMain { verifier.confirm() }

        assertEquals(1, driver.showPromptCount)

        driver.emit(PromptEvent.Error)

        assertFalse(first.await())
        assertFalse(second.await())
    }

    @Test
    fun cancellingOneConcurrentCallerKeepsPromptOpenForRemainingCaller() = runTest {
        val driver = FakeAndroidIdentityDriver()
        val verifier = createVerifier(driver)

        val first = asyncMain { verifier.confirm() }
        val second = asyncMain { verifier.confirm() }

        first.cancel()

        assertEquals(0, driver.cancelCount)
        assertFalse(second.isCompleted)

        driver.emit(PromptEvent.Succeeded)

        assertTrue(second.await())
    }

    @Test
    fun cancellingSoleCallerWaitsForAsyncCancelErrorAndPostsNextPrompt() = runTest {
        val driver = FakeAndroidIdentityDriver()
        val verifier = createVerifier(driver)

        val first = asyncMain { verifier.confirm() }
        assertEquals(1, driver.showPromptCount)

        first.cancel()
        assertEquals(1, driver.cancelCount)

        // Immediately request a new confirm while the old cancel callback has not yet fired.
        val second = asyncMain { verifier.confirm() }
        assertEquals(1, driver.showPromptCount)

        // Old cancel error arrives asynchronously; next prompt still waits for a posted turn.
        driver.emit(PromptEvent.Error)
        assertEquals(1, driver.showPromptCount)

        runCurrent()
        assertEquals(2, driver.showPromptCount)

        driver.emit(PromptEvent.Succeeded)
        assertTrue(second.await())
    }

    @Test
    fun cancellingSoleCallerRecoversWhenCancelErrorNeverArrives() = runTest {
        val driver = FakeAndroidIdentityDriver()
        val verifier = createVerifier(driver)

        val first = asyncMain { verifier.confirm() }
        first.cancel()
        assertEquals(1, driver.cancelCount)

        val second = asyncMain { verifier.confirm() }
        assertEquals(1, driver.showPromptCount)

        advanceTimeBy(AndroidIdentityVerifier.DEFAULT_CANCEL_SETTLE_TIMEOUT_MS)
        runCurrent()
        assertEquals(2, driver.showPromptCount)

        driver.emit(PromptEvent.Succeeded)
        assertTrue(second.await())
    }

    @Test
    fun inlineRetryAfterErrorPostsBeforeNextPromptForSingleCaller() = runTest {
        val driver = FakeAndroidIdentityDriver()
        val verifier = createVerifier(driver)

        val retry = asyncMain {
            val first = verifier.confirm()
            assertFalse(first)
            verifier.confirm()
        }

        assertEquals(1, driver.showPromptCount)
        driver.emit(PromptEvent.Error)

        // Resumed inline on UnconfinedTestDispatcher; must not call showPrompt until postDispatcher runs.
        assertEquals(1, driver.showPromptCount)

        runCurrent()
        assertEquals(2, driver.showPromptCount)

        driver.emit(PromptEvent.Succeeded)
        assertTrue(retry.await())
    }

    @Test
    fun inlineRetryAfterErrorPostsAndSharesSinglePromptForJoinedCallers() = runTest {
        val driver = FakeAndroidIdentityDriver()
        val verifier = createVerifier(driver)

        val first = asyncMain {
            assertFalse(verifier.confirm())
            verifier.confirm()
        }
        val second = asyncMain {
            assertFalse(verifier.confirm())
            verifier.confirm()
        }

        assertEquals(1, driver.showPromptCount)
        driver.emit(PromptEvent.Error)

        assertEquals(1, driver.showPromptCount)

        runCurrent()
        assertEquals(2, driver.showPromptCount)

        driver.emit(PromptEvent.Succeeded)
        assertTrue(first.await())
        assertTrue(second.await())
    }

    @Test
    fun earlierSuccessIsNeverReused() = runTest {
        val driver = FakeAndroidIdentityDriver()
        val verifier = createVerifier(driver)

        val first = asyncMain { verifier.confirm() }
        driver.emit(PromptEvent.Succeeded)
        assertTrue(first.await())

        val second = asyncMain { verifier.confirm() }
        runCurrent()
        assertEquals(2, driver.showPromptCount)
        driver.emit(PromptEvent.Error)
        assertFalse(second.await())
    }

    @Test
    fun missingActivityOrShowPromptExceptionReturnsFalseWithoutStuckSession() = runTest {
        val driver = FakeAndroidIdentityDriver()
        val verifier = createVerifier(driver)

        driver.showPromptReturnsNull = true
        assertFalse(verifier.confirm())

        driver.showPromptReturnsNull = false
        driver.showPromptThrows = IllegalStateException("FragmentManager destroyed")
        assertFalse(verifier.confirm())

        driver.showPromptThrows = null
        val third = asyncMain { verifier.confirm() }
        assertEquals(3, driver.showPromptCount)
        driver.emit(PromptEvent.Succeeded)
        assertTrue(third.await())
    }

    @Test
    fun synchronousCallbackInsideShowPromptCompletesCleanly() = runTest {
        val driver = FakeAndroidIdentityDriver()
        val verifier = createVerifier(driver)

        driver.synchronousEvent = PromptEvent.Succeeded
        assertTrue(verifier.confirm())

        driver.synchronousEvent = PromptEvent.Error
        val second = asyncMain { verifier.confirm() }
        runCurrent()
        assertFalse(second.await())

        val next = asyncMain { verifier.confirm() }
        runCurrent()
        assertEquals(3, driver.showPromptCount)
        driver.emit(PromptEvent.Succeeded)
        assertTrue(next.await())
    }

    @Test
    fun isSetUpOnApi30PlusUsesCanAuthenticateAndReadsFresh() {
        val driver = FakeAndroidIdentityDriver(sdkInt = 30)
        val verifier = AndroidIdentityVerifier(driver, StandardTestDispatcher(), StandardTestDispatcher())

        driver.hasScreenLock = false
        driver.hasBiometrics = false
        assertFalse(verifier.isSetUp())

        driver.hasScreenLock = true
        driver.hasBiometrics = false
        assertTrue(verifier.isSetUp())

        driver.hasScreenLock = true
        driver.hasBiometrics = true
        assertTrue(verifier.isSetUp())

        driver.hasScreenLock = false
        driver.hasBiometrics = false
        assertFalse(verifier.isSetUp())
    }

    @Test
    fun isSetUpOnApi24To29UsesIsDeviceSecureAndReadsFresh() {
        for (sdk in listOf(24, 29)) {
            val driver = FakeAndroidIdentityDriver(sdkInt = sdk)
            driver.forceCanAuthenticateResult = BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE
            val verifier = AndroidIdentityVerifier(driver, StandardTestDispatcher(), StandardTestDispatcher())

            driver.hasScreenLock = false
            driver.hasBiometrics = false
            assertFalse(verifier.isSetUp(), "Expected false for sdk $sdk with no screen lock")

            driver.hasScreenLock = true
            driver.hasBiometrics = false
            assertTrue(verifier.isSetUp(), "Expected true for sdk $sdk with PIN only")

            driver.hasScreenLock = true
            driver.hasBiometrics = true
            assertTrue(verifier.isSetUp(), "Expected true for sdk $sdk with PIN + biometrics")

            driver.hasScreenLock = false
            driver.hasBiometrics = false
            assertFalse(verifier.isSetUp(), "Expected false for sdk $sdk after lock removed")
        }
    }

    @Test
    fun openSettingsDelegatesWithAllowedAuthenticators() {
        val driver = FakeAndroidIdentityDriver()
        val verifier = AndroidIdentityVerifier(driver, StandardTestDispatcher(), StandardTestDispatcher())

        verifier.openSettings()

        assertEquals(
            listOf(AndroidIdentityVerifier.ALLOWED_AUTHENTICATORS),
            driver.openSettingsCalls,
        )
    }
}
