package org.example.clink.core.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import org.example.clink.core.di.AppContainer
import org.example.clink.feature.group.GroupDetailRoute
import org.example.clink.feature.group.GroupDetailScreen
import org.example.clink.feature.group.GroupDetailViewModel
import kotlinx.datetime.TimeZone
import org.example.clink.feature.link.LinkDetailRoute
import org.example.clink.feature.link.LinkDetailScreen
import org.example.clink.feature.link.LinkDetailViewModel
import org.example.clink.feature.home.HomeRoute
import org.example.clink.feature.home.HomeScreen
import org.example.clink.feature.home.HomeViewModel

@Composable
fun AppNavHost(container: AppContainer, showMessage: (String) -> Unit) {
    val nav = rememberNavController()
    NavHost(nav, startDestination = HomeRoute) {
        composable<HomeRoute> { entry ->
            HomeScreen(
                viewModel { HomeViewModel(container.savedLinkStore, container.groups, container.clock, container.linkActions) },
                onOpenGroup = { if (entry.isResumed()) nav.navigate(GroupDetailRoute(it)) },
                showMessage = showMessage,
            )
        }
        composable<GroupDetailRoute> { entry ->
            val id = entry.toRoute<GroupDetailRoute>().groupId
            GroupDetailScreen(
                viewModel { GroupDetailViewModel(id, container.savedLinkStore, container.groups, container.clock, container.linkActions) },
                onBack = { if (entry.isResumed()) nav.popBackStack() },
                onOpenLinkDetails = { if (entry.isResumed()) nav.navigate(LinkDetailRoute(it)) },
                showMessage = showMessage,
            )
        }
        composable<LinkDetailRoute> { entry ->
            val url = entry.toRoute<LinkDetailRoute>().url
            LinkDetailScreen(
                viewModel {
                    LinkDetailViewModel(
                        url, container.savedLinkStore, container.groups, TimeZone.currentSystemDefault(), container.linkActions,
                    )
                },
                onBack = { if (entry.isResumed()) nav.popBackStack() },
                onClose = { if (nav.currentBackStackEntry?.id == entry.id) nav.popBackStack() },
                showMessage = showMessage,
            )
        }
    }
}

private fun NavBackStackEntry.isResumed() = lifecycle.currentState == Lifecycle.State.RESUMED
