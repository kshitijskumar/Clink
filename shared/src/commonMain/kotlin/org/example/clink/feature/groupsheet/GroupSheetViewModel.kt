package org.example.clink.feature.groupsheet

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.example.clink.core.auth.UnlockPrivateGroups
import org.example.clink.core.auth.UnlockResult
import org.example.clink.core.mvi.MviViewModel
import org.example.clink.core.ui.groupMark
import org.example.clink.core.ui.privateMessage
import org.example.clink.data.links.GroupColour
import org.example.clink.data.links.GroupStore
import org.example.clink.data.links.LinkGroup
import org.example.clink.data.links.ObserveVisibleLibrary
import org.example.clink.data.links.byId
import kotlin.random.Random

private const val MAX_NAME_LENGTH = 40

class GroupSheetViewModel(
    private val mode: GroupSheetMode,
    observeVisibleLibrary: ObserveVisibleLibrary,
    private val store: GroupStore,
    random: Random,
    private val unlock: UnlockPrivateGroups,
) : MviViewModel<GroupSheetState, GroupSheetIntent, GroupSheetEffect>(
    GroupSheetState(
        title = when (mode) {
            GroupSheetMode.Create -> "New group"
            is GroupSheetMode.Edit -> "Edit group"
        },
        cta = when (mode) {
            GroupSheetMode.Create -> "Create group"
            is GroupSheetMode.Edit -> "Save"
        },
        draft = GroupDraft("", GroupColour.entries.random(random)),
        showPrivateSwitch = mode == GroupSheetMode.Create,
    ),
) {
    private val editingId: String? = when (mode) {
        GroupSheetMode.Create -> null
        is GroupSheetMode.Edit -> mode.groupId
    }
    private var groups: List<LinkGroup> = emptyList()
    private var original: GroupDraft? = null
    private var draft: GroupDraft = state.value.draft
    private var loaded = false
    private var submitting = false
    private var dismissRequested = false
    private var closing = false

    init {
        viewModelScope.launch {
            observeVisibleLibrary().collect { library ->
                val list = library.groups
                groups = list
                if (!loaded) {
                    if (editingId != null) {
                        val group = list.byId(editingId) ?: return@collect
                        original = GroupDraft.of(group)
                        draft = GroupDraft.of(group)
                    }
                    loaded = true
                }
                recompute()
            }
        }
    }

    override suspend fun handleIntent(intent: GroupSheetIntent) {
        when (intent) {
            is GroupSheetIntent.NameChanged -> {
                draft = draft.copy(name = capped(intent.text))
                recompute()
            }
            is GroupSheetIntent.ColourPicked -> {
                draft = draft.copy(colour = intent.colour)
                recompute()
            }
            is GroupSheetIntent.PrivateSwitched -> switchPrivate(intent.on)
            GroupSheetIntent.ScreenLockSettingsTapped -> unlock.openScreenLockSettings()
            GroupSheetIntent.Submit -> submit()
            GroupSheetIntent.Dismiss -> when {
                closing -> Unit
                submitting -> dismissRequested = true
                else -> close()
            }
        }
    }

    // No check yet: the phone is asked when the group is created.
    private suspend fun switchPrivate(on: Boolean) {
        if (closing || submitting || mode != GroupSheetMode.Create) return
        if (on && unlock.needsScreenLock()) {
            sendEffect(GroupSheetEffect.OpenSetUpLock)
            return
        }
        draft = draft.copy(isPrivate = on)
        recompute()
    }

    private suspend fun submit() {
        if (closing || !state.value.canSubmit) return
        submitting = true
        recompute()
        val out = draft.normalised()
        try {
            when (mode) {
                GroupSheetMode.Create -> create(out)
                is GroupSheetMode.Edit -> {
                    store.update(mode.groupId, out.name, out.colour)
                    close()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            submitFailed()
        }
    }

    private suspend fun create(group: GroupDraft) {
        if (group.isPrivate) {
            when (unlock()) {
                UnlockResult.Unlocked -> Unit
                UnlockResult.Refused -> {
                    submitFailed()
                    return
                }
                UnlockResult.NeedsScreenLock -> {
                    sendEffect(GroupSheetEffect.OpenSetUpLock)
                    submitFailed()
                    return
                }
            }
        }
        val id = store.create(group.name, group.colour, group.isPrivate)
        if (group.isPrivate) sendEffect(GroupSheetEffect.ShowLongMessage(privateMessage(group.name)))
        sendEffect(GroupSheetEffect.OpenGroup(id))
    }

    /** Lets the sheet be used again, or closes it if that was asked for meanwhile. */
    private suspend fun submitFailed() {
        submitting = false
        if (dismissRequested) close() else recompute()
    }

    private suspend fun close() {
        closing = true
        sendEffect(GroupSheetEffect.Close)
    }

    private fun capped(text: String): String {
        val cut = text.take(MAX_NAME_LENGTH)
        return if (cut.length == MAX_NAME_LENGTH && cut.last().isHighSurrogate()) cut.dropLast(1) else cut
    }

    private fun recompute() {
        val current = draft
        val isLoaded = loaded
        val isSubmitting = submitting
        val clash = current.clashIn(groups, original, editingId)
        val changed = when (mode) {
            GroupSheetMode.Create -> true
            is GroupSheetMode.Edit -> current.normalised() != original
        }
        setState {
            copy(
                loaded = isLoaded,
                draft = current,
                cta = when (mode) {
                    GroupSheetMode.Create -> if (current.isPrivate) "Create private group" else "Create group"
                    is GroupSheetMode.Edit -> cta
                },
                mark = groupMark(current.name),
                error = clash?.takeUnless { isSubmitting }?.let { "You already have a group called ${it.name}" },
                canSubmit = isLoaded && !isSubmitting && !current.isBlank && clash == null && changed,
            )
        }
    }
}
