package org.example.clink.core

import kotlinx.coroutines.CompletableDeferred
import org.example.clink.core.auth.IdentityVerifier

internal class FakeIdentityVerifier(var setUp: Boolean = true, var answer: Boolean = true) : IdentityVerifier {
    var confirmCalls = 0
    var settingsCalls = 0

    /** When set, [confirm] waits for it and returns its value. */
    var pending: CompletableDeferred<Boolean>? = null

    override fun isSetUp(): Boolean = setUp

    override suspend fun confirm(): Boolean {
        confirmCalls++
        return pending?.await() ?: answer
    }

    override fun openSettings() {
        settingsCalls++
    }
}
