package org.example.clink

import androidx.compose.ui.window.ComposeUIViewController
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import org.example.clink.core.di.AppContainer
import org.example.clink.data.db.ClinkDatabase
import platform.UIKit.UIViewController

fun MainViewController(): UIViewController {
    val container = AppContainer(NativeSqliteDriver(ClinkDatabase.Schema, "clink.db"))
    return ComposeUIViewController { App(container) }
}
