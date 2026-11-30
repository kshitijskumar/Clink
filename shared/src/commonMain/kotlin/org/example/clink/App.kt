package org.example.clink

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import org.example.clink.core.di.AppContainer
import org.example.clink.core.navigation.AppNavHost

@Composable
fun App(container: AppContainer, showMessage: (String) -> Unit) {
    MaterialTheme {
        AppNavHost(container, showMessage)
    }
}
