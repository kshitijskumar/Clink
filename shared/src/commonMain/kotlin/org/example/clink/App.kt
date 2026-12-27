package org.example.clink

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.example.clink.core.di.AppContainer
import org.example.clink.core.navigation.AppNavHost
import org.example.clink.core.ui.ClinkTheme

@Composable
fun App(container: AppContainer, showMessage: (String) -> Unit, showLongMessage: (String) -> Unit) {
    ClinkTheme {
        Box(Modifier.fillMaxSize().background(ClinkTheme.colors.screenBg)) {
            AppNavHost(container, showMessage, showLongMessage)
        }
    }
}
