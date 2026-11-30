package org.example.clink

import android.app.Application
import org.example.clink.core.di.AppContainer
import org.example.clink.core.url.AndroidLinkOpener
import org.example.clink.data.db.createAndroidSqlDriver

class ClinkApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(createAndroidSqlDriver(this), AndroidLinkOpener(this))
    }
}
