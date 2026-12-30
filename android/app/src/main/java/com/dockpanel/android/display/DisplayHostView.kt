package com.dockpanel.android.display

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import kotlin.math.abs

/**
 * Fullscreen hardware-decoded Display surface for DockPanel (`OMX.MTK.VIDEO.DECODER.AVC`).
 * Displays raw H.264 stream from `127.0.0.1:8767` with minimal floating Exit / FPS pill
 * and zero dashboard chrome interference.
 */
class DisplayHostView(
    context: Context,
    private val onTouchpadEvent: (kind: String, dx: Float, dy: Float, button: Int, count: Int) -> Unit,
    private val onExit: () -> Unit
) : FrameLayout(context), SurfaceHolder.Callback {

    private val surfaceView = SurfaceView(context)
    private val statusPill = TextView(context)
    private var streamClient: DisplayStreamClient? = null
    private var targetW = 1280
    private var targetH = 720
    private var surfaceReady = false
    private var lastX = 0f
    private var lastY = 0f
    private var downX = 0f
    private var downY = 0f
    private var moved = 0f

    init {
        setBackgroundColor(Color.BLACK)
        addView(surfaceView, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        surfaceView.holder.addCallback(this)

        val d = resources.displayMetrics.density
        statusPill.apply {
            text = "LIVE DISPLAY  ·  ✕ EXIT"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setPadding((14 * d).toInt(), (7 * d).toInt(), (14 * d).toInt(), (7 * d).toInt())
            background = GradientDrawable().apply {
                setColor(0x9911141B.toInt())
                cornerRadius = 18 * d
                setStroke((1 * d).toInt(), 0x44FFFFFF)
            }
            setOnClickListener { onExit() }
        }
        val lp = LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END).apply {
            topMargin = (10 * d).toInt()
            rightMargin = (12 * d).toInt()
        }
        addView(statusPill, lp)

        surfaceView.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    lastX = ev.x; lastY = ev.y; downX = ev.x; downY = ev.y; moved = 0f
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = ev.x - lastX; val dy = ev.y - lastY
                    lastX = ev.x; lastY = ev.y
                    moved += abs(dx) + abs(dy)
                    if (abs(dx) > 0.5f || abs(dy) > 0.5f) {
                        onTouchpadEvent("move", dx * 1.4f, dy * 1.4f, 0, 0)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (moved < 10f * d) {
                        onTouchpadEvent("click", 0f, 0f, 0, 1)
                    }
                    true
                }
                else -> false
            }
        }
    }

    fun startSession(width: Int, height: Int) {
        targetW = width.coerceAtLeast(320)
        targetH = height.coerceAtLeast(180)
        if (surfaceReady) {
            beginDecoder()
        }
    }

    fun stopSession() {
        streamClient?.stop()
        streamClient = null
    }

    private fun beginDecoder() {
        stopSession()
        val holder = surfaceView.holder
        val c = DisplayStreamClient(port = 8767) { fps, frames, dropped, status ->
            post {
                statusPill.text = if (fps > 0.1) {
                    String.format(java.util.Locale.US, "%.0f FPS · %d f · %d drop  ·  ✕ EXIT", fps, frames, dropped)
                } else {
                    "$status  ·  ✕ EXIT"
                }
            }
        }
        streamClient = c
        c.start(holder.surface, targetW, targetH)
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        surfaceReady = true
        beginDecoder()
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        // Keep decoder running seamlessly on resize
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        surfaceReady = false
        stopSession()
    }
}
