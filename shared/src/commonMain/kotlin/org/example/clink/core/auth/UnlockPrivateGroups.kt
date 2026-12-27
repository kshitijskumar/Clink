package org.example.clink.core.auth

import org.example.clink.data.links.PrivacyLock

enum class UnlockResult { Unlocked, Refused, NeedsScreenLock }

/** Unlocks [lock] after the phone confirms its owner. Asks nothing while it is already unlocked. */
class UnlockPrivateGroups(private val lock: PrivacyLock, private val verifier: IdentityVerifier) {
    /** True if unlocking can't be asked for until the phone has a screen lock. */
    fun needsScreenLock(): Boolean = lock.session.value == null && !verifier.isSetUp()

    /** Has the limits of [IdentityVerifier.confirm] on the scope it is called from. */
    suspend operator fun invoke(): UnlockResult {
        if (lock.session.value != null) return UnlockResult.Unlocked
        if (!verifier.isSetUp()) return UnlockResult.NeedsScreenLock
        if (!verifier.confirm()) return UnlockResult.Refused
        lock.unlock()
        return UnlockResult.Unlocked
    }

    fun openScreenLockSettings() = verifier.openSettings()
}
