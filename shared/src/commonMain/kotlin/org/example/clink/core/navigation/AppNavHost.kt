package org.example.clink.core.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import org.example.clink.core.di.AppContainer
import org.example.clink.feature.group.GroupDetailRoute
import org.example.clink.feature.group.GroupDetailScreen
import org.example.clink.feature.group.GroupDetailViewModel
import org.example.clink.feature.home.HomeRoute
import org.example.clink.feature.home.HomeScreen
import org.example.clink.feature.home.HomeViewModel

@Composable
fun AppNavHost(container: AppContainer, showMessage: (String) -> Unit) {
    val nav = rememberNavController()
    NavHost(nav, startDestination = HomeRoute) {
        composable<HomeRoute> {
            HomeScreen(
                viewModel { HomeViewModel(container.savedLinkStore, container.groups, container.clock, container.linkOpener) },
                onOpenGroup = { nav.navigate(GroupDetailRoute(it)) },
                showMessage = showMessage,
            )
        }
        composable<GroupDetailRoute> { entry ->
            val id = entry.toRoute<GroupDetailRoute>().groupId
            GroupDetailScreen(
                viewModel { GroupDetailViewModel(id, container.savedLinkStore, container.groups, container.clock, container.linkOpener) },
                onBack = { nav.popBackStack() },
                showMessage = showMessage,
            )
        }
    }
}
