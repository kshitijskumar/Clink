package org.example.clink

import android.app.Activity
import android.app.Application
import android.os.Bundle
import org.example.clink.data.links.AutoLock

/** Tells [autoLock] when Clink leaves the screen and comes back. */
class LockLifecycle(private val autoLock: AutoLock) : Application.ActivityLifecycleCallbacks {
    override fun onActivityStarted(activity: Activity) {
        if (activity is MainActivity) autoLock.returned()
        // The share sheet must not open unlocked if the 5 minutes ran out while the process was frozen.
        if (activity is ShareActivity) autoLock.lockIfExpired()
    }

    // Resumed as well as started: cancelling the share chooser can pause Clink without stopping it.
    override fun onActivityResumed(activity: Activity) {
        if (activity is MainActivity) autoLock.returned()
    }

    // Stopped, not paused: the notification shade and split screen leave Clink visible.
    override fun onActivityStopped(activity: Activity) {
        if (activity is MainActivity && !activity.isChangingConfigurations) autoLock.left()
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
}
