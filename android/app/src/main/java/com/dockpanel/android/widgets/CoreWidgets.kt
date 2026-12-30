package com.dockpanel.android.widgets

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import com.dockpanel.android.core.LinkState
import com.dockpanel.android.layout.WidgetConfig
import com.dockpanel.android.theme.ThemeTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun registerCoreWidgets(registry: WidgetRegistry) {
    registry.register("system_clock") { ClockWidget(it) }
    registry.register("mac_status") { MacStatusWidget(it) }
    registry.register("metric_gauge") { MetricGaugeWidget(it) }
    registry.register("metric_sparkline") { MetricSparklineWidget(it) }
    registry.register("action_button") { ActionButtonWidget(it) }
    registry.register("slider_control") { SliderWidget(it) }
    registry.register("knob_control") { KnobWidget(it) }
    registry.register("toggle_control") { ToggleWidget(it) }
    registry.register("media_deck") { MediaDeckWidget(it) }
    registry.register("placeholder_card") { PlaceholderWidget(it) }
    registry.register("diagnostics_panel") { DiagnosticsPanelWidget(it) }
}

abstract class BaseWidget(override val widgetConfig: WidgetConfig) : WidgetInstance {
    override val bounds = RectF()
    override var visible: Boolean = false
}

class ClockWidget(cfg: WidgetConfig) : BaseWidget(cfg) {
    private val timeFmt = SimpleDateFormat("HH:mm", Locale.US)
    private val secFmt = SimpleDateFormat("ss", Locale.US)
    private val dateFmt = SimpleDateFormat("EEE, MMM d", Locale.US)
    private val now = Date()

    override fun onDraw(canvas: Canvas, ctx: WidgetRenderContext, theme: ThemeTokens, state: WidgetState) {
        val p = ctx.primitives
        val t = ctx.typography
        p.drawSurface(canvas, bounds, theme)
        now.time = System.currentTimeMillis()

        val pad = ctx.dp(theme.widgetPaddingDp)
        val x = bounds.left + pad
        val labelFamily = if (theme.style == "monochrome") theme.monoFamily else theme.fontFamily
        t.configure(p.textPaint, labelFamily, true, 9.5f, theme.textMuted)
        canvas.drawText(widgetConfig.title.ifEmpty { "TIME" }, x, bounds.top + pad + ctx.dp(6f), p.textPaint)

        val timeText = timeFmt.format(now)
        val isTall = bounds.height() > ctx.dp(105f)
        val mainSize = if (isTall) 46f else 38f
        t.configure(p.textPaint, theme.fontFamily, true, mainSize, theme.textPrimary)
        val cy = bounds.centerY() + ctx.dp(4f)
        val baseY = t.baselineY(cy, p.textPaint)
        canvas.drawText(timeText, x, baseY, p.textPaint)

        val secX = x + p.textPaint.measureText(timeText) + ctx.dp(6f)
        t.configure(p.textPaint, theme.monoFamily, false, 15f, theme.accent)
        canvas.drawText(secFmt.format(now), secX, baseY - ctx.dp(2f), p.textPaint)

        t.configure(p.textPaint, labelFamily, false, 12f, theme.textSecondary)
        canvas.drawText(dateFmt.format(now), x, bounds.bottom - pad - ctx.dp(2f), p.textPaint)
    }
}

class MacStatusWidget(cfg: WidgetConfig) : BaseWidget(cfg) {
    override fun onDraw(canvas: Canvas, ctx: WidgetRenderContext, theme: ThemeTokens, state: WidgetState) {
        val p = ctx.primitives
        val t = ctx.typography
        p.drawSurface(canvas, bounds, theme, elevated = theme.useTonalSurfaces)

        val s = state.dashboard
        val pad = ctx.dp(theme.widgetPaddingDp)
        val x = bounds.left + pad
        val maxW = bounds.width() - pad * 2f

        val dotColor = when (s.linkState) {
            LinkState.CONNECTED -> theme.success
            LinkState.CONNECTING -> theme.warning
            else -> theme.error
        }
        p.fillPaint.color = dotColor
        canvas.drawCircle(x + ctx.dp(3.5f), bounds.top + pad + ctx.dp(3f), ctx.dp(3.5f), p.fillPaint)

        t.configure(p.textPaint, theme.monoFamily, true, 9.5f, theme.textMuted)
        val statusWord = if (s.linkState == LinkState.CONNECTED) "USB LINKED" else "OFFLINE"
        canvas.drawText(statusWord, x + ctx.dp(12f), bounds.top + pad + ctx.dp(6f), p.textPaint)

        t.configure(p.textPaint, theme.fontFamily, true, 16.5f, theme.textPrimary)
        canvas.drawText(t.fit(s.host.hostName, p.textPaint, maxW), x, bounds.top + pad + ctx.dp(28f), p.textPaint)

        val spec = if (s.host.cpuCount > 0) {
            String.format(Locale.US, "%s • %dC (%dP+%dE) • %.0f GB", s.host.hostModel, s.host.cpuCount, s.host.perfCores, s.host.effCores, s.host.memTotalGb)
        } else {
            s.statusDetail
        }
        t.configure(p.textPaint, theme.monoFamily, false, 10.2f, theme.accent)
        canvas.drawText(t.fit(spec, p.textPaint, maxW), x, bounds.top + pad + ctx.dp(46f), p.textPaint)

        val rttLine = if (s.rtt.samples > 0) {
            String.format(Locale.US, "%s • RTT %.1f ms (avg %.1f)", s.host.hostOS, s.rtt.lastMs, s.rtt.avgMs)
        } else {
            "${s.host.hostOS} • waiting for ping"
        }
        t.configure(p.textPaint, theme.monoFamily, false, 9.8f, theme.textSecondary)
        canvas.drawText(t.fit(rttLine, p.textPaint, maxW), x, bounds.bottom - pad - ctx.dp(3f), p.textPaint)
    }
}

class MetricGaugeWidget(cfg: WidgetConfig) : BaseWidget(cfg) {
    override fun onDraw(canvas: Canvas, ctx: WidgetRenderContext, theme: ThemeTokens, state: WidgetState) {
        val p = ctx.primitives
        val t = ctx.typography
        p.drawSurface(canvas, bounds, theme)

        val pad = ctx.dp(theme.widgetPaddingDp)
        val metric = widgetConfig.settings.optString("metric", "")
        val toneColor = theme.resolveTone(widgetConfig.settings.optString("tone", "accent"))
        val unit = widgetConfig.settings.optString("unit", "%")
        val snap = state.dashboard.metrics
        val stale = snap == null || snap.isStale(android.os.SystemClock.elapsedRealtime())

        var valueNum = -1.0
        var displayText = "—"
        var subText = "N/A"
        var badgeText = "WAIT"
        var badgeColor = theme.textMuted

        if (snap != null) {
            when (metric) {
                "cpu" -> if (snap.cpu.available) {
                    valueNum = snap.cpu.totalPct
                    displayText = String.format(Locale.US, "%.0f", valueNum)
                    subText = "%"
                    badgeText = if (stale) "STALE" else "LIVE"
                    badgeColor = if (stale) theme.warning else theme.success
                }
                "memory" -> if (snap.memory.available) {
                    valueNum = snap.memory.usedPct
                    displayText = String.format(Locale.US, "%.0f", valueNum)
                    subText = "%"
                    badgeText = if (stale) "STALE" else snap.memory.pressureLabel
                    badgeColor = if (stale || snap.memory.pressureLevel > 1) theme.warning else theme.success
                }
                "gpu" -> if (snap.gpu.available && snap.gpu.utilPct >= 0) {
                    valueNum = snap.gpu.utilPct.toDouble()
                    displayText = "${snap.gpu.utilPct}"
                    subText = "%"
                    badgeText = if (stale) "STALE" else "IO"
                    badgeColor = if (stale) theme.warning else theme.success
                } else {
                    badgeText = "N/A"
                }
                "thermal" -> if (snap.thermal.sensorsAvailable) {
                    valueNum = snap.thermal.selectedCelsius
                    displayText = String.format(Locale.US, "%.0f", valueNum)
                    subText = "°C"
                    badgeText = if (stale) "STALE" else snap.thermal.pressureLabel.take(4)
                    badgeColor = if (stale || snap.thermal.pressureLevel > 0) theme.warning else theme.success
                } else if (snap.thermal.pressureAvailable) {
                    valueNum = -1.0
                    displayText = snap.thermal.pressureLabel.take(4)
                    subText = "PRES"
                    badgeText = "OK"
                    badgeColor = theme.success
                }
            }
        }

        val live = valueNum >= 0.0
        val fraction = if (live) (valueNum / 100.0).toFloat().coerceIn(0f, 1f) else 0f

        t.configure(p.textPaint, theme.monoFamily, true, 9.5f, theme.textMuted)
        canvas.drawText(widgetConfig.title, bounds.left + pad, bounds.top + pad + ctx.dp(6f), p.textPaint)

        t.configure(p.textPaint, theme.monoFamily, true, 7.8f, badgeColor, Paint.Align.RIGHT)
        canvas.drawText(badgeText, bounds.right - pad, bounds.top + pad + ctx.dp(6f), p.textPaint)

        val cx = bounds.centerX()
        val availH = bounds.height() - pad * 2f - ctx.dp(24f)
        val availW = bounds.width() - pad * 2f
        val radius = (minOf(availW, availH) * 0.48f).coerceAtLeast(ctx.dp(18f))
        val cy = bounds.top + pad + ctx.dp(18f) + availH / 2f + ctx.dp(3f)

        val rounded = theme.style != "monochrome"
        val arcColor = if (stale) theme.warning else toneColor
        p.drawArcGauge(
            canvas, cx, cy, radius,
            fraction,
            if (live) arcColor else p.withAlpha(theme.textMuted, 100),
            p.withAlpha(theme.textMuted, 45),
            strokeDp = if (rounded) 6.5f else 3.2f,
            rounded = rounded
        )

        t.configure(p.textPaint, theme.fontFamily, true, if (bounds.width() > ctx.dp(135f)) 24f else 19f, if (live) theme.textPrimary else theme.textMuted, Paint.Align.CENTER)
        canvas.drawText(displayText, cx, t.baselineY(cy - ctx.dp(2f), p.textPaint), p.textPaint)

        t.configure(p.textPaint, theme.monoFamily, false, 9.5f, if (live) theme.textSecondary else theme.textMuted, Paint.Align.CENTER)
        canvas.drawText(subText, cx, cy + radius * 0.56f, p.textPaint)
    }

    override fun onTouch(event: MotionEvent, ctx: WidgetRenderContext, state: WidgetState): Boolean {
        val target = when (widgetConfig.settings.optString("metric", "")) {
            "cpu" -> "cpu_detail"
            "memory" -> "mem_detail"
            "gpu", "thermal" -> "gpu_detail"
            else -> return false
        }
        if (event.actionMasked == MotionEvent.ACTION_DOWN) return true
        if (event.actionMasked == MotionEvent.ACTION_UP && bounds.contains(event.x, event.y)) {
            ctx.callbacks.onHaptic(false)
            ctx.callbacks.onNavigate(target)
            return true
        }
        return false
    }
}

class MetricSparklineWidget(cfg: WidgetConfig) : BaseWidget(cfg) {
    override fun onDraw(canvas: Canvas, ctx: WidgetRenderContext, theme: ThemeTokens, state: WidgetState) {
        val p = ctx.primitives
        val t = ctx.typography
        p.drawSurface(canvas, bounds, theme, cardIndex = 3)

        val pad = ctx.dp(theme.widgetPaddingDp)
        val snap = state.dashboard.metrics
        val net = snap?.network
        val stale = snap == null || snap.isStale(android.os.SystemClock.elapsedRealtime())

        val hdrText = if (theme.style == "retro_terminal") "[ ${widgetConfig.title} ]" else widgetConfig.title
        t.configure(p.textPaint, theme.monoFamily, true, 9.5f, if (theme.style == "neo_brutalism" || theme.style == "maximalism") theme.textPrimary else theme.textMuted)
        canvas.drawText(hdrText, bounds.left + pad, bounds.top + pad + ctx.dp(6f), p.textPaint)

        val badge = when {
            net == null || !net.available -> "WAIT"
            stale -> "STALE"
            else -> net.iface
        }
        t.configure(p.textPaint, theme.monoFamily, true, 8f, if (stale) theme.warning else theme.success, Paint.Align.RIGHT)
        canvas.drawText(badge, bounds.right - pad, bounds.top + pad + ctx.dp(6f), p.textPaint)

        val downStr = if (net != null && net.available) formatCompactRate(net.downBps) else "—"
        val upStr = if (net != null && net.available) formatCompactRate(net.upBps) else "—"

        t.configure(p.textPaint, theme.monoFamily, true, 12.5f, if (net?.available == true) theme.accent else theme.textMuted)
        canvas.drawText("↓ $downStr", bounds.left + pad, bounds.top + pad + ctx.dp(27f), p.textPaint)

        t.configure(p.textPaint, theme.monoFamily, true, 11.5f, if (net?.available == true) theme.success else theme.textMuted, Paint.Align.RIGHT)
        canvas.drawText("↑ $upStr", bounds.right - pad, bounds.top + pad + ctx.dp(27f), p.textPaint)

        p.tmpRect.set(bounds.left + pad, bounds.top + pad + ctx.dp(37f), bounds.right - pad, bounds.bottom - pad)
        if (snap != null && net != null && net.available) {
            p.drawDualChart(canvas, p.tmpRect, snap.history.netDown, snap.history.netUp, theme.accent, theme.success, theme.graphStyle)
        } else {
            p.drawChart(canvas, p.tmpRect, FloatArray(0), 0, theme.textMuted, theme.graphStyle)
        }
    }

    private fun formatCompactRate(bps: Double): String = when {
        bps >= 1024 * 1024 -> String.format(Locale.US, "%.1fMB", bps / (1024 * 1024))
        bps >= 1024 -> String.format(Locale.US, "%.0fKB", bps / 1024)
        else -> String.format(Locale.US, "%.0fB", bps)
    }

    override fun onTouch(event: MotionEvent, ctx: WidgetRenderContext, state: WidgetState): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) return true
        if (event.actionMasked == MotionEvent.ACTION_UP && bounds.contains(event.x, event.y)) {
            ctx.callbacks.onHaptic(false)
            ctx.callbacks.onNavigate("net_detail")
            return true
        }
        return false
    }
}

class ActionButtonWidget(cfg: WidgetConfig) : BaseWidget(cfg) {
    private var pressed = false

    override fun onDraw(canvas: Canvas, ctx: WidgetRenderContext, theme: ThemeTokens, state: WidgetState) {
        val p = ctx.primitives
        val t = ctx.typography
        val available = widgetConfig.settings.optBoolean("available", true)
        val tone = theme.resolveTone(widgetConfig.settings.optString("tone", "accent"))
        val icon = widgetConfig.settings.optString("icon", "bolt")
        val subtitle = widgetConfig.settings.optString("subtitle", "")

        val r = ctx.dp(theme.buttonCornerRadiusDp)
        val bg = when {
            !available -> theme.surface
            pressed -> p.withAlpha(tone, 80)
            theme.useTonalSurfaces -> theme.surfaceElevated
            else -> theme.surface
        }
        p.fillPaint.color = bg
        canvas.drawRoundRect(bounds, r, r, p.fillPaint)

        if (theme.showCardBorders || pressed) {
            p.strokePaint.style = Paint.Style.STROKE
            p.strokePaint.strokeWidth = ctx.dp(if (pressed) 1.6f else theme.borderWidthDp.coerceAtLeast(1f))
            p.strokePaint.color = if (available) (if (pressed) tone else theme.border) else p.withAlpha(theme.border, 120)
            canvas.drawRoundRect(bounds, r, r, p.strokePaint)
        }

        val iconColor = if (available) tone else theme.textMuted
        val textColor = if (available) theme.textPrimary else theme.textMuted

        p.drawIcon(canvas, icon, bounds.centerX(), bounds.centerY() - ctx.dp(10f), 19f, iconColor)
        t.configure(p.textPaint, theme.fontFamily, true, 12.5f, textColor, Paint.Align.CENTER)
        canvas.drawText(t.fit(widgetConfig.title, p.textPaint, bounds.width() - ctx.dp(16f)), bounds.centerX(), bounds.centerY() + ctx.dp(11f), p.textPaint)
        if (subtitle.isNotEmpty()) {
            t.configure(p.textPaint, theme.monoFamily, false, 8.5f, if (available) theme.textSecondary else theme.textMuted, Paint.Align.CENTER)
            canvas.drawText(subtitle, bounds.centerX(), bounds.centerY() + ctx.dp(24f), p.textPaint)
        }
    }

    override fun onTouch(event: MotionEvent, ctx: WidgetRenderContext, state: WidgetState): Boolean {
        val available = widgetConfig.settings.optBoolean("available", true)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pressed = true
                ctx.callbacks.onRequestRedraw()
                return true
            }
            MotionEvent.ACTION_UP -> {
                val inside = bounds.contains(event.x, event.y)
                pressed = false
                ctx.callbacks.onRequestRedraw()
                if (inside && available) {
                    ctx.callbacks.onHaptic(false)
                    ctx.callbacks.onAction(widgetConfig.settings.optString("actionId", ""))
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                pressed = false
                ctx.callbacks.onRequestRedraw()
                return true
            }
        }
        return false
    }
}

class SliderWidget(cfg: WidgetConfig) : BaseWidget(cfg) {
    private var dragging = false
    private val minV = cfg.settings.optDouble("min", 0.0).toFloat()
    private val maxV = cfg.settings.optDouble("max", 100.0).toFloat().coerceAtLeast(minV + 1f)
    private var lastHapticStep = -1

    override fun onDraw(canvas: Canvas, ctx: WidgetRenderContext, theme: ThemeTokens, state: WidgetState) {
        val p = ctx.primitives
        val t = ctx.typography
        p.drawSurface(canvas, bounds, theme)

        val value = state.localValues[widgetConfig.id] ?: widgetConfig.settings.optDouble("value", 50.0).toFloat()
        val frac = ((value - minV) / (maxV - minV)).coerceIn(0f, 1f)
        val unit = widgetConfig.settings.optString("unit", "%")
        val pad = ctx.dp(theme.widgetPaddingDp)

        t.configure(p.textPaint, theme.monoFamily, true, 9.5f, theme.textMuted)
        canvas.drawText(widgetConfig.title, bounds.left + pad, bounds.top + pad + ctx.dp(6f), p.textPaint)

        t.configure(p.textPaint, theme.monoFamily, true, 16f, if (dragging) theme.accent else theme.textPrimary, Paint.Align.RIGHT)
        canvas.drawText("${value.toInt()}$unit", bounds.right - pad, bounds.top + pad + ctx.dp(10f), p.textPaint)

        val barH = ctx.dp(if (theme.style == "monochrome") 8f else 12f)
        val barLeft = bounds.left + pad
        val barRight = bounds.right - pad
        val cy = bounds.centerY() + ctx.dp(10f)
        p.drawProgressBar(
            canvas, barLeft, cy - barH / 2f, barRight, cy + barH / 2f,
            frac,
            if (dragging) theme.success else theme.accent,
            p.withAlpha(theme.textMuted, 55),
            if (theme.buttonStyle == "pill") 6f else 2f
        )

        val thumbX = barLeft + (barRight - barLeft) * frac
        val thumbR = ctx.dp(if (dragging) 11f else 9f)
        p.fillPaint.color = theme.textPrimary
        canvas.drawCircle(thumbX, cy, thumbR, p.fillPaint)
    }

    override fun onTouch(event: MotionEvent, ctx: WidgetRenderContext, state: WidgetState): Boolean {
        val pad = ctx.dp(12f)
        val left = bounds.left + pad
        val right = bounds.right - pad
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                dragging = true
                val frac = ((event.x - left) / (right - left).coerceAtLeast(1f)).coerceIn(0f, 1f)
                val v = minV + frac * (maxV - minV)
                val step = (v / 10f).toInt()
                if (step != lastHapticStep) {
                    lastHapticStep = step
                    ctx.callbacks.onHaptic(false)
                }
                ctx.callbacks.onLocalControlChanged(widgetConfig.id, v)
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dragging = false
                ctx.callbacks.onRequestRedraw()
                return true
            }
        }
        return false
    }
}

class KnobWidget(cfg: WidgetConfig) : BaseWidget(cfg) {
    private var dragging = false
    private var startY = 0f
    private var startVal = 45f
    private val minV = cfg.settings.optDouble("min", 0.0).toFloat()
    private val maxV = cfg.settings.optDouble("max", 100.0).toFloat().coerceAtLeast(minV + 1f)
    private var lastHapticStep = -1

    override fun onDraw(canvas: Canvas, ctx: WidgetRenderContext, theme: ThemeTokens, state: WidgetState) {
        val p = ctx.primitives
        val t = ctx.typography
        p.drawSurface(canvas, bounds, theme)

        val value = state.localValues[widgetConfig.id] ?: widgetConfig.settings.optDouble("value", 45.0).toFloat()
        val frac = ((value - minV) / (maxV - minV)).coerceIn(0f, 1f)
        val pad = ctx.dp(theme.widgetPaddingDp)

        t.configure(p.textPaint, theme.monoFamily, true, 9.5f, theme.textMuted, Paint.Align.CENTER)
        canvas.drawText(widgetConfig.title, bounds.centerX(), bounds.top + pad + ctx.dp(6f), p.textPaint)

        val radius = (minOf(bounds.width() - pad * 2f, bounds.height() - ctx.dp(56f)) * 0.45f).coerceAtLeast(ctx.dp(24f))
        p.drawRotaryKnob(canvas, bounds.centerX(), bounds.centerY() - ctx.dp(2f), radius, frac, theme, dragging)

        t.configure(p.textPaint, theme.monoFamily, true, 16f, if (dragging) theme.accent else theme.textPrimary, Paint.Align.CENTER)
        canvas.drawText("${value.toInt()}${widgetConfig.settings.optString("unit", "%")}", bounds.centerX(), bounds.bottom - pad - ctx.dp(2f), p.textPaint)
    }

    override fun onTouch(event: MotionEvent, ctx: WidgetRenderContext, state: WidgetState): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                dragging = true
                startY = event.y
                startVal = state.localValues[widgetConfig.id] ?: widgetConfig.settings.optDouble("value", 45.0).toFloat()
                ctx.callbacks.onRequestRedraw()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dy = startY - event.y
                val delta = (dy / ctx.dp(120f)) * (maxV - minV)
                val v = (startVal + delta).coerceIn(minV, maxV)
                val step = (v / 10f).toInt()
                if (step != lastHapticStep) {
                    lastHapticStep = step
                    ctx.callbacks.onHaptic(false)
                }
                ctx.callbacks.onLocalControlChanged(widgetConfig.id, v)
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dragging = false
                ctx.callbacks.onRequestRedraw()
                return true
            }
        }
        return false
    }
}

class ToggleWidget(cfg: WidgetConfig) : BaseWidget(cfg) {
    private fun currentOn(state: WidgetState): Boolean {
        return when (widgetConfig.settings.optString("key", "")) {
            "hapticsEnabled" -> state.config.hapticsEnabled
            "reducedMotion" -> state.config.reducedMotion
            "previewSampleData" -> state.config.previewSampleData
            else -> false
        }
    }

    override fun onDraw(canvas: Canvas, ctx: WidgetRenderContext, theme: ThemeTokens, state: WidgetState) {
        val p = ctx.primitives
        val t = ctx.typography
        p.drawSurface(canvas, bounds, theme)

        val on = currentOn(state)
        val pad = ctx.dp(theme.widgetPaddingDp)
        t.configure(p.textPaint, theme.fontFamily, true, 12f, theme.textPrimary)
        canvas.drawText(t.fit(widgetConfig.title, p.textPaint, bounds.width() - pad * 2f), bounds.left + pad, bounds.top + pad + ctx.dp(11f), p.textPaint)

        val sub = widgetConfig.settings.optString("subtitle", "")
        if (sub.isNotEmpty()) {
            t.configure(p.textPaint, theme.monoFamily, false, 8.5f, theme.textMuted)
            canvas.drawText(sub, bounds.left + pad, bounds.top + pad + ctx.dp(24f), p.textPaint)
        }
        p.drawToggleSwitch(canvas, bounds.centerX(), bounds.bottom - pad - ctx.dp(14f), on, theme)
    }

    override fun onTouch(event: MotionEvent, ctx: WidgetRenderContext, state: WidgetState): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) return true
        if (event.actionMasked == MotionEvent.ACTION_UP && bounds.contains(event.x, event.y)) {
            ctx.callbacks.onHaptic(false)
            ctx.callbacks.onToggleConfig(widgetConfig.settings.optString("key", ""))
            return true
        }
        return false
    }
}

class MediaDeckWidget(cfg: WidgetConfig) : BaseWidget(cfg) {
    override fun onDraw(canvas: Canvas, ctx: WidgetRenderContext, theme: ThemeTokens, state: WidgetState) {
        val p = ctx.primitives
        val t = ctx.typography
        p.drawSurface(canvas, bounds, theme)

        val pad = ctx.dp(16f)
        val isLand = bounds.width() >= bounds.height()
        val artSize = if (isLand) (bounds.height() - pad * 2f).coerceAtMost(ctx.dp(165f)) else (bounds.width() - pad * 2f).coerceAtMost(ctx.dp(200f))
        val artRect = if (isLand) {
            RectF(bounds.left + pad, bounds.centerY() - artSize / 2f, bounds.left + pad + artSize, bounds.centerY() + artSize / 2f)
        } else {
            RectF(bounds.centerX() - artSize / 2f, bounds.top + pad + ctx.dp(16f), bounds.centerX() + artSize / 2f, bounds.top + pad + ctx.dp(16f) + artSize)
        }
        p.fillPaint.color = theme.surfaceElevated
        canvas.drawRoundRect(artRect, ctx.dp(theme.cardCornerRadiusDp), ctx.dp(theme.cardCornerRadiusDp), p.fillPaint)
        p.drawIcon(canvas, "music", artRect.centerX(), artRect.centerY(), 46f, p.withAlpha(theme.textMuted, 170))

        val infoLeft = if (isLand) artRect.right + ctx.dp(20f) else bounds.left + pad
        val infoRight = bounds.right - pad
        val infoTop = if (isLand) artRect.top + ctx.dp(8f) else artRect.bottom + ctx.dp(20f)

        t.configure(p.textPaint, theme.monoFamily, true, 9.5f, theme.warning)
        canvas.drawText("MEDIA INTEGRATION • SESSION 8", infoLeft, infoTop + ctx.dp(6f), p.textPaint)

        t.configure(p.textPaint, theme.fontFamily, true, 22f, theme.textPrimary)
        canvas.drawText("No Active Player", infoLeft, infoTop + ctx.dp(34f), p.textPaint)

        t.configure(p.textPaint, theme.fontFamily, false, 13f, theme.textSecondary)
        canvas.drawText(t.fit("Apple Music & Spotify connect in Session 8", p.textPaint, infoRight - infoLeft), infoLeft, infoTop + ctx.dp(54f), p.textPaint)

        val barY = infoTop + ctx.dp(82f)
        p.drawProgressBar(canvas, infoLeft, barY, infoRight, barY + ctx.dp(5f), 0f, theme.accent, p.withAlpha(theme.textMuted, 60), 3f)

        val ctrlY = barY + ctx.dp(42f)
        val cx = (infoLeft + infoRight) / 2f
        val gap = ctx.dp(58f)
        p.fillPaint.color = theme.surfaceElevated
        canvas.drawCircle(cx, ctrlY, ctx.dp(22f), p.fillPaint)
        p.drawIcon(canvas, "prev", cx - gap, ctrlY, 18f, theme.textMuted)
        p.drawIcon(canvas, "play", cx + ctx.dp(1.5f), ctrlY, 20f, theme.textMuted)
        p.drawIcon(canvas, "next", cx + gap, ctrlY, 18f, theme.textMuted)
    }
}

class PlaceholderWidget(cfg: WidgetConfig) : BaseWidget(cfg) {
    override fun onDraw(canvas: Canvas, ctx: WidgetRenderContext, theme: ThemeTokens, state: WidgetState) {
        val p = ctx.primitives
        val t = ctx.typography
        p.drawSurface(canvas, bounds, theme)

        val pad = ctx.dp(theme.widgetPaddingDp)
        val badge = widgetConfig.settings.optString("badge", "PLANNED")
        val sub = widgetConfig.settings.optString("subtitle", "Scheduled for a later session")
        val large = widgetConfig.settings.optBoolean("large", false)

        t.configure(p.textPaint, theme.monoFamily, true, 9.5f, theme.textMuted)
        canvas.drawText(widgetConfig.title, bounds.left + pad, bounds.top + pad + ctx.dp(6f), p.textPaint)

        t.configure(p.textPaint, theme.monoFamily, true, 8.5f, theme.accent, Paint.Align.RIGHT)
        canvas.drawText(badge, bounds.right - pad, bounds.top + pad + ctx.dp(6f), p.textPaint)

        if (large) {
            p.drawIcon(canvas, "touch", bounds.centerX(), bounds.centerY() - ctx.dp(14f), 40f, p.withAlpha(theme.accent, 180))
            t.configure(p.textPaint, theme.fontFamily, false, 13f, theme.textSecondary, Paint.Align.CENTER)
            canvas.drawText(t.fit(sub, p.textPaint, bounds.width() - pad * 2f), bounds.centerX(), bounds.centerY() + ctx.dp(26f), p.textPaint)
        } else {
            t.configure(p.textPaint, theme.fontFamily, false, 11.5f, theme.textSecondary, Paint.Align.CENTER)
            canvas.drawText(t.fit(sub, p.textPaint, bounds.width() - pad * 2f), bounds.centerX(), bounds.centerY() + ctx.dp(8f), p.textPaint)
        }
    }
}

class DiagnosticsPanelWidget(cfg: WidgetConfig) : BaseWidget(cfg) {
    private val sparkBuf = FloatArray(32)
    private val btnPingRect = RectF()
    private val btnActRect = RectF()

    override fun onDraw(canvas: Canvas, ctx: WidgetRenderContext, theme: ThemeTokens, state: WidgetState) {
        val p = ctx.primitives
        val t = ctx.typography
        p.drawSurface(canvas, bounds, theme)

        val s = state.dashboard
        val hw = s.hardware
        val pad = ctx.dp(12f)
        val x = bounds.left + pad
        val maxW = bounds.width() - pad * 2f
        val isLand = bounds.width() >= bounds.height()

        t.configure(p.textPaint, theme.monoFamily, true, 10f, theme.accent)
        canvas.drawText("DEVICE & PROTOCOL DIAGNOSTICS • rev ${state.config.revision} • ${theme.name}", x, bounds.top + pad + ctx.dp(6f), p.textPaint)

        var y = bounds.top + pad + ctx.dp(26f)
        val lh = ctx.dp(16f)

        t.configure(p.textPaint, theme.monoFamily, false, 10f, theme.textPrimary)
        canvas.drawText(t.fit("Mac: ${s.host.hostName} (${s.host.hostModel}) • ${s.host.hostOS}", p.textPaint, maxW), x, y, p.textPaint); y += lh
        t.configure(p.textPaint, theme.monoFamily, false, 9.8f, theme.textSecondary)
        canvas.drawText(t.fit("Vivo: ${hw.model} • API ${hw.sdkInt} • ${hw.abi} • ${hw.screenWidth}x${hw.screenHeight}@${hw.densityDpi}dpi", p.textPaint, maxW), x, y, p.textPaint); y += lh
        canvas.drawText(t.fit("GPU: ${hw.glesRenderer} (${hw.glesVersion})", p.textPaint, maxW), x, y, p.textPaint); y += lh
        canvas.drawText(t.fit(String.format(Locale.US, "App Java+Native PSS (excl. GL): %.1f MB • Free RAM: %d/%d MB", s.appMemMb, hw.availRamMb, hw.totalRamMb), p.textPaint, maxW), x, y, p.textPaint); y += lh
        canvas.drawText(t.fit(String.format(Locale.US, "Battery: %d%% %s • %.1f°C • %dmV • Draw %.1fms (slow:%d)", s.battery.percent, if (s.battery.charging) "CHG" else "BAT", s.battery.tempC, s.battery.voltageMv, ctx.perf.avgDrawMs, ctx.perf.slowFrameCount), p.textPaint, maxW), x, y, p.textPaint); y += lh
        canvas.drawText(t.fit(String.format(Locale.US, "RTT: last %.2f | min %.2f | avg %.2f | max %.2f ms (n=%d) • Tx %d / Rx %d", s.rtt.lastMs, s.rtt.minMs, s.rtt.avgMs, s.rtt.maxMs, s.rtt.samples, s.messagesSent, s.messagesRecv), p.textPaint, maxW), x, y, p.textPaint); y += lh
        t.configure(p.textPaint, theme.monoFamily, false, 9.8f, theme.success)
        canvas.drawText(t.fit("Last Action: ${s.lastActionResult}", p.textPaint, maxW), x, y, p.textPaint); y += lh + ctx.dp(4f)

        val btnH = ctx.dp(38f)
        val chartBottom = bounds.bottom - pad - btnH - ctx.dp(8f)
        if (chartBottom - y > ctx.dp(24f)) {
            val hist = s.rtt.history
            val n = minOf(hist.size, sparkBuf.size)
            for (i in 0 until n) sparkBuf[i] = hist[hist.size - n + i]
            p.tmpRect.set(x, y, if (isLand) bounds.right - pad else bounds.right - pad, chartBottom)
            p.drawChart(canvas, p.tmpRect, sparkBuf, n, theme.accent, theme.graphStyle)
        }

        val bw = (maxW - ctx.dp(10f)) / 2f
        val bt = bounds.bottom - pad - btnH
        btnPingRect.set(x, bt, x + bw, bt + btnH)
        btnActRect.set(x + bw + ctx.dp(10f), bt, bounds.right - pad, bt + btnH)
        drawDiagBtn(canvas, ctx, theme, btnPingRect, "PING MAC", theme.accent)
        drawDiagBtn(canvas, ctx, theme, btnActRect, "SEND TEST ACTION", theme.success)
    }

    private fun drawDiagBtn(canvas: Canvas, ctx: WidgetRenderContext, theme: ThemeTokens, rect: RectF, label: String, color: Int) {
        val r = ctx.dp(theme.buttonCornerRadiusDp.coerceAtMost(10f))
        ctx.primitives.fillPaint.color = color
        canvas.drawRoundRect(rect, r, r, ctx.primitives.fillPaint)
        ctx.typography.configure(ctx.primitives.textPaint, theme.monoFamily, true, 11f, 0xFF070A0F.toInt(), Paint.Align.CENTER)
        canvas.drawText(label, rect.centerX(), ctx.typography.baselineY(rect.centerY(), ctx.primitives.textPaint), ctx.primitives.textPaint)
    }

    override fun onTouch(event: MotionEvent, ctx: WidgetRenderContext, state: WidgetState): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            return btnPingRect.contains(event.x, event.y) || btnActRect.contains(event.x, event.y)
        }
        if (event.actionMasked == MotionEvent.ACTION_UP) {
            if (btnPingRect.contains(event.x, event.y)) {
                ctx.callbacks.onHaptic(false)
                ctx.callbacks.onAction("local.ping")
                return true
            }
            if (btnActRect.contains(event.x, event.y)) {
                ctx.callbacks.onHaptic(false)
                ctx.callbacks.onAction("dockpanel.test.ping_mac")
                return true
            }
        }
        return false
    }
}
