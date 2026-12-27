package org.example.clink

import android.app.Application
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import org.example.clink.core.auth.AndroidIdentityVerifier
import org.example.clink.core.auth.ForegroundActivityTracker
import org.example.clink.core.di.AppContainer
import org.example.clink.core.url.AndroidLinkActions
import org.example.clink.data.db.createAndroidSqlDriver
import kotlin.time.AbstractLongTimeSource
import kotlin.time.DurationUnit

// Counts the time the phone sleeps, which TimeSource.Monotonic does not.
private val SinceBoot = object : AbstractLongTimeSource(DurationUnit.NANOSECONDS) {
    override fun read(): Long = SystemClock.elapsedRealtimeNanos()
}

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
            awayTime = SinceBoot,
        )
        registerActivityLifecycleCallbacks(LockLifecycle(container.autoLock))
        lockWhenScreenTurnsOff()
    }

    private fun lockWhenScreenTurnsOff() {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = container.autoLock.screenTurnedOff()
        }
        // Screen on too: a background process can get the screen-off broadcast late, or not at all.
        registerReceiver(receiver, IntentFilter(Intent.ACTION_SCREEN_OFF).apply { addAction(Intent.ACTION_SCREEN_ON) })
    }
}
