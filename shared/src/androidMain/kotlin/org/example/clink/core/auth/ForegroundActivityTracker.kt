package org.example.clink.core.auth

import android.app.Activity
import android.app.Application
import android.os.Bundle
import androidx.fragment.app.FragmentActivity

class ForegroundActivityTracker : Application.ActivityLifecycleCallbacks {
    var current: FragmentActivity? = null
        private set

    override fun onActivityResumed(activity: Activity) {
        if (activity is FragmentActivity) {
            current = activity
        }
    }

    override fun onActivityPaused(activity: Activity) {
        if (current === activity) {
            current = null
        }
    }

    override fun onActivityDestroyed(activity: Activity) {
        if (current === activity) {
            current = null
        }
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityStarted(activity: Activity) = Unit
    override fun onActivityStopped(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
}
