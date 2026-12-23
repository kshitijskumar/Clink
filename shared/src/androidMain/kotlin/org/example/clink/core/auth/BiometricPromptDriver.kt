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

        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onEvent(PromptEvent.Succeeded)
            }

            override fun onAuthenticationFailed() {
                onEvent(PromptEvent.FailedAttempt)
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                onEvent(PromptEvent.Error(errorCode))
            }
        }

        val prompt = BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), callback)
        prompt.authenticate(promptInfo)
        return PromptCancelHandle { prompt.cancelAuthentication() }
    }

    override fun openSecuritySettings(authenticators: Int) {
        val candidates = if (sdkInt >= Build.VERSION_CODES.R) {
            listOf(
                Intent(Settings.ACTION_BIOMETRIC_ENROLL)
                    .putExtra(Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED, authenticators),
                Intent(DevicePolicyManager.ACTION_SET_NEW_PASSWORD),
                Intent(Settings.ACTION_SECURITY_SETTINGS),
                Intent(Settings.ACTION_SETTINGS),
            )
        } else {
            listOf(
                Intent(DevicePolicyManager.ACTION_SET_NEW_PASSWORD),
                Intent(Settings.ACTION_SECURITY_SETTINGS),
                Intent(Settings.ACTION_SETTINGS),
            )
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
