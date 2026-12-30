package com.dockpanel.android.render

import android.os.SystemClock
import android.view.View

/**
 * Centralized lightweight time-based animation scheduler.
 * Frame-rate capped (default 30 FPS for Vivo 1609 MT6750). Completely idle when no tweens run.
 */
class AnimationScheduler(private val hostView: View) {
    private class Tween(
        val id: String,
        val from: Float,
        val to: Float,
        val startMs: Long,
        val durationMs: Long,
        val sharp: Boolean,
        val onUpdate: (Float) -> Unit,
        val onEnd: (() -> Unit)?
    )

    private val active = HashMap<String, Tween>(8)
    private val finishedKeys = ArrayList<String>(4)
    private var scheduled = false
    private var minFrameMs = 33L // ~30 FPS cap

    var reducedMotion: Boolean = false
    var targetFps: Int = 30
        set(value) {
            field = value.coerceIn(15, 60)
            minFrameMs = (1000L / field).coerceAtLeast(16L)
        }

    private var lastFrameMs = 0L

    private val tickRunnable = object : Runnable {
        override fun run() {
            scheduled = false
            val now = SystemClock.uptimeMillis()
            if (active.isEmpty()) return

            finishedKeys.clear()
            for ((k, tw) in active) {
                val rawT = if (tw.durationMs <= 0L) 1f else ((now - tw.startMs).toFloat() / tw.durationMs.toFloat()).coerceIn(0f, 1f)
                val eased = if (tw.sharp) easeOutQuad(rawT) else easeOutCubic(rawT)
                tw.onUpdate(tw.from + (tw.to - tw.from) * eased)
                if (rawT >= 1f) {
                    finishedKeys.add(k)
                }
            }
            for (k in finishedKeys) {
                val done = active.remove(k)
                done?.onEnd?.invoke()
            }
            lastFrameMs = now
            hostView.invalidate()
            if (active.isNotEmpty()) {
                scheduleNext()
            }
        }
    }

    fun startTween(
        id: String,
        from: Float,
        to: Float,
        durationMs: Int,
        sharp: Boolean = false,
        onUpdate: (Float) -> Unit,
        onEnd: (() -> Unit)? = null
    ) {
        if (reducedMotion || durationMs <= 0) {
            active.remove(id)
            onUpdate(to)
            onEnd?.invoke()
            hostView.invalidate()
            return
        }
        active[id] = Tween(id, from, to, SystemClock.uptimeMillis(), durationMs.toLong(), sharp, onUpdate, onEnd)
        if (!scheduled) {
            scheduleNext()
        }
    }

    fun cancelAll() {
        active.clear()
        hostView.removeCallbacks(tickRunnable)
        scheduled = false
    }

    fun isAnimating(): Boolean = active.isNotEmpty()

    private fun scheduleNext() {
        if (scheduled) return
        scheduled = true
        val elapsed = SystemClock.uptimeMillis() - lastFrameMs
        val delay = (minFrameMs - elapsed).coerceIn(0L, minFrameMs)
        hostView.postDelayed(tickRunnable, delay)
    }

    private fun easeOutCubic(t: Float): Float {
        val inv = 1f - t
        return 1f - inv * inv * inv
    }

    private fun easeOutQuad(t: Float): Float {
        return 1f - (1f - t) * (1f - t)
    }
}
