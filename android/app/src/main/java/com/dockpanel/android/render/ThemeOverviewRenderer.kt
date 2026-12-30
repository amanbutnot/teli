package com.dockpanel.android.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.SystemClock
import com.dockpanel.android.core.DashboardState
import com.dockpanel.android.theme.ThemeTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Hand-crafted, art-directed System Overview compositions — one COMPLETELY DISTINCT
 * layout per design system (NO shared 5-card bento template!).
 *
 * Each renderer returns interactive tap zones for cpu_detail, mem_detail, gpu_detail,
 * net_detail, and diagnostics, plus (for Liquid Glass) the exact optical glass RectFs.
 */
class ThemeOverviewRenderer(private val density: Float) {
    private fun dp(v: Float): Float = v * density

    private val timeFmt = SimpleDateFormat("HH:mm", Locale.US)
    private val dateFmt = SimpleDateFormat("EEE, MMM d", Locale.US)
    private val dateObj = Date()

    val cpuHit = RectF()
    val memHit = RectF()
    val gpuHit = RectF()
    val netHit = RectF()
    val thermHit = RectF()

    val glassRects = ArrayList<RectF>(4)
    val glassRadii = ArrayList<Float>(4)

    private val animCpu = AnimatedMetric(250L)
    private val animMem = AnimatedMetric(300L)
    private val animGpu = AnimatedMetric(250L)
    private val animTemp = AnimatedMetric(400L)
    private val shapePath = Path()
    private val clipPath = Path()

    fun updateMetrics(state: DashboardState?, reducedMotion: Boolean) {
        val m = state?.metrics ?: return
        if (m.cpu.available) animCpu.update(m.cpu.totalPct.toFloat(), reducedMotion)
        if (m.memory.available) animMem.update(m.memory.usedPct.toFloat(), reducedMotion)
        if (m.gpu.available && m.gpu.utilPct >= 0) animGpu.update(m.gpu.utilPct.toFloat(), reducedMotion)
        if (m.thermal.sensorsAvailable) animTemp.update(m.thermal.selectedCelsius.toFloat(), reducedMotion)
    }

    fun stepAnimations(): Boolean {
        val a = animCpu.step()
        val b = animMem.step()
        val c = animGpu.step()
        val d = animTemp.step()
        return a || b || c || d
    }

    fun computeGlassPanels(viewW: Float, viewH: Float, navBar: RectF, theme: ThemeTokens) {
        glassRects.clear()
        glassRadii.clear()
        if (!theme.glassEnabled) return

        // Restraint: ONLY 2 focused right-side optical lenses + 1 floating bottom nav capsule!
        val pad = dp(14f)
        val topY = dp(32f)
        val botY = navBar.top - dp(10f)
        val midX = viewW * 0.50f
        val lensGap = dp(10f)
        val memH = (botY - topY) * 0.44f

        glassRects.add(RectF(midX, topY, viewW - pad, topY + memH))
        glassRadii.add(dp(22f))

        glassRects.add(RectF(midX, topY + memH + lensGap, viewW - pad, botY))
        glassRadii.add(dp(22f))

        // Floating optical navigation capsule (inset cleanly from bottom & sides)
        val navCapW = min(viewW - dp(32f), dp(460f))
        val navCx = viewW * 0.5f
        glassRects.add(RectF(navCx - navCapW * 0.5f, navBar.top + dp(3f), navCx + navCapW * 0.5f, navBar.bottom - dp(5f)))
        glassRadii.add(dp(20f))
    }

    fun render(
        canvas: Canvas,
        p: Primitives,
        t: Typography,
        theme: ThemeTokens,
        state: DashboardState?,
        viewW: Float,
        viewH: Float,
        statusBottom: Float,
        navTop: Float
    ) {
        dateObj.time = System.currentTimeMillis()
        when (theme.style) {
            "expressive" -> renderExpressive(canvas, p, t, theme, state, viewW, statusBottom, navTop)
            "liquid_glass" -> renderLiquidGlass(canvas, p, t, theme, state, viewW, statusBottom, navTop)
            "nothing" -> renderNothing(canvas, p, t, theme, state, viewW, statusBottom, navTop)
            "neo_brutalism" -> renderNeoBrutalism(canvas, p, t, theme, state, viewW, statusBottom, navTop)
            "retro_terminal" -> renderRetroTerminal(canvas, p, t, theme, state, viewW, statusBottom, navTop)
            "minimal" -> renderMinimalMonochrome(canvas, p, t, theme, state, viewW, statusBottom, navTop)
            "maximalism" -> renderMaximalism(canvas, p, t, theme, state, viewW, statusBottom, navTop)
            else -> renderExpressive(canvas, p, t, theme, state, viewW, statusBottom, navTop)
        }
    }

    fun hitTest(x: Float, y: Float): String? {
        return when {
            cpuHit.contains(x, y) -> "cpu_detail"
            memHit.contains(x, y) -> "mem_detail"
            gpuHit.contains(x, y) -> "gpu_detail"
            netHit.contains(x, y) -> "net_detail"
            thermHit.contains(x, y) -> "gpu_detail"
            else -> null
        }
    }

    // ───────────────────────────────────────────────────────────────────────────
    // 1. MATERIAL 3 EXPRESSIVE — Sculptural Asymmetry (stadium hero + clock pill + circles + open wave)
    // ───────────────────────────────────────────────────────────────────────────
    private fun renderExpressive(canvas: Canvas, p: Primitives, t: Typography, theme: ThemeTokens, state: DashboardState?, w: Float, top: Float, bot: Float) {
        val m = state?.metrics
        val pad = dp(12f)
        val gap = dp(10f)
        val y0 = top + dp(4f)
        val y1 = bot - dp(8f)
        val h = y1 - y0
        val leftW = (w - pad * 2 - gap) * 0.48f

        // Left: Oversized expressive organic CPU pill/stadium container
        cpuHit.set(pad, y0, pad + leftW, y1)
        p.fillPaint.color = theme.cardColorAt(0)
        canvas.drawRoundRect(cpuHit, dp(36f), dp(36f), p.fillPaint)

        val cx = cpuHit.centerX()
        val cy = cpuHit.top + h * 0.42f
        val arcR = min(leftW * 0.34f, h * 0.32f)
        val cpuPct = if (animCpu.hasValue) animCpu.displayedValue else 0f
        p.drawArcGauge(canvas, cx, cy, arcR, cpuPct / 100f, theme.accent, p.withAlpha(theme.textPrimary, 24), 10f, rounded = true, startDeg = 135f, sweepDeg = 270f)

        val cpuTxt = if (animCpu.hasValue) String.format(Locale.US, "%.0f", cpuPct) else "—"
        t.configure(p.textPaint, theme.fontFamily, true, 52f, theme.textPrimary, Paint.Align.CENTER)
        canvas.drawText(cpuTxt, cx, t.baselineY(cy - dp(2f), p.textPaint), p.textPaint)
        t.configure(p.textPaint, theme.fontFamily, true, 10f, theme.accent, Paint.Align.CENTER)
        canvas.drawText("CPU %", cx, cy + arcR * 0.62f, p.textPaint)

        // Playful pill-shaped 10-core bars tucked inside bottom of stadium
        if (m?.cpu?.perCorePct?.isNotEmpty() == true) {
            p.tmpRect.set(cpuHit.left + dp(28f), y1 - dp(46f), cpuHit.right - dp(28f), y1 - dp(18f))
            p.drawBarChart(canvas, p.tmpRect, m.cpu.perCorePct, theme.accent, theme.success, p.withAlpha(theme.textPrimary, 20), m.cpu.effCores, 8f)
        }

        // Right column
        val rx = pad + leftW + gap
        val rw = w - pad - rx

        // Top-right: Integrated warm Clock Stadium Pill
        val clockH = h * 0.30f
        val clockRect = RectF(rx, y0, rx + rw, y0 + clockH)
        p.fillPaint.color = theme.cardColorAt(4)
        canvas.drawRoundRect(clockRect, clockH / 2f, clockH / 2f, p.fillPaint)
        t.configure(p.textPaint, theme.fontFamily, true, 36f, theme.textPrimary, Paint.Align.LEFT)
        canvas.drawText(timeFmt.format(dateObj), clockRect.left + dp(22f), t.baselineY(clockRect.centerY(), p.textPaint), p.textPaint)
        t.configure(p.textPaint, theme.fontFamily, false, 11f, theme.textSecondary, Paint.Align.RIGHT)
        canvas.drawText(dateFmt.format(dateObj).uppercase(Locale.US), clockRect.right - dp(22f), t.baselineY(clockRect.centerY(), p.textPaint), p.textPaint)

        // Mid-right: Borderless tonal Memory Capsule
        val memTop = clockRect.bottom + gap
        val memH = h * 0.25f
        memHit.set(rx, memTop, rx + rw, memTop + memH)
        p.fillPaint.color = theme.cardColorAt(1)
        canvas.drawRoundRect(memHit, dp(22f), dp(22f), p.fillPaint)
        val memPct = if (animMem.hasValue) animMem.displayedValue else 0f
        t.configure(p.textPaint, theme.fontFamily, true, 24f, theme.textPrimary, Paint.Align.LEFT)
        canvas.drawText(if (animMem.hasValue) String.format(Locale.US, "%.0f%%", memPct) else "—", rx + dp(18f), memTop + dp(28f), p.textPaint)
        t.configure(p.textPaint, theme.fontFamily, false, 10f, theme.textSecondary, Paint.Align.RIGHT)
        val totGb = (m?.memory?.totalBytes ?: 17179869184L) / 1073741824.0
        val usedGb = (m?.memory?.usedBytes ?: 0L) / 1073741824.0
        canvas.drawText(String.format(Locale.US, "Memory  %.1f / %.0f GB", usedGb, totGb), memHit.right - dp(18f), memTop + dp(26f), p.textPaint)
        if (m?.memory?.available == true && m.memory.totalBytes > 0) {
            val tot = m.memory.totalBytes.toFloat()
            p.tmpRect.set(rx + dp(18f), memHit.bottom - dp(21f), memHit.right - dp(18f), memHit.bottom - dp(10f))
            p.drawStackedBar(canvas, p.tmpRect, floatArrayOf(m.memory.wiredBytes / tot, m.memory.activeBytes / tot, m.memory.compressedBytes / tot), intArrayOf(theme.error, theme.accentSecondary, theme.warning), p.withAlpha(theme.textPrimary, 20), 6f)
        }

        // Bottom-right: Circular GPU + Soft Squircle Thermal + Open Borderless Network Wave
        val botTop = memHit.bottom + gap
        val botH = y1 - botTop
        val dSize = min(botH, rw * 0.30f)

        // GPU circle
        val gCx = rx + dSize * 0.5f
        val gCy = botTop + botH * 0.5f
        gpuHit.set(rx, botTop, rx + dSize, botTop + botH)
        p.fillPaint.color = theme.cardColorAt(2)
        canvas.drawCircle(gCx, gCy, dSize * 0.49f, p.fillPaint)
        t.configure(p.textPaint, theme.fontFamily, true, 22f, theme.textPrimary, Paint.Align.CENTER)
        canvas.drawText(if (animGpu.hasValue) String.format(Locale.US, "%.0f%%", animGpu.displayedValue) else "—", gCx, t.baselineY(gCy - dp(4f), p.textPaint), p.textPaint)
        t.configure(p.textPaint, theme.fontFamily, true, 8.5f, theme.success, Paint.Align.CENTER)
        canvas.drawText("GPU", gCx, gCy + dp(17f), p.textPaint)

        // Thermal rounded squircle
        val tLeft = rx + dSize + gap
        thermHit.set(tLeft, botTop, tLeft + dSize, botTop + botH)
        p.fillPaint.color = theme.cardColorAt(3)
        canvas.drawRoundRect(thermHit.left, gCy - dSize * 0.48f, thermHit.right, gCy + dSize * 0.48f, dp(18f), dp(18f), p.fillPaint)
        t.configure(p.textPaint, theme.fontFamily, true, 22f, theme.textPrimary, Paint.Align.CENTER)
        canvas.drawText(if (animTemp.hasValue) String.format(Locale.US, "%.0f°", animTemp.displayedValue) else "—", thermHit.centerX(), t.baselineY(gCy - dp(4f), p.textPaint), p.textPaint)
        t.configure(p.textPaint, theme.fontFamily, true, 8.5f, theme.warning, Paint.Align.CENTER)
        canvas.drawText("TEMP", thermHit.centerX(), gCy + dp(17f), p.textPaint)

        // Open borderless Network fluid wave
        val nLeft = thermHit.right + gap
        netHit.set(nLeft, botTop, rx + rw, y1)
        val down = m?.network?.let { formatShortRate(it.downBps) } ?: "—"
        t.configure(p.textPaint, theme.fontFamily, true, 16f, theme.textPrimary, Paint.Align.LEFT)
        canvas.drawText("↓ $down", nLeft + dp(4f), botTop + dp(20f), p.textPaint)
        val hist = m?.history?.netDown ?: FloatArray(0)
        p.tmpRect.set(nLeft + dp(4f), botTop + dp(30f), rx + rw - dp(2f), y1 - dp(6f))
        p.drawChart(canvas, p.tmpRect, hist, hist.size, theme.accentSecondary, "smooth_fill")
    }

    // ───────────────────────────────────────────────────────────────────────────
    // 2. LIQUID GLASS — macOS Tahoe Restraint (open canvas hero + ONLY 2 glass lenses + floating capsule)
    // ───────────────────────────────────────────────────────────────────────────
    private fun renderLiquidGlass(canvas: Canvas, p: Primitives, t: Typography, theme: ThemeTokens, state: DashboardState?, w: Float, top: Float, bot: Float) {
        val m = state?.metrics
        val fg = if (theme.glassBackground == "alpine_mist" || theme.glassBackground == "pastel_silk") 0xFF0E141C.toInt() else 0xFFFFFFFF.toInt()
        val fgSoft = p.withAlpha(fg, 175)
        val fgMute = p.withAlpha(fg, 118)

        // LEFT: COMPLETELY OPEN ATMOSPHERIC CANVAS (NO glass box wrapping hero text!)
        val lx = dp(24f)
        val leftRight = w * 0.46f
        cpuHit.set(lx, top + dp(8f), leftRight, bot - dp(12f))

        t.configure(p.textPaint, theme.fontFamily, false, 13f, fgSoft)
        canvas.drawText(dateFmt.format(dateObj) + "   •   " + timeFmt.format(dateObj), lx, top + dp(38f), p.textPaint)

        val cpuStr = if (animCpu.hasValue) String.format(Locale.US, "%.0f", animCpu.displayedValue) else "—"
        t.configure(p.textPaint, "sans-serif-light", false, 84f, fg)
        canvas.drawText(cpuStr, lx - dp(4f), top + dp(126f), p.textPaint)
        val uX = lx + p.textPaint.measureText(cpuStr)
        t.configure(p.textPaint, "sans-serif-light", false, 24f, fgSoft)
        canvas.drawText("%", uX, top + dp(104f), p.textPaint)

        t.configure(p.textPaint, theme.fontFamily, false, 10.5f, fgMute)
        val cpuSub = if (m?.cpu?.available == true) String.format(Locale.US, "CPU  •  %dE + %dP  •  Load %.1f", m.cpu.effCores, m.cpu.perfCores, m.cpu.load1) else "CPU  •  Connecting"
        canvas.drawText(cpuSub, lx, top + dp(152f), p.textPaint)

        // Whisper-clean minimal 10-core ticks directly over atmospheric canvas
        if (m?.cpu?.perCorePct?.isNotEmpty() == true) {
            p.tmpRect.set(lx, bot - dp(54f), leftRight - dp(12f), bot - dp(18f))
            p.drawBarChart(canvas, p.tmpRect, m.cpu.perCorePct, p.withAlpha(fg, 220), p.withAlpha(fg, 165), p.withAlpha(fg, 34), m.cpu.effCores, 4f)
        }

        // RIGHT: ONLY THE 2 INTENTIONAL OPTICAL GLASS LENSES (drawn by LiquidGlassView underneath!)
        if (glassRects.size >= 2) {
            val memR = glassRects[0]
            val telR = glassRects[1]
            memHit.set(memR)

            val pad = dp(20f)
            t.configure(p.textPaint, theme.fontFamily, false, 10f, fgMute)
            canvas.drawText("Unified Memory", memR.left + pad, memR.top + dp(28f), p.textPaint)
            t.configure(p.textPaint, theme.fontFamily, false, 10f, fgSoft, Paint.Align.RIGHT)
            val totGb = (m?.memory?.totalBytes ?: 17179869184L) / 1073741824.0
            val usedGb = (m?.memory?.usedBytes ?: 0L) / 1073741824.0
            canvas.drawText(String.format(Locale.US, "%.1f / %.0f GB", usedGb, totGb), memR.right - pad, memR.top + dp(28f), p.textPaint)

            t.configure(p.textPaint, "sans-serif-light", false, 44f, fg)
            canvas.drawText(if (animMem.hasValue) String.format(Locale.US, "%.0f%%", animMem.displayedValue) else "—", memR.left + pad, memR.top + dp(78f), p.textPaint)

            if (m?.memory?.available == true && m.memory.totalBytes > 0) {
                p.tmpRect.set(memR.left + pad, memR.bottom - dp(26f), memR.right - pad, memR.bottom - dp(18f))
                p.drawProgressBar(canvas, p.tmpRect.left, p.tmpRect.top, p.tmpRect.right, p.tmpRect.bottom, (m.memory.usedPct / 100.0).toFloat(), p.withAlpha(fg, 225), p.withAlpha(fg, 38), 4f)
            }

            // Lens 2: Clean 3-column hairline-divided Telemetry Lens (GPU | NET | TEMP)
            val colW = telR.width() / 3f
            gpuHit.set(telR.left, telR.top, telR.left + colW, telR.bottom)
            netHit.set(telR.left + colW, telR.top, telR.left + colW * 2, telR.bottom)
            thermHit.set(telR.left + colW * 2, telR.top, telR.right, telR.bottom)

            p.strokePaint.style = Paint.Style.STROKE
            p.strokePaint.strokeWidth = dp(0.8f)
            p.strokePaint.color = p.withAlpha(fg, 38)
            canvas.drawLine(telR.left + colW, telR.top + dp(22f), telR.left + colW, telR.bottom - dp(22f), p.strokePaint)
            canvas.drawLine(telR.left + colW * 2, telR.top + dp(22f), telR.left + colW * 2, telR.bottom - dp(22f), p.strokePaint)

            drawGlassMetricCol(canvas, p, t, gpuHit, "GPU", if (animGpu.hasValue) String.format(Locale.US, "%.0f%%", animGpu.displayedValue) else "—", "M4", fg, fgMute)
            val dRate = m?.network?.let { formatShortRate(it.downBps) } ?: "—"
            val uRate = m?.network?.let { formatShortRate(it.upBps) } ?: "—"
            drawGlassMetricCol(canvas, p, t, netHit, "NET", "↓ $dRate", "↑ $uRate", fg, fgMute)
            drawGlassMetricCol(canvas, p, t, thermHit, "TEMP", if (animTemp.hasValue) String.format(Locale.US, "%.0f°", animTemp.displayedValue) else "—", m?.thermal?.pressureLabel?.lowercase(Locale.US) ?: "nominal", fg, fgMute)
        }
    }

    private fun drawGlassMetricCol(canvas: Canvas, p: Primitives, t: Typography, rect: RectF, label: String, valStr: String, sub: String, fg: Int, mute: Int) {
        val cx = rect.centerX()
        t.configure(p.textPaint, "sans-serif", false, 9.5f, mute, Paint.Align.CENTER)
        canvas.drawText(label, cx, rect.top + dp(34f), p.textPaint)
        t.configure(p.textPaint, "sans-serif-light", false, 24f, fg, Paint.Align.CENTER)
        canvas.drawText(valStr, cx, t.baselineY(rect.centerY() + dp(4f), p.textPaint), p.textPaint)
        t.configure(p.textPaint, "sans-serif", false, 9f, mute, Paint.Align.CENTER)
        canvas.drawText(sub, cx, rect.bottom - dp(24f), p.textPaint)
    }

    // ───────────────────────────────────────────────────────────────────────────
    // 3. NOTHING OS — Braun / Pocket Hardware Instrument (giant dotted radial dial + red interrupt)
    // ───────────────────────────────────────────────────────────────────────────
    private fun renderNothing(canvas: Canvas, p: Primitives, t: Typography, theme: ThemeTokens, state: DashboardState?, w: Float, top: Float, bot: Float) {
        val m = state?.metrics
        val pad = dp(12f)
        val gap = dp(10f)
        val y0 = top + dp(4f)
        val y1 = bot - dp(8f)
        val h = y1 - y0
        val leftW = (w - pad * 2 - gap) * 0.48f

        // Left: Giant Radial Dotted CPU Instrument Dial
        cpuHit.set(pad, y0, pad + leftW, y1)
        p.fillPaint.color = theme.surface
        canvas.drawRoundRect(cpuHit, dp(22f), dp(22f), p.fillPaint)
        p.strokePaint.style = Paint.Style.STROKE; p.strokePaint.strokeWidth = dp(1f); p.strokePaint.color = theme.border
        canvas.drawRoundRect(cpuHit, dp(22f), dp(22f), p.strokePaint)

        val cx = cpuHit.centerX()
        val cy = cpuHit.top + h * 0.44f
        val r = min(leftW * 0.36f, h * 0.34f)
        val dots = 28
        val cpuFrac = (if (animCpu.hasValue) animCpu.displayedValue else 0f) / 100f
        val litCount = (cpuFrac * dots).toInt().coerceIn(0, dots)
        for (i in 0 until dots) {
            val ang = Math.toRadians((135.0 + 270.0 * (i.toDouble() / (dots - 1))))
            val dx = cx + cos(ang).toFloat() * r
            val dy = cy + sin(ang).toFloat() * r
            p.fillPaint.color = when {
                i == litCount && litCount > 0 -> theme.accent // Single signature red interrupt dot!
                i < litCount -> theme.textPrimary
                else -> p.withAlpha(theme.textMuted, 65)
            }
            canvas.drawCircle(dx, dy, dp(if (i == litCount && litCount > 0) 3.4f else 2.2f), p.fillPaint)
        }
        val cpuTxt = if (animCpu.hasValue) String.format(Locale.US, "%.0f", animCpu.displayedValue) else "—"
        val tw = DotMatrixFont.measureWidth(cpuTxt, dp(34f) / 7f)
        DotMatrixFont.drawText(canvas, cpuTxt, cx - tw / 2f, cy - dp(19f), dp(34f), theme.textPrimary, p.withAlpha(theme.textMuted, 28), p.fillPaint)
        t.configure(p.textPaint, theme.monoFamily, true, 8.5f, theme.textMuted, Paint.Align.CENTER)
        canvas.drawText("CPU UTIL %", cx, cy + dp(28f), p.textPaint)

        // Clean 10-core dotted matrix bar
        if (m?.cpu?.perCorePct?.isNotEmpty() == true) {
            p.tmpRect.set(cpuHit.left + dp(22f), y1 - dp(40f), cpuHit.right - dp(22f), y1 - dp(14f))
            p.drawBarChart(canvas, p.tmpRect, m.cpu.perCorePct, theme.accent, theme.textPrimary, p.withAlpha(theme.textMuted, 35), m.cpu.effCores, 1f)
        }

        // Right column: 2-up stark circular/square dials + bottom industrial strip
        val rx = pad + leftW + gap
        val rw = w - pad - rx
        val topH = h * 0.56f
        val dW = (rw - gap) / 2f

        // Memory Circular Hardware Tile
        memHit.set(rx, y0, rx + dW, y0 + topH)
        p.fillPaint.color = theme.surface
        canvas.drawRoundRect(memHit, dp(22f), dp(22f), p.fillPaint)
        p.strokePaint.style = Paint.Style.STROKE; p.strokePaint.color = theme.border
        canvas.drawRoundRect(memHit, dp(22f), dp(22f), p.strokePaint)
        val mcX = memHit.centerX(); val mcY = memHit.centerY() - dp(6f)
        p.drawArcGauge(canvas, mcX, mcY, min(dW, topH) * 0.34f, (if (animMem.hasValue) animMem.displayedValue else 0f) / 100f, theme.textPrimary, p.withAlpha(theme.textMuted, 50), 4.5f, false, 135f, 270f)
        val mTxt = if (animMem.hasValue) String.format(Locale.US, "%.0f", animMem.displayedValue) else "—"
        val mtw = DotMatrixFont.measureWidth(mTxt, dp(20f) / 7f)
        DotMatrixFont.drawText(canvas, mTxt, mcX - mtw / 2f, mcY - dp(10f), dp(20f), theme.textPrimary, 0, p.fillPaint)
        t.configure(p.textPaint, theme.monoFamily, true, 8.2f, theme.textMuted, Paint.Align.CENTER)
        canvas.drawText("MEM %", mcX, memHit.bottom - dp(14f), p.textPaint)

        // Thermal Tile (explicitly reset strokePaint after drawArcGauge!)
        thermHit.set(rx + dW + gap, y0, rx + rw, y0 + topH)
        p.fillPaint.color = theme.surface
        canvas.drawRoundRect(thermHit, dp(22f), dp(22f), p.fillPaint)
        p.strokePaint.style = Paint.Style.STROKE; p.strokePaint.strokeWidth = dp(1f); p.strokePaint.color = theme.border
        canvas.drawRoundRect(thermHit, dp(22f), dp(22f), p.strokePaint)
        val tmpStr = if (animTemp.hasValue) String.format(Locale.US, "%.0f°", animTemp.displayedValue) else "—"
        val ttw = DotMatrixFont.measureWidth(tmpStr, dp(26f) / 7f)
        DotMatrixFont.drawText(canvas, tmpStr, thermHit.centerX() - ttw / 2f, thermHit.centerY() - dp(18f), dp(26f), theme.textPrimary, p.withAlpha(theme.textMuted, 28), p.fillPaint)
        // Red interrupt dot for active live sensor
        p.fillPaint.color = theme.accent
        canvas.drawCircle(thermHit.right - dp(16f), thermHit.top + dp(16f), dp(3.5f), p.fillPaint)
        t.configure(p.textPaint, theme.monoFamily, true, 8.2f, theme.textMuted, Paint.Align.CENTER)
        canvas.drawText("SOC TEMP", thermHit.centerX(), thermHit.bottom - dp(14f), p.textPaint)

        // Bottom-right industrial telemetry strip (GPU + NET)
        val bTop = y0 + topH + gap
        gpuHit.set(rx, bTop, rx + rw * 0.42f, y1)
        netHit.set(rx + rw * 0.42f + gap, bTop, rx + rw, y1)
        p.strokePaint.style = Paint.Style.STROKE; p.strokePaint.strokeWidth = dp(1f); p.strokePaint.color = theme.border
        p.fillPaint.color = theme.surface
        canvas.drawRoundRect(gpuHit, dp(16f), dp(16f), p.fillPaint); canvas.drawRoundRect(gpuHit, dp(16f), dp(16f), p.strokePaint)
        canvas.drawRoundRect(netHit, dp(16f), dp(16f), p.fillPaint); canvas.drawRoundRect(netHit, dp(16f), dp(16f), p.strokePaint)

        t.configure(p.textPaint, theme.monoFamily, true, 8.2f, theme.textMuted)
        canvas.drawText("GPU", gpuHit.left + dp(14f), gpuHit.top + dp(20f), p.textPaint)
        val gStr = if (animGpu.hasValue) String.format(Locale.US, "%.0f%%", animGpu.displayedValue) else "—"
        t.configure(p.textPaint, theme.monoFamily, true, 24f, theme.textPrimary)
        canvas.drawText(gStr, gpuHit.left + dp(14f), gpuHit.bottom - dp(20f), p.textPaint)

        t.configure(p.textPaint, theme.monoFamily, true, 8.2f, theme.textMuted)
        canvas.drawText("NETWORK", netHit.left + dp(14f), netHit.top + dp(20f), p.textPaint)
        t.configure(p.textPaint, theme.monoFamily, true, 12f, theme.textPrimary)
        canvas.drawText("↓ ${m?.network?.let { formatShortRate(it.downBps) } ?: "—"}", netHit.left + dp(14f), netHit.centerY() + dp(10f), p.textPaint)
        t.configure(p.textPaint, theme.monoFamily, false, 10f, theme.textSecondary)
        canvas.drawText("↑ ${m?.network?.let { formatShortRate(it.upBps) } ?: "—"}", netHit.left + dp(14f), netHit.bottom - dp(16f), p.textPaint)
    }

    // ───────────────────────────────────────────────────────────────────────────
    // 4. NEO BRUTALISM — Print Zine Editorial Poster (giant yellow slab + black ticker + hard shadows)
    // ───────────────────────────────────────────────────────────────────────────
    private fun renderNeoBrutalism(canvas: Canvas, p: Primitives, t: Typography, theme: ThemeTokens, state: DashboardState?, w: Float, top: Float, bot: Float) {
        val m = state?.metrics
        val pad = dp(10f)
        val gap = dp(10f)
        val off = dp(4f)
        val y0 = top + dp(4f)
        val y1 = bot - dp(10f)
        val h = y1 - y0
        val leftW = (w - pad * 2 - gap) * 0.52f

        // Left: Giant Yellow CPU Poster Slab with Black Ticker Ribbon
        cpuHit.set(pad, y0, pad + leftW, y1)
        drawBrutalBox(canvas, p, cpuHit, theme.cardColorAt(0), theme.hardShadowColor, theme.border, off)

        val tickerH = dp(28f)
        p.fillPaint.color = 0xFF000000.toInt()
        canvas.drawRect(cpuHit.left, cpuHit.bottom - tickerH, cpuHit.right, cpuHit.bottom, p.fillPaint)
        t.configure(p.textPaint, theme.monoFamily, true, 9.5f, 0xFFFFD84D.toInt())
        val tickTxt = if (m?.cpu?.available == true) String.format(Locale.US, "M4  %dE+%dP  •  LOAD %.1f  •  %s", m.cpu.effCores, m.cpu.perfCores, m.cpu.load1, timeFmt.format(dateObj)) else "M4 TELEMETRY"
        canvas.drawText(tickTxt, cpuHit.left + dp(12f), t.baselineY(cpuHit.bottom - tickerH / 2f, p.textPaint), p.textPaint)

        // Rotated punchy stamp badge top-right of slab
        p.fillPaint.color = 0xFFFF5E5B.toInt()
        p.tmpRect.set(cpuHit.right - dp(72f), cpuHit.top + dp(14f), cpuHit.right - dp(14f), cpuHit.top + dp(38f))
        canvas.drawRect(p.tmpRect, p.fillPaint)
        p.strokePaint.style = Paint.Style.STROKE; p.strokePaint.strokeWidth = dp(2f); p.strokePaint.color = 0xFF000000.toInt()
        canvas.drawRect(p.tmpRect, p.strokePaint)
        t.configure(p.textPaint, theme.monoFamily, true, 9.5f, 0xFF000000.toInt(), Paint.Align.CENTER)
        canvas.drawText("CPU!", p.tmpRect.centerX(), t.baselineY(p.tmpRect.centerY(), p.textPaint), p.textPaint)

        val cpuTxt = if (animCpu.hasValue) String.format(Locale.US, "%.0f", animCpu.displayedValue) else "—"
        t.configure(p.textPaint, theme.fontFamily, true, 78f, 0xFF0A0A0A.toInt())
        canvas.drawText(cpuTxt, cpuHit.left + dp(16f), cpuHit.top + dp(86f), p.textPaint)
        val pctX = cpuHit.left + dp(20f) + p.textPaint.measureText(cpuTxt)
        t.configure(p.textPaint, theme.fontFamily, true, 28f, 0xFF0A0A0A.toInt())
        canvas.drawText("%", pctX, cpuHit.top + dp(56f), p.textPaint)

        val cTop = cpuHit.top + dp(104f)
        if (cpuHit.bottom - tickerH - dp(12f) - cTop > dp(22f)) {
            p.tmpRect.set(cpuHit.left + dp(14f), cTop, cpuHit.right - dp(14f), cpuHit.bottom - tickerH - dp(12f))
            val hist = m?.history?.cpu ?: FloatArray(0)
            p.drawChart(canvas, p.tmpRect, hist, hist.size, 0xFF000000.toInt(), "brutal_thick")
        }

        // Right column: Chunky Lavender Memory + Split Mint GPU / Coral Temp + Sky Network strip
        val rx = pad + leftW + gap
        val rw = w - pad - rx
        val memH = h * 0.40f
        memHit.set(rx, y0, rx + rw, y0 + memH)
        drawBrutalBox(canvas, p, memHit, theme.cardColorAt(1), theme.hardShadowColor, theme.border, off)
        t.configure(p.textPaint, theme.monoFamily, true, 10f, 0xFF0A0A0A.toInt())
        canvas.drawText("MEMORY", memHit.left + dp(14f), memHit.top + dp(22f), p.textPaint)
        t.configure(p.textPaint, theme.fontFamily, true, 40f, 0xFF0A0A0A.toInt())
        canvas.drawText(if (animMem.hasValue) String.format(Locale.US, "%.0f%%", animMem.displayedValue) else "—", memHit.left + dp(14f), memHit.top + dp(62f), p.textPaint)
        if (m?.memory?.available == true && m.memory.totalBytes > 0) {
            val tot = m.memory.totalBytes.toFloat()
            p.tmpRect.set(memHit.left + dp(14f), memHit.bottom - dp(28f), memHit.right - dp(14f), memHit.bottom - dp(12f))
            p.drawStackedBar(canvas, p.tmpRect, floatArrayOf(m.memory.wiredBytes / tot, m.memory.activeBytes / tot, m.memory.compressedBytes / tot), intArrayOf(0xFFFF5E5B.toInt(), 0xFF000000.toInt(), 0xFFFFD84D.toInt()), 0xFFFFFFFF.toInt(), 0f)
            p.strokePaint.style = Paint.Style.STROKE; p.strokePaint.strokeWidth = dp(2f); p.strokePaint.color = 0xFF000000.toInt()
            canvas.drawRect(p.tmpRect, p.strokePaint)
        }

        // Bottom-right split Mint GPU + Coral TMP
        val rMidTop = memHit.bottom + gap
        val splitH = h * 0.34f
        val halfW = (rw - gap) / 2f
        gpuHit.set(rx, rMidTop, rx + halfW, rMidTop + splitH)
        thermHit.set(rx + halfW + gap, rMidTop, rx + rw, rMidTop + splitH)
        drawBrutalBox(canvas, p, gpuHit, theme.cardColorAt(2), theme.hardShadowColor, theme.border, off)
        drawBrutalBox(canvas, p, thermHit, theme.cardColorAt(4), theme.hardShadowColor, theme.border, off)

        t.configure(p.textPaint, theme.monoFamily, true, 9.5f, 0xFF0A0A0A.toInt())
        canvas.drawText("GPU", gpuHit.left + dp(12f), gpuHit.top + dp(20f), p.textPaint)
        t.configure(p.textPaint, theme.fontFamily, true, 32f, 0xFF0A0A0A.toInt())
        canvas.drawText(if (animGpu.hasValue) String.format(Locale.US, "%.0f%%", animGpu.displayedValue) else "—", gpuHit.left + dp(12f), gpuHit.bottom - dp(18f), p.textPaint)

        t.configure(p.textPaint, theme.monoFamily, true, 9.5f, 0xFF0A0A0A.toInt())
        canvas.drawText("TEMP", thermHit.left + dp(12f), thermHit.top + dp(20f), p.textPaint)
        t.configure(p.textPaint, theme.fontFamily, true, 32f, 0xFF0A0A0A.toInt())
        canvas.drawText(if (animTemp.hasValue) String.format(Locale.US, "%.0f°", animTemp.displayedValue) else "—", thermHit.left + dp(12f), thermHit.bottom - dp(18f), p.textPaint)

        // Bottom Sky Network Banner
        val netTop = gpuHit.bottom + gap
        netHit.set(rx, netTop, rx + rw, y1)
        drawBrutalBox(canvas, p, netHit, theme.cardColorAt(3), theme.hardShadowColor, theme.border, off)
        val dn = m?.network?.let { formatShortRate(it.downBps) } ?: "—"
        val up = m?.network?.let { formatShortRate(it.upBps) } ?: "—"
        t.configure(p.textPaint, theme.monoFamily, true, 12.5f, 0xFF0A0A0A.toInt())
        canvas.drawText("NET  ↓ $dn   ↑ $up", netHit.left + dp(14f), t.baselineY(netHit.centerY(), p.textPaint), p.textPaint)
    }

    private fun drawBrutalBox(canvas: Canvas, p: Primitives, rect: RectF, fill: Int, shadow: Int, border: Int, off: Float) {
        p.tmpRect.set(rect.left + off, rect.top + off, rect.right + off, rect.bottom + off)
        p.fillPaint.color = shadow
        canvas.drawRect(p.tmpRect, p.fillPaint)
        p.fillPaint.color = fill
        canvas.drawRect(rect, p.fillPaint)
        p.strokePaint.style = Paint.Style.STROKE
        p.strokePaint.strokeWidth = dp(2.4f)
        p.strokePaint.color = border
        canvas.drawRect(rect, p.strokePaint)
    }

    // ───────────────────────────────────────────────────────────────────────────
    // 5. RETRO TERMINAL — ONE Unified VT100 / Unix `htop` Phosphor Screen (ZERO floating cards!)
    // ───────────────────────────────────────────────────────────────────────────
    private fun renderRetroTerminal(canvas: Canvas, p: Primitives, t: Typography, theme: ThemeTokens, state: DashboardState?, w: Float, top: Float, bot: Float) {
        val m = state?.metrics
        val pad = dp(14f)
        val fg = theme.textPrimary
        val mid = theme.textSecondary
        val dim = theme.textMuted

        // Inverted classic top Unix status bar
        val hdrH = dp(22f)
        p.fillPaint.color = fg
        canvas.drawRect(pad, top + dp(4f), w - pad, top + dp(4f) + hdrH, p.fillPaint)
        t.configure(p.textPaint, theme.monoFamily, true, 10f, theme.background)
        val host = state?.host?.hostName?.replace("’s ", "-")?.replace(" ", "-")?.lowercase(Locale.US) ?: "mac-mini"
        val loadStr = m?.cpu?.let { String.format(Locale.US, "%.2f", it.load1) } ?: "0.00"
        canvas.drawText(" DOCKPANEL://SYS  $host  |  load $loadStr  |  ${timeFmt.format(dateObj)}", pad + dp(6f), t.baselineY(top + dp(4f) + hdrH / 2f, p.textPaint), p.textPaint)

        var y = top + dp(46f)
        val lh = dp(16f)

        // CPU meter row
        val cpuPct = if (animCpu.hasValue) animCpu.displayedValue else 0f
        cpuHit.set(pad, y - dp(12f), w - pad, y + lh * 5 + dp(6f))
        t.configure(p.textPaint, theme.monoFamily, true, 11.5f, fg)
        canvas.drawText(String.format(Locale.US, "CPU  %s  %5.1f%%   USR:%2.0f  SYS:%2.0f", asciiBar(cpuPct / 100f, 24), cpuPct, m?.cpu?.userPct ?: 0.0, m?.cpu?.systemPct ?: 0.0), pad + dp(2f), y, p.textPaint)
        y += lh + dp(4f)

        // Dual-column authentic 10-core `htop` bars (c00..c09)
        val cores = m?.cpu?.perCorePct ?: FloatArray(0)
        val half = (cores.size + 1) / 2
        val col2X = w * 0.51f
        for (i in 0 until min(half, 5)) {
            val vL = cores[i]
            t.configure(p.textPaint, theme.monoFamily, false, 10f, if (i < (m?.cpu?.effCores ?: 6)) mid else fg)
            canvas.drawText(String.format(Locale.US, "c%02d %s %4.0f%%", i, asciiBar(vL / 100f, 16), vL), pad + dp(6f), y, p.textPaint)
            val rIdx = i + half
            if (rIdx < cores.size) {
                val vR = cores[rIdx]
                t.configure(p.textPaint, theme.monoFamily, false, 10f, if (rIdx < (m?.cpu?.effCores ?: 6)) mid else fg)
                canvas.drawText(String.format(Locale.US, "c%02d %s %4.0f%%", rIdx, asciiBar(vR / 100f, 16), vR), col2X, y, p.textPaint)
            }
            y += lh
        }

        // Hairline separator
        y += dp(4f)
        p.strokePaint.style = Paint.Style.STROKE; p.strokePaint.strokeWidth = dp(1f); p.strokePaint.color = dim
        canvas.drawLine(pad, y, w - pad, y, p.strokePaint)
        y += dp(18f)

        // Memory row
        val memPct = if (animMem.hasValue) animMem.displayedValue else 0f
        memHit.set(pad, y - dp(12f), w - pad, y + dp(12f))
        t.configure(p.textPaint, theme.monoFamily, true, 11.5f, fg)
        val uGb = (m?.memory?.usedBytes ?: 0L) / 1073741824.0
        val tGb = (m?.memory?.totalBytes ?: 17179869184L) / 1073741824.0
        val swGb = (m?.memory?.swapUsedBytes ?: 0L) / 1073741824.0
        canvas.drawText(String.format(Locale.US, "MEM  %s  %5.1f%%  %.1f/%.0fG  SWP %.1fG", asciiBar(memPct / 100f, 20), memPct, uGb, tGb, swGb), pad + dp(2f), y, p.textPaint)
        y += lh + dp(6f)

        // GPU + Thermal row
        val gpuPct = if (animGpu.hasValue) animGpu.displayedValue else 0f
        gpuHit.set(pad, y - dp(12f), w * 0.55f, y + dp(12f))
        thermHit.set(w * 0.55f, y - dp(12f), w - pad, y + dp(12f))
        canvas.drawText(String.format(Locale.US, "GPU  %s  %5.1f%%  M4", asciiBar(gpuPct / 100f, 16), gpuPct), pad + dp(2f), y, p.textPaint)
        canvas.drawText(String.format(Locale.US, "TMP  %4.1fC  [%s]", if (animTemp.hasValue) animTemp.displayedValue else 0f, m?.thermal?.pressureLabel ?: "NOMINAL"), col2X, y, p.textPaint)
        y += lh + dp(6f)

        // Network row
        netHit.set(pad, y - dp(12f), w - pad, bot - dp(10f))
        val dStr = m?.network?.let { formatShortRate(it.downBps) } ?: "—"
        val uStr = m?.network?.let { formatShortRate(it.upBps) } ?: "—"
        t.configure(p.textPaint, theme.monoFamily, false, 11f, mid)
        canvas.drawText(String.format(Locale.US, "NET  %-4s  RX %-10s  TX %-10s", m?.network?.iface ?: "en1", dStr, uStr), pad + dp(2f), y, p.textPaint)

        // Bottom full-width ASCII block history trace
        val histTop = y + dp(16f)
        if (bot - dp(12f) - histTop > dp(24f)) {
            p.tmpRect.set(pad + dp(2f), histTop, w - pad - dp(2f), bot - dp(12f))
            val hist = m?.history?.cpu ?: FloatArray(0)
            p.drawChart(canvas, p.tmpRect, hist, hist.size, fg, "ascii_bar")
        }
    }

    private fun asciiBar(frac: Float, slots: Int): String {
        val lit = (frac.coerceIn(0f, 1f) * slots).toInt()
        val sb = StringBuilder(slots + 2)
        sb.append('[')
        for (i in 0 until slots) sb.append(if (i < lit) '|' else '·')
        sb.append(']')
        return sb.toString()
    }

    // ───────────────────────────────────────────────────────────────────────────
    // 6. MINIMAL MONOCHROME — Dieter Rams / Swiss International Typographic Style (ZERO boxes!)
    // ───────────────────────────────────────────────────────────────────────────
    private fun renderMinimalMonochrome(canvas: Canvas, p: Primitives, t: Typography, theme: ThemeTokens, state: DashboardState?, w: Float, top: Float, bot: Float) {
        val m = state?.metrics
        val pad = dp(24f)
        val fg = theme.textPrimary
        val sec = theme.textSecondary
        val mute = theme.textMuted

        val splitX = w * 0.46f
        val railY = bot - dp(66f)

        // Whisper-thin architectural grid hairlines (ZERO boxes, ZERO dots!)
        p.strokePaint.style = Paint.Style.STROKE
        p.strokePaint.strokeWidth = dp(0.8f)
        p.strokePaint.color = theme.border
        canvas.drawLine(splitX, top + dp(24f), splitX, railY - dp(18f), p.strokePaint)
        canvas.drawLine(pad, railY, w - pad, railY, p.strokePaint)

        // Left: Commanding Swiss light-weight Clock
        t.configure(p.textPaint, "sans-serif-light", false, 70f, fg)
        canvas.drawText(timeFmt.format(dateObj), pad, top + dp(112f), p.textPaint)
        t.configure(p.textPaint, theme.fontFamily, false, 10.5f, mute)
        canvas.drawText(dateFmt.format(dateObj).uppercase(Locale.US) + "   ·   " + (state?.host?.hostName ?: "MAC MINI").uppercase(Locale.US), pad + dp(2f), top + dp(140f), p.textPaint)

        // Right: Massive airy CPU figure + whisper-thin hairline trace
        cpuHit.set(splitX, top, w, railY)
        val rx = splitX + dp(28f)
        t.configure(p.textPaint, theme.fontFamily, false, 9.5f, mute)
        canvas.drawText("PROCESSOR", rx, top + dp(46f), p.textPaint)
        val cpuTxt = if (animCpu.hasValue) String.format(Locale.US, "%.0f", animCpu.displayedValue) else "—"
        t.configure(p.textPaint, "sans-serif-light", false, 68f, fg)
        canvas.drawText(cpuTxt, rx - dp(2f), top + dp(112f), p.textPaint)
        val ux = rx + p.textPaint.measureText(cpuTxt) + dp(2f)
        t.configure(p.textPaint, "sans-serif-light", false, 20f, sec)
        canvas.drawText("%", ux, top + dp(88f), p.textPaint)

        p.tmpRect.set(rx, top + dp(132f), w - pad, railY - dp(24f))
        val hist = m?.history?.cpu ?: FloatArray(0)
        p.drawChart(canvas, p.tmpRect, hist, hist.size, fg, "minimal_thin")

        // Bottom: Serene 4-column typographic baseline rail
        val colW = (w - pad * 2) / 4f
        memHit.set(pad, railY, pad + colW, bot)
        gpuHit.set(pad + colW, railY, pad + colW * 2, bot)
        netHit.set(pad + colW * 2, railY, pad + colW * 3, bot)
        thermHit.set(pad + colW * 3, railY, w - pad, bot)

        val lY = railY + dp(22f)
        val vY = railY + dp(48f)
        drawMinimalCol(canvas, p, t, pad, lY, vY, "MEMORY", if (animMem.hasValue) String.format(Locale.US, "%.0f%%", animMem.displayedValue) else "—", fg, mute)
        drawMinimalCol(canvas, p, t, pad + colW, lY, vY, "GPU", if (animGpu.hasValue) String.format(Locale.US, "%.0f%%", animGpu.displayedValue) else "—", fg, mute)
        drawMinimalCol(canvas, p, t, pad + colW * 2, lY, vY, "NETWORK", "↓ ${m?.network?.let { formatShortRate(it.downBps) } ?: "—"}", fg, mute)
        drawMinimalCol(canvas, p, t, pad + colW * 3, lY, vY, "THERMAL", if (animTemp.hasValue) String.format(Locale.US, "%.0f°C", animTemp.displayedValue) else "—", fg, mute)
    }

    private fun drawMinimalCol(canvas: Canvas, p: Primitives, t: Typography, x: Float, lY: Float, vY: Float, label: String, value: String, fg: Int, mute: Int) {
        t.configure(p.textPaint, "sans-serif", false, 8.5f, mute)
        canvas.drawText(label, x, lY, p.textPaint)
        t.configure(p.textPaint, "sans-serif-light", false, 22f, fg)
        canvas.drawText(value, x, vY, p.textPaint)
    }

    // ───────────────────────────────────────────────────────────────────────────
    // 7. MAXIMALISM — Composed Editorial Graphic Poster Spread (layered planes + M4 stamp + checker ribbon)
    // ───────────────────────────────────────────────────────────────────────────
    private fun renderMaximalism(canvas: Canvas, p: Primitives, t: Typography, theme: ThemeTokens, state: DashboardState?, w: Float, top: Float, bot: Float) {
        val m = state?.metrics
        val y0 = top + dp(4f)
        val y1 = bot - dp(8f)

        // Selective intentional checkerboard vertical ribbon on far left (14 dp wide — NOT whole screen!)
        val ribW = dp(16f)
        val sq = dp(8f)
        var ry = y0
        var ri = 0
        while (ry < y1) {
            for (ci in 0..1) {
                p.fillPaint.color = if ((ri + ci) % 2 == 0) 0xFF0B0B10.toInt() else 0xFFFFF4D6.toInt()
                canvas.drawRect(ci * sq, ry, (ci + 1) * sq, min(ry + sq, y1), p.fillPaint)
            }
            ry += sq; ri++
        }

        // Bold diagonal cream editorial plane behind CPU hero
        shapePath.reset()
        shapePath.moveTo(ribW + dp(10f), y0 + dp(10f))
        shapePath.lineTo(w * 0.54f, y0 + dp(10f))
        shapePath.lineTo(w * 0.48f, y1 - dp(6f))
        shapePath.lineTo(ribW + dp(10f), y1 - dp(6f))
        shapePath.close()
        // Hot pink offset shadow
        canvas.save(); canvas.translate(dp(6f), dp(6f))
        p.fillPaint.color = theme.hardShadowColor
        canvas.drawPath(shapePath, p.fillPaint)
        canvas.restore()
        p.fillPaint.color = 0xFFFFF4D6.toInt()
        canvas.drawPath(shapePath, p.fillPaint)
        p.strokePaint.style = Paint.Style.STROKE; p.strokePaint.strokeWidth = dp(2.8f); p.strokePaint.color = 0xFF0B0B10.toInt()
        canvas.drawPath(shapePath, p.strokePaint)

        // Giant Focal CPU Poster Numeral
        cpuHit.set(ribW + dp(10f), y0, w * 0.52f, y1)
        val cpuTxt = if (animCpu.hasValue) String.format(Locale.US, "%.0f", animCpu.displayedValue) else "—"
        t.configure(p.textPaint, theme.fontFamily, true, 88f, 0xFF0B0B10.toInt())
        canvas.drawText(cpuTxt, ribW + dp(26f), y0 + dp(112f), p.textPaint)

        // Playful Hot-Pink Circular Stamp ("M4")
        val sx = w * 0.42f; val sy = y0 + dp(56f)
        p.fillPaint.color = 0xFFFF2E93.toInt()
        canvas.drawCircle(sx, sy, dp(24f), p.fillPaint)
        p.strokePaint.strokeWidth = dp(2.4f); p.strokePaint.color = 0xFF0B0B10.toInt()
        canvas.drawCircle(sx, sy, dp(24f), p.strokePaint)
        t.configure(p.textPaint, theme.monoFamily, true, 12f, 0xFFFFFFFF.toInt(), Paint.Align.CENTER)
        canvas.drawText("M4%", sx, t.baselineY(sy, p.textPaint), p.textPaint)

        // Bold graphic CPU wave
        p.tmpRect.set(ribW + dp(26f), y0 + dp(138f), w * 0.44f, y1 - dp(24f))
        val hist = m?.history?.cpu ?: FloatArray(0)
        p.drawChart(canvas, p.tmpRect, hist, hist.size, 0xFFFF2E93.toInt(), "maximal_bold")

        // Right editorial column
        val rx = w * 0.56f
        val rw = w - dp(14f) - rx
        // Acid-lime Clock banner
        p.tmpRect.set(rx, y0 + dp(10f), rx + rw, y0 + dp(68f))
        drawBrutalBox(canvas, p, p.tmpRect, 0xFFC8FF00.toInt(), 0xFF0B0B10.toInt(), 0xFF0B0B10.toInt(), dp(4f))
        t.configure(p.textPaint, theme.fontFamily, true, 34f, 0xFF0B0B10.toInt())
        canvas.drawText(timeFmt.format(dateObj), rx + dp(16f), t.baselineY(p.tmpRect.centerY(), p.textPaint), p.textPaint)
        t.configure(p.textPaint, theme.monoFamily, true, 9f, 0xFF0B0B10.toInt(), Paint.Align.RIGHT)
        canvas.drawText(dateFmt.format(dateObj).uppercase(Locale.US), p.tmpRect.right - dp(14f), t.baselineY(p.tmpRect.centerY(), p.textPaint), p.textPaint)

        // High-contrast Memory strip
        val mTop = y0 + dp(82f)
        memHit.set(rx, mTop, rx + rw, mTop + dp(56f))
        drawBrutalBox(canvas, p, memHit, 0xFFFFFFFF.toInt(), theme.hardShadowColor, 0xFF0B0B10.toInt(), dp(4f))
        t.configure(p.textPaint, theme.fontFamily, true, 26f, 0xFF0B0B10.toInt())
        canvas.drawText(if (animMem.hasValue) String.format(Locale.US, "%.0f%% MEM", animMem.displayedValue) else "— MEM", rx + dp(14f), t.baselineY(memHit.centerY() - dp(4f), p.textPaint), p.textPaint)
        if (m?.memory?.available == true) {
            p.drawProgressBar(canvas, rx + dp(14f), memHit.bottom - dp(16f), memHit.right - dp(14f), memHit.bottom - dp(8f), (m.memory.usedPct / 100.0).toFloat(), 0xFF1E3AFF.toInt(), 0xFFE5E5EC.toInt(), 0f)
        }

        // Bold 3-block Graphic Footer (GPU / TMP / NET)
        val bTop = mTop + dp(70f)
        val bw = (rw - dp(16f)) / 3f
        gpuHit.set(rx, bTop, rx + bw, y1 - dp(6f))
        thermHit.set(rx + bw + dp(8f), bTop, rx + bw * 2 + dp(8f), y1 - dp(6f))
        netHit.set(rx + bw * 2 + dp(16f), bTop, rx + rw, y1 - dp(6f))

        drawBrutalBox(canvas, p, gpuHit, 0xFFFF90E8.toInt(), 0xFF0B0B10.toInt(), 0xFF0B0B10.toInt(), dp(3.5f))
        drawBrutalBox(canvas, p, thermHit, 0xFFFFC857.toInt(), 0xFF0B0B10.toInt(), 0xFF0B0B10.toInt(), dp(3.5f))
        drawBrutalBox(canvas, p, netHit, 0xFF9BF6FF.toInt(), 0xFF0B0B10.toInt(), 0xFF0B0B10.toInt(), dp(3.5f))

        drawMaxTile(canvas, p, t, gpuHit, "GPU", if (animGpu.hasValue) String.format(Locale.US, "%.0f%%", animGpu.displayedValue) else "—")
        drawMaxTile(canvas, p, t, thermHit, "TMP", if (animTemp.hasValue) String.format(Locale.US, "%.0f°", animTemp.displayedValue) else "—")
        drawMaxTile(canvas, p, t, netHit, "NET", m?.network?.let { formatShortRate(it.downBps) } ?: "—")
    }

    private fun drawMaxTile(canvas: Canvas, p: Primitives, t: Typography, rect: RectF, label: String, valStr: String) {
        t.configure(p.textPaint, "monospace", true, 9f, 0xFF0B0B10.toInt(), Paint.Align.CENTER)
        canvas.drawText(label, rect.centerX(), rect.top + dp(20f), p.textPaint)
        t.configure(p.textPaint, "sans-serif", true, 20f, 0xFF0B0B10.toInt(), Paint.Align.CENTER)
        canvas.drawText(valStr, rect.centerX(), t.baselineY(rect.centerY() + dp(10f), p.textPaint), p.textPaint)
    }

    private fun formatShortRate(bps: Double): String {
        if (bps >= 1_000_000) return String.format(Locale.US, "%.1fM", bps / 1_000_000.0)
        if (bps >= 1_000) return String.format(Locale.US, "%.0fK", bps / 1_000.0)
        return String.format(Locale.US, "%.0fB", bps)
    }
}
