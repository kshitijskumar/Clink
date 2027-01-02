package org.example.clink.data.links

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.getAndUpdate

/** A change to a group that Home offers to undo. */
sealed interface GroupUndo {
    /** The group as it was before the change. */
    val group: LinkGroup

    data class Delete(val deleted: DeletedGroup) : GroupUndo {
        override val group: LinkGroup get() = deleted.group
    }

    data class MakePublic(override val group: LinkGroup) : GroupUndo
}

/**
 * The last change whose Undo has not been offered yet. One to a private group lasts only as long as the unlocked
 * session it was offered in. Safe from any thread.
 */
class GroupUndoHolder(private val lock: PrivacyLock) {
    private class Offer(val undo: GroupUndo, val session: PrivacyLock.Session?)

    private val offered = MutableStateFlow<Offer?>(null)
    val pending: Flow<GroupUndo?> = combine(offered, lock.session) { offer, session -> offer?.validIn(session) }

    /** Replaces any older entry. */
    fun offer(undo: GroupUndo) {
        offered.value = Offer(undo, lock.session.value)
    }

    /** Returns the entry and clears it, atomically; null if none. */
    fun take(): GroupUndo? = offered.getAndUpdate { null }?.validIn(lock.session.value)

    private fun Offer.validIn(current: PrivacyLock.Session?): GroupUndo? =
        undo.takeIf { !it.group.isPrivate || (session != null && session === current) }
}
