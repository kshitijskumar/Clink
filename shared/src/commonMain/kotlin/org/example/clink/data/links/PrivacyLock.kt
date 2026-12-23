package org.example.clink.data.links

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Whether private groups are locked, app-wide. Starts locked in every process; never stored. */
class PrivacyLock {
    private val _locked = MutableStateFlow(true)
    val locked: StateFlow<Boolean> = _locked.asStateFlow()
    private val lockActions = mutableListOf<() -> Unit>()

    /** Sets locked, then runs the [onLock] actions before returning. */
    fun lock() {
        _locked.value = true
        lockActions.forEach { it() }
    }

    fun unlock() {
        _locked.value = false
    }

    /** For app-lifetime objects only; there is no way to unregister. */
    fun onLock(action: () -> Unit) {
        lockActions += action
    }
}
