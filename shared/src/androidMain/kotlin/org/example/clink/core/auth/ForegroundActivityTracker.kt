package org.example.clink.core.auth

import android.app.Activity
import android.app.Application
import android.os.Bundle
import androidx.fragment.app.FragmentActivity

internal class ResumedActivityStack<T : Any>(
    private val hasFocus: (T) -> Boolean,
) {
    private val resumed = mutableListOf<T>()

    val current: T?
        get() = resumed.lastOrNull(hasFocus) ?: resumed.lastOrNull()

    fun onResumed(activity: T) {
        resumed.removeAll { it === activity }
        resumed.add(activity)
    }

    fun onRemoved(activity: T) {
        resumed.removeAll { it === activity }
    }
}

class ForegroundActivityTracker : Application.ActivityLifecycleCallbacks {
    private val stack = ResumedActivityStack<FragmentActivity> { it.hasWindowFocus() }

    val current: FragmentActivity?
        get() = stack.current

    override fun onActivityResumed(activity: Activity) {
        if (activity is FragmentActivity) {
            stack.onResumed(activity)
        }
    }

    override fun onActivityPaused(activity: Activity) {
        if (activity is FragmentActivity) {
            stack.onRemoved(activity)
        }
    }

    override fun onActivityDestroyed(activity: Activity) {
        if (activity is FragmentActivity) {
            stack.onRemoved(activity)
        }
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityStarted(activity: Activity) = Unit
    override fun onActivityStopped(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
}
