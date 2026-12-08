package org.example.clink

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect

private val DefaultDarkScrim = Color.argb(0x80, 0x1b, 0x1b, 0x1b)

@Composable
internal fun ComponentActivity.SystemBarsEffect(darkTheme: Boolean) {
    DisposableEffect(darkTheme) {
        enableEdgeToEdge(
            statusBarStyle = if (darkTheme) {
                SystemBarStyle.dark(Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
            },
            navigationBarStyle = if (darkTheme) {
                SystemBarStyle.dark(Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(Color.TRANSPARENT, DefaultDarkScrim)
            },
        )
        onDispose {}
    }
}
