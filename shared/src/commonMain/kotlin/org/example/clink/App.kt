package org.example.clink

import androidx.compose.runtime.Composable
import org.example.clink.core.di.AppContainer
import org.example.clink.core.navigation.AppNavHost
import org.example.clink.core.ui.ClinkTheme

@Composable
fun App(container: AppContainer, showMessage: (String) -> Unit) {
    ClinkTheme {
        AppNavHost(container, showMessage)
    }
}
