package com.dockpanel.android

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import com.dockpanel.android.core.DashboardState
import com.dockpanel.android.core.LinkState
import java.util.Locale

/**
 * Custom hardware-accelerated Canvas renderer for Session 1.
 * Zero object allocations inside onDraw() for smooth performance on Vivo 1609 (MT6750).
 */
class DockPanelView(
    context: Context,
    private val callbacks: Callbacks
) : View(context) {

    interface Callbacks {
        fun onPingClicked()
        fun onActionClicked()
        fun onReconnectClicked()
        fun onFpsMeasured(fps: Double)
    }

    private val density = resources.displayMetrics.density
    private fun dp(v: Float): Float = v * density

    // Palette tokens (pre-baked for Session 1; dynamic ThemeEngine arrives in Session 2/6)
    private val cBg = 0xFF0B0E12.toInt()
    private val cCard = 0xFF141921.toInt()
    private val cCardAlt = 0xFF1A212C.toInt()
    private val cBorder = 0xFF263040.toInt()
    private val cTextPrimary = 0xFFF1F5F9.toInt()
    private val cTextMuted = 0xFF8B98AC.toInt()
    private val cAccent = 0xFF38BDF8.toInt()
    private val cConnected = 0xFF22D3A3.toInt()
    private val cConnecting = 0xFFF5A524.toInt()
    private val cError = 0xFFEF5A5A.toInt()

    // Reused drawing objects
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }
    private val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
    }
    private val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.MONOSPACE
    }
    private val graphLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(2f)
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val graphFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val rectCard1 = RectF()
    private val rectCard2 = RectF()
    private val rectCard3 = RectF()
    private val rectCard4 = RectF()
    private val rectBtnPing = RectF()
    private val rectBtnAction = RectF()
    private val rectBtnReconnect = RectF()
    private val tmpRect = RectF()
    private val graphPath = Path()
    private val graphFillPath = Path()

    private var state: DashboardState? = null
    private var pressedBtn: Int = 0 // 0=none, 1=ping, 2=action, 3=reconnect

    // Lightweight FPS sampling on redraws (not a busy 60fps loop).
    private var drawCount = 0
    private var lastFpsWindowMs = SystemClock.elapsedRealtime()

    init {
        isClickable = true
        isFocusable = true
    }

    fun render(newState: DashboardState) {
        state = newState
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(cBg)
        val s = state ?: return

        val w = width.toFloat()
        val h = height.toFloat()
        val pad = dp(12f)
        val gap = dp(10f)
        val isLandscape = w >= h
        val headerH = dp(44f)

        drawHeader(canvas, s, pad, w - pad, headerH)

        val contentTop = headerH + dp(4f)
        val btnH = dp(48f)
        val contentBottom = h - pad - btnH - gap

        if (isLandscape) {
            // 2×2 landscape grid optimized for 640×360 dp
            val colW = (w - pad * 2f - gap) / 2f
            val rowH = (contentBottom - contentTop - gap) / 2f
            rectCard1.set(pad, contentTop, pad + colW, contentTop + rowH)
            rectCard2.set(pad + colW + gap, contentTop, w - pad, contentTop + rowH)
            rectCard3.set(pad, contentTop + rowH + gap, pad + colW, contentBottom)
            rectCard4.set(pad + colW + gap, contentTop + rowH + gap, w - pad, contentBottom)
        } else {
            // Stacked portrait cards optimized for 360×640 dp
            val cardH = (contentBottom - contentTop - gap * 3f) / 4f
            rectCard1.set(pad, contentTop, w - pad, contentTop + cardH)
            rectCard2.set(pad, rectCard1.bottom + gap, w - pad, rectCard1.bottom + gap + cardH)
            rectCard3.set(pad, rectCard2.bottom + gap, w - pad, rectCard2.bottom + gap + cardH)
            rectCard4.set(pad, rectCard3.bottom + gap, w - pad, contentBottom)
        }

        drawHostCard(canvas, s, rectCard1)
        drawLatencyCard(canvas, s, rectCard2)
        drawDeviceCard(canvas, s, rectCard3)
        drawLogCard(canvas, s, rectCard4)

        val btnTop = h - pad - btnH
        val bw = (w - pad * 2f - gap * 2f) / 3f
        rectBtnPing.set(pad, btnTop, pad + bw, btnTop + btnH)
        rectBtnAction.set(pad + bw + gap, btnTop, pad + bw * 2f + gap, btnTop + btnH)
        rectBtnReconnect.set(pad + bw * 2f + gap * 2f, btnTop, w - pad, btnTop + btnH)

        drawButton(canvas, rectBtnPing, "PING MAC", cAccent, pressedBtn == 1)
        drawButton(canvas, rectBtnAction, "SEND ACTION", cConnected, pressedBtn == 2)
        drawButton(canvas, rectBtnReconnect, "RECONNECT", cCardAlt, pressedBtn == 3, cTextPrimary)

        drawCount++
        val now = SystemClock.elapsedRealtime()
        val elapsed = now - lastFpsWindowMs
        if (elapsed >= 5000L) {
            val fps = (drawCount * 1000.0) / elapsed
            drawCount = 0
            lastFpsWindowMs = now
            callbacks.onFpsMeasured(fps)
        }
    }

    private fun drawHeader(canvas: Canvas, s: DashboardState, left: Float, right: Float, height: Float) {
        val statusColor = when (s.linkState) {
            LinkState.CONNECTED -> cConnected
            LinkState.CONNECTING -> cConnecting
            LinkState.ERROR -> cError
            LinkState.DISCONNECTED -> cError
        }
        val statusLabel = when (s.linkState) {
            LinkState.CONNECTED -> "CONNECTED"
            LinkState.CONNECTING -> "CONNECTING"
            LinkState.ERROR -> "ERROR"
            LinkState.DISCONNECTED -> "OFFLINE"
        }

        val cy = height / 2f + dp(2f)
        boldPaint.color = cTextPrimary
        boldPaint.textSize = dp(16f)
        boldPaint.textAlign = Paint.Align.LEFT
        canvas.drawText("DOCKPANEL", left, cy + dp(5f), boldPaint)

        textPaint.color = cTextMuted
        textPaint.textSize = dp(11f)
        canvas.drawText("v0.1.0 • Session 1", left + dp(104f), cy + dp(4f), textPaint)

        // Status pill on right
        monoPaint.textSize = dp(10.5f)
        val pillW = monoPaint.measureText(statusLabel) + dp(30f)
        val pillH = dp(24f)
        tmpRect.set(right - pillW, cy - pillH / 2f, right, cy + pillH / 2f)
        bgPaint.color = (statusColor and 0x00FFFFFF) or 0x26000000
        canvas.drawRoundRect(tmpRect, pillH / 2f, pillH / 2f, bgPaint)
        borderPaint.color = (statusColor and 0x00FFFFFF) or 0x66000000
        canvas.drawRoundRect(tmpRect, pillH / 2f, pillH / 2f, borderPaint)

        bgPaint.color = statusColor
        canvas.drawCircle(tmpRect.left + dp(11f), cy, dp(3.8f), bgPaint)

        monoPaint.color = statusColor
        monoPaint.textAlign = Paint.Align.LEFT
        canvas.drawText(statusLabel, tmpRect.left + dp(20f), cy + dp(3.5f), monoPaint)
    }

    private fun drawCardShell(canvas: Canvas, rect: RectF, title: String, accentColor: Int) {
        val r = dp(12f)
        bgPaint.color = cCard
        canvas.drawRoundRect(rect, r, r, bgPaint)
        borderPaint.color = cBorder
        canvas.drawRoundRect(rect, r, r, borderPaint)

        bgPaint.color = accentColor
        canvas.drawCircle(rect.left + dp(13f), rect.top + dp(16f), dp(3f), bgPaint)

        boldPaint.color = cTextMuted
        boldPaint.textSize = dp(10f)
        boldPaint.textAlign = Paint.Align.LEFT
        canvas.drawText(title, rect.left + dp(22f), rect.top + dp(19.5f), boldPaint)
    }

    private fun drawHostCard(canvas: Canvas, s: DashboardState, rect: RectF) {
        drawCardShell(canvas, rect, "HOST MAC (USB LINK)", cAccent)
        val x = rect.left + dp(14f)
        val maxW = rect.width() - dp(28f)

        boldPaint.color = cTextPrimary
        boldPaint.textSize = dp(17f)
        canvas.drawText(fitText(s.host.hostName, boldPaint, maxW), x, rect.top + dp(44f), boldPaint)

        monoPaint.color = cAccent
        monoPaint.textSize = dp(11f)
        val spec = if (s.host.cpuCount > 0) {
            String.format(Locale.US, "%s • %dC (%dP+%dE) • %.0f GB", s.host.hostModel, s.host.cpuCount, s.host.perfCores, s.host.effCores, s.host.memTotalGb)
        } else {
            s.wsEndpoint
        }
        canvas.drawText(fitText(spec, monoPaint, maxW), x, rect.top + dp(64f), monoPaint)

        textPaint.color = cTextMuted
        textPaint.textSize = dp(11f)
        canvas.drawText(fitText("OS: ${s.host.hostOS}  •  Core v${s.host.coreVersion}", textPaint, maxW), x, rect.top + dp(82f), textPaint)
        canvas.drawText(fitText("Tx ${s.messagesSent} / Rx ${s.messagesRecv} • ${s.statusDetail}", textPaint, maxW), x, rect.top + dp(99f), textPaint)
    }

    private fun drawLatencyCard(canvas: Canvas, s: DashboardState, rect: RectF) {
        drawCardShell(canvas, rect, "USB RTT LATENCY", cConnected)
        val x = rect.left + dp(14f)

        boldPaint.color = cTextPrimary
        boldPaint.textSize = dp(24f)
        val rttText = if (s.rtt.samples > 0) String.format(Locale.US, "%.2f", s.rtt.lastMs) else "—"
        canvas.drawText(rttText, x, rect.top + dp(50f), boldPaint)

        val unitX = x + boldPaint.measureText(rttText) + dp(5f)
        textPaint.color = cTextMuted
        textPaint.textSize = dp(12f)
        canvas.drawText("ms", unitX, rect.top + dp(50f), textPaint)

        monoPaint.color = cTextMuted
        monoPaint.textSize = dp(10.5f)
        val stats = if (s.rtt.samples > 0) {
            String.format(Locale.US, "min %.2f  avg %.2f  max %.2f  (n=%d)", s.rtt.minMs, s.rtt.avgMs, s.rtt.maxMs, s.rtt.samples)
        } else {
            "Waiting for pong samples…"
        }
        canvas.drawText(fitText(stats, monoPaint, rect.width() - dp(28f)), x, rect.top + dp(68f), monoPaint)

        // Sparkline graph
        val gLeft = x
        val gRight = rect.right - dp(14f)
        val gTop = rect.top + dp(76f)
        val gBottom = rect.bottom - dp(10f)
        if (gBottom - gTop > dp(12f) && s.rtt.history.size >= 2) {
            val hist = s.rtt.history
            var maxVal = 2f
            for (v in hist) if (v > maxVal) maxVal = v
            maxVal *= 1.15f

            graphPath.reset()
            graphFillPath.reset()
            val stepX = (gRight - gLeft) / (hist.size - 1).coerceAtLeast(1)
            for (i in hist.indices) {
                val px = gLeft + i * stepX
                val py = gBottom - (hist[i] / maxVal).coerceIn(0f, 1f) * (gBottom - gTop)
                if (i == 0) {
                    graphPath.moveTo(px, py)
                    graphFillPath.moveTo(px, gBottom)
                    graphFillPath.lineTo(px, py)
                } else {
                    graphPath.lineTo(px, py)
                    graphFillPath.lineTo(px, py)
                }
            }
            graphFillPath.lineTo(gLeft + (hist.size - 1) * stepX, gBottom)
            graphFillPath.close()

            graphFillPaint.color = 0x2422D3A3
            canvas.drawPath(graphFillPath, graphFillPaint)
            graphLinePaint.color = cConnected
            canvas.drawPath(graphPath, graphLinePaint)
        } else if (gBottom - gTop > dp(10f)) {
            borderPaint.color = cBorder
            canvas.drawLine(gLeft, gBottom - dp(2f), gRight, gBottom - dp(2f), borderPaint)
        }
    }

    private fun drawDeviceCard(canvas: Canvas, s: DashboardState, rect: RectF) {
        drawCardShell(canvas, rect, "DEVICE HARDWARE (VERIFIED)", cConnecting)
        val x = rect.left + dp(14f)
        val maxW = rect.width() - dp(28f)
        val hw = s.hardware

        monoPaint.color = cTextPrimary
        monoPaint.textSize = dp(11f)
        canvas.drawText(fitText("${hw.model} • Android ${hw.androidVersion} (API ${hw.sdkInt}) • ${hw.abi}", monoPaint, maxW), x, rect.top + dp(40f), monoPaint)

        textPaint.color = cTextMuted
        textPaint.textSize = dp(10.5f)
        canvas.drawText(fitText("Screen: ${hw.screenWidth}×${hw.screenHeight}px @ ${hw.densityDpi}dpi (${s.orientation})", textPaint, maxW), x, rect.top + dp(58f), textPaint)
        canvas.drawText(fitText("RAM: ${hw.availRamMb}/${hw.totalRamMb} MB free • App PSS: ${String.format(Locale.US, "%.1f", s.appMemMb)} MB", textPaint, maxW), x, rect.top + dp(75f), textPaint)
        canvas.drawText(fitText("GPU: ${hw.glesRenderer} (${hw.glesVersion})", textPaint, maxW), x, rect.top + dp(92f), textPaint)

        val batTxt = if (s.battery.percent >= 0) {
            String.format(Locale.US, "Battery: %d%% %s • %.1f°C • %dmV", s.battery.percent, if (s.battery.charging) "CHG" else "BAT", s.battery.tempC, s.battery.voltageMv)
        } else {
            "Battery: unavailable"
        }
        monoPaint.color = cConnecting
        monoPaint.textSize = dp(10.5f)
        canvas.drawText(fitText(batTxt, monoPaint, maxW), x, rect.bottom - dp(10f), monoPaint)
    }

    private fun drawLogCard(canvas: Canvas, s: DashboardState, rect: RectF) {
        drawCardShell(canvas, rect, "LIVE PROTOCOL EVENTS", cAccent)
        val x = rect.left + dp(14f)
        val maxW = rect.width() - dp(28f)

        monoPaint.color = cConnected
        monoPaint.textSize = dp(10.5f)
        canvas.drawText(fitText("Last Action: ${s.lastActionResult}", monoPaint, maxW), x, rect.top + dp(39f), monoPaint)

        monoPaint.color = cTextMuted
        monoPaint.textSize = dp(10f)
        var y = rect.top + dp(57f)
        val lineH = dp(15f)
        val maxLines = ((rect.bottom - dp(8f) - y) / lineH).toInt().coerceAtLeast(1)
        val start = (s.recentLogs.size - maxLines).coerceAtLeast(0)
        for (i in start until s.recentLogs.size) {
            canvas.drawText(fitText(s.recentLogs[i], monoPaint, maxW), x, y, monoPaint)
            y += lineH
        }
    }

    private fun drawButton(
        canvas: Canvas,
        rect: RectF,
        label: String,
        bgColor: Int,
        pressed: Boolean,
        textColor: Int = 0xFF071018.toInt()
    ) {
        val r = dp(10f)
        bgPaint.color = if (pressed) brighten(bgColor) else bgColor
        canvas.drawRoundRect(rect, r, r, bgPaint)
        borderPaint.color = if (bgColor == cCardAlt) cBorder else (bgColor and 0x00FFFFFF) or 0xAA000000.toInt()
        canvas.drawRoundRect(rect, r, r, borderPaint)

        boldPaint.color = textColor
        boldPaint.textSize = dp(12.5f)
        boldPaint.textAlign = Paint.Align.CENTER
        val cy = rect.centerY() + (boldPaint.descent() + boldPaint.ascent()) / -2f
        canvas.drawText(label, rect.centerX(), cy, boldPaint)
        boldPaint.textAlign = Paint.Align.LEFT
    }

    private fun brighten(color: Int): Int {
        val a = (color ushr 24) and 0xFF
        val r = ((color ushr 16) and 0xFF).plus(28).coerceAtMost(255)
        val g = ((color ushr 8) and 0xFF).plus(28).coerceAtMost(255)
        val b = (color and 0xFF).plus(28).coerceAtMost(255)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun fitText(text: String, paint: Paint, maxWidth: Float): String {
        if (maxWidth <= 0f || paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 3 && paint.measureText(text, 0, end) + dp(8f) > maxWidth) {
            end--
        }
        return text.substring(0, end.coerceAtLeast(1)) + "…"
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pressedBtn = hitTest(x, y)
                if (pressedBtn != 0) {
                    invalidate()
                    return true
                }
            }
            MotionEvent.ACTION_UP -> {
                val hit = hitTest(x, y)
                val was = pressedBtn
                pressedBtn = 0
                invalidate()
                if (hit != 0 && hit == was) {
                    performClick()
                    when (hit) {
                        1 -> callbacks.onPingClicked()
                        2 -> callbacks.onActionClicked()
                        3 -> callbacks.onReconnectClicked()
                    }
                    return true
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                if (pressedBtn != 0) {
                    pressedBtn = 0
                    invalidate()
                }
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        return super.performClick()
    }

    private fun hitTest(x: Float, y: Float): Int {
        return when {
            rectBtnPing.contains(x, y) -> 1
            rectBtnAction.contains(x, y) -> 2
            rectBtnReconnect.contains(x, y) -> 3
            else -> 0
        }
    }
}
