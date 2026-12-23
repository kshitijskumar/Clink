package org.example.clink.core.auth

interface IdentityVerifier {
    /** True if the phone has any screen lock set up. Read fresh each call; shows no UI. */
    fun isSetUp(): Boolean

    /** Asks the phone to confirm its owner. True only on OS-reported success. */
    suspend fun confirm(): Boolean

    /** Opens the phone's screen-lock / biometric setup settings. */
    fun openSettings()
}
