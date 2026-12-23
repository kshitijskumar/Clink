package org.example.clink.core.auth

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.StandardTestDispatcher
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
            activeCallback = onEvent
            synchronousEvent?.let { event ->
                synchronousEvent = null
                onEvent(event)
            }
            return PromptCancelHandle {
                cancelCount++
                activeCallback = null
            }
        }

        override fun openSecuritySettings(authenticators: Int) {
            openSettingsCalls.add(authenticators)
        }

        fun emit(event: PromptEvent) {
            activeCallback?.invoke(event)
        }
    }

    @Test
    fun confirmReturnsTrueOnSuccessAndPassesExactPromptDetails() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val driver = FakeAndroidIdentityDriver()
        val verifier = AndroidIdentityVerifier(driver, dispatcher)

        val result = async { verifier.confirm() }
        runCurrent()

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
        runCurrent()

        assertTrue(result.await())
    }

    @Test
    fun confirmReturnsFalseOnEveryErrorCode() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val errorCodes = listOf(
            BiometricPrompt.ERROR_USER_CANCELED,
            BiometricPrompt.ERROR_NEGATIVE_BUTTON,
            BiometricPrompt.ERROR_CANCELED,
            BiometricPrompt.ERROR_TIMEOUT,
            BiometricPrompt.ERROR_LOCKOUT,
            BiometricPrompt.ERROR_LOCKOUT_PERMANENT,
            BiometricPrompt.ERROR_HW_UNAVAILABLE,
            BiometricPrompt.ERROR_UNABLE_TO_PROCESS,
            999,
        )

        for (code in errorCodes) {
            val driver = FakeAndroidIdentityDriver()
            val verifier = AndroidIdentityVerifier(driver, dispatcher)

            val result = async { verifier.confirm() }
            runCurrent()
            driver.emit(PromptEvent.Error(code))
            runCurrent()

            assertFalse(result.await(), "Expected false for error code $code")
        }
    }

    @Test
    fun failedAttemptDoesNotFinishPromptAndSubsequentSuccessReturnsTrue() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val driver = FakeAndroidIdentityDriver()
        val verifier = AndroidIdentityVerifier(driver, dispatcher)

        val result = async { verifier.confirm() }
        runCurrent()

        driver.emit(PromptEvent.FailedAttempt)
        runCurrent()
        assertFalse(result.isCompleted)

        driver.emit(PromptEvent.Succeeded)
        runCurrent()
        assertTrue(result.await())
    }

    @Test
    fun failedAttemptFollowedByErrorReturnsFalse() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val driver = FakeAndroidIdentityDriver()
        val verifier = AndroidIdentityVerifier(driver, dispatcher)

        val result = async { verifier.confirm() }
        runCurrent()

        driver.emit(PromptEvent.FailedAttempt)
        runCurrent()
        assertFalse(result.isCompleted)

        driver.emit(PromptEvent.Error(BiometricPrompt.ERROR_LOCKOUT))
        runCurrent()
        assertFalse(result.await())
    }

    @Test
    fun concurrentConfirmSharesSinglePromptAndDeliversSuccessToBoth() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val driver = FakeAndroidIdentityDriver()
        val verifier = AndroidIdentityVerifier(driver, dispatcher)

        val first = async { verifier.confirm() }
        val second = async { verifier.confirm() }
        runCurrent()

        assertEquals(1, driver.showPromptCount)

        driver.emit(PromptEvent.Succeeded)
        runCurrent()

        assertTrue(first.await())
        assertTrue(second.await())
    }

    @Test
    fun concurrentConfirmSharesSinglePromptAndDeliversErrorToBoth() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val driver = FakeAndroidIdentityDriver()
        val verifier = AndroidIdentityVerifier(driver, dispatcher)

        val first = async { verifier.confirm() }
        val second = async { verifier.confirm() }
        runCurrent()

        assertEquals(1, driver.showPromptCount)

        driver.emit(PromptEvent.Error(BiometricPrompt.ERROR_USER_CANCELED))
        runCurrent()

        assertFalse(first.await())
        assertFalse(second.await())
    }

    @Test
    fun cancellingOneConcurrentCallerKeepsPromptOpenForRemainingCaller() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val driver = FakeAndroidIdentityDriver()
        val verifier = AndroidIdentityVerifier(driver, dispatcher)

        val first = async { verifier.confirm() }
        val second = async { verifier.confirm() }
        runCurrent()

        first.cancel()
        runCurrent()

        assertEquals(0, driver.cancelCount)
        assertFalse(second.isCompleted)

        driver.emit(PromptEvent.Succeeded)
        runCurrent()

        assertTrue(second.await())
    }

    @Test
    fun cancellingSoleCallerCancelsPromptAndAllowsFreshConfirm() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val driver = FakeAndroidIdentityDriver()
        val verifier = AndroidIdentityVerifier(driver, dispatcher)

        val first = async { verifier.confirm() }
        runCurrent()
        assertEquals(1, driver.showPromptCount)

        first.cancel()
        runCurrent()
        assertEquals(1, driver.cancelCount)

        val second = async { verifier.confirm() }
        runCurrent()
        assertEquals(2, driver.showPromptCount)

        driver.emit(PromptEvent.Succeeded)
        runCurrent()
        assertTrue(second.await())
    }

    @Test
    fun earlierSuccessIsNeverReused() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val driver = FakeAndroidIdentityDriver()
        val verifier = AndroidIdentityVerifier(driver, dispatcher)

        val first = async { verifier.confirm() }
        runCurrent()
        driver.emit(PromptEvent.Succeeded)
        runCurrent()
        assertTrue(first.await())

        val second = async { verifier.confirm() }
        runCurrent()
        assertEquals(2, driver.showPromptCount)
        driver.emit(PromptEvent.Error(BiometricPrompt.ERROR_USER_CANCELED))
        runCurrent()
        assertFalse(second.await())
    }

    @Test
    fun missingActivityOrShowPromptExceptionReturnsFalseWithoutStuckSession() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val driver = FakeAndroidIdentityDriver()
        val verifier = AndroidIdentityVerifier(driver, dispatcher)

        driver.showPromptReturnsNull = true
        assertFalse(verifier.confirm())

        driver.showPromptReturnsNull = false
        driver.showPromptThrows = IllegalStateException("FragmentManager destroyed")
        assertFalse(verifier.confirm())

        driver.showPromptThrows = null
        val third = async { verifier.confirm() }
        runCurrent()
        assertEquals(3, driver.showPromptCount)
        driver.emit(PromptEvent.Succeeded)
        runCurrent()
        assertTrue(third.await())
    }

    @Test
    fun synchronousCallbackInsideShowPromptCompletesCleanly() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val driver = FakeAndroidIdentityDriver()
        val verifier = AndroidIdentityVerifier(driver, dispatcher)

        driver.synchronousEvent = PromptEvent.Succeeded
        assertTrue(verifier.confirm())

        driver.synchronousEvent = PromptEvent.Error(BiometricPrompt.ERROR_CANCELED)
        assertFalse(verifier.confirm())

        val next = async { verifier.confirm() }
        runCurrent()
        assertEquals(3, driver.showPromptCount)
        driver.emit(PromptEvent.Succeeded)
        runCurrent()
        assertTrue(next.await())
    }

    @Test
    fun isSetUpOnApi30PlusUsesCanAuthenticateAndReadsFresh() {
        val driver = FakeAndroidIdentityDriver(sdkInt = 30)
        val verifier = AndroidIdentityVerifier(driver, StandardTestDispatcher())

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
            val verifier = AndroidIdentityVerifier(driver, StandardTestDispatcher())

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
        val verifier = AndroidIdentityVerifier(driver, StandardTestDispatcher())

        verifier.openSettings()

        assertEquals(
            listOf(AndroidIdentityVerifier.ALLOWED_AUTHENTICATORS),
            driver.openSettingsCalls,
        )
    }
}
