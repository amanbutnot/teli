package com.dockpanel.android.render

import android.os.SystemClock

/**
 * Smooth, critically-damped / ease-out metric value interpolator.
 * Separates raw measured value from displayed value.
 * Retargets smoothly from current displayed position when new telemetry arrives mid-animation.
 * Never overshoots and stops ticking once settled.
 */
class AnimatedMetric(private val durationMs: Long = 250L) {
    var rawValue: Float = 0f
        private set
    var displayedValue: Float = 0f
        private set
    var hasValue: Boolean = false
        private set

    private var startValue: Float = 0f
    private var targetValue: Float = 0f
    private var startMs: Long = 0L
    private var animating: Boolean = false

    fun update(nextRaw: Float, reducedMotion: Boolean = false) {
        if (nextRaw.isNaN() || nextRaw.isInfinite()) return
        rawValue = nextRaw
        if (!hasValue || reducedMotion || durationMs <= 0L) {
            hasValue = true
            startValue = nextRaw
            targetValue = nextRaw
            displayedValue = nextRaw
            animating = false
            return
        }
        val diff = kotlin.math.abs(nextRaw - displayedValue)
        if (diff < 0.05f) {
            targetValue = nextRaw
            displayedValue = nextRaw
            animating = false
            return
        }
        // Retarget smoothly from current displayed position (never restart from outdated value).
        startValue = displayedValue
        targetValue = nextRaw
        startMs = SystemClock.uptimeMillis()
        animating = true
    }

    /** Advances animation state; returns true if still animating and needs another frame. */
    fun step(nowUptimeMs: Long = SystemClock.uptimeMillis()): Boolean {
        if (!animating) return false
        val t = ((nowUptimeMs - startMs).toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        // Restrained cubic ease-out: zero overshoot, smooth settle.
        val inv = 1f - t
        val eased = 1f - inv * inv * inv
        displayedValue = startValue + (targetValue - startValue) * eased
        if (t >= 1f) {
            displayedValue = targetValue
            animating = false
        }
        return animating
    }

    fun isAnimating(): Boolean = animating

    fun clear() {
        hasValue = false
        animating = false
    }
}
