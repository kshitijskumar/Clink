package org.example.clink.core.navigation

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.get
import androidx.navigation.toRoute
import kotlinx.datetime.TimeZone
import org.example.clink.core.di.AppContainer
import org.example.clink.core.mvi.rememberSheetViewModel
import org.example.clink.core.ui.SetUpLockSheet
import org.example.clink.feature.deletegroup.DeleteGroupSheet
import org.example.clink.feature.deletegroup.DeleteGroupViewModel
import org.example.clink.feature.group.GroupDetailIntent
import org.example.clink.feature.group.GroupDetailRoute
import org.example.clink.feature.group.GroupOptionsSheet
import org.example.clink.feature.group.GroupDetailScreen
import org.example.clink.feature.group.GroupDetailViewModel
import org.example.clink.feature.groupsheet.GroupSheet
import org.example.clink.feature.groupsheet.GroupSheetIntent
import org.example.clink.feature.groupsheet.GroupSheetMode
import org.example.clink.feature.groupsheet.GroupSheetViewModel
import org.example.clink.feature.home.HomeIntent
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
fun AppNavHost(container: AppContainer, showMessage: (String) -> Unit, showLongMessage: (String) -> Unit) {
    val nav = rememberNavController()
    val guard = viewModel { HistoryGuardViewModel(container.observeVisibleLibrary) }
    val guardState = guard.state.collectAsStateWithLifecycle()
    // Entries removed by a fresh Home, so their pages and sheets don't stay on screen while they fade out.
    var dropped by remember { mutableStateOf(emptySet<String>()) }
    val isShown = { entry: NavBackStackEntry -> guardState.value.checked && entry.id !in dropped }
    NavHost(nav, startDestination = HomeRoute) {
        guardedScreen<HomeRoute>(isShown) { entry ->
            var newGroup by remember { mutableStateOf(false) }
            var setUpLock by remember { mutableStateOf(false) }
            val home = viewModel { HomeViewModel(container.savedLinkStore, container.groupStore, container.groupUndos, container.observeVisibleLibrary, container.clock, container.linkActions, container.privacyLock, container.unlockPrivateGroups) }
            HomeScreen(
                home,
                onOpenGroup = { if (entry.isResumed()) nav.navigate(GroupDetailRoute(it)) },
                onOpenInbox = { if (entry.isResumed()) nav.navigate(InboxRoute) },
                onNewGroup = { newGroup = true },
                onSetUpLock = { setUpLock = true },
                showMessage = showMessage,
            )
            if (newGroup) {
                var setUpLockForGroup by remember { mutableStateOf(false) }
                val groupSheet = rememberSheetViewModel(GroupSheetMode.Create) {
                    GroupSheetViewModel(GroupSheetMode.Create, container.observeVisibleLibrary, container.groupStore, container.random, container.unlockPrivateGroups)
                }
                GroupSheet(
                    groupSheet,
                    onClose = { newGroup = false },
                    onOpenGroup = {
                        newGroup = false
                        // Not isResumed(): the answer from a PIN screen can arrive just before the page resumes.
                        if (nav.currentBackStackEntry?.id == entry.id) nav.navigate(GroupDetailRoute(it))
                    },
                    onSetUpLock = { setUpLockForGroup = true },
                    showLongMessage = showLongMessage,
                )
                if (setUpLockForGroup) {
                    SetUpLockSheet { openSettings ->
                        setUpLockForGroup = false
                        if (openSettings) groupSheet.onIntent(GroupSheetIntent.ScreenLockSettingsTapped)
                    }
                }
            }
            if (setUpLock) {
                SetUpLockSheet { openSettings ->
                    setUpLock = false
                    if (openSettings) home.onIntent(HomeIntent.ScreenLockSettingsTapped)
                }
            }
        }
        guardedScreen<GroupDetailRoute>(isShown) { entry ->
            val id = entry.toRoute<GroupDetailRoute>().groupId
            var sheet by remember { mutableStateOf<LinkSheet?>(null) }
            var groupOptions by remember { mutableStateOf(false) }
            var editGroup by remember { mutableStateOf<String?>(null) }
            var deleteGroup by remember { mutableStateOf(false) }
            var setUpLock by remember { mutableStateOf(false) }
            val detail = viewModel { GroupDetailViewModel(id, container.savedLinkStore, container.observeVisibleLibrary, container.groupUndos, container.clock, container.linkActions, container.groupStore, container.unlockPrivateGroups) }
            GroupDetailScreen(
                detail,
                onBack = { if (entry.isResumed()) nav.popBackStack() },
                onOpenLinkOptions = { sheet = LinkSheet.Options(it) },
                onOpenGroupOptions = { groupOptions = true },
                onEditGroup = { groupOptions = false; editGroup = it },
                onDeleteGroup = { groupOptions = false; deleteGroup = true },
                onSetUpLock = { setUpLock = true },
                onGoHome = {
                    // Not isResumed(): the answer from a PIN screen can arrive just before the page resumes.
                    if (nav.currentBackStackEntry?.id == entry.id) {
                        groupOptions = false
                        nav.navigate(HomeRoute) { popUpTo<HomeRoute> { inclusive = true } }
                    }
                },
                showMessage = showMessage,
                showLongMessage = showLongMessage,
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
                    onPrivateChange = { detail.onIntent(GroupDetailIntent.PrivateSwitched(it)) },
                    onDismiss = { groupOptions = false },
                )
            }
            editGroup?.let { groupId ->
                val mode = GroupSheetMode.Edit(groupId)
                GroupSheet(
                    rememberSheetViewModel(mode) {
                        GroupSheetViewModel(mode, container.observeVisibleLibrary, container.groupStore, container.random, container.unlockPrivateGroups)
                    },
                    onClose = { editGroup = null },
                    onOpenGroup = {},
                    // Editing has no Private switch, so neither of these is asked for.
                    onSetUpLock = {},
                    showLongMessage = showLongMessage,
                )
            }
            if (deleteGroup) {
                DeleteGroupSheet(
                    rememberSheetViewModel(id) {
                        DeleteGroupViewModel(id, container.observeVisibleLibrary, container.groupStore, container.groupUndos)
                    },
                    onClose = { deleteGroup = false },
                    onDeleted = { deleteGroup = false },
                )
            }
            if (setUpLock) {
                SetUpLockSheet { openSettings ->
                    setUpLock = false
                    if (openSettings) detail.onIntent(GroupDetailIntent.ScreenLockSettingsTapped)
                }
            }
        }
        guardedScreen<InboxRoute>(isShown) { entry ->
            var sheet by remember { mutableStateOf<LinkSheet?>(null) }
            InboxScreen(
                viewModel { InboxViewModel(container.savedLinkStore, container.observeVisibleLibrary, container.clock, container.linkActions) },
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
        guardedScreen<LinkDetailRoute>(isShown) { entry ->
            val route = entry.toRoute<LinkDetailRoute>()
            var sheet by remember { mutableStateOf<LinkSheet?>(null) }
            LinkDetailScreen(
                viewModel {
                    LinkDetailViewModel(
                        route.url, container.savedLinkStore, container.observeVisibleLibrary, TimeZone.currentSystemDefault(), container.linkActions,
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
    // Below NavHost, which sets the graph that the navigator's back stack depends on.
    val composeNavigator = nav.navigatorProvider[ComposeNavigator::class]
    LaunchedEffect(nav, guard) {
        composeNavigator.backStack.collect { entries ->
            if (entries.isEmpty()) return@collect
            guard.onIntent(
                HistoryGuardIntent.HistoryChanged(
                    groupIds = entries.filter { it.destination.hasRoute<GroupDetailRoute>() }
                        .map { it.toRoute<GroupDetailRoute>().groupId }.toSet(),
                    linkUrls = entries.filter { it.destination.hasRoute<LinkDetailRoute>() }
                        .map { it.toRoute<LinkDetailRoute>().url }.toSet(),
                ),
            )
        }
    }
    // Not CollectEffects: the history must be replaced even while the app is in the background.
    LaunchedEffect(nav, guard) {
        guard.effects.collect { effect ->
            when (effect) {
                HistoryGuardEffect.OpenFreshHome -> {
                    dropped = composeNavigator.backStack.value.map { it.id }.toSet()
                    nav.navigate(HomeRoute) { popUpTo<HomeRoute> { inclusive = true } }
                }
            }
        }
    }
}

/**
 * A destination whose content exists only while [isShown]. Every screen must be declared with this, and a route
 * that shows a group or link must also be reported in [HistoryGuardIntent.HistoryChanged]; nothing fails to
 * compile if either is forgotten.
 */
private inline fun <reified T : Any> NavGraphBuilder.guardedScreen(
    noinline isShown: (NavBackStackEntry) -> Boolean,
    noinline content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit,
) {
    composable<T> { entry -> if (isShown(entry)) content(entry) }
}

private fun NavBackStackEntry.isResumed() = lifecycle.currentState == Lifecycle.State.RESUMED
