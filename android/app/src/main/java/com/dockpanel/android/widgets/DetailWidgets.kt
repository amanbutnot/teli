package com.dockpanel.android.widgets

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import com.dockpanel.android.layout.WidgetConfig
import com.dockpanel.android.theme.ThemeTokens
import java.util.Locale

fun registerDetailWidgets(registry: WidgetRegistry) {
    registry.register("cpu_detail") { CpuDetailWidget(it) }
    registry.register("mem_detail") { MemoryDetailWidget(it) }
    registry.register("net_detail") { NetworkDetailWidget(it) }
    registry.register("storage_detail") { StorageDetailWidget(it) }
    registry.register("gpu_detail") { GpuThermalDetailWidget(it) }
}

private fun formatRateShort(bps: Double): String {
    return when {
        bps >= 1024.0 * 1024.0 -> String.format(Locale.US, "%.2f MB/s", bps / (1024.0 * 1024.0))
        bps >= 1024.0 -> String.format(Locale.US, "%.0f KB/s", bps / 1024.0)
        else -> String.format(Locale.US, "%.0f B/s", bps)
    }
}

private fun formatBytesGB(bytes: Long): String {
    return String.format(Locale.US, "%.1f GB", bytes / (1024.0 * 1024.0 * 1024.0))
}

private fun formatBytesMB(bytes: Long): String {
    return String.format(Locale.US, "%.0f MB", bytes / (1024.0 * 1024.0))
}

abstract class BaseDetailWidget(cfg: WidgetConfig) : BaseWidget(cfg) {
    protected val backRect = RectF()
    protected val nextBtnRect = RectF()
    protected open val nextPageId: String? = null
    protected open val nextPageLabel: String = ""

    protected fun drawHeader(canvas: Canvas, ctx: WidgetRenderContext, theme: ThemeTokens, title: String, subtitle: String) {
        val p = ctx.primitives
        val t = ctx.typography
        val pad = ctx.dp(11f)
        val btnW = ctx.dp(60f)
        val btnH = ctx.dp(26f)
        backRect.set(bounds.left + pad, bounds.top + pad - ctx.dp(2f), bounds.left + pad + btnW, bounds.top + pad - ctx.dp(2f) + btnH)
        p.fillPaint.color = theme.surfaceElevated
        canvas.drawRoundRect(backRect, ctx.dp(theme.buttonCornerRadiusDp.coerceAtMost(10f)), ctx.dp(theme.buttonCornerRadiusDp.coerceAtMost(10f)), p.fillPaint)
        t.configure(p.textPaint, theme.monoFamily, true, 9.5f, theme.accent, Paint.Align.CENTER)
        canvas.drawText("← BACK", backRect.centerX(), t.baselineY(backRect.centerY(), p.textPaint), p.textPaint)

        t.configure(p.textPaint, theme.fontFamily, true, 14f, theme.textPrimary)
        canvas.drawText(title, backRect.right + ctx.dp(10f), t.baselineY(backRect.centerY(), p.textPaint), p.textPaint)

        val np = nextPageId
        if (np != null) {
            val nw = ctx.dp(74f)
            nextBtnRect.set(bounds.right - pad - nw, backRect.top, bounds.right - pad, backRect.bottom)
            p.fillPaint.color = theme.surfaceElevated
            canvas.drawRoundRect(nextBtnRect, ctx.dp(theme.buttonCornerRadiusDp.coerceAtMost(10f)), ctx.dp(theme.buttonCornerRadiusDp.coerceAtMost(10f)), p.fillPaint)
            t.configure(p.textPaint, theme.monoFamily, true, 9f, theme.textSecondary, Paint.Align.CENTER)
            canvas.drawText(nextPageLabel, nextBtnRect.centerX(), t.baselineY(nextBtnRect.centerY(), p.textPaint), p.textPaint)
        } else {
            nextBtnRect.setEmpty()
            t.configure(p.textPaint, theme.monoFamily, false, 9.2f, theme.textMuted, Paint.Align.RIGHT)
            canvas.drawText(subtitle, bounds.right - pad, t.baselineY(backRect.centerY(), p.textPaint), p.textPaint)
        }
    }

    override fun onTouch(event: MotionEvent, ctx: WidgetRenderContext, state: WidgetState): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            return backRect.contains(event.x, event.y) || (!nextBtnRect.isEmpty && nextBtnRect.contains(event.x, event.y))
        }
        if (event.actionMasked == MotionEvent.ACTION_UP) {
            if (backRect.contains(event.x, event.y)) {
                ctx.callbacks.onHaptic(false)
                ctx.callbacks.onNavigate("system")
                return true
            }
            val np = nextPageId
            if (np != null && nextBtnRect.contains(event.x, event.y)) {
                ctx.callbacks.onHaptic(false)
                ctx.callbacks.onNavigate(np)
                return true
            }
        }
        return false
    }
}

class CpuDetailWidget(cfg: WidgetConfig) : BaseDetailWidget(cfg) {
    override val nextPageId: String = "mem_detail"
    override val nextPageLabel: String = "MEM →"

    override fun onDraw(canvas: Canvas, ctx: WidgetRenderContext, theme: ThemeTokens, state: WidgetState) {
        val p = ctx.primitives
        val t = ctx.typography
        p.drawSurface(canvas, bounds, theme)
        drawHeader(canvas, ctx, theme, "CPU & PER-CORE", "")

        val m = state.dashboard.metrics
        val cpu = m?.cpu
        val pad = ctx.dp(12f)
        val top = bounds.top + ctx.dp(44f)
        val x = bounds.left + pad
        val isLand = bounds.width() >= bounds.height()

        if (cpu == null || !cpu.available) {
            t.configure(p.textPaint, theme.monoFamily, false, 12f, theme.textMuted, Paint.Align.CENTER)
            canvas.drawText("Waiting for live CPU telemetry…", bounds.centerX(), bounds.centerY(), p.textPaint)
            return
        }

        // Top summary row
        t.configure(p.textPaint, theme.fontFamily, true, 32f, theme.textPrimary)
        canvas.drawText(String.format(Locale.US, "%.1f%%", cpu.totalPct), x, top + ctx.dp(24f), p.textPaint)

        t.configure(p.textPaint, theme.monoFamily, false, 9.8f, theme.textSecondary)
        canvas.drawText(
            String.format(Locale.US, "USR %.1f%%  SYS %.1f%%  IDLE %.1f%%  •  LOAD %.2f / %.2f / %.2f", cpu.userPct, cpu.systemPct, cpu.idlePct, cpu.load1, cpu.load5, cpu.load15),
            x, top + ctx.dp(42f), p.textPaint
        )

        val splitIdx = cpu.effCores.coerceIn(0, cpu.perCorePct.size)
        val barRect = if (isLand) {
            RectF(x, top + ctx.dp(54f), bounds.left + bounds.width() * 0.54f, bounds.bottom - pad - ctx.dp(16f))
        } else {
            RectF(x, top + ctx.dp(56f), bounds.right - pad, top + ctx.dp(165f))
        }
        p.drawBarChart(canvas, barRect, cpu.perCorePct, theme.accent, theme.success, p.withAlpha(theme.textMuted, 40), splitIdx, if (theme.style == "monochrome") 1.5f else 4f)

        t.configure(p.textPaint, theme.monoFamily, false, 8.6f, theme.textMuted)
        canvas.drawText("${cpu.effCores}E + ${cpu.perfCores}P cores (freq: privileged)", barRect.left, barRect.bottom + ctx.dp(12f), p.textPaint)

        // Right column (landscape) or lower half (portrait): history + top CPU processes
        val rLeft = if (isLand) barRect.right + ctx.dp(14f) else x
        val rTop = if (isLand) top + ctx.dp(54f) else barRect.bottom + ctx.dp(26f)
        val rRight = bounds.right - pad

        val histH = ctx.dp(if (isLand) 68f else 84f)
        val hRect = RectF(rLeft, rTop, rRight, rTop + histH)
        p.drawChart(canvas, hRect, m.history.cpu, m.history.cpu.size, theme.accent, theme.graphStyle)

        var py = hRect.bottom + ctx.dp(18f)
        t.configure(p.textPaint, theme.monoFamily, true, 9f, theme.textMuted)
        canvas.drawText("TOP CPU PROCESSES (PER-CORE %)", rLeft, py, p.textPaint)
        py += ctx.dp(14f)
        val procs = m.processes.topCpu.take(4)
        for (proc in procs) {
            if (py > bounds.bottom - ctx.dp(10f)) break
            t.configure(p.textPaint, theme.monoFamily, false, 9.6f, theme.textPrimary)
            canvas.drawText(t.fit(proc.name, p.textPaint, (rRight - rLeft) - ctx.dp(56f)), rLeft, py, p.textPaint)
            t.configure(p.textPaint, theme.monoFamily, true, 9.6f, theme.accent, Paint.Align.RIGHT)
            canvas.drawText(String.format(Locale.US, "%.1f%%", proc.cpuPct), rRight, py, p.textPaint)
            py += ctx.dp(15f)
        }
    }
}

class MemoryDetailWidget(cfg: WidgetConfig) : BaseDetailWidget(cfg) {
    override val nextPageId: String = "net_detail"
    override val nextPageLabel: String = "NET →"

    override fun onDraw(canvas: Canvas, ctx: WidgetRenderContext, theme: ThemeTokens, state: WidgetState) {
        val p = ctx.primitives
        val t = ctx.typography
        p.drawSurface(canvas, bounds, theme)
        drawHeader(canvas, ctx, theme, "UNIFIED MEMORY", "")

        val m = state.dashboard.metrics
        val mem = m?.memory
        val pad = ctx.dp(12f)
        val top = bounds.top + ctx.dp(46f)
        val x = bounds.left + pad
        val maxW = bounds.width() - pad * 2f

        if (mem == null || !mem.available || mem.totalBytes <= 0L) {
            t.configure(p.textPaint, theme.monoFamily, false, 12f, theme.textMuted, Paint.Align.CENTER)
            canvas.drawText("Waiting for live memory telemetry…", bounds.centerX(), bounds.centerY(), p.textPaint)
            return
        }

        val pColor = when (mem.pressureLevel) {
            1 -> theme.success
            2 -> theme.warning
            else -> theme.error
        }

        t.configure(p.textPaint, theme.fontFamily, true, 28f, theme.textPrimary)
        canvas.drawText("${formatBytesGB(mem.usedBytes)} / ${formatBytesGB(mem.totalBytes)}", x, top + ctx.dp(22f), p.textPaint)

        t.configure(p.textPaint, theme.monoFamily, true, 10f, pColor, Paint.Align.RIGHT)
        canvas.drawText("PRESSURE: ${mem.pressureLabel}", bounds.right - pad, top + ctx.dp(20f), p.textPaint)

        val tot = mem.totalBytes.toFloat().coerceAtLeast(1f)
        val barRect = RectF(x, top + ctx.dp(34f), bounds.right - pad, top + ctx.dp(50f))
        p.drawStackedBar(
            canvas, barRect,
            floatArrayOf(mem.wiredBytes / tot, mem.activeBytes / tot, mem.compressedBytes / tot),
            intArrayOf(theme.error, theme.accent, theme.warning),
            p.withAlpha(theme.textMuted, 40),
            if (theme.style == "monochrome") 2f else 6f
        )

        t.configure(p.textPaint, theme.monoFamily, false, 9.5f, theme.textSecondary)
        canvas.drawText(
            "Wired ${formatBytesGB(mem.wiredBytes)}  •  Active ${formatBytesGB(mem.activeBytes)}  •  Compressed ${formatBytesGB(mem.compressedBytes)}  •  Swap ${formatBytesGB(mem.swapUsedBytes)}",
            x, barRect.bottom + ctx.dp(15f), p.textPaint
        )

        val isLand = bounds.width() >= bounds.height()
        val midTop = barRect.bottom + ctx.dp(30f)
        val hRect = if (isLand) RectF(x, midTop, bounds.left + bounds.width() * 0.48f, bounds.bottom - pad) else RectF(x, midTop, bounds.right - pad, midTop + ctx.dp(110f))
        p.drawChart(canvas, hRect, m.history.mem, m.history.mem.size, theme.accentSecondary, theme.graphStyle)

        val pLeft = if (isLand) hRect.right + ctx.dp(16f) else x
        var py = if (isLand) midTop + ctx.dp(8f) else hRect.bottom + ctx.dp(24f)
        t.configure(p.textPaint, theme.monoFamily, true, 9f, theme.textMuted)
        canvas.drawText("TOP MEMORY PROCESSES", pLeft, py, p.textPaint)
        py += ctx.dp(16f)
        for (proc in m.processes.topMem.take(5)) {
            if (py > bounds.bottom - ctx.dp(10f)) break
            t.configure(p.textPaint, theme.monoFamily, false, 9.8f, theme.textPrimary)
            canvas.drawText(t.fit(proc.name, p.textPaint, (bounds.right - pad - pLeft) - ctx.dp(62f)), pLeft, py, p.textPaint)
            t.configure(p.textPaint, theme.monoFamily, true, 9.8f, theme.accentSecondary, Paint.Align.RIGHT)
            canvas.drawText(formatBytesMB(proc.residentBytes), bounds.right - pad, py, p.textPaint)
            py += ctx.dp(16f)
        }
    }
}

class NetworkDetailWidget(cfg: WidgetConfig) : BaseDetailWidget(cfg) {
    override val nextPageId: String = "storage_detail"
    override val nextPageLabel: String = "SSD →"

    override fun onDraw(canvas: Canvas, ctx: WidgetRenderContext, theme: ThemeTokens, state: WidgetState) {
        val p = ctx.primitives
        val t = ctx.typography
        p.drawSurface(canvas, bounds, theme)
        drawHeader(canvas, ctx, theme, "NETWORK", "")

        val m = state.dashboard.metrics
        val net = m?.network
        val pad = ctx.dp(12f)
        val top = bounds.top + ctx.dp(48f)
        val x = bounds.left + pad

        if (net == null || !net.available) {
            t.configure(p.textPaint, theme.monoFamily, false, 12f, theme.textMuted, Paint.Align.CENTER)
            canvas.drawText("No active network interface detected", bounds.centerX(), bounds.centerY(), p.textPaint)
            return
        }

        t.configure(p.textPaint, theme.monoFamily, true, 10f, theme.accent)
        canvas.drawText("↓ DOWN  ${formatRateShort(net.downBps)}", x, top + ctx.dp(14f), p.textPaint)

        t.configure(p.textPaint, theme.monoFamily, true, 10f, theme.success)
        canvas.drawText("↑ UP  ${formatRateShort(net.upBps)}", x + ctx.dp(170f), top + ctx.dp(14f), p.textPaint)

        t.configure(p.textPaint, theme.monoFamily, false, 9.5f, theme.textSecondary, Paint.Align.RIGHT)
        canvas.drawText("${net.iface}  •  Rx ${formatBytesGB(net.totalRx)}  Tx ${formatBytesGB(net.totalTx)}", bounds.right - pad, top + ctx.dp(14f), p.textPaint)

        val chartRect = RectF(x, top + ctx.dp(28f), bounds.right - pad, bounds.bottom - pad - ctx.dp(18f))
        p.drawDualChart(canvas, chartRect, m.history.netDown, m.history.netUp, theme.accent, theme.success, theme.graphStyle)

        t.configure(p.textPaint, theme.monoFamily, false, 8.8f, theme.textMuted)
        canvas.drawText("Source: getifaddrs AF_LINK (loopback & virtual tunnels excluded)", x, bounds.bottom - pad - ctx.dp(2f), p.textPaint)
    }
}

class StorageDetailWidget(cfg: WidgetConfig) : BaseDetailWidget(cfg) {
    override val nextPageId: String = "gpu_detail"
    override val nextPageLabel: String = "GPU →"

    override fun onDraw(canvas: Canvas, ctx: WidgetRenderContext, theme: ThemeTokens, state: WidgetState) {
        val p = ctx.primitives
        val t = ctx.typography
        p.drawSurface(canvas, bounds, theme)
        drawHeader(canvas, ctx, theme, "SSD STORAGE (APFS)", "")

        val m = state.dashboard.metrics
        val st = m?.storage
        val pad = ctx.dp(12f)
        val top = bounds.top + ctx.dp(48f)
        val x = bounds.left + pad

        if (st == null || !st.capAvailable) {
            t.configure(p.textPaint, theme.monoFamily, false, 12f, theme.textMuted, Paint.Align.CENTER)
            canvas.drawText("Waiting for storage telemetry…", bounds.centerX(), bounds.centerY(), p.textPaint)
            return
        }

        t.configure(p.textPaint, theme.fontFamily, true, 24f, theme.textPrimary)
        canvas.drawText("${formatBytesGB(st.usedBytes)} / ${formatBytesGB(st.totalBytes)}  (${String.format(Locale.US, "%.0f%%", st.usedPct)})", x, top + ctx.dp(20f), p.textPaint)

        val barRect = RectF(x, top + ctx.dp(32f), bounds.right - pad, top + ctx.dp(46f))
        p.drawProgressBar(canvas, barRect.left, barRect.top, barRect.right, barRect.bottom, (st.usedPct / 100.0).toFloat(), theme.accent, p.withAlpha(theme.textMuted, 45), if (theme.style == "monochrome") 2f else 6f)

        t.configure(p.textPaint, theme.monoFamily, false, 10f, theme.textSecondary)
        canvas.drawText("READ ${formatRateShort(st.readBps)}   •   WRITE ${formatRateShort(st.writeBps)}   •   FREE ${formatBytesGB(st.availBytes)}", x, barRect.bottom + ctx.dp(18f), p.textPaint)

        val chartRect = RectF(x, barRect.bottom + ctx.dp(30f), bounds.right - pad, bounds.bottom - pad - ctx.dp(16f))
        p.drawDualChart(canvas, chartRect, m.history.diskRead, m.history.diskWrite, theme.accent, theme.warning, theme.graphStyle)

        t.configure(p.textPaint, theme.monoFamily, false, 8.6f, theme.textMuted)
        canvas.drawText("APFS shared container (statfs /System/Volumes/Data) + IOBlockStorageDriver", x, bounds.bottom - pad - ctx.dp(2f), p.textPaint)
    }
}

class GpuThermalDetailWidget(cfg: WidgetConfig) : BaseDetailWidget(cfg) {
    override val nextPageId: String = "cpu_detail"
    override val nextPageLabel: String = "CPU →"

    override fun onDraw(canvas: Canvas, ctx: WidgetRenderContext, theme: ThemeTokens, state: WidgetState) {
        val p = ctx.primitives
        val t = ctx.typography
        p.drawSurface(canvas, bounds, theme)
        drawHeader(canvas, ctx, theme, "GPU & THERMALS", "")

        val m = state.dashboard.metrics
        val gpu = m?.gpu
        val th = m?.thermal
        val pad = ctx.dp(12f)
        val top = bounds.top + ctx.dp(46f)
        val x = bounds.left + pad
        val maxW = bounds.width() - pad * 2f

        val gUtil = if (gpu != null && gpu.available && gpu.utilPct >= 0) "${gpu.utilPct}%" else "UNAVAILABLE"
        t.configure(p.textPaint, theme.fontFamily, true, 24f, if (gpu?.available == true) theme.textPrimary else theme.textMuted)
        canvas.drawText("GPU: $gUtil", x, top + ctx.dp(20f), p.textPaint)

        if (gpu != null && gpu.available) {
            t.configure(p.textPaint, theme.monoFamily, false, 9.5f, theme.textSecondary)
            canvas.drawText(
                "Renderer ${gpu.rendererPct}%  •  Tiler ${gpu.tilerPct}%  •  Mem ${formatBytesGB(gpu.inUseMemBytes)}/${formatBytesGB(gpu.allocMemBytes)}",
                x, top + ctx.dp(37f), p.textPaint
            )
        }

        val pLabel = th?.pressureLabel ?: "—"
        val pCol = if (pLabel == "NOMINAL") theme.success else theme.warning
        t.configure(p.textPaint, theme.monoFamily, true, 9.8f, pCol, Paint.Align.RIGHT)
        canvas.drawText("THERMAL: $pLabel", bounds.right - pad, top + ctx.dp(18f), p.textPaint)

        val tempStr = if (th != null && th.sensorsAvailable) {
            String.format(Locale.US, "%s: %.1f °C", th.selectedSensor, th.selectedCelsius)
        } else {
            "Sensors: unavailable"
        }
        t.configure(p.textPaint, theme.monoFamily, false, 9.8f, theme.warning, Paint.Align.RIGHT)
        canvas.drawText(tempStr, bounds.right - pad, top + ctx.dp(36f), p.textPaint)

        val chartRect = RectF(x, top + ctx.dp(48f), bounds.right - pad, top + ctx.dp(136f))
        p.drawChart(canvas, chartRect, m?.history?.gpu ?: FloatArray(0), m?.history?.gpu?.size ?: 0, theme.success, theme.graphStyle)

        t.configure(p.textPaint, theme.monoFamily, false, 9f, theme.textMuted)
        canvas.drawText(t.fit("GPU source: IOAccelerator PerformanceStatistics (experimental, no root) • Power/Freq: privileged • Fan RPM: unsupported", p.textPaint, maxW), x, bounds.bottom - pad - ctx.dp(4f), p.textPaint)
    }
}
