package org.example.clink.core.auth

import android.content.Context
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal sealed interface PromptEvent {
    data object Succeeded : PromptEvent
    data object FailedAttempt : PromptEvent
    data class Error(val code: Int) : PromptEvent
}

internal fun interface PromptCancelHandle {
    fun cancel()
}

internal interface AndroidIdentityDriver {
    val sdkInt: Int
    fun canAuthenticate(authenticators: Int): Int
    fun isDeviceSecure(): Boolean
    /** Returns null if the prompt could not be shown (e.g. no foreground activity). */
    fun showPrompt(
        title: String,
        subtitle: String,
        authenticators: Int,
        onEvent: (PromptEvent) -> Unit,
    ): PromptCancelHandle?
    fun openSecuritySettings(authenticators: Int)
}

class AndroidIdentityVerifier internal constructor(
    private val driver: AndroidIdentityDriver,
    private val mainDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : IdentityVerifier {

    constructor(
        context: Context,
        activityProvider: () -> FragmentActivity?,
    ) : this(BiometricPromptDriver(context.applicationContext ?: context, activityProvider))

    private class InFlightSession {
        val deferred = CompletableDeferred<Boolean>()
        var waiters: Int = 0
        var handle: PromptCancelHandle? = null
    }

    // Accessed only on mainDispatcher (Android main thread in production, matching BiometricPrompt's main executor).
    private var inFlight: InFlightSession? = null

    override fun isSetUp(): Boolean = if (driver.sdkInt >= Build.VERSION_CODES.R) {
        driver.canAuthenticate(ALLOWED_AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS
    } else {
        driver.isDeviceSecure()
    }

    override suspend fun confirm(): Boolean = withContext(mainDispatcher) {
        val session = inFlight ?: startSession() ?: return@withContext false
        session.waiters++
        try {
            session.deferred.await()
        } finally {
            session.waiters--
            if (session.waiters == 0 && !session.deferred.isCompleted) {
                if (inFlight === session) inFlight = null
                session.deferred.complete(false)
                session.handle?.cancel()
            }
        }
    }

    override fun openSettings() = driver.openSecuritySettings(ALLOWED_AUTHENTICATORS)

    private fun startSession(): InFlightSession? {
        val session = InFlightSession()
        inFlight = session
        val handle = try {
            driver.showPrompt(PROMPT_TITLE, PROMPT_SUBTITLE, ALLOWED_AUTHENTICATORS) { event ->
                handleEvent(session, event)
            }
        } catch (_: Exception) {
            finish(session, false)
            return null
        }
        if (handle == null) {
            finish(session, false)
            return null
        }
        session.handle = handle
        return session
    }

    private fun handleEvent(session: InFlightSession, event: PromptEvent) {
        when (event) {
            PromptEvent.Succeeded -> finish(session, true)
            PromptEvent.FailedAttempt -> Unit
            is PromptEvent.Error -> finish(session, false)
        }
    }

    private fun finish(session: InFlightSession, result: Boolean) {
        if (inFlight === session) inFlight = null
        session.deferred.complete(result)
    }

    internal companion object {
        const val PROMPT_TITLE = "Confirm it's you"
        const val PROMPT_SUBTITLE = "Use your fingerprint, face or screen lock"
        const val ALLOWED_AUTHENTICATORS =
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
    }
}
