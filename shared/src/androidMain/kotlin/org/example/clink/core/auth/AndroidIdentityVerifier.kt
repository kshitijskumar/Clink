package org.example.clink.core.auth

import android.content.Context
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal sealed interface PromptEvent {
    data object Succeeded : PromptEvent
    data object FailedAttempt : PromptEvent
    data object Error : PromptEvent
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
    private val postDispatcher: CoroutineDispatcher = Dispatchers.Main,
) : IdentityVerifier {

    constructor(
        context: Context,
        activityProvider: () -> FragmentActivity?,
    ) : this(BiometricPromptDriver(context.applicationContext ?: context, activityProvider))

    private class InFlightSession {
        val deferred = CompletableDeferred<Boolean>()
        val settled = CompletableDeferred<Unit>()
        var waiters: Int = 0
        var handle: PromptCancelHandle? = null
    }

    // Accessed only on mainDispatcher (Android main thread in production, matching BiometricPrompt's main executor).
    private var inFlight: InFlightSession? = null
    private var pendingCancel: InFlightSession? = null
    private var needsPostBeforeNextPrompt: Boolean = false

    override fun isSetUp(): Boolean = if (driver.sdkInt >= Build.VERSION_CODES.R) {
        driver.canAuthenticate(ALLOWED_AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS
    } else {
        driver.isDeviceSecure()
    }

    // Host destruction is observed on the activity that started the prompt and does not follow
    // an activity recreated on a configuration change.
    override suspend fun confirm(): Boolean = withContext(mainDispatcher) {
        val session = acquireSession() ?: return@withContext false
        session.waiters++
        try {
            session.deferred.await()
        } finally {
            session.waiters--
            if (session.waiters == 0 && !session.deferred.isCompleted) {
                if (inFlight === session) inFlight = null
                session.deferred.complete(false)
                pendingCancel = session
                val handle = session.handle
                session.handle = null
                handle?.cancel()
            }
        }
    }

    override fun openSettings() = driver.openSecuritySettings(ALLOWED_AUTHENTICATORS)

    private suspend fun acquireSession(): InFlightSession? {
        while (true) {
            inFlight?.let { return it }
            val cancelling = pendingCancel
            if (cancelling != null) {
                withTimeoutOrNull(DEFAULT_CANCEL_SETTLE_TIMEOUT_MS) {
                    cancelling.settled.await()
                }
                if (pendingCancel === cancelling) pendingCancel = null
                needsPostBeforeNextPrompt = true
                continue
            }
            if (needsPostBeforeNextPrompt) {
                // Let BiometricFragment's posted removal finish on the main looper before starting a new prompt.
                withContext(postDispatcher) {}
                needsPostBeforeNextPrompt = false
                continue
            }
            return startSession()
        }
    }

    private fun startSession(): InFlightSession? {
        val session = InFlightSession()
        inFlight = session
        val handle = try {
            driver.showPrompt(PROMPT_TITLE, PROMPT_SUBTITLE, ALLOWED_AUTHENTICATORS) { event ->
                handleEvent(session, event)
            }
        } catch (_: Exception) {
            null
        }
        if (handle == null) {
            finish(session, false, hadPrompt = false)
            return null
        }
        if (!session.deferred.isCompleted) {
            session.handle = handle
        }
        return session
    }

    private fun handleEvent(session: InFlightSession, event: PromptEvent) {
        when (event) {
            PromptEvent.Succeeded -> finish(session, true, hadPrompt = true)
            PromptEvent.FailedAttempt -> Unit
            PromptEvent.Error -> finish(session, false, hadPrompt = true)
        }
    }

    private fun finish(session: InFlightSession, result: Boolean, hadPrompt: Boolean) {
        if (inFlight === session) inFlight = null
        if (pendingCancel === session) pendingCancel = null
        session.handle = null
        if (hadPrompt) needsPostBeforeNextPrompt = true
        session.settled.complete(Unit)
        session.deferred.complete(result)
    }

    internal companion object {
        const val PROMPT_TITLE = "Confirm it's you"
        const val PROMPT_SUBTITLE = "Use your fingerprint, face or screen lock"
        const val DEFAULT_CANCEL_SETTLE_TIMEOUT_MS = 500L
        const val ALLOWED_AUTHENTICATORS =
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
    }
}
