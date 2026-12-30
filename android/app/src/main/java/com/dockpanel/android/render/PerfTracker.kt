package com.dockpanel.android.render

import android.os.SystemClock

/**
 * Lightweight API 23-safe rendering & layout performance tracker.
 * Only tracks active draw durations (no busy polling loop).
 */
class PerfTracker {
    var enabled: Boolean = true
    var lastDrawMs: Float = 0f
    var lastLayoutMs: Float = 0f
    var lastConfigApplyMs: Long = 0L
    var avgDrawMs: Float = 0f
    var slowFrameCount: Int = 0
    var totalDraws: Long = 0L

    private val drawRing = FloatArray(30)
    private var ringIdx = 0
    private var ringCount = 0

    private var fpsWindowStart = SystemClock.elapsedRealtime()
    private var fpsFrames = 0
    var measuredFps: Double = 0.0

    fun recordDrawNs(durationNs: Long) {
        if (!enabled) return
        val ms = durationNs / 1_000_000f
        lastDrawMs = ms
        totalDraws++
        if (ms > 33.3f) slowFrameCount++
        drawRing[ringIdx] = ms
        ringIdx = (ringIdx + 1) % drawRing.size
        if (ringCount < drawRing.size) ringCount++
        var sum = 0f
        for (i in 0 until ringCount) sum += drawRing[i]
        avgDrawMs = if (ringCount > 0) sum / ringCount else 0f

        fpsFrames++
        val now = SystemClock.elapsedRealtime()
        val elapsed = now - fpsWindowStart
        if (elapsed >= 2000L) {
            measuredFps = (fpsFrames * 1000.0) / elapsed
            fpsFrames = 0
            fpsWindowStart = now
        }
    }

    fun recordLayoutNs(durationNs: Long) {
        if (!enabled) return
        lastLayoutMs = durationNs / 1_000_000f
    }
}
