package org.example.clink.feature.home

/** Turns how far the pull has gone, where 1f is the threshold, into the ring's progress and the moments to signal. */
internal class PullCue {
    // False until a pull is seen below the re-arm point, so a restored or held pull past the threshold stays silent.
    private var armed = false

    fun progress(fraction: Float): Float = fraction.coerceIn(0f, 1f)

    /** True when this step of the pull reaches the threshold. Jitter around it does not count again. */
    fun onPull(fraction: Float): Boolean {
        if (fraction < RearmBelow) armed = true
        if (fraction < 1f || !armed) return false
        armed = false
        return true
    }

    private companion object {
        const val RearmBelow = 0.9f
    }
}
