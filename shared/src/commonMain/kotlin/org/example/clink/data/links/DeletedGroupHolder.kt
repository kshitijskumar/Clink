package org.example.clink.data.links

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate

/** The last group deleted whose Undo has not been offered yet. */
class DeletedGroupHolder {
    private val _pending = MutableStateFlow<DeletedGroup?>(null)
    val pending: StateFlow<DeletedGroup?> = _pending.asStateFlow()

    /** Replaces any older entry. */
    fun offer(deleted: DeletedGroup) {
        _pending.value = deleted
    }

    /** Returns the entry and clears it, atomically; null if none. */
    fun take(): DeletedGroup? = _pending.getAndUpdate { null }
}
