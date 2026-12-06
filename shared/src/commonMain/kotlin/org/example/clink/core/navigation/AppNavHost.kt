package org.example.clink.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import kotlinx.datetime.TimeZone
import org.example.clink.core.di.AppContainer
import org.example.clink.core.mvi.rememberSheetViewModel
import org.example.clink.feature.deletegroup.DeleteGroupSheet
import org.example.clink.feature.deletegroup.DeleteGroupViewModel
import org.example.clink.feature.group.GroupDetailIntent
import org.example.clink.feature.group.GroupDetailRoute
import org.example.clink.feature.group.GroupOptionsSheet
import org.example.clink.feature.group.GroupDetailScreen
import org.example.clink.feature.group.GroupDetailViewModel
import org.example.clink.feature.groupsheet.GroupSheet
import org.example.clink.feature.groupsheet.GroupSheetMode
import org.example.clink.feature.groupsheet.GroupSheetViewModel
import org.example.clink.feature.home.HomeRoute
import org.example.clink.feature.home.HomeScreen
import org.example.clink.feature.home.HomeViewModel
import org.example.clink.feature.inbox.InboxRoute
import org.example.clink.feature.inbox.InboxScreen
import org.example.clink.feature.inbox.InboxViewModel
import org.example.clink.feature.link.LinkDetailRoute
import org.example.clink.feature.link.LinkDetailScreen
import org.example.clink.feature.link.LinkDetailViewModel

@Composable
fun AppNavHost(container: AppContainer, showMessage: (String) -> Unit) {
    val nav = rememberNavController()
    NavHost(nav, startDestination = HomeRoute) {
        composable<HomeRoute> { entry ->
            var newGroup by remember { mutableStateOf(false) }
            HomeScreen(
                viewModel { HomeViewModel(container.savedLinkStore, container.groupStore, container.deletedGroups, container.observeGroups, container.clock, container.linkActions) },
                onOpenGroup = { if (entry.isResumed()) nav.navigate(GroupDetailRoute(it)) },
                onOpenInbox = { if (entry.isResumed()) nav.navigate(InboxRoute) },
                onNewGroup = { newGroup = true },
                showMessage = showMessage,
            )
            if (newGroup) {
                GroupSheet(
                    rememberSheetViewModel(GroupSheetMode.Create) {
                        GroupSheetViewModel(GroupSheetMode.Create, container.observeGroups, container.groupStore, container.random)
                    },
                    onClose = { newGroup = false },
                    onOpenGroup = {
                        newGroup = false
                        if (entry.isResumed()) nav.navigate(GroupDetailRoute(it))
                    },
                )
            }
        }
        composable<GroupDetailRoute> { entry ->
            val id = entry.toRoute<GroupDetailRoute>().groupId
            var sheet by remember { mutableStateOf<LinkSheet?>(null) }
            var groupOptions by remember { mutableStateOf(false) }
            var editGroup by remember { mutableStateOf<String?>(null) }
            var deleteGroup by remember { mutableStateOf(false) }
            var deleted by rememberSaveable { mutableStateOf(false) }
            val detail = viewModel { GroupDetailViewModel(id, container.savedLinkStore, container.observeGroups, container.clock, container.linkActions) }
            GroupDetailScreen(
                detail,
                onBack = { if (entry.isResumed()) nav.popBackStack() },
                onOpenLinkOptions = { sheet = LinkSheet.Options(it) },
                onOpenGroupOptions = { groupOptions = true },
                onEditGroup = { groupOptions = false; editGroup = it },
                onDeleteGroup = { groupOptions = false; deleteGroup = true },
                showMessage = showMessage,
            )
            LinkSheetHost(
                sheet, { sheet = it }, container, showMessage,
                onEditNote = { if (entry.isResumed()) nav.navigate(LinkDetailRoute(it, focusNote = true)) },
            )
            val header = detail.state.collectAsStateWithLifecycle().value.header
            if (groupOptions && header != null) {
                GroupOptionsSheet(
                    header,
                    onRename = { detail.onIntent(GroupDetailIntent.RenameTapped) },
                    onDelete = { detail.onIntent(GroupDetailIntent.DeleteTapped) },
                    onDismiss = { groupOptions = false },
                )
            }
            editGroup?.let { groupId ->
                val mode = GroupSheetMode.Edit(groupId)
                GroupSheet(
                    rememberSheetViewModel(mode) {
                        GroupSheetViewModel(mode, container.observeGroups, container.groupStore, container.random)
                    },
                    onClose = { editGroup = null },
                    onOpenGroup = {},
                )
            }
            if (deleteGroup) {
                DeleteGroupSheet(
                    rememberSheetViewModel(id) {
                        DeleteGroupViewModel(id, container.savedLinkStore, container.observeGroups, container.groupStore, container.deletedGroups)
                    },
                    onClose = { deleteGroup = false },
                    onDeleted = { deleteGroup = false; deleted = true },
                )
            }
            if (deleted) {
                LifecycleResumeEffect(Unit) {
                    if (nav.currentBackStackEntry?.id == entry.id) nav.popBackStack()
                    onPauseOrDispose {}
                }
            }
        }
        composable<InboxRoute> { entry ->
            var sheet by remember { mutableStateOf<LinkSheet?>(null) }
            InboxScreen(
                viewModel { InboxViewModel(container.savedLinkStore, container.observeGroups, container.clock, container.linkActions) },
                onBack = { if (nav.currentBackStackEntry?.id == entry.id) nav.popBackStack() },
                onOpenLinkOptions = { sheet = LinkSheet.Options(it) },
                onOpenGroupPicker = { sheet = LinkSheet.Picker(it) },
                showMessage = showMessage,
            )
            LinkSheetHost(
                sheet, { sheet = it }, container, showMessage,
                onEditNote = { if (entry.isResumed()) nav.navigate(LinkDetailRoute(it, focusNote = true)) },
            )
        }
        composable<LinkDetailRoute> { entry ->
            val route = entry.toRoute<LinkDetailRoute>()
            var sheet by remember { mutableStateOf<LinkSheet?>(null) }
            LinkDetailScreen(
                viewModel {
                    LinkDetailViewModel(
                        route.url, container.savedLinkStore, container.observeGroups, TimeZone.currentSystemDefault(), container.linkActions,
                    )
                },
                focusNote = route.focusNote,
                onClose = { if (nav.currentBackStackEntry?.id == entry.id) nav.popBackStack() },
                onOpenGroupPicker = { sheet = LinkSheet.Picker(route.url) },
                showMessage = showMessage,
            )
            LinkSheetHost(sheet, { sheet = it }, container, showMessage, onEditNote = {})
        }
    }
}

private fun NavBackStackEntry.isResumed() = lifecycle.currentState == Lifecycle.State.RESUMED
