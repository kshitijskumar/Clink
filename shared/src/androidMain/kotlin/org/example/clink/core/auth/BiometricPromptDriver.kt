package org.example.clink.core.auth

import android.app.KeyguardManager
import android.app.admin.DevicePolicyManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

internal class HostDestroyGuard(
    removeObserver: () -> Unit,
    onHostDestroyed: () -> Unit,
) {
    private var removeObserver: (() -> Unit)? = removeObserver
    private var onHostDestroyed: (() -> Unit)? = onHostDestroyed
    private var detached = false

    fun detach() {
        if (!detached) {
            detached = true
            val remove = removeObserver
            removeObserver = null
            onHostDestroyed = null
            remove?.invoke()
        }
    }

    fun onDestroy(isChangingConfigurations: Boolean) {
        if (detached) return
        val notify = onHostDestroyed
        detach()
        if (!isChangingConfigurations) {
            notify?.invoke()
        }
    }
}

internal class BiometricPromptDriver(
    private val context: Context,
    private val activityProvider: () -> FragmentActivity?,
) : AndroidIdentityDriver {

    override val sdkInt: Int
        get() = Build.VERSION.SDK_INT

    override fun canAuthenticate(authenticators: Int): Int =
        BiometricManager.from(context).canAuthenticate(authenticators)

    override fun isDeviceSecure(): Boolean =
        context.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true

    override fun showPrompt(
        title: String,
        subtitle: String,
        authenticators: Int,
        onEvent: (PromptEvent) -> Unit,
    ): PromptCancelHandle? {
        val activity = activityProvider() ?: return null
        if (activity.isFinishing || activity.isDestroyed) return null

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(authenticators)
            .build()

        val lifecycle = activity.lifecycle
        lateinit var destroyObserver: LifecycleEventObserver
        val guard = HostDestroyGuard(
            removeObserver = { lifecycle.removeObserver(destroyObserver) },
            onHostDestroyed = { onEvent(PromptEvent.Error) },
        )
        destroyObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_DESTROY) {
                guard.onDestroy(activity.isChangingConfigurations)
            }
        }

        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                guard.detach()
                onEvent(PromptEvent.Succeeded)
            }

            override fun onAuthenticationFailed() {
                onEvent(PromptEvent.FailedAttempt)
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                guard.detach()
                onEvent(PromptEvent.Error)
            }
        }

        lifecycle.addObserver(destroyObserver)
        val prompt = BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), callback)
        try {
            prompt.authenticate(promptInfo)
        } catch (e: Exception) {
            guard.detach()
            throw e
        }
        return PromptCancelHandle { prompt.cancelAuthentication() }
    }

    override fun openSecuritySettings(authenticators: Int) {
        val candidates = buildList {
            if (sdkInt >= Build.VERSION_CODES.R) {
                add(
                    Intent(Settings.ACTION_BIOMETRIC_ENROLL)
                        .putExtra(Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED, authenticators),
                )
            }
            add(Intent(DevicePolicyManager.ACTION_SET_NEW_PASSWORD))
            add(Intent(Settings.ACTION_SECURITY_SETTINGS))
            add(Intent(Settings.ACTION_SETTINGS))
        }

        for (intent in candidates) {
            try {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (_: ActivityNotFoundException) {
            } catch (_: SecurityException) {
            }
        }
    }
}
