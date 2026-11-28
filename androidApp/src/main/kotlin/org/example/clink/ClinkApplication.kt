package org.example.clink

import android.app.Application
import org.example.clink.core.di.AppContainer

class ClinkApplication : Application() {
    val container = AppContainer()
}
