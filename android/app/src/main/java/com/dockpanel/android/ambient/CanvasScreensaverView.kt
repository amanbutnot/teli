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
        "generative_art" to GenerativeArtSaver(),
        // 12 Canvas Theme-Signature Screensavers
        "expressive_playground" to ExpressivePlaygroundSaver(),
        "elastic_clock" to ElasticClockSaver(),
        "glyph_symphony" to GlyphSymphonySaver(),
        "dot_field" to DotFieldSaver(),
        "brutal_motion" to BrutalMotionSaver(),
        "poster_clock" to PosterClockSaver(),
        "ghost_terminal" to GhostTerminalSaver(),
        "phosphor_scope" to PhosphorScopeSaver(),
        "still_time" to StillTimeSaver(),
        "one_line" to OneLineSaver(),
        "graphic_chaos" to GraphicChaosSaver(),
        "chromatic_kaleidoscope" to ChromaticKaleidoscopeSaver(),
        "liquid_time_overlay" to LiquidTimeOverlaySaver()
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
            val lightBg = ScreensaverCatalog.isLightSurface(params.id, params.variant)
            val d = resources.displayMetrics.density
            overlayPaint.textSize = 11f * d
            when (params.activeThemeStyle) {
                "neo_brutalism" -> {
                    val tw = overlayPaint.measureText(txt) + 14f * d
                    val rx = width - 14f * d
                    val bgP = Paint().apply { color = 0xFFFFED66.toInt() }
                    val stP = Paint().apply { style = Paint.Style.STROKE; strokeWidth = 2f * d; color = 0xFF000000.toInt() }
                    val rect = android.graphics.RectF(rx - tw, 10f * d, rx, 30f * d)
                    canvas.drawRect(rect, bgP); canvas.drawRect(rect, stP)
                    overlayPaint.color = 0xFF000000.toInt()
                    canvas.drawText(txt, rx - 7f * d, 24f * d, overlayPaint)
                }
                "retro_terminal" -> {
                    overlayPaint.color = 0xCC33FF66.toInt()
                    canvas.drawText("[$txt]", width - 16f * d, 22f * d, overlayPaint)
                }
                else -> {
                    // Luminance-aware automatic contrast fix (fixes flip_clock/ivory white-on-cream!)
                    overlayPaint.color = if (lightBg) 0xCC16161A.toInt() else 0xBBFFFFFF.toInt()
                    canvas.drawText(txt, width - 16f * d, 22f * d, overlayPaint)
                }
            }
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
