package com.dockpanel.android.ambient

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lightweight hardware-accelerated Canvas runner for our 11 Canvas screensavers,
 * plus optional unobtrusive ambient overlay (clock / CPU / temp).
 */
class CanvasScreensaverView(
    context: Context,
    private val onExitRequested: () -> Unit
) : View(context) {

    private val savers: Map<String, CanvasSaver> = mapOf(
        "hello" to HelloSaver(),
        "flip_clock" to FlipClockSaver(),
        "digital_rain" to DigitalRainSaver(),
        "zen_garden" to ZenGardenSaver(),
        "dvd_bounce" to DvdBounceSaver(),
        "constellations" to ConstellationsSaver(),
        "pixel_world" to PixelWorldSaver(),
        "kinetic_sculpture" to KineticSculptureSaver(),
        "music_visualizer" to MusicVisualizerSaver(),
        "dot_matrix_clock" to DotMatrixClockSaver(),
        "generative_art" to GenerativeArtSaver()
    )

    private var activeSaver: CanvasSaver = savers["flip_clock"]!!
    private var params: ScreensaverParams = ScreensaverParams()
    private var active = false
    private var startMs = SystemClock.uptimeMillis()
    private var lastMs = startMs
    private val overlayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.MONOSPACE
        textAlign = Paint.Align.RIGHT
    }
    private val fmt = SimpleDateFormat("HH:mm", Locale.US)
    private val dateObj = Date()
    private var cpuText: String = ""
    private var tempText: String = ""

    @Volatile var measuredFps: Double = 0.0
        private set

    private val frameTick = object : Runnable {
        override fun run() {
            if (!active || !isAttachedToWindow) return
            val now = SystemClock.uptimeMillis()
            val dt = ((now - lastMs) / 1000f).coerceIn(0.004f, 0.2f)
            lastMs = now
            measuredFps = measuredFps * 0.88 + (1.0 / dt) * 0.12
            val elapsed = (now - startMs) / 1000f
            activeSaver.update(dt, elapsed)
            invalidate()

            val targetMs = when {
                params.quality == "eco" -> 66L       // ~15 FPS
                params.quality == "high" -> 22L      // ~45 FPS
                params.id == "dot_matrix_clock" -> 500L
                else -> 33L                          // ~30 FPS Balanced
            }
            postDelayed(this, targetMs)
        }
    }

    fun configure(next: ScreensaverParams, cpuLabel: String = "", tempLabel: String = "") {
        val idChanged = next.id != params.id
        params = next
        cpuText = cpuLabel
        tempText = tempLabel
        activeSaver = savers[next.id] ?: savers["flip_clock"]!!
        if (idChanged && width > 0 && height > 0) {
            activeSaver.onResize(width.toFloat(), height.toFloat(), resources.displayMetrics.density)
            startMs = SystemClock.uptimeMillis()
            lastMs = startMs
        }
        invalidate()
    }

    fun startLoop() {
        active = true
        lastMs = SystemClock.uptimeMillis()
        removeCallbacks(frameTick)
        post(frameTick)
    }

    fun stopLoop() {
        active = false
        removeCallbacks(frameTick)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0) {
            activeSaver.onResize(w.toFloat(), h.toFloat(), resources.displayMetrics.density)
        }
    }

    override fun onDraw(canvas: Canvas) {
        val elapsed = (SystemClock.uptimeMillis() - startMs) / 1000f
        activeSaver.draw(canvas, width.toFloat(), height.toFloat(), resources.displayMetrics.density, elapsed, params)

        if (params.overlay != "none") {
            dateObj.time = System.currentTimeMillis()
            val txt = when (params.overlay) {
                "clock_cpu" -> "${fmt.format(dateObj)}  ·  $cpuText"
                "clock_temp" -> "${fmt.format(dateObj)}  ·  $tempText"
                else -> fmt.format(dateObj)
            }
            overlayPaint.textSize = 11f * resources.displayMetrics.density
            overlayPaint.color = 0x99FFFFFF.toInt()
            canvas.drawText(txt, width - 16f * resources.displayMetrics.density, 22f * resources.displayMetrics.density, overlayPaint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val meta = ScreensaverCatalog.byId(params.id)
        if (meta.interactive) {
            activeSaver.onTouch(event.x, event.y, event.actionMasked == MotionEvent.ACTION_DOWN || event.actionMasked == MotionEvent.ACTION_MOVE)
            // Swipe down / edge tap exits interactive savers cleanly
            if (event.actionMasked == MotionEvent.ACTION_UP && event.y < 48f * resources.displayMetrics.density) {
                onExitRequested()
            }
            return true
        }
        if (event.actionMasked == MotionEvent.ACTION_UP && params.exitOnTap) {
            onExitRequested()
        }
        return true
    }

    override fun onDetachedFromWindow() {
        stopLoop()
        super.onDetachedFromWindow()
    }
}
