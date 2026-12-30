package com.dockpanel.android.widgets

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.view.MotionEvent
import com.dockpanel.android.layout.WidgetConfig
import com.dockpanel.android.render.AnimatedMetric
import com.dockpanel.android.render.DotMatrixFont
import com.dockpanel.android.theme.ThemeTokens
import java.util.Locale

fun registerHeroWidgets(registry: WidgetRegistry) {
    registry.register("cpu_hero") { CpuHeroWidget(it) }
    registry.register("mem_hero") { MemHeroWidget(it) }
    registry.register("gpu_tile") { GpuTileWidget(it) }
    registry.register("thermal_tile") { ThermalTileWidget(it) }
}

class CpuHeroWidget(cfg: WidgetConfig) : BaseWidget(cfg) {
    private val animCpu = AnimatedMetric(250L)

    override fun onDataUpdate(state: WidgetState) {
        val cpu = state.dashboard.metrics?.cpu
        if (cpu != null && cpu.available) {
            animCpu.update(cpu.totalPct.toFloat(), state.config.reducedMotion)
        }
    }

    override fun onDraw(canvas: Canvas, ctx: WidgetRenderContext, theme: ThemeTokens, state: WidgetState) {
        val p = ctx.primitives
        val t = ctx.typography
        p.drawSurface(canvas, bounds, theme, cardIndex = 0)

        val snap = state.dashboard.metrics
        val cpu = snap?.cpu
        val stale = snap == null || snap.isStale(SystemClock.elapsedRealtime())
        val pad = ctx.dp(theme.widgetPaddingDp)
        val x = bounds.left + pad

        val stillAnim = animCpu.step()
        if (stillAnim) ctx.callbacks.onRequestSmoothFrame()

        val hdrText = if (theme.style == "retro_terminal") "[ CPU ]" else "CPU"
        t.configure(p.textPaint, theme.monoFamily, true, 9.5f, if (theme.style == "neo_brutalism" || theme.style == "maximalism") theme.textPrimary else theme.textMuted)
        canvas.drawText(hdrText, x, bounds.top + pad + ctx.dp(6f), p.textPaint)

        val badge = when {
            cpu == null || !cpu.available -> "WAIT"
            stale -> "STALE"
            else -> "${cpu.effCores}E+${cpu.perfCores}P"
        }
        t.configure(p.textPaint, theme.monoFamily, true, 8.2f, if (stale) theme.warning else theme.textSecondary, Paint.Align.RIGHT)
        canvas.drawText(badge, bounds.right - pad, bounds.top + pad + ctx.dp(6f), p.textPaint)

        val valStr = if (animCpu.hasValue) String.format(Locale.US, "%.0f", animCpu.displayedValue) else "—"
        val bigBase = bounds.top + pad + ctx.dp(46f)
        if (theme.style == "nothing") {
            val endX = DotMatrixFont.drawText(
                canvas, valStr, x, bounds.top + pad + ctx.dp(14f), ctx.dp(34f),
                if (stale) theme.warning else theme.textPrimary,
                p.withAlpha(theme.textMuted, 42), p.fillPaint
            )
            t.configure(p.textPaint, theme.monoFamily, true, 14f, theme.accent)
            canvas.drawText("%", endX + ctx.dp(2f), bigBase - ctx.dp(2f), p.textPaint)
        } else {
            t.configure(p.textPaint, theme.fontFamily, theme.style != "minimal", if (theme.style == "maximalism") 44f else 40f, if (stale && animCpu.hasValue) theme.warning else theme.textPrimary)
            canvas.drawText(valStr, x, bigBase, p.textPaint)
            val uX = x + p.textPaint.measureText(valStr) + ctx.dp(3f)
            t.configure(p.textPaint, theme.monoFamily, theme.style == "neo_brutalism", 15f, theme.accent)
            canvas.drawText("%", uX, bigBase - ctx.dp(2f), p.textPaint)
        }

        if (cpu != null && cpu.available) {
            t.configure(p.textPaint, theme.monoFamily, false, 8.8f, theme.textSecondary)
            canvas.drawText(String.format(Locale.US, "USR %.0f  SYS %.0f  LOAD %.1f", cpu.userPct, cpu.systemPct, cpu.load1), x, bigBase + ctx.dp(15f), p.textPaint)
        }

        val midTop = bigBase + ctx.dp(22f)
        val bottom = bounds.bottom - pad
        if (bottom - midTop > ctx.dp(18f)) {
            val rightInset = if (theme.cardCornerRadiusDp >= 20f) ctx.dp(6f) else 0f
            val splitX = bounds.left + bounds.width() * 0.56f
            // Compact live sparkline on left
            p.tmpRect.set(x, midTop, splitX - ctx.dp(6f), bottom)
            val hist = snap?.history?.cpu ?: FloatArray(0)
            p.drawChart(canvas, p.tmpRect, hist, hist.size, if (stale) theme.warning else theme.accent, theme.graphStyle)

            // Compact 10-core M4 mini bars on right (inset keeps bar #10 clear of rounded corners)
            if (cpu != null && cpu.perCorePct.isNotEmpty()) {
                p.tmpRect.set(splitX + ctx.dp(2f), midTop, bounds.right - pad - rightInset, bottom)
                val barRadius = when (theme.style) {
                    "retro_terminal", "minimal" -> 0f
                    "nothing", "neo_brutalism" -> 1f
                    else -> 2.5f
                }
                p.drawBarChart(canvas, p.tmpRect, cpu.perCorePct, theme.accent, if (theme.style == "nothing") theme.textPrimary else theme.success, p.withAlpha(theme.textMuted, 42), cpu.effCores, barRadius)
            }
        }
    }

    override fun onTouch(event: MotionEvent, ctx: WidgetRenderContext, state: WidgetState): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) return true
        if (event.actionMasked == MotionEvent.ACTION_UP && bounds.contains(event.x, event.y)) {
            ctx.callbacks.onHaptic(false)
            ctx.callbacks.onNavigate("cpu_detail")
            return true
        }
        return false
    }
}

class MemHeroWidget(cfg: WidgetConfig) : BaseWidget(cfg) {
    private val animMem = AnimatedMetric(300L)

    override fun onDataUpdate(state: WidgetState) {
        val mem = state.dashboard.metrics?.memory
        if (mem != null && mem.available) {
            animMem.update(mem.usedPct.toFloat(), state.config.reducedMotion)
        }
    }

    override fun onDraw(canvas: Canvas, ctx: WidgetRenderContext, theme: ThemeTokens, state: WidgetState) {
        val p = ctx.primitives
        val t = ctx.typography
        p.drawSurface(canvas, bounds, theme, cardIndex = 1)

        val snap = state.dashboard.metrics
        val mem = snap?.memory
        val stale = snap == null || snap.isStale(SystemClock.elapsedRealtime())
        val pad = ctx.dp(theme.widgetPaddingDp)
        val x = bounds.left + pad

        if (animMem.step()) ctx.callbacks.onRequestSmoothFrame()

        val hdrText = if (theme.style == "retro_terminal") "[ MEMORY ]" else "MEMORY"
        t.configure(p.textPaint, theme.monoFamily, true, 9.5f, if (theme.style == "neo_brutalism" || theme.style == "maximalism") theme.textPrimary else theme.textMuted)
        canvas.drawText(hdrText, x, bounds.top + pad + ctx.dp(6f), p.textPaint)

        val pLabel = when {
            mem == null || !mem.available -> "WAIT"
            stale -> "STALE"
            else -> mem.pressureLabel
        }
        val pColor = when {
            stale || mem?.pressureLevel == 2 -> theme.warning
            mem?.pressureLevel == 4 -> theme.error
            mem?.available == true -> theme.success
            else -> theme.textMuted
        }
        t.configure(p.textPaint, theme.monoFamily, true, 8.2f, pColor, Paint.Align.RIGHT)
        canvas.drawText(pLabel, bounds.right - pad, bounds.top + pad + ctx.dp(6f), p.textPaint)

        val pctStr = if (animMem.hasValue) String.format(Locale.US, "%.0f%%", animMem.displayedValue) else "—"
        val bigBase = bounds.top + pad + ctx.dp(42f)
        if (theme.style == "nothing") {
            DotMatrixFont.drawText(
                canvas, pctStr, x, bounds.top + pad + ctx.dp(15f), ctx.dp(29f),
                if (stale) theme.warning else theme.textPrimary,
                p.withAlpha(theme.textMuted, 40), p.fillPaint
            )
        } else {
            t.configure(p.textPaint, theme.fontFamily, theme.style != "minimal", if (theme.style == "maximalism") 38f else 34f, if (stale && animMem.hasValue) theme.warning else theme.textPrimary)
            canvas.drawText(pctStr, x, bigBase, p.textPaint)
        }

        if (mem != null && mem.available && mem.totalBytes > 0L) {
            val usedGb = mem.usedBytes / (1024.0 * 1024.0 * 1024.0)
            val totGb = mem.totalBytes / (1024.0 * 1024.0 * 1024.0)
            t.configure(p.textPaint, theme.monoFamily, false, 11f, theme.textSecondary, Paint.Align.RIGHT)
            canvas.drawText(String.format(Locale.US, "%.1f / %.0f GB", usedGb, totGb), bounds.right - pad, bigBase - ctx.dp(4f), p.textPaint)

            val tot = mem.totalBytes.toFloat()
            val barTop = bigBase + ctx.dp(18f)
            p.tmpRect.set(x, barTop, bounds.right - pad, barTop + ctx.dp(14f))
            p.drawStackedBar(
                canvas, p.tmpRect,
                floatArrayOf(mem.wiredBytes / tot, mem.activeBytes / tot, mem.compressedBytes / tot),
                intArrayOf(theme.error, theme.accent, theme.warning),
                p.withAlpha(theme.textMuted, 40),
                if (theme.style == "monochrome") 2f else 7f
            )

            val legY = barTop + ctx.dp(30f)
            t.configure(p.textPaint, theme.monoFamily, false, 8.8f, theme.textMuted)
            val swapGb = mem.swapUsedBytes / (1024.0 * 1024.0 * 1024.0)
            canvas.drawText(
                String.format(Locale.US, "W %.1f  A %.1f  C %.1f  •  Swap %.1f GB",
                    mem.wiredBytes / 1073741824.0, mem.activeBytes / 1073741824.0, mem.compressedBytes / 1073741824.0, swapGb),
                x, legY, p.textPaint
            )
        }
    }

    override fun onTouch(event: MotionEvent, ctx: WidgetRenderContext, state: WidgetState): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) return true
        if (event.actionMasked == MotionEvent.ACTION_UP && bounds.contains(event.x, event.y)) {
            ctx.callbacks.onHaptic(false)
            ctx.callbacks.onNavigate("mem_detail")
            return true
        }
        return false
    }
}

class GpuTileWidget(cfg: WidgetConfig) : BaseWidget(cfg) {
    private val animGpu = AnimatedMetric(250L)

    override fun onDataUpdate(state: WidgetState) {
        val g = state.dashboard.metrics?.gpu
        if (g != null && g.available && g.utilPct >= 0) {
            animGpu.update(g.utilPct.toFloat(), state.config.reducedMotion)
        } else {
            animGpu.clear()
        }
    }

    override fun onDraw(canvas: Canvas, ctx: WidgetRenderContext, theme: ThemeTokens, state: WidgetState) {
        val p = ctx.primitives
        val t = ctx.typography
        p.drawSurface(canvas, bounds, theme, cardIndex = 2)

        val snap = state.dashboard.metrics
        val gpu = snap?.gpu
        val stale = snap == null || snap.isStale(SystemClock.elapsedRealtime())
        val pad = ctx.dp(theme.widgetPaddingDp)
        val x = bounds.left + pad

        if (animGpu.step()) ctx.callbacks.onRequestSmoothFrame()

        val hdrText = if (theme.style == "retro_terminal") "[ GPU ]" else "GPU"
        t.configure(p.textPaint, theme.monoFamily, true, 9.5f, if (theme.style == "neo_brutalism" || theme.style == "maximalism") theme.textPrimary else theme.textMuted)
        canvas.drawText(hdrText, x, bounds.top + pad + ctx.dp(6f), p.textPaint)

        val badge = when {
            gpu == null || !gpu.available -> "N/A"
            stale -> "STALE"
            else -> "M4"
        }
        t.configure(p.textPaint, theme.monoFamily, true, 8.2f, if (stale) theme.warning else theme.textSecondary, Paint.Align.RIGHT)
        canvas.drawText(badge, bounds.right - pad, bounds.top + pad + ctx.dp(6f), p.textPaint)

        val valStr = if (animGpu.hasValue) String.format(Locale.US, "%.0f", animGpu.displayedValue) else "—"
        val y = bounds.top + pad + ctx.dp(38f)
        if (theme.style == "nothing") {
            val ex = DotMatrixFont.drawText(canvas, valStr, x, bounds.top + pad + ctx.dp(14f), ctx.dp(25f), theme.textPrimary, p.withAlpha(theme.textMuted, 40), p.fillPaint)
            t.configure(p.textPaint, theme.monoFamily, true, 12f, theme.accent)
            canvas.drawText("%", ex + ctx.dp(2f), y - ctx.dp(2f), p.textPaint)
        } else {
            t.configure(p.textPaint, theme.fontFamily, theme.style != "minimal", 30f, if (stale && animGpu.hasValue) theme.warning else theme.textPrimary)
            canvas.drawText(valStr, x, y, p.textPaint)
            if (animGpu.hasValue) {
                val uX = x + p.textPaint.measureText(valStr) + ctx.dp(3f)
                t.configure(p.textPaint, theme.monoFamily, false, 12f, theme.success)
                canvas.drawText("%", uX, y - ctx.dp(2f), p.textPaint)
            }
        }

        val cTop = y + ctx.dp(12f)
        if (bounds.bottom - pad - cTop > ctx.dp(14f)) {
            p.tmpRect.set(x, cTop, bounds.right - pad, bounds.bottom - pad)
            val hist = snap?.history?.gpu ?: FloatArray(0)
            p.drawChart(canvas, p.tmpRect, hist, hist.size, if (stale) theme.warning else theme.success, theme.graphStyle)
        }
    }

    override fun onTouch(event: MotionEvent, ctx: WidgetRenderContext, state: WidgetState): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) return true
        if (event.actionMasked == MotionEvent.ACTION_UP && bounds.contains(event.x, event.y)) {
            ctx.callbacks.onHaptic(false)
            ctx.callbacks.onNavigate("gpu_detail")
            return true
        }
        return false
    }
}

class ThermalTileWidget(cfg: WidgetConfig) : BaseWidget(cfg) {
    private val animTemp = AnimatedMetric(400L)

    override fun onDataUpdate(state: WidgetState) {
        val th = state.dashboard.metrics?.thermal
        if (th != null && th.sensorsAvailable) {
            animTemp.update(th.selectedCelsius.toFloat(), state.config.reducedMotion)
        }
    }

    override fun onDraw(canvas: Canvas, ctx: WidgetRenderContext, theme: ThemeTokens, state: WidgetState) {
        val p = ctx.primitives
        val t = ctx.typography
        p.drawSurface(canvas, bounds, theme, cardIndex = 4)

        val snap = state.dashboard.metrics
        val th = snap?.thermal
        val stale = snap == null || snap.isStale(SystemClock.elapsedRealtime())
        val pad = ctx.dp(theme.widgetPaddingDp)
        val x = bounds.left + pad

        if (animTemp.step()) ctx.callbacks.onRequestSmoothFrame()

        val hdrText = if (theme.style == "retro_terminal") "[ THERMAL ]" else "THERMAL"
        t.configure(p.textPaint, theme.monoFamily, true, 9.5f, if (theme.style == "neo_brutalism" || theme.style == "maximalism") theme.textPrimary else theme.textMuted)
        canvas.drawText(hdrText, x, bounds.top + pad + ctx.dp(6f), p.textPaint)

        val pLabel = when {
            th == null || !th.pressureAvailable -> "N/A"
            stale -> "STALE"
            else -> th.pressureLabel
        }
        t.configure(p.textPaint, theme.monoFamily, true, 8.2f, if (stale || (th?.pressureLevel ?: 0) > 0) theme.warning else theme.success, Paint.Align.RIGHT)
        canvas.drawText(pLabel, bounds.right - pad, bounds.top + pad + ctx.dp(6f), p.textPaint)

        val valStr = if (animTemp.hasValue) String.format(Locale.US, "%.0f", animTemp.displayedValue) else "—"
        val y = bounds.top + pad + ctx.dp(38f)
        if (theme.style == "nothing") {
            val ex = DotMatrixFont.drawText(canvas, valStr, x, bounds.top + pad + ctx.dp(14f), ctx.dp(25f), theme.textPrimary, p.withAlpha(theme.textMuted, 40), p.fillPaint)
            t.configure(p.textPaint, theme.monoFamily, true, 12f, theme.accent)
            canvas.drawText("°C", ex + ctx.dp(2f), y - ctx.dp(2f), p.textPaint)
        } else {
            t.configure(p.textPaint, theme.fontFamily, theme.style != "minimal", 30f, if (stale && animTemp.hasValue) theme.warning else theme.textPrimary)
            canvas.drawText(valStr, x, y, p.textPaint)
            if (animTemp.hasValue) {
                val uX = x + p.textPaint.measureText(valStr) + ctx.dp(3f)
                t.configure(p.textPaint, theme.monoFamily, false, 12f, theme.warning)
                canvas.drawText("°C", uX, y - ctx.dp(2f), p.textPaint)
            }
        }

        val cTop = y + ctx.dp(12f)
        if (bounds.bottom - pad - cTop > ctx.dp(14f)) {
            p.tmpRect.set(x, cTop, bounds.right - pad, bounds.bottom - pad)
            val hist = snap?.history?.temp ?: FloatArray(0)
            p.drawChart(canvas, p.tmpRect, hist, hist.size, if (stale) theme.warning else theme.warning, theme.graphStyle)
        }
    }

    override fun onTouch(event: MotionEvent, ctx: WidgetRenderContext, state: WidgetState): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) return true
        if (event.actionMasked == MotionEvent.ACTION_UP && bounds.contains(event.x, event.y)) {
            ctx.callbacks.onHaptic(false)
            ctx.callbacks.onNavigate("gpu_detail")
            return true
        }
        return false
    }
}
