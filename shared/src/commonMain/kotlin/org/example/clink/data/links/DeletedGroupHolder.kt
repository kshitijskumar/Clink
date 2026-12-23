package org.example.clink.data.links

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update

/** The last group deleted whose Undo has not been offered yet. */
class DeletedGroupHolder(private val lock: PrivacyLock) {
    private val _pending = MutableStateFlow<DeletedGroup?>(null)
    val pending: StateFlow<DeletedGroup?> = _pending.asStateFlow()

    init {
        lock.onLock { _pending.update { it?.takeUnless { deleted -> deleted.group.isPrivate } } }
    }

    /** Replaces any older entry. A private group is ignored while locked. */
    fun offer(deleted: DeletedGroup) {
        if (deleted.group.isPrivate && lock.locked.value) return
        _pending.value = deleted
    }

    /** Returns the entry and clears it, atomically; null if none. */
    fun take(): DeletedGroup? = _pending.getAndUpdate { null }
}
