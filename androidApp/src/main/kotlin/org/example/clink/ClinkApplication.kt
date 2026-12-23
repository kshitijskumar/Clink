package org.example.clink

import android.app.Application
import android.content.ComponentName
import org.example.clink.core.auth.AndroidIdentityVerifier
import org.example.clink.core.auth.ForegroundActivityTracker
import org.example.clink.core.di.AppContainer
import org.example.clink.core.url.AndroidLinkActions
import org.example.clink.data.db.createAndroidSqlDriver

class ClinkApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        val tracker = ForegroundActivityTracker()
        registerActivityLifecycleCallbacks(tracker)
        container = AppContainer(
            createAndroidSqlDriver(this),
            AndroidLinkActions(this, ComponentName(this, ShareActivity::class.java)),
            AndroidIdentityVerifier(this) { tracker.current },
        )
    }
}
