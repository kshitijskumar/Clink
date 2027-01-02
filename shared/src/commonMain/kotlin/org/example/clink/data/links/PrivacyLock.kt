package org.example.clink.data.links

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** Whether private groups are locked, app-wide. Starts locked in every process; never stored. Safe from any thread. */
class PrivacyLock {
    /** One stretch of being unlocked. Every unlock after a lock starts a new one. */
    class Session internal constructor()

    private val _session = MutableStateFlow<Session?>(null)

    /** null while locked. */
    val session: StateFlow<Session?> = _session.asStateFlow()
    val locked: Flow<Boolean> = session.map { it == null }.distinctUntilChanged()

    fun lock() {
        _session.value = null
    }

    fun unlock() {
        _session.update { it ?: Session() }
    }
}
