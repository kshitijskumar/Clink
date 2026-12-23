package org.example.clink.core.navigation

import androidx.compose.runtime.Composable
import org.example.clink.core.di.AppContainer
import org.example.clink.core.mvi.rememberSheetViewModel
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
        is LinkSheet.Picker -> GroupPickerSheet(
            viewModel = rememberSheetViewModel(sheet) {
                GroupPickerViewModel(sheet.url, container.savedLinkStore, container.observeVisibleLibrary)
            },
            onClose = { onSheetChange(null) },
            showMessage = showMessage,
        )
    }
}
