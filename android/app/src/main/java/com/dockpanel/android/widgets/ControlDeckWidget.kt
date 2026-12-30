package com.dockpanel.android.widgets

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.view.MotionEvent
import com.dockpanel.android.layout.WidgetConfig
import com.dockpanel.android.theme.ThemeTokens

fun registerControlDeckWidgets(registry: WidgetRegistry) {
    registry.register("control_deck") { ControlDeckWidget(it) }
}

private data class DeckBtn(
    val rect: RectF = RectF(),
    val actionId: String = "",
    val label: String = "",
    val icon: String = "bolt",
    val subtitle: String = "",
    val confirm: Boolean = false,
    val available: Boolean = true,
    val running: Boolean = false,
    val accent: Boolean = false
)

class ControlDeckWidget(cfg: WidgetConfig) : BaseWidget(cfg) {
    private var tab = 0 // 0=Deck, 1=Apps, 2=Macros
    private val tabRects = arrayOf(RectF(), RectF(), RectF())
    private val btns = ArrayList<DeckBtn>(12)
    private val volSliderRect = RectF()
    private val knobRect = RectF()

    private var draggingSlider = false
    private var draggingKnob = false
    private var knobStartY = 0f
    private var knobStartVol = 50f
    private var localVolPct = -1
    private var lastSentVolMs = 0L
    private var pendingConfirmId: String? = null
    private var confirmExpireMs = 0L
    private var lastHapticStep = -1

    private val appList = listOf(
        Triple("Finder", "app.finder", "grid"),
        Triple("Safari", "app.safari", "grid"),
        Triple("Chrome", "app.chrome", "grid"),
        Triple("Terminal", "app.terminal", "bolt"),
        Triple("Antigravity", "app.antigravity", "bolt"),
        Triple("Blender", "app.blender", "palette"),
        Triple("Godot", "app.godot", "play"),
        Triple("Spotify", "app.spotify", "music"),
        Triple("Music", "app.music", "music")
    )

    override fun onDraw(canvas: Canvas, ctx: WidgetRenderContext, theme: ThemeTokens, state: WidgetState) {
        val p = ctx.primitives
        val t = ctx.typography
        val pad = ctx.dp(4f)
        val tabH = ctx.dp(30f)
        val labels = arrayOf("DECK", "APPS", "MACROS")
        val tw = ctx.dp(74f)
        for (i in 0..2) {
            val l = bounds.left + pad + i * (tw + ctx.dp(6f))
            tabRects[i].set(l, bounds.top, l + tw, bounds.top + tabH)
            p.fillPaint.color = if (tab == i) theme.navActive else theme.surface
            canvas.drawRoundRect(tabRects[i], ctx.dp(theme.buttonCornerRadiusDp.coerceAtMost(12f)), ctx.dp(theme.buttonCornerRadiusDp.coerceAtMost(12f)), p.fillPaint)
            t.configure(p.textPaint, theme.monoFamily, true, 9.2f, if (tab == i) theme.accent else theme.textSecondary, Paint.Align.CENTER)
            canvas.drawText(labels[i], tabRects[i].centerX(), t.baselineY(tabRects[i].centerY(), p.textPaint), p.textPaint)
        }

        val ctl = state.dashboard.controlState
        val axText = if (ctl.accessibilityOk) "AX OK" else "AX REQ"
        val axColor = if (ctl.accessibilityOk) theme.success else theme.warning
        t.configure(p.textPaint, theme.monoFamily, true, 8.8f, axColor, Paint.Align.RIGHT)
        canvas.drawText(axText, bounds.right - ctx.dp(6f), t.baselineY(tabRects[0].centerY(), p.textPaint), p.textPaint)

        val areaTop = bounds.top + tabH + ctx.dp(8f)
        val area = RectF(bounds.left, areaTop, bounds.right, bounds.bottom)
        btns.clear()

        when (tab) {
            0 -> drawDeckTab(canvas, ctx, theme, state, area)
            1 -> drawAppsTab(canvas, ctx, theme, state, area)
            else -> drawMacrosTab(canvas, ctx, theme, area)
        }
    }

    private fun drawDeckTab(canvas: Canvas, ctx: WidgetRenderContext, theme: ThemeTokens, state: WidgetState, area: RectF) {
        val p = ctx.primitives
        val t = ctx.typography
        val gap = ctx.dp(7f)
        val audio = state.dashboard.controlState.audio
        val displayVol = when {
            draggingSlider || draggingKnob -> localVolPct.coerceIn(0, 100)
            audio.volumePct >= 0 -> audio.volumePct
            localVolPct >= 0 -> localVolPct
            else -> 0
        }

        val isLand = area.width() >= area.height()
        val rowH = (area.height() - gap * 2f) / 3f

        if (isLand) {
            // Row 0: Prev, Play/Pause, Next, Mute
            val w4 = (area.width() - gap * 3f) / 4f
            addAndDrawBtn(canvas, ctx, theme, RectF(area.left, area.top, area.left + w4, area.top + rowH), "media.prev", "Prev", "prev", "MEDIA")
            addAndDrawBtn(canvas, ctx, theme, RectF(area.left + (w4 + gap), area.top, area.left + (w4 + gap) + w4, area.top + rowH), "media.play_pause", "Play/Pause", "play", "MEDIA", accent = true)
            addAndDrawBtn(canvas, ctx, theme, RectF(area.left + (w4 + gap) * 2, area.top, area.left + (w4 + gap) * 2 + w4, area.top + rowH), "media.next", "Next", "next", "MEDIA")
            addAndDrawBtn(canvas, ctx, theme, RectF(area.left + (w4 + gap) * 3, area.top, area.right, area.top + rowH), "audio.toggle_mute", if (audio.muted) "Unmute" else "Mute", "music", if (audio.muted) "MUTED" else "AUDIO")

            // Row 1: Volume slider (col 0..8) + Rotary knob (col 8..12, spans rows 1..2)
            val r1Top = area.top + rowH + gap
            val r2Top = r1Top + rowH + gap
            val knobW = (area.width() - gap) * 0.28f
            val leftW = area.width() - knobW - gap

            volSliderRect.set(area.left, r1Top, area.left + leftW, r1Top + rowH)
            p.drawSurface(canvas, volSliderRect, theme)
            val pad = ctx.dp(11f)
            t.configure(p.textPaint, theme.monoFamily, true, 9f, theme.textMuted)
            canvas.drawText(if (audio.deviceName.isNotEmpty()) t.fit("VOLUME • ${audio.deviceName}", p.textPaint, volSliderRect.width() - ctx.dp(70f)) else "MAC VOLUME", volSliderRect.left + pad, volSliderRect.top + pad + ctx.dp(5f), p.textPaint)
            t.configure(p.textPaint, theme.monoFamily, true, 16f, if (audio.muted) theme.warning else theme.textPrimary, Paint.Align.RIGHT)
            canvas.drawText(if (audio.available) "$displayVol%" else "N/A", volSliderRect.right - pad, volSliderRect.top + pad + ctx.dp(8f), p.textPaint)
            val barCy = volSliderRect.bottom - pad - ctx.dp(10f)
            val barH = ctx.dp(10f)
            p.drawProgressBar(canvas, volSliderRect.left + pad, barCy - barH / 2f, volSliderRect.right - pad, barCy + barH / 2f, displayVol / 100f, if (audio.muted) theme.warning else theme.accent, p.withAlpha(theme.textMuted, 55), 5f)
            val tx = volSliderRect.left + pad + (volSliderRect.width() - pad * 2f) * (displayVol / 100f)
            p.fillPaint.color = 0xFFFFFFFF.toInt()
            canvas.drawCircle(tx, barCy, ctx.dp(if (draggingSlider) 10f else 8f), p.fillPaint)

            // Rotary knob
            knobRect.set(area.left + leftW + gap, r1Top, area.right, area.bottom)
            p.drawSurface(canvas, knobRect, theme)
            t.configure(p.textPaint, theme.monoFamily, true, 8.8f, theme.textMuted, Paint.Align.CENTER)
            canvas.drawText("VOL DIAL", knobRect.centerX(), knobRect.top + pad + ctx.dp(4f), p.textPaint)
            val kr = (minOf(knobRect.width() - pad * 2f, knobRect.height() - ctx.dp(50f)) * 0.44f).coerceAtLeast(ctx.dp(22f))
            p.drawRotaryKnob(canvas, knobRect.centerX(), knobRect.centerY(), kr, displayVol / 100f, theme, draggingKnob)
            t.configure(p.textPaint, theme.monoFamily, true, 14f, theme.textPrimary, Paint.Align.CENTER)
            canvas.drawText("$displayVol%", knobRect.centerX(), knobRect.bottom - pad, p.textPaint)

            // Row 2: Spaces, Mission Control, Screenshot, Lock Mac (confirm)
            val bw4 = (leftW - gap * 3f) / 4f
            addAndDrawBtn(canvas, ctx, theme, RectF(area.left, r2Top, area.left + bw4, area.bottom), "desktop.prev_space", "Space ←", "grid", "CTRL+←")
            addAndDrawBtn(canvas, ctx, theme, RectF(area.left + (bw4 + gap), r2Top, area.left + (bw4 + gap) + bw4, area.bottom), "desktop.mission_control", "Mission", "grid", "CTRL+↑")
            addAndDrawBtn(canvas, ctx, theme, RectF(area.left + (bw4 + gap) * 2, r2Top, area.left + (bw4 + gap) * 2 + bw4, area.bottom), "system.screenshot_region", "Capture", "camera", "REGION")
            val lockConfirming = pendingConfirmId == "system.lock_mac" && SystemClock.uptimeMillis() < confirmExpireMs
            addAndDrawBtn(canvas, ctx, theme, RectF(area.left + (bw4 + gap) * 3, r2Top, area.left + leftW, area.bottom), "system.lock_mac", if (lockConfirming) "Confirm?" else "Lock Mac", "lock", if (lockConfirming) "TAP AGAIN" else "CONFIRM", confirm = true)
        } else {
            // Portrait compact layout
            val w2 = (area.width() - gap) / 2f
            val rH = (area.height() - gap * 3f) / 4f
            addAndDrawBtn(canvas, ctx, theme, RectF(area.left, area.top, area.left + w2, area.top + rH), "media.play_pause", "Play/Pause", "play", "MEDIA", accent = true)
            addAndDrawBtn(canvas, ctx, theme, RectF(area.left + w2 + gap, area.top, area.right, area.top + rH), "audio.toggle_mute", if (audio.muted) "Unmute" else "Mute", "music", "AUDIO")
            volSliderRect.set(area.left, area.top + rH + gap, area.right, area.top + rH * 2f + gap)
            p.drawSurface(canvas, volSliderRect, theme)
            val pad = ctx.dp(12f)
            t.configure(p.textPaint, theme.monoFamily, true, 10f, theme.textPrimary)
            canvas.drawText("MAC VOLUME  $displayVol%", volSliderRect.left + pad, volSliderRect.top + pad + ctx.dp(12f), p.textPaint)
            val cy = volSliderRect.centerY() + ctx.dp(14f)
            p.drawProgressBar(canvas, volSliderRect.left + pad, cy - ctx.dp(5f), volSliderRect.right - pad, cy + ctx.dp(5f), displayVol / 100f, theme.accent, p.withAlpha(theme.textMuted, 55), 5f)
            knobRect.setEmpty()
            addAndDrawBtn(canvas, ctx, theme, RectF(area.left, area.top + (rH + gap) * 2f, area.left + w2, area.top + (rH + gap) * 2f + rH), "desktop.mission_control", "Mission", "grid", "CTRL+↑")
            addAndDrawBtn(canvas, ctx, theme, RectF(area.left + w2 + gap, area.top + (rH + gap) * 2f, area.right, area.top + (rH + gap) * 2f + rH), "system.screenshot_region", "Capture", "camera", "REGION")
            addAndDrawBtn(canvas, ctx, theme, RectF(area.left, area.top + (rH + gap) * 3f, area.right, area.bottom), "system.lock_mac", "Lock Mac", "lock", "TAP TO CONFIRM", confirm = true)
        }
    }

    private fun drawAppsTab(canvas: Canvas, ctx: WidgetRenderContext, theme: ThemeTokens, state: WidgetState, area: RectF) {
        val gap = ctx.dp(7f)
        val cols = if (area.width() >= area.height()) 3 else 2
        val rows = (appList.size + cols - 1) / cols
        val cw = (area.width() - gap * (cols - 1)) / cols
        val ch = (area.height() - gap * (rows - 1)) / rows
        val statuses = state.dashboard.controlState.apps.associateBy { it.name }
        for (i in appList.indices) {
            val (name, aid, icon) = appList[i]
            val r = i / cols
            val c = i % cols
            val rect = RectF(area.left + c * (cw + gap), area.top + r * (ch + gap), area.left + c * (cw + gap) + cw, area.top + r * (ch + gap) + ch)
            val st = statuses[name]
            val installed = st?.installed ?: true
            val running = st?.running ?: false
            addAndDrawBtn(canvas, ctx, theme, rect, aid, name, icon, if (!installed) "MISSING" else if (running) "RUNNING" else "OPEN", available = installed, running = running)
        }
    }

    private fun drawMacrosTab(canvas: Canvas, ctx: WidgetRenderContext, theme: ThemeTokens, area: RectF) {
        val gap = ctx.dp(10f)
        val macros = listOf(
            Triple("macro.dev_workspace", "Dev Workspace", "Terminal + Antigravity"),
            Triple("macro.gamedev_workspace", "Game Dev", "Godot + Blender"),
            Triple("macro.focus_mode", "Focus Mode", "Mute + Focus page")
        )
        val cols = if (area.width() >= area.height()) 3 else 1
        val cw = (area.width() - gap * (cols - 1)) / cols
        val ch = if (cols == 3) area.height() else (area.height() - gap * 2f) / 3f
        for (i in macros.indices) {
            val (id, name, desc) = macros[i]
            val rect = if (cols == 3) {
                RectF(area.left + i * (cw + gap), area.top, area.left + i * (cw + gap) + cw, area.bottom)
            } else {
                RectF(area.left, area.top + i * (ch + gap), area.right, area.top + i * (ch + gap) + ch)
            }
            addAndDrawBtn(canvas, ctx, theme, rect, id, name, "bolt", desc, accent = i == 0)
        }
    }

    private fun addAndDrawBtn(
        canvas: Canvas,
        ctx: WidgetRenderContext,
        theme: ThemeTokens,
        rect: RectF,
        actionId: String,
        label: String,
        icon: String,
        subtitle: String,
        confirm: Boolean = false,
        available: Boolean = true,
        running: Boolean = false,
        accent: Boolean = false
    ) {
        btns.add(DeckBtn(rect, actionId, label, icon, subtitle, confirm, available, running, accent))
        val p = ctx.primitives
        val t = ctx.typography
        val r = ctx.dp(theme.buttonCornerRadiusDp.coerceAtMost(14f))
        p.fillPaint.color = when {
            !available -> theme.surface
            accent -> theme.surfaceAccent
            else -> theme.surfaceElevated
        }
        canvas.drawRoundRect(rect, r, r, p.fillPaint)
        if (theme.showCardBorders) {
            p.strokePaint.style = Paint.Style.STROKE
            p.strokePaint.strokeWidth = ctx.dp(theme.borderWidthDp.coerceAtLeast(1f))
            p.strokePaint.color = if (accent) theme.accent else theme.border
            canvas.drawRoundRect(rect, r, r, p.strokePaint)
        }
        if (running) {
            p.fillPaint.color = theme.success
            canvas.drawCircle(rect.right - ctx.dp(10f), rect.top + ctx.dp(10f), ctx.dp(3.5f), p.fillPaint)
        }
        val ic = if (!available) theme.textMuted else if (accent) theme.accent else theme.textPrimary
        p.drawIcon(canvas, icon, rect.centerX(), rect.centerY() - ctx.dp(10f), 17f, ic)
        t.configure(p.textPaint, theme.fontFamily, true, 11.5f, if (available) theme.textPrimary else theme.textMuted, Paint.Align.CENTER)
        canvas.drawText(t.fit(label, p.textPaint, rect.width() - ctx.dp(12f)), rect.centerX(), rect.centerY() + ctx.dp(9f), p.textPaint)
        if (subtitle.isNotEmpty()) {
            t.configure(p.textPaint, theme.monoFamily, false, 7.8f, if (running) theme.success else theme.textMuted, Paint.Align.CENTER)
            canvas.drawText(t.fit(subtitle, p.textPaint, rect.width() - ctx.dp(10f)), rect.centerX(), rect.centerY() + ctx.dp(21f), p.textPaint)
        }
    }

    override fun onTouch(event: MotionEvent, ctx: WidgetRenderContext, state: WidgetState): Boolean {
        val x = event.x
        val y = event.y
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                for (i in 0..2) {
                    if (tabRects[i].contains(x, y)) {
                        tab = i
                        ctx.callbacks.onHaptic(false)
                        ctx.callbacks.onRequestRedraw()
                        return true
                    }
                }
                if (tab == 0 && volSliderRect.contains(x, y)) {
                    draggingSlider = true
                    updateSliderFromX(x, ctx, false)
                    return true
                }
                if (tab == 0 && !knobRect.isEmpty && knobRect.contains(x, y)) {
                    draggingKnob = true
                    knobStartY = y
                    val audio = state.dashboard.controlState.audio
                    knobStartVol = if (audio.volumePct >= 0) audio.volumePct.toFloat() else localVolPct.coerceAtLeast(0).toFloat()
                    ctx.callbacks.onRequestRedraw()
                    return true
                }
                for (b in btns) {
                    if (b.rect.contains(x, y)) return true
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (draggingSlider) {
                    updateSliderFromX(x, ctx, false)
                    return true
                }
                if (draggingKnob) {
                    val dy = knobStartY - y
                    val next = (knobStartVol + (dy / ctx.dp(110f)) * 100f).toInt().coerceIn(0, 100)
                    applyVolume(next, ctx, false)
                    return true
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (draggingSlider) {
                    draggingSlider = false
                    updateSliderFromX(x, ctx, true)
                    return true
                }
                if (draggingKnob) {
                    draggingKnob = false
                    applyVolume(localVolPct.coerceIn(0, 100), ctx, true)
                    return true
                }
                if (event.actionMasked == MotionEvent.ACTION_UP) {
                    for (b in btns) {
                        if (b.rect.contains(x, y) && b.available) {
                            ctx.callbacks.onHaptic(b.confirm)
                            if (b.confirm) {
                                val now = SystemClock.uptimeMillis()
                                if (pendingConfirmId == b.actionId && now < confirmExpireMs) {
                                    pendingConfirmId = null
                                    ctx.callbacks.onAction(b.actionId)
                                } else {
                                    pendingConfirmId = b.actionId
                                    confirmExpireMs = now + 3500L
                                    ctx.callbacks.onRequestRedraw()
                                }
                            } else {
                                ctx.callbacks.onAction(b.actionId)
                            }
                            return true
                        }
                    }
                }
            }
        }
        return false
    }

    private fun updateSliderFromX(x: Float, ctx: WidgetRenderContext, forceSend: Boolean) {
        val pad = ctx.dp(11f)
        val frac = ((x - (volSliderRect.left + pad)) / (volSliderRect.width() - pad * 2f).coerceAtLeast(1f)).coerceIn(0f, 1f)
        applyVolume((frac * 100f).toInt(), ctx, forceSend)
    }

    private fun applyVolume(pct: Int, ctx: WidgetRenderContext, forceSend: Boolean) {
        localVolPct = pct
        val step = pct / 10
        if (step != lastHapticStep) {
            lastHapticStep = step
            ctx.callbacks.onHaptic(false)
        }
        val now = SystemClock.uptimeMillis()
        if (forceSend || now - lastSentVolMs > 90L) {
            lastSentVolMs = now
            ctx.callbacks.onActionWithParams("audio.set_volume", mapOf("value" to pct.toString()))
        }
        ctx.callbacks.onRequestRedraw()
    }
}
