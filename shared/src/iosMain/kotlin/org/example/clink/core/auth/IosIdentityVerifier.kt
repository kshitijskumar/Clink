package org.example.clink.core.auth

class IosIdentityVerifier : IdentityVerifier {
    override fun isSetUp(): Boolean = false
    override suspend fun confirm(): Boolean = false
    override fun openSettings() = Unit
}
