package org.example.clink

import androidx.compose.ui.window.ComposeUIViewController
import org.example.clink.core.di.AppContainer

fun MainViewController() = ComposeUIViewController { App(AppContainer()) }