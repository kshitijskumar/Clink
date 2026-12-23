package org.example.clink.data.links

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.getAndUpdate

/**
 * The last group deleted whose Undo has not been offered yet. A private one lasts only as long as the unlocked
 * session it was offered in. Safe from any thread.
 */
class DeletedGroupHolder(private val lock: PrivacyLock) {
    private class Offer(val deleted: DeletedGroup, val session: PrivacyLock.Session?)

    private val offered = MutableStateFlow<Offer?>(null)
    val pending: Flow<DeletedGroup?> = combine(offered, lock.session) { offer, session -> offer?.validIn(session) }

    /** Replaces any older entry. */
    fun offer(deleted: DeletedGroup) {
        offered.value = Offer(deleted, lock.session.value)
    }

    /** Returns the entry and clears it, atomically; null if none. */
    fun take(): DeletedGroup? = offered.getAndUpdate { null }?.validIn(lock.session.value)

    private fun Offer.validIn(current: PrivacyLock.Session?): DeletedGroup? =
        deleted.takeIf { !it.group.isPrivate || (session != null && session === current) }
}
