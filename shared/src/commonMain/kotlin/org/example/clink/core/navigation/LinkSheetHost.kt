package org.example.clink.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import org.example.clink.core.di.AppContainer
import org.example.clink.core.mvi.rememberSheetViewModel
import org.example.clink.core.ui.SetUpLockSheet
import org.example.clink.feature.move.GroupPickerIntent
import org.example.clink.feature.move.GroupPickerSheet
import org.example.clink.feature.move.GroupPickerViewModel
import org.example.clink.feature.options.LinkOptionsSheet
import org.example.clink.feature.options.LinkOptionsViewModel

sealed interface LinkSheet {
    data class Options(val url: String) : LinkSheet
    data class Picker(val url: String) : LinkSheet
}

@Composable
internal fun LinkSheetHost(
    sheet: LinkSheet?,
    onSheetChange: (LinkSheet?) -> Unit,
    container: AppContainer,
    showMessage: (String) -> Unit,
    onEditNote: (url: String) -> Unit,
) {
    when (sheet) {
        null -> Unit
        is LinkSheet.Options -> LinkOptionsSheet(
            viewModel = rememberSheetViewModel(sheet) {
                LinkOptionsViewModel(sheet.url, container.savedLinkStore, container.observeVisibleLibrary, container.linkActions)
            },
            onClose = { onSheetChange(null) },
            onMove = { onSheetChange(LinkSheet.Picker(sheet.url)) },
            onEditNote = {
                onSheetChange(null)
                onEditNote(sheet.url)
            },
            showMessage = showMessage,
        )
        is LinkSheet.Picker -> {
            var setUpLock by remember(sheet) { mutableStateOf(false) }
            val picker = rememberSheetViewModel(sheet) {
                GroupPickerViewModel(sheet.url, container.savedLinkStore, container.observeVisibleLibrary, container.unlockPrivateGroups)
            }
            GroupPickerSheet(
                viewModel = picker,
                onClose = { onSheetChange(null) },
                onSetUpLock = { setUpLock = true },
                showMessage = showMessage,
            )
            if (setUpLock) {
                SetUpLockSheet { openSettings ->
                    setUpLock = false
                    if (openSettings) picker.onIntent(GroupPickerIntent.ScreenLockSettingsTapped)
                }
            }
        }
    }
}
