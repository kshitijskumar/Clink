package org.example.clink.core.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import org.example.clink.core.di.AppContainer
import org.example.clink.feature.home.HomeRoute
import org.example.clink.feature.home.HomeScreen
import org.example.clink.feature.home.HomeViewModel

@Composable
fun AppNavHost(container: AppContainer) {
    NavHost(rememberNavController(), startDestination = HomeRoute) {
        composable<HomeRoute> { HomeScreen(viewModel { HomeViewModel(container.savedLinkStore, container.groups, container.clock) }) }
    }
}
