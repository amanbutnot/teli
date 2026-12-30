package com.dockpanel.android.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.SystemClock
import android.view.MotionEvent
import com.dockpanel.android.core.DashboardState
import com.dockpanel.android.core.LinkState
import com.dockpanel.android.theme.ThemeTokens
import com.dockpanel.android.widgets.WidgetCallbacks
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Independent, theme-native page compositions for ALL non-overview screens:
 * controls, media, focus, touchpad, cpu_detail, mem_detail, net_detail,
 * storage_detail, gpu_detail, diagnostics.
 *
 * Every theme keeps identical functional semantics & real Mac bindings while
 * presenting a genuinely different spatial silhouette, control vocabulary,
 * typography, and navigation grammar.
 */
class ThemePageRenderer(private val density: Float) {
    private fun dp(v: Float): Float = v * density

    private data class HitItem(
        val rect: RectF,
        val kind: String, // action | nav | focus_toggle | focus_reset | tp_left | tp_right | sens_m | sens_p | vol_slider | tab
        val id: String = "",
        val confirm: Boolean = false
    )

    private val hits = ArrayList<HitItem>(24)
    private val timeFmt = SimpleDateFormat("HH:mm", Locale.US)
    private val secFmt = SimpleDateFormat("ss", Locale.US)
    private val dateFmt = SimpleDateFormat("EEE · MMM d", Locale.US)
    private val now = Date()
    private val tmpPath = Path()
    private val padArea = RectF()
    private val volTrackRect = RectF()

    // Interactive state shared cleanly per session
    private var controlTab = 0 // 0=Deck, 1=Apps, 2=Macros
    private var focusTotalSec = 25 * 60
    private var focusRemainSec = 25 * 60
    private var focusRunning = false
    private var focusLastTickMs = SystemClock.uptimeMillis()
    private var pendingConfirmId: String? = null
    private var confirmExpireMs = 0L

    // Touchpad state
    private var tpSens = 1.6f
    private var tpLastX = 0f
    private var tpLastY = 0f
    private var tpDownX = 0f
    private var tpDownY = 0f
    private var tpDownMs = 0L
    private var tpMoved = 0f
    private var tpMaxPtr = 0
    private var tpHeldLeft = false
    private var tpLastTapMs = 0L
    private var tpLastSendMs = 0L
    private var tpAccDx = 0f
    private var tpAccDy = 0f
    private var tpCursorX = 0.5f
    private var tpCursorY = 0.5f
    private var tpLabel = "READY"
    private var draggingVol = false
    private var localVolPct = -1
    private var lastVolSendMs = 0L

    fun tickFocusIfRunning(): Boolean {
        if (!focusRunning) return false
        val t = SystemClock.uptimeMillis()
        if (t - focusLastTickMs >= 1000L) {
            focusLastTickMs = t
            if (focusRemainSec > 0) focusRemainSec-- else focusRunning = false
            return true
        }
        return false
    }

    fun supportsPage(pageId: String): Boolean = pageId in setOf(
        "controls", "media", "focus", "touchpad",
        "cpu_detail", "mem_detail", "net_detail", "storage_detail", "gpu_detail", "diagnostics"
    )

    fun computeGlassPanels(
        pageId: String,
        content: RectF,
        navBar: RectF,
        viewW: Float,
        theme: ThemeTokens,
        outRects: ArrayList<RectF>,
        outRadii: ArrayList<Float>
    ) {
        outRects.clear()
        outRadii.clear()
        if (!theme.glassEnabled) return
        val pad = dp(12f)
        val c = RectF(content.left + pad, content.top + dp(6f), content.right - pad, content.bottom - dp(8f))
        when (pageId) {
            "media" -> {
                outRects.add(RectF(c.left + c.width() * 0.42f, c.top + dp(10f), c.right, c.bottom - dp(10f)))
                outRadii.add(dp(26f))
            }
            "focus" -> {
                val r = min(c.width(), c.height()) * 0.42f
                outRects.add(RectF(c.centerX() - r * 1.15f, c.centerY() - r, c.centerX() + r * 1.15f, c.centerY() + r))
                outRadii.add(dp(36f))
            }
            "touchpad" -> {
                outRects.add(RectF(c.left, c.top + dp(34f), c.right, c.bottom - dp(46f)))
                outRadii.add(dp(24f))
            }
            "controls" -> {
                outRects.add(RectF(c.left, c.top + dp(34f), c.left + c.width() * 0.64f, c.bottom))
                outRadii.add(dp(22f))
                outRects.add(RectF(c.left + c.width() * 0.66f, c.top + dp(34f), c.right, c.bottom))
                outRadii.add(dp(22f))
            }
            else -> {
                outRects.add(RectF(c))
                outRadii.add(dp(22f))
            }
        }
        val navCap = ThemeChrome.floatingNavRect(navBar, viewW, density, theme.style)
        outRects.add(navCap)
        outRadii.add(dp(20f))
    }

    fun render(
        canvas: Canvas,
        p: Primitives,
        t: Typography,
        theme: ThemeTokens,
        pageId: String,
        state: DashboardState?,
        content: RectF
    ) {
        hits.clear()
        val pad = dp(if (theme.style == "minimal") 18f else 12f)
        val area = RectF(content.left + pad, content.top + dp(8f), content.right - pad, content.bottom - dp(8f))
        if (area.width() < 40f || area.height() < 40f) return

        when (pageId) {
            "controls" -> renderControls(canvas, p, t, theme, state, area)
            "media" -> renderMedia(canvas, p, t, theme, state, area)
            "focus" -> renderFocus(canvas, p, t, theme, state, area)
            "touchpad" -> renderTouchpad(canvas, p, t, theme, state, area)
            "cpu_detail" -> renderCpuDetail(canvas, p, t, theme, state, area)
            "mem_detail" -> renderMemDetail(canvas, p, t, theme, state, area)
            "net_detail" -> renderNetDetail(canvas, p, t, theme, state, area)
            "storage_detail" -> renderStorageDetail(canvas, p, t, theme, state, area)
            "gpu_detail" -> renderGpuDetail(canvas, p, t, theme, state, area)
            "diagnostics" -> renderDiagnostics(canvas, p, t, theme, state, area)
        }
    }

    // -------------------------------------------------------------------------
    // Shared Theme-Native Drawing Helpers
    // -------------------------------------------------------------------------
    private fun drawThemedBox(canvas: Canvas, p: Primitives, rect: RectF, theme: ThemeTokens, fill: Int = theme.surface, radiusDp: Float = theme.cardCornerRadiusDp, selected: Boolean = false) {
        if (theme.glassEnabled) {
            if (selected) {
                p.fillPaint.color = p.withAlpha(theme.accent, 65)
                canvas.drawRoundRect(rect, dp(radiusDp), dp(radiusDp), p.fillPaint)
            }
            p.strokePaint.style = Paint.Style.STROKE
            p.strokePaint.strokeWidth = dp(0.9f)
            p.strokePaint.color = if (selected) theme.accent else 0x33FFFFFF
            canvas.drawRoundRect(rect, dp(radiusDp), dp(radiusDp), p.strokePaint)
            return
        }
        when (theme.style) {
            "neo_brutalism" -> {
                val off = dp(3f)
                p.fillPaint.color = theme.hardShadowColor
                canvas.drawRect(rect.left + off, rect.top + off, rect.right + off, rect.bottom + off, p.fillPaint)
                p.fillPaint.color = if (selected) theme.accent else fill
                canvas.drawRect(rect, p.fillPaint)
                p.strokePaint.style = Paint.Style.STROKE
                p.strokePaint.strokeWidth = dp(2.2f)
                p.strokePaint.color = theme.border
                canvas.drawRect(rect, p.strokePaint)
            }
            "retro_terminal" -> {
                p.fillPaint.color = if (selected) theme.accent else p.withAlpha(theme.surface, 140)
                canvas.drawRect(rect, p.fillPaint)
                p.strokePaint.style = Paint.Style.STROKE
                p.strokePaint.strokeWidth = dp(1f)
                p.strokePaint.color = if (selected) theme.accent else p.withAlpha(theme.border, 190)
                canvas.drawRect(rect, p.strokePaint)
            }
            "minimal" -> {
                if (selected) {
                    p.fillPaint.color = p.withAlpha(theme.textPrimary, 22)
                    canvas.drawRect(rect, p.fillPaint)
                }
                p.strokePaint.style = Paint.Style.STROKE
                p.strokePaint.strokeWidth = dp(0.75f)
                p.strokePaint.color = p.withAlpha(theme.textMuted, 75)
                canvas.drawLine(rect.left, rect.bottom, rect.right, rect.bottom, p.strokePaint)
            }
            "maximalism" -> {
                p.fillPaint.color = if (selected) theme.accent else fill
                canvas.drawRoundRect(rect, dp(radiusDp.coerceAtMost(16f)), dp(radiusDp.coerceAtMost(16f)), p.fillPaint)
                p.strokePaint.style = Paint.Style.STROKE
                p.strokePaint.strokeWidth = dp(2f)
                p.strokePaint.color = 0xFF0A0A10.toInt()
                canvas.drawRoundRect(rect, dp(radiusDp.coerceAtMost(16f)), dp(radiusDp.coerceAtMost(16f)), p.strokePaint)
            }
            "nothing" -> {
                p.fillPaint.color = if (selected) theme.surfaceElevated else fill
                canvas.drawRoundRect(rect, dp(radiusDp.coerceAtMost(18f)), dp(radiusDp.coerceAtMost(18f)), p.fillPaint)
                p.strokePaint.style = Paint.Style.STROKE
                p.strokePaint.strokeWidth = dp(1f)
                p.strokePaint.color = if (selected) theme.accent else theme.border
                canvas.drawRoundRect(rect, dp(radiusDp.coerceAtMost(18f)), dp(radiusDp.coerceAtMost(18f)), p.strokePaint)
            }
            else -> {
                p.fillPaint.color = if (selected) theme.surfaceElevated else fill
                canvas.drawRoundRect(rect, dp(radiusDp), dp(radiusDp), p.fillPaint)
            }
        }
    }

    private fun detailInk(theme: ThemeTokens): Int = if (theme.style == "maximalism") 0xFFFFFFFF.toInt() else theme.textPrimary
    private fun detailSubInk(theme: ThemeTokens): Int = if (theme.style == "maximalism") 0xE6FFFFFF.toInt() else theme.textSecondary
    private fun lumOf(c: Int): Double = 0.299 * ((c shr 16) and 0xFF) + 0.587 * ((c shr 8) and 0xFF) + 0.114 * (c and 0xFF)

    private fun drawBtn(
        canvas: Canvas,
        p: Primitives,
        t: Typography,
        theme: ThemeTokens,
        rect: RectF,
        label: String,
        actionId: String,
        icon: String = "bolt",
        accent: Boolean = false,
        confirm: Boolean = false,
        sub: String = "",
        fillOverride: Int? = null
    ) {
        hits.add(HitItem(RectF(rect), "action", actionId, confirm))
        val fill = fillOverride ?: if (accent) {
            when (theme.style) {
                "neo_brutalism" -> 0xFFFF5E5B.toInt()
                "maximalism" -> theme.navActive
                else -> theme.surfaceAccent
            }
        } else {
            theme.surfaceElevated
        }
        val rad = when (theme.style) {
            "expressive", "liquid_glass" -> min(rect.height() * 0.42f / density, 26f)
            "nothing" -> 18f
            "neo_brutalism", "retro_terminal", "minimal" -> 0f
            else -> 12f
        }
        drawThemedBox(canvas, p, rect, theme, fill, rad, selected = accent && theme.style != "neo_brutalism")

        val fg = when {
            theme.style == "retro_terminal" && accent -> theme.background
            fillOverride != null || theme.style == "neo_brutalism" || theme.style == "maximalism" -> if (lumOf(fill) < 135) 0xFFFFFFFF.toInt() else 0xFF0A0A10.toInt()
            accent && !theme.isLightTheme -> theme.textPrimary
            else -> theme.textPrimary
        }

        if (theme.style == "retro_terminal") {
            t.configure(p.textPaint, theme.monoFamily, true, 10.5f, fg, Paint.Align.CENTER)
            canvas.drawText("[ ${label.uppercase(Locale.US)} ]", rect.centerX(), t.baselineY(rect.centerY(), p.textPaint), p.textPaint)
            return
        }
        if (theme.style == "minimal") {
            t.configure(p.textPaint, theme.fontFamily, accent, 12f, if (accent) theme.textPrimary else theme.textSecondary, Paint.Align.LEFT)
            canvas.drawText(t.fit(label, p.textPaint, rect.width() - dp(12f)), rect.left + dp(8f), t.baselineY(rect.centerY(), p.textPaint), p.textPaint)
            if (sub.isNotEmpty()) {
                t.configure(p.textPaint, theme.monoFamily, false, 8.5f, theme.textMuted, Paint.Align.RIGHT)
                canvas.drawText(sub, rect.right - dp(8f), t.baselineY(rect.centerY(), p.textPaint), p.textPaint)
            }
            return
        }

        val showIcon = rect.height() >= dp(46f) && icon.isNotEmpty()
        if (showIcon) {
            p.drawIcon(canvas, icon, rect.centerX(), rect.centerY() - dp(if (sub.isNotEmpty()) 11f else 7f), 16f, if (accent && theme.style == "nothing") theme.accent else fg)
        }
        val textY = if (showIcon) rect.centerY() + dp(if (sub.isNotEmpty()) 8f else 11f) else t.baselineY(rect.centerY(), p.textPaint)
        t.configure(p.textPaint, if (theme.style == "nothing" || theme.style == "neo_brutalism") theme.monoFamily else theme.fontFamily, true, 11f, fg, Paint.Align.CENTER)
        canvas.drawText(t.fit(label, p.textPaint, rect.width() - dp(10f)), rect.centerX(), if (showIcon) textY else t.baselineY(rect.centerY(), p.textPaint), p.textPaint)
        if (sub.isNotEmpty() && rect.height() >= dp(54f)) {
            t.configure(p.textPaint, theme.monoFamily, false, 7.6f, p.withAlpha(fg, 175), Paint.Align.CENTER)
            canvas.drawText(t.fit(sub, p.textPaint, rect.width() - dp(8f)), rect.centerX(), rect.centerY() + dp(20f), p.textPaint)
        }
    }

    private fun drawDetailHeader(canvas: Canvas, p: Primitives, t: Typography, theme: ThemeTokens, area: RectF, title: String, nextId: String, nextLbl: String): Float {
        val h = dp(30f)
        val back = RectF(area.left, area.top, area.left + dp(68f), area.top + h)
        val next = RectF(area.right - dp(76f), area.top, area.right, area.top + h)
        hits.add(HitItem(back, "nav", "system"))
        hits.add(HitItem(next, "nav", nextId))

        when (theme.style) {
            "retro_terminal" -> {
                t.configure(p.textPaint, theme.monoFamily, true, 11f, theme.accent)
                canvas.drawText("<< $title", back.left, t.baselineY(back.centerY(), p.textPaint), p.textPaint)
                t.configure(p.textPaint, theme.monoFamily, true, 10f, theme.textSecondary, Paint.Align.RIGHT)
                canvas.drawText("[${nextLbl}]", next.right, t.baselineY(next.centerY(), p.textPaint), p.textPaint)
            }
            "minimal" -> {
                t.configure(p.textPaint, theme.monoFamily, false, 9.5f, theme.textMuted)
                canvas.drawText("←  $title", back.left, t.baselineY(back.centerY(), p.textPaint), p.textPaint)
                t.configure(p.textPaint, theme.monoFamily, false, 9.5f, theme.textMuted, Paint.Align.RIGHT)
                canvas.drawText(nextLbl, next.right, t.baselineY(next.centerY(), p.textPaint), p.textPaint)
                p.strokePaint.style = Paint.Style.STROKE
                p.strokePaint.strokeWidth = dp(0.75f)
                p.strokePaint.color = p.withAlpha(theme.textMuted, 70)
                canvas.drawLine(area.left, area.top + h, area.right, area.top + h, p.strokePaint)
            }
            else -> {
                drawThemedBox(canvas, p, back, theme, theme.surfaceElevated, 10f)
                t.configure(p.textPaint, theme.monoFamily, true, 9.2f, theme.accent, Paint.Align.CENTER)
                canvas.drawText("← BACK", back.centerX(), t.baselineY(back.centerY(), p.textPaint), p.textPaint)

                t.configure(p.textPaint, if (theme.style == "nothing") theme.monoFamily else theme.fontFamily, true, 14f, detailInk(theme))
                canvas.drawText(title, back.right + dp(12f), t.baselineY(back.centerY(), p.textPaint), p.textPaint)

                drawThemedBox(canvas, p, next, theme, theme.surfaceElevated, 10f)
                t.configure(p.textPaint, theme.monoFamily, true, 9f, theme.textSecondary, Paint.Align.CENTER)
                canvas.drawText(nextLbl, next.centerX(), t.baselineY(next.centerY(), p.textPaint), p.textPaint)
            }
        }
        return area.top + h + dp(10f)
    }

    // -------------------------------------------------------------------------
    // 1. CONTROLS — 7 Distinct Control Architectures
    // -------------------------------------------------------------------------
    private fun renderControls(canvas: Canvas, p: Primitives, t: Typography, theme: ThemeTokens, state: DashboardState?, area: RectF) {
        val tabH = dp(28f)
        val tabLabels = arrayOf("DECK", "APPS", "MACROS")
        val tw = dp(76f)
        for (i in 0..2) {
            val l = area.left + i * (tw + dp(6f))
            val r = RectF(l, area.top, l + tw, area.top + tabH)
            hits.add(HitItem(r, "tab", "$i"))
            val sel = controlTab == i
            if (theme.style == "retro_terminal") {
                if (sel) { p.fillPaint.color = theme.accent; canvas.drawRect(r, p.fillPaint) }
                t.configure(p.textPaint, theme.monoFamily, true, 9.5f, if (sel) theme.background else theme.textSecondary, Paint.Align.CENTER)
                canvas.drawText("[${i + 1}:${tabLabels[i]}]", r.centerX(), t.baselineY(r.centerY(), p.textPaint), p.textPaint)
            } else if (theme.style == "minimal") {
                t.configure(p.textPaint, theme.fontFamily, sel, 11f, if (sel) theme.textPrimary else theme.textMuted)
                canvas.drawText(tabLabels[i], r.left, t.baselineY(r.centerY(), p.textPaint), p.textPaint)
                if (sel) { p.fillPaint.color = theme.textPrimary; canvas.drawRect(r.left, r.bottom - dp(2f), r.left + dp(34f), r.bottom, p.fillPaint) }
            } else {
                val tabFill = if (sel) (if (theme.style == "neo_brutalism") 0xFFFF5E5B.toInt() else theme.navActive) else theme.surface
                drawThemedBox(canvas, p, r, theme, tabFill, 14f, selected = sel && theme.style != "neo_brutalism")
                val tabFg = when {
                    sel && (theme.style == "neo_brutalism" || theme.style == "maximalism") -> 0xFF000000.toInt()
                    sel -> theme.accent
                    else -> theme.textSecondary
                }
                t.configure(p.textPaint, theme.monoFamily, true, 9f, tabFg, Paint.Align.CENTER)
                canvas.drawText(tabLabels[i], r.centerX(), t.baselineY(r.centerY(), p.textPaint), p.textPaint)
            }
        }
        val axOk = state?.controlState?.accessibilityOk == true
        t.configure(p.textPaint, theme.monoFamily, true, 8.5f, if (axOk) theme.success else theme.warning, Paint.Align.RIGHT)
        canvas.drawText(if (axOk) "AX OK" else "AX REQ", area.right, t.baselineY(area.top + tabH / 2f, p.textPaint), p.textPaint)

        val body = RectF(area.left, area.top + tabH + dp(10f), area.right, area.bottom)
        if (controlTab == 1) {
            renderAppsGrid(canvas, p, t, theme, state, body)
            return
        }
        if (controlTab == 2) {
            renderMacrosBoard(canvas, p, t, theme, body)
            return
        }

        val audio = state?.controlState?.audio
        val vol = when {
            draggingVol -> localVolPct.coerceIn(0, 100)
            audio != null && audio.volumePct >= 0 -> audio.volumePct
            localVolPct >= 0 -> localVolPct
            else -> 0
        }
        val muted = audio?.muted == true
        val lockConf = pendingConfirmId == "system.lock_mac" && SystemClock.uptimeMillis() < confirmExpireMs
        val gap = dp(8f)

        when (theme.style) {
            "retro_terminal" -> {
                // Command menu list + ASCII volume meter
                val rows = listOf(
                    Triple("1", "MEDIA PLAY / PAUSE", "media.play_pause"),
                    Triple("2", if (muted) "AUDIO UNMUTE" else "AUDIO MUTE", "audio.toggle_mute"),
                    Triple("3", "PREV / NEXT TRACK", "media.next"),
                    Triple("4", "MISSION CONTROL", "desktop.mission_control"),
                    Triple("5", "SCREENSHOT REGION", "system.screenshot_region"),
                    Triple("6", if (lockConf) "CONFIRM LOCK MAC" else "LOCK MAC", "system.lock_mac")
                )
                val rowH = (body.height() - dp(38f)) / rows.size
                for (i in rows.indices) {
                    val (k, lbl, aid) = rows[i]
                    val r = RectF(body.left, body.top + i * rowH, body.right, body.top + (i + 1) * rowH - dp(4f))
                    hits.add(HitItem(r, "action", aid, aid == "system.lock_mac"))
                    if (i == 0) { p.fillPaint.color = p.withAlpha(theme.accent, 34); canvas.drawRect(r, p.fillPaint) }
                    t.configure(p.textPaint, theme.monoFamily, true, 12f, theme.accent)
                    canvas.drawText("[$k]", r.left + dp(8f), t.baselineY(r.centerY(), p.textPaint), p.textPaint)
                    t.configure(p.textPaint, theme.monoFamily, false, 12f, theme.textPrimary)
                    canvas.drawText(lbl, r.left + dp(46f), t.baselineY(r.centerY(), p.textPaint), p.textPaint)
                    t.configure(p.textPaint, theme.monoFamily, false, 10f, theme.textMuted, Paint.Align.RIGHT)
                    canvas.drawText(">>", r.right - dp(8f), t.baselineY(r.centerY(), p.textPaint), p.textPaint)
                }
                volTrackRect.set(body.left, body.bottom - dp(32f), body.right, body.bottom)
                hits.add(HitItem(volTrackRect, "vol_slider"))
                val filled = (vol / 5).coerceIn(0, 20)
                val bar = "█".repeat(filled) + "░".repeat(20 - filled)
                t.configure(p.textPaint, theme.monoFamily, true, 11.5f, if (muted) theme.warning else theme.accent)
                canvas.drawText("VOL [$bar] $vol%", body.left + dp(8f), t.baselineY(volTrackRect.centerY(), p.textPaint), p.textPaint)
            }
            "nothing" -> {
                // Physical industrial panel: Left giant rotary dial + right circular buttons
                val dialW = body.width() * 0.36f
                val dialBox = RectF(body.left, body.top, body.left + dialW, body.bottom)
                drawThemedBox(canvas, p, dialBox, theme, theme.surface, 18f)
                DotMatrixFont.drawText(canvas, "${vol}%", dialBox.left + dp(14f), dialBox.top + dp(12f), dp(26f), if (muted) theme.accent else theme.textPrimary, p.withAlpha(theme.textMuted, 40), p.fillPaint)
                val kr = min(dialBox.width() * 0.34f, dialBox.height() * 0.28f)
                p.drawRotaryKnob(canvas, dialBox.centerX(), dialBox.centerY() + dp(14f), kr, vol / 100f, theme, draggingVol)
                volTrackRect.set(dialBox.left + dp(12f), dialBox.bottom - dp(30f), dialBox.right - dp(12f), dialBox.bottom - dp(8f))
                hits.add(HitItem(volTrackRect, "vol_slider"))
                p.drawProgressBar(canvas, volTrackRect.left, volTrackRect.centerY() - dp(3f), volTrackRect.right, volTrackRect.centerY() + dp(3f), vol / 100f, theme.accent, theme.surfaceElevated, 3f)

                val rx = dialBox.right + gap
                val rw = body.right - rx
                val cw = (rw - gap * 2f) / 3f
                val ch = (body.height() - gap) / 2f
                val spec = listOf(
                    Triple("PLAY", "media.play_pause", "play"),
                    Triple("NEXT", "media.next", "next"),
                    Triple(if (muted) "UNMUTE" else "MUTE", "audio.toggle_mute", "music"),
                    Triple("MISSION", "desktop.mission_control", "grid"),
                    Triple("SNAP", "system.screenshot_region", "camera"),
                    Triple(if (lockConf) "SURE?" else "LOCK", "system.lock_mac", "lock")
                )
                for (i in spec.indices) {
                    val col = i % 3; val row = i / 3
                    val bx = rx + col * (cw + gap) + cw / 2f
                    val by = body.top + row * (ch + gap) + ch / 2f
                    val rad = min(cw, ch) * 0.44f
                    val cr = RectF(bx - rad, by - rad, bx + rad, by + rad)
                    hits.add(HitItem(cr, "action", spec[i].second, spec[i].second == "system.lock_mac"))
                    p.fillPaint.color = if (i == 0 || (i == 5 && lockConf)) theme.accent else theme.surfaceElevated
                    canvas.drawCircle(bx, by, rad, p.fillPaint)
                    p.strokePaint.style = Paint.Style.STROKE; p.strokePaint.strokeWidth = dp(1f); p.strokePaint.color = theme.border
                    canvas.drawCircle(bx, by, rad, p.strokePaint)
                    val fg = if (i == 0) 0xFFFFFFFF.toInt() else theme.textPrimary
                    p.drawIcon(canvas, spec[i].third, bx, by - dp(7f), 16f, fg)
                    t.configure(p.textPaint, theme.monoFamily, true, 7.6f, fg, Paint.Align.CENTER)
                    canvas.drawText(spec[i].first, bx, by + dp(13f), p.textPaint)
                }
            }
            "minimal" -> {
                // Sparse typographic rows separated by hairlines
                val list = listOf(
                    Triple("Play / Pause", "media.play_pause", "MEDIA"),
                    Triple("Next Track", "media.next", "MEDIA"),
                    Triple(if (muted) "Unmute Output" else "Mute Output", "audio.toggle_mute", "$vol%"),
                    Triple("Mission Control", "desktop.mission_control", "SPACE"),
                    Triple("Capture Region", "system.screenshot_region", "PNG"),
                    Triple(if (lockConf) "Confirm Lock" else "Lock Mac", "system.lock_mac", "SYS")
                )
                val rowH = (body.height() - dp(36f)) / list.size
                for (i in list.indices) {
                    val r = RectF(body.left, body.top + i * rowH, body.right, body.top + (i + 1) * rowH)
                    drawBtn(canvas, p, t, theme, r, list[i].first, list[i].second, "", accent = i == 0, confirm = list[i].second == "system.lock_mac", sub = list[i].third)
                }
                volTrackRect.set(body.left, body.bottom - dp(24f), body.right, body.bottom)
                hits.add(HitItem(volTrackRect, "vol_slider"))
                p.drawProgressBar(canvas, volTrackRect.left, volTrackRect.centerY() - dp(1f), volTrackRect.right, volTrackRect.centerY() + dp(1f), vol / 100f, theme.textPrimary, p.withAlpha(theme.textMuted, 70), 0f)
            }
            "neo_brutalism", "maximalism" -> {
                // Asymmetric editorial action collage (oversized PLAY block + staggered colorful tiles)
                val bigW = body.width() * 0.42f
                val playRect = RectF(body.left, body.top, body.left + bigW, body.top + body.height() * 0.62f)
                val volRect = RectF(body.left, playRect.bottom + gap, body.left + bigW, body.bottom)
                val pal = theme.cardPalette
                drawBtn(canvas, p, t, theme, playRect, "PLAY / PAUSE", "media.play_pause", "play", accent = true, sub = "NOW")
                volTrackRect.set(volRect)
                hits.add(HitItem(volTrackRect, "vol_slider"))
                drawThemedBox(canvas, p, volRect, theme, pal?.get(1) ?: theme.surfaceElevated, 10f)
                t.configure(p.textPaint, theme.monoFamily, true, 16f, 0xFF0A0A10.toInt())
                canvas.drawText("VOL $vol%", volRect.left + dp(12f), volRect.top + dp(24f), p.textPaint)
                p.drawProgressBar(canvas, volRect.left + dp(12f), volRect.bottom - dp(18f), volRect.right - dp(12f), volRect.bottom - dp(10f), vol / 100f, 0xFF0A0A10.toInt(), 0x44000000, 0f)

                val rx = playRect.right + gap
                val rw = body.right - rx
                val topH = (body.height() - gap * 2f) * 0.36f
                val midH = (body.height() - gap * 2f) * 0.32f
                drawBtn(canvas, p, t, theme, RectF(rx, body.top, rx + (rw - gap) * 0.55f, body.top + topH), if (muted) "UNMUTE" else "MUTE", "audio.toggle_mute", "music", fillOverride = pal?.get(2))
                drawBtn(canvas, p, t, theme, RectF(rx + (rw - gap) * 0.55f + gap, body.top, body.right, body.top + topH), "NEXT", "media.next", "next", fillOverride = pal?.get(3))
                drawBtn(canvas, p, t, theme, RectF(rx, body.top + topH + gap, body.right, body.top + topH + gap + midH), "MISSION CONTROL", "desktop.mission_control", "grid", fillOverride = pal?.get(0))
                val r2Top = body.top + topH + midH + gap * 2f
                drawBtn(canvas, p, t, theme, RectF(rx, r2Top, rx + (rw - gap) * 0.5f, body.bottom), "CAPTURE", "system.screenshot_region", "camera", fillOverride = pal?.get(4))
                drawBtn(canvas, p, t, theme, RectF(rx + (rw - gap) * 0.5f + gap, r2Top, body.right, body.bottom), if (lockConf) "CONFIRM?" else "LOCK", "system.lock_mac", "lock", confirm = true, fillOverride = theme.error)
            }
            else -> {
                // Material 3 Expressive & Liquid Glass: Sculptural oversized hero pill + sleek volume capsule + cluster
                val leftW = body.width() * 0.62f
                val playW = (leftW - gap) * 0.56f
                drawBtn(canvas, p, t, theme, RectF(body.left, body.top, body.left + playW, body.top + body.height() * 0.44f), "Play / Pause", "media.play_pause", "play", accent = true, sub = "MAC MEDIA")
                drawBtn(canvas, p, t, theme, RectF(body.left + playW + gap, body.top, body.left + leftW, body.top + body.height() * 0.44f), if (muted) "Unmute" else "Mute", "audio.toggle_mute", "music", sub = if (muted) "MUTED" else "AUDIO")

                volTrackRect.set(body.left, body.top + body.height() * 0.44f + gap, body.left + leftW, body.top + body.height() * 0.72f)
                hits.add(HitItem(volTrackRect, "vol_slider"))
                drawThemedBox(canvas, p, volTrackRect, theme, theme.surface, 26f)
                t.configure(p.textPaint, theme.monoFamily, true, 13f, theme.textPrimary)
                canvas.drawText("VOLUME  $vol%", volTrackRect.left + dp(16f), volTrackRect.top + dp(22f), p.textPaint)
                val barY = volTrackRect.bottom - dp(16f)
                p.drawProgressBar(canvas, volTrackRect.left + dp(16f), barY - dp(5f), volTrackRect.right - dp(16f), barY + dp(5f), vol / 100f, if (muted) theme.warning else theme.accent, p.withAlpha(theme.textMuted, 55), 5f)

                val bt = volTrackRect.bottom + gap
                val bw = (leftW - gap) / 2f
                drawBtn(canvas, p, t, theme, RectF(body.left, bt, body.left + bw, body.bottom), "Prev", "media.prev", "prev")
                drawBtn(canvas, p, t, theme, RectF(body.left + bw + gap, bt, body.left + leftW, body.bottom), "Next", "media.next", "next")

                val rx = body.left + leftW + gap
                val rh = (body.height() - gap * 2f) / 3f
                drawBtn(canvas, p, t, theme, RectF(rx, body.top, body.right, body.top + rh), "Mission Control", "desktop.mission_control", "grid")
                drawBtn(canvas, p, t, theme, RectF(rx, body.top + rh + gap, body.right, body.top + rh * 2f + gap), "Capture Region", "system.screenshot_region", "camera")
                drawBtn(canvas, p, t, theme, RectF(rx, body.top + (rh + gap) * 2f, body.right, body.bottom), if (lockConf) "Tap to Lock" else "Lock Mac", "system.lock_mac", "lock", confirm = true)
            }
        }
    }

    private fun renderAppsGrid(canvas: Canvas, p: Primitives, t: Typography, theme: ThemeTokens, state: DashboardState?, area: RectF) {
        val apps = listOf(
            "Finder" to "app.finder", "Safari" to "app.safari", "Chrome" to "app.chrome",
            "Terminal" to "app.terminal", "Antigravity" to "app.antigravity", "Blender" to "app.blender",
            "Godot" to "app.godot", "Spotify" to "app.spotify", "Music" to "app.music"
        )
        val running = state?.controlState?.apps?.associateBy { it.name } ?: emptyMap()
        val cols = 3; val rows = 3; val gap = dp(8f)
        val cw = (area.width() - gap * (cols - 1)) / cols
        val ch = (area.height() - gap * (rows - 1)) / rows
        for (i in apps.indices) {
            val (name, aid) = apps[i]
            val c = i % cols; val r = i / cols
            val rect = RectF(area.left + c * (cw + gap), area.top + r * (ch + gap), area.left + c * (cw + gap) + cw, area.top + r * (ch + gap) + ch)
            val isRun = running[name]?.running == true
            val pal = theme.cardPalette
            drawBtn(canvas, p, t, theme, rect, name, aid, "grid", accent = isRun, sub = if (isRun) "RUNNING" else "OPEN", fillOverride = if (theme.style == "maximalism" && pal != null) pal[i.mod(pal.size)] else null)
        }
    }

    private fun renderMacrosBoard(canvas: Canvas, p: Primitives, t: Typography, theme: ThemeTokens, area: RectF) {
        val macros = listOf(
            Triple("Dev Workspace", "macro.dev_workspace", "Terminal + Antigravity"),
            Triple("Game Dev", "macro.gamedev_workspace", "Godot + Blender"),
            Triple("Focus Mode", "macro.focus_mode", "Mute + Focus page")
        )
        val gap = dp(10f)
        val cw = (area.width() - gap * 2f) / 3f
        for (i in macros.indices) {
            val r = RectF(area.left + i * (cw + gap), area.top, area.left + i * (cw + gap) + cw, area.bottom)
            drawBtn(canvas, p, t, theme, r, macros[i].first, macros[i].second, "bolt", accent = i == 0, sub = macros[i].third)
        }
    }

    // -------------------------------------------------------------------------
    // 2. MEDIA — 7 Distinct Music Player Experiences (real playback buttons!)
    // -------------------------------------------------------------------------
    private fun renderMedia(canvas: Canvas, p: Primitives, t: Typography, theme: ThemeTokens, state: DashboardState?, area: RectF) {
        val muted = state?.controlState?.audio?.muted == true
        val dev = state?.controlState?.audio?.deviceName?.ifEmpty { "Mac Output" } ?: "Mac Output"
        val gap = dp(12f)

        when (theme.style) {
            "retro_terminal" -> {
                drawThemedBox(canvas, p, area, theme, theme.surface, 0f)
                t.configure(p.textPaint, theme.monoFamily, true, 12f, theme.accent)
                canvas.drawText("DOCKPANEL_MEDIA :: OUTPUT [$dev]", area.left + dp(14f), area.top + dp(26f), p.textPaint)
                t.configure(p.textPaint, theme.monoFamily, false, 11f, theme.textSecondary)
                canvas.drawText("STATUS : LIVE TRANSPORT READY  |  METADATA BRIDGE: SESSION 8", area.left + dp(14f), area.top + dp(48f), p.textPaint)
                t.configure(p.textPaint, theme.monoFamily, false, 11f, theme.textMuted)
                canvas.drawText("TRACK  : [──────────────────────────────────────]  --:--", area.left + dp(14f), area.centerY() - dp(10f), p.textPaint)
                val bw = (area.width() - dp(28f) - gap * 3f) / 4f
                val by = area.bottom - dp(58f)
                drawBtn(canvas, p, t, theme, RectF(area.left + dp(14f), by, area.left + dp(14f) + bw, area.bottom - dp(14f)), "PREV", "media.prev")
                drawBtn(canvas, p, t, theme, RectF(area.left + dp(14f) + (bw + gap), by, area.left + dp(14f) + (bw + gap) + bw, area.bottom - dp(14f)), "PLAY/PAUSE", "media.play_pause", accent = true)
                drawBtn(canvas, p, t, theme, RectF(area.left + dp(14f) + (bw + gap) * 2, by, area.left + dp(14f) + (bw + gap) * 2 + bw, area.bottom - dp(14f)), "NEXT", "media.next")
                drawBtn(canvas, p, t, theme, RectF(area.left + dp(14f) + (bw + gap) * 3, by, area.right - dp(14f), area.bottom - dp(14f)), if (muted) "UNMUTE" else "MUTE", "audio.toggle_mute")
            }
            "nothing" -> {
                val artS = min(area.height() - dp(16f), area.width() * 0.38f)
                val art = RectF(area.left, area.centerY() - artS / 2f, area.left + artS, area.centerY() + artS / 2f)
                drawThemedBox(canvas, p, art, theme, theme.surface, 20f)
                // Concentric dot vinyl motif
                for (ring in 1..4) {
                    val rr = artS * 0.10f * ring
                    p.strokePaint.style = Paint.Style.STROKE; p.strokePaint.strokeWidth = dp(1f); p.strokePaint.color = p.withAlpha(theme.textMuted, 110)
                    canvas.drawCircle(art.centerX(), art.centerY(), rr, p.strokePaint)
                }
                p.fillPaint.color = theme.accent
                canvas.drawCircle(art.centerX(), art.centerY(), dp(6f), p.fillPaint)

                val lx = art.right + dp(18f)
                t.configure(p.textPaint, theme.monoFamily, true, 24f, theme.textPrimary)
                canvas.drawText("MEDIA", lx, area.top + dp(40f), p.textPaint)
                p.fillPaint.color = theme.accent
                canvas.drawCircle(lx + dp(96f), area.top + dp(33f), dp(3.5f), p.fillPaint)
                t.configure(p.textPaint, theme.monoFamily, false, 10f, theme.textMuted)
                canvas.drawText("$dev  •  METADATA IN S8", lx, area.top + dp(68f), p.textPaint)
                val cx = (lx + area.right) * 0.5f; val cy = area.centerY() + dp(34f)
                val bs = dp(52f)
                val playR = RectF(cx - bs * 0.6f, cy - bs * 0.6f, cx + bs * 0.6f, cy + bs * 0.6f)
                val prevR = RectF(cx - dp(112f), cy - bs * 0.45f, cx - dp(62f), cy + bs * 0.45f)
                val nextR = RectF(cx + dp(62f), cy - bs * 0.45f, cx + dp(112f), cy + bs * 0.45f)
                hits.add(HitItem(playR, "action", "media.play_pause"))
                hits.add(HitItem(prevR, "action", "media.prev"))
                hits.add(HitItem(nextR, "action", "media.next"))
                p.fillPaint.color = theme.accent; canvas.drawCircle(playR.centerX(), playR.centerY(), bs * 0.58f, p.fillPaint)
                p.fillPaint.color = theme.surfaceElevated
                canvas.drawCircle(prevR.centerX(), prevR.centerY(), bs * 0.45f, p.fillPaint)
                canvas.drawCircle(nextR.centerX(), nextR.centerY(), bs * 0.45f, p.fillPaint)
                p.drawIcon(canvas, "play", playR.centerX() + dp(2f), playR.centerY(), 22f, 0xFFFFFFFF.toInt())
                p.drawIcon(canvas, "prev", prevR.centerX(), prevR.centerY(), 17f, theme.textPrimary)
                p.drawIcon(canvas, "next", nextR.centerX(), nextR.centerY(), 17f, theme.textPrimary)
            }
            "minimal" -> {
                t.configure(p.textPaint, theme.monoFamily, false, 9.5f, theme.textMuted)
                canvas.drawText("NOW PLAYING", area.left, area.top + dp(24f), p.textPaint)
                t.configure(p.textPaint, theme.fontFamily, true, 30f, theme.textPrimary)
                canvas.drawText(dev, area.left, area.centerY() - dp(16f), p.textPaint)
                t.configure(p.textPaint, theme.fontFamily, false, 12f, theme.textSecondary)
                canvas.drawText("Playback controls live  •  Apple Music / Spotify metadata arrives in Session 8", area.left, area.centerY() + dp(10f), p.textPaint)
                p.fillPaint.color = p.withAlpha(theme.textMuted, 80)
                canvas.drawRect(area.left, area.centerY() + dp(34f), area.right, area.centerY() + dp(35.5f), p.fillPaint)
                val by = area.bottom - dp(44f)
                drawBtn(canvas, p, t, theme, RectF(area.left, by, area.left + dp(84f), area.bottom), "Prev", "media.prev")
                drawBtn(canvas, p, t, theme, RectF(area.left + dp(96f), by, area.left + dp(220f), area.bottom), "Play / Pause", "media.play_pause", accent = true)
                drawBtn(canvas, p, t, theme, RectF(area.left + dp(232f), by, area.left + dp(316f), area.bottom), "Next", "media.next")
            }
            else -> {
                // Album-art-led expressive / optical / brutalist / maximal poster split
                val artW = area.width() * 0.40f
                val artRect = RectF(area.left, area.top, area.left + artW, area.bottom)
                val pal = theme.cardPalette
                drawThemedBox(canvas, p, artRect, theme, if (theme.style == "maximalism" && pal != null) pal[0] else theme.surfaceElevated, if (theme.style == "neo_brutalism") 0f else 26f)
                p.drawIcon(canvas, "music", artRect.centerX(), artRect.centerY(), 54f, if (theme.style == "maximalism") 0xFF0A0A10.toInt() else theme.accent)

                val infoL = artRect.right + dp(18f)
                t.configure(p.textPaint, theme.monoFamily, true, 9.2f, theme.accent)
                canvas.drawText(t.fit("OUTPUT  •  $dev", p.textPaint, area.right - infoL), infoL, area.top + dp(22f), p.textPaint)
                t.configure(p.textPaint, theme.fontFamily, true, if (theme.style == "neo_brutalism") 28f else 24f, theme.textPrimary)
                canvas.drawText("Media Deck", infoL, area.top + dp(56f), p.textPaint)
                t.configure(p.textPaint, theme.fontFamily, false, 11.5f, theme.textSecondary)
                canvas.drawText(t.fit("Live Mac playback active • Track sync in S8", p.textPaint, area.right - infoL), infoL, area.top + dp(78f), p.textPaint)

                // Organic wave / graphic track bar
                val wy = area.centerY() + dp(16f)
                val bw = area.right - infoL
                val bars = 18
                val step = bw / bars
                for (i in 0 until bars) {
                    val bh = dp(8f + ((sin(i * 0.8) + 1.0) * 11.0).toFloat())
                    p.fillPaint.color = if (i < 6) theme.accent else p.withAlpha(theme.textMuted, 75)
                    canvas.drawRoundRect(RectF(infoL + i * step + dp(1f), wy - bh / 2f, infoL + (i + 1) * step - dp(2f), wy + bh / 2f), dp(3f), dp(3f), p.fillPaint)
                }

                val by = area.bottom - dp(56f)
                val cbw = (bw - gap * 2f) / 3f
                drawBtn(canvas, p, t, theme, RectF(infoL, by, infoL + cbw, area.bottom), "Prev", "media.prev", "prev")
                drawBtn(canvas, p, t, theme, RectF(infoL + cbw + gap, by, infoL + cbw * 2 + gap, area.bottom), "Play", "media.play_pause", "play", accent = true)
                drawBtn(canvas, p, t, theme, RectF(infoL + (cbw + gap) * 2, by, area.right, area.bottom), "Next", "media.next", "next")
            }
        }
    }

    // -------------------------------------------------------------------------
    // 3. FOCUS — Working Interactive Pomodoro Timer (7 distinct compositions!)
    // -------------------------------------------------------------------------
    private fun renderFocus(canvas: Canvas, p: Primitives, t: Typography, theme: ThemeTokens, state: DashboardState?, area: RectF) {
        val mm = focusRemainSec / 60; val ss = focusRemainSec % 60
        val timerStr = String.format(Locale.US, "%02d:%02d", mm, ss)
        val frac = (1f - focusRemainSec.toFloat() / focusTotalSec.toFloat()).coerceIn(0f, 1f)
        now.time = System.currentTimeMillis()
        val clockStr = timeFmt.format(now)

        val btnH = dp(40f)
        val toggleR = RectF(area.centerX() - dp(112f), area.bottom - btnH, area.centerX() - dp(6f), area.bottom)
        val resetR = RectF(area.centerX() + dp(6f), area.bottom - btnH, area.centerX() + dp(112f), area.bottom)
        hits.add(HitItem(toggleR, "focus_toggle"))
        hits.add(HitItem(resetR, "focus_reset"))

        when (theme.style) {
            "nothing" -> {
                val dotH = dp(76f)
                val dotW = DotMatrixFont.measureWidth(timerStr, dotH / 7f)
                DotMatrixFont.drawText(canvas, timerStr, area.centerX() - dotW * 0.5f, area.centerY() - dotH * 0.65f, dotH, if (focusRunning) theme.accent else theme.textPrimary, p.withAlpha(theme.textMuted, 36), p.fillPaint)
                t.configure(p.textPaint, theme.monoFamily, true, 10f, theme.textMuted, Paint.Align.CENTER)
                canvas.drawText("FOCUS SESSION  •  LOCAL $clockStr", area.centerX(), area.top + dp(20f), p.textPaint)
                p.drawProgressBar(canvas, area.left + dp(40f), area.centerY() + dp(46f), area.right - dp(40f), area.centerY() + dp(52f), frac, theme.accent, theme.surfaceElevated, 3f)
            }
            "retro_terminal" -> {
                drawThemedBox(canvas, p, RectF(area.left + dp(28f), area.top + dp(10f), area.right - dp(28f), area.bottom - dp(52f)), theme, theme.surface, 0f)
                t.configure(p.textPaint, theme.monoFamily, true, 56f, theme.accent, Paint.Align.CENTER)
                canvas.drawText(timerStr, area.centerX(), area.centerY() + dp(2f), p.textPaint)
                val seg = (frac * 24).toInt().coerceIn(0, 24)
                t.configure(p.textPaint, theme.monoFamily, false, 12f, theme.textSecondary, Paint.Align.CENTER)
                canvas.drawText("[" + "#".repeat(seg) + ".".repeat(24 - seg) + "]  $clockStr", area.centerX(), area.centerY() + dp(34f), p.textPaint)
            }
            "neo_brutalism", "maximalism" -> {
                val card = RectF(area.left + dp(16f), area.top + dp(6f), area.right - dp(16f), area.bottom - dp(52f))
                drawThemedBox(canvas, p, card, theme, theme.cardColorAt(1), 12f)
                t.configure(p.textPaint, theme.fontFamily, true, 78f, 0xFF0A0A10.toInt(), Paint.Align.CENTER)
                canvas.drawText(timerStr, card.centerX(), t.baselineY(card.centerY() - dp(4f), p.textPaint), p.textPaint)
                t.configure(p.textPaint, theme.monoFamily, true, 11f, 0xFF0A0A10.toInt(), Paint.Align.CENTER)
                canvas.drawText(if (focusRunning) "LOCKED IN  •  $clockStr" else "READY  •  $clockStr", card.centerX(), card.bottom - dp(16f), p.textPaint)
            }
            "minimal" -> {
                t.configure(p.textPaint, theme.fontFamily, true, 84f, theme.textPrimary, Paint.Align.CENTER)
                canvas.drawText(timerStr, area.centerX(), t.baselineY(area.centerY() - dp(12f), p.textPaint), p.textPaint)
                p.fillPaint.color = p.withAlpha(theme.textMuted, 75)
                canvas.drawRect(area.centerX() - dp(120f), area.centerY() + dp(38f), area.centerX() + dp(120f), area.centerY() + dp(39.5f), p.fillPaint)
                p.fillPaint.color = theme.textPrimary
                canvas.drawRect(area.centerX() - dp(120f), area.centerY() + dp(38f), area.centerX() - dp(120f) + dp(240f) * frac, area.centerY() + dp(40f), p.fillPaint)
                t.configure(p.textPaint, theme.monoFamily, false, 10f, theme.textMuted, Paint.Align.CENTER)
                canvas.drawText("LOCAL $clockStr", area.centerX(), area.top + dp(20f), p.textPaint)
            }
            else -> {
                // Organic / optical sculptural ring
                val r = min(area.width(), area.height() - dp(48f)) * 0.42f
                p.drawArcGauge(canvas, area.centerX(), area.centerY() - dp(20f), r, frac, theme.accent, p.withAlpha(theme.textMuted, 55), if (theme.style == "expressive") 12f else 6f, rounded = true)
                t.configure(p.textPaint, theme.fontFamily, true, 48f, theme.textPrimary, Paint.Align.CENTER)
                canvas.drawText(timerStr, area.centerX(), t.baselineY(area.centerY() - dp(22f), p.textPaint), p.textPaint)
                t.configure(p.textPaint, theme.monoFamily, false, 10f, theme.textSecondary, Paint.Align.CENTER)
                canvas.drawText(if (focusRunning) "FOCUSING  •  $clockStr" else "25M TIMER  •  $clockStr", area.centerX(), area.centerY() + dp(18f), p.textPaint)
            }
        }

        // Start / Reset buttons
        drawThemedBox(canvas, p, toggleR, theme, if (focusRunning) theme.warning else theme.accent, if (theme.style == "neo_brutalism") 0f else 18f, selected = !focusRunning)
        t.configure(p.textPaint, theme.monoFamily, true, 11f, if (theme.style == "nothing" && !focusRunning) 0xFFFFFFFF.toInt() else 0xFF0A0A10.toInt(), Paint.Align.CENTER)
        canvas.drawText(if (focusRunning) "PAUSE" else "START", toggleR.centerX(), t.baselineY(toggleR.centerY(), p.textPaint), p.textPaint)

        drawThemedBox(canvas, p, resetR, theme, theme.surfaceElevated, if (theme.style == "neo_brutalism") 0f else 18f)
        t.configure(p.textPaint, theme.monoFamily, true, 11f, theme.textPrimary, Paint.Align.CENTER)
        canvas.drawText("RESET", resetR.centerX(), t.baselineY(resetR.centerY(), p.textPaint), p.textPaint)
    }

    // -------------------------------------------------------------------------
    // 4. TOUCHPAD — Real Low-Latency Touchpad w/ 7 Distinct Surfaces
    // -------------------------------------------------------------------------
    private fun renderTouchpad(canvas: Canvas, p: Primitives, t: Typography, theme: ThemeTokens, state: DashboardState?, area: RectF) {
        val axOk = state?.controlState?.accessibilityOk == true
        val topH = dp(28f)
        val btnH = dp(40f)
        val gap = dp(8f)

        val exitR = RectF(area.left, area.top, area.left + dp(68f), area.top + topH)
        val sPlus = RectF(area.right - dp(34f), area.top, area.right, area.top + topH)
        val sMinus = RectF(sPlus.left - dp(38f), area.top, sPlus.left - dp(4f), area.top + topH)
        hits.add(HitItem(exitR, "nav", "system"))
        hits.add(HitItem(sMinus, "sens_m"))
        hits.add(HitItem(sPlus, "sens_p"))

        drawThemedBox(canvas, p, exitR, theme, theme.surfaceElevated, 10f)
        t.configure(p.textPaint, theme.monoFamily, true, 9.2f, theme.accent, Paint.Align.CENTER)
        canvas.drawText("← EXIT", exitR.centerX(), t.baselineY(exitR.centerY(), p.textPaint), p.textPaint)
        drawThemedBox(canvas, p, sMinus, theme, theme.surfaceElevated, 10f)
        drawThemedBox(canvas, p, sPlus, theme, theme.surfaceElevated, 10f)
        t.configure(p.textPaint, theme.monoFamily, true, 13f, theme.textPrimary, Paint.Align.CENTER)
        canvas.drawText("−", sMinus.centerX(), t.baselineY(sMinus.centerY(), p.textPaint), p.textPaint)
        canvas.drawText("+", sPlus.centerX(), t.baselineY(sPlus.centerY(), p.textPaint), p.textPaint)

        t.configure(p.textPaint, theme.monoFamily, true, 8.8f, if (axOk) theme.success else theme.warning, Paint.Align.CENTER)
        canvas.drawText(if (axOk) "$tpLabel  •  ${String.format(Locale.US, "%.1fx", tpSens)}" else "MAC ACCESSIBILITY REQUIRED", (exitR.right + sMinus.left) * 0.5f, t.baselineY(exitR.centerY(), p.textPaint), p.textPaint)

        padArea.set(area.left, area.top + topH + gap, area.right, area.bottom - btnH - gap)
        drawThemedBox(canvas, p, padArea, theme, theme.surface, if (theme.style == "expressive" || theme.style == "liquid_glass") 24f else if (theme.style == "nothing") 18f else 0f)

        // Theme-signature surface detail
        when (theme.style) {
            "nothing" -> p.drawDotGrid(canvas, padArea.width(), padArea.height(), p.withAlpha(theme.textMuted, 40))
            "retro_terminal" -> {
                val cx = padArea.left + padArea.width() * tpCursorX
                val cy = padArea.top + padArea.height() * tpCursorY
                p.strokePaint.style = Paint.Style.STROKE; p.strokePaint.strokeWidth = dp(1f); p.strokePaint.color = p.withAlpha(theme.accent, 110)
                canvas.drawLine(cx, padArea.top, cx, padArea.bottom, p.strokePaint)
                canvas.drawLine(padArea.left, cy, padArea.right, cy, p.strokePaint)
                t.configure(p.textPaint, theme.monoFamily, true, 10f, theme.accent, Paint.Align.LEFT)
                canvas.drawText(String.format(Locale.US, "[X:%04d Y:%04d]", (tpCursorX * 1280).toInt(), (tpCursorY * 720).toInt()), padArea.left + dp(10f), padArea.top + dp(18f), p.textPaint)
            }
            "expressive", "liquid_glass" -> {
                val cx = padArea.left + padArea.width() * tpCursorX
                val cy = padArea.top + padArea.height() * tpCursorY
                p.fillPaint.color = p.withAlpha(theme.accent, 40)
                canvas.drawCircle(cx, cy, dp(34f), p.fillPaint)
                p.fillPaint.color = p.withAlpha(theme.accent, 120)
                canvas.drawCircle(cx, cy, dp(6f), p.fillPaint)
            }
            "maximalism" -> {
                p.fillPaint.color = theme.accentSecondary
                canvas.drawCircle(padArea.left + dp(22f), padArea.top + dp(22f), dp(8f), p.fillPaint)
                p.fillPaint.color = theme.accent
                canvas.drawRect(padArea.right - dp(28f), padArea.bottom - dp(28f), padArea.right - dp(12f), padArea.bottom - dp(12f), p.fillPaint)
            }
        }
        t.configure(p.textPaint, theme.monoFamily, false, 9.6f, p.withAlpha(theme.textMuted, 175), Paint.Align.CENTER)
        canvas.drawText(if (axOk) "1-finger move • tap click • 2-finger scroll" else "Studio → Permissions → Accessibility", padArea.centerX(), padArea.centerY(), p.textPaint)

        val bw = (area.width() - gap) * 0.5f
        val lr = RectF(area.left, area.bottom - btnH, area.left + bw, area.bottom)
        val rr = RectF(area.left + bw + gap, area.bottom - btnH, area.right, area.bottom)
        hits.add(HitItem(lr, "tp_left"))
        hits.add(HitItem(rr, "tp_right"))
        drawThemedBox(canvas, p, lr, theme, if (tpHeldLeft) theme.accent else theme.surfaceElevated, 12f, selected = tpHeldLeft)
        drawThemedBox(canvas, p, rr, theme, theme.surfaceElevated, 12f)
        t.configure(p.textPaint, theme.monoFamily, true, 10.5f, if (tpHeldLeft) 0xFF0A0A10.toInt() else theme.textPrimary, Paint.Align.CENTER)
        canvas.drawText("LEFT CLICK", lr.centerX(), t.baselineY(lr.centerY(), p.textPaint), p.textPaint)
        t.configure(p.textPaint, theme.monoFamily, true, 10.5f, theme.textPrimary, Paint.Align.CENTER)
        canvas.drawText("RIGHT CLICK", rr.centerX(), t.baselineY(rr.centerY(), p.textPaint), p.textPaint)
    }

    // -------------------------------------------------------------------------
    // 5. HARDWARE DETAIL PAGES (Real Telemetry, Theme-Specific Compositions!)
    // -------------------------------------------------------------------------
    private fun renderCpuDetail(canvas: Canvas, p: Primitives, t: Typography, theme: ThemeTokens, state: DashboardState?, area: RectF) {
        val top = drawDetailHeader(canvas, p, t, theme, area, "CPU & CORES", "mem_detail", "MEM →")
        val m = state?.metrics; val cpu = m?.cpu
        if (cpu == null || !cpu.available) {
            t.configure(p.textPaint, theme.monoFamily, false, 12f, theme.textMuted, Paint.Align.CENTER)
            canvas.drawText("Waiting for live CPU telemetry…", area.centerX(), area.centerY(), p.textPaint)
            return
        }
        val body = RectF(area.left, top, area.right, area.bottom)
        val pctStr = String.format(Locale.US, "%.1f%%", cpu.totalPct)
        if (theme.style == "nothing") {
            DotMatrixFont.drawText(canvas, pctStr, body.left, body.top + dp(4f), dp(34f), theme.accent, p.withAlpha(theme.textMuted, 38), p.fillPaint)
        } else {
            t.configure(p.textPaint, if (theme.style == "retro_terminal") theme.monoFamily else theme.fontFamily, true, if (theme.style == "neo_brutalism" || theme.style == "maximalism") 44f else 34f, detailInk(theme))
            canvas.drawText(pctStr, body.left, body.top + dp(34f), p.textPaint)
        }
        t.configure(p.textPaint, theme.monoFamily, false, 9.2f, detailSubInk(theme), Paint.Align.RIGHT)
        canvas.drawText(String.format(Locale.US, "USR %.0f%%  SYS %.0f%%  LOAD %.2f", cpu.userPct, cpu.systemPct, cpu.load1), body.right, body.top + dp(20f), p.textPaint)

        val split = cpu.effCores.coerceIn(0, cpu.perCorePct.size)
        val barRect = RectF(body.left, body.top + dp(52f), body.left + body.width() * 0.54f, body.bottom - dp(18f))
        if (theme.style == "retro_terminal") {
            val lh = barRect.height() / maxOf(cpu.perCorePct.size, 1)
            for (i in cpu.perCorePct.indices) {
                val v = cpu.perCorePct[i].coerceIn(0f, 100f)
                val blocks = (v / 10f).toInt().coerceIn(0, 10)
                val lbl = if (i < split) "E$i" else "P${i - split}"
                t.configure(p.textPaint, theme.monoFamily, false, 9.5f, if (i < split) theme.textSecondary else theme.accent)
                canvas.drawText("$lbl [" + "█".repeat(blocks) + "░".repeat(10 - blocks) + String.format(Locale.US, "] %3.0f%%", v), barRect.left, barRect.top + (i + 0.8f) * lh, p.textPaint)
            }
        } else {
            p.drawBarChart(canvas, barRect, cpu.perCorePct, theme.accent, theme.success, p.withAlpha(theme.textMuted, 40), split, if (theme.style == "minimal") 1f else 4f)
        }

        val rLeft = barRect.right + dp(14f)
        val hRect = RectF(rLeft, body.top + dp(52f), body.right, body.top + dp(122f))
        p.drawChart(canvas, hRect, m.history.cpu, m.history.cpu.size, theme.accent, theme.graphStyle)
        var py = hRect.bottom + dp(16f)
        t.configure(p.textPaint, theme.monoFamily, true, 8.6f, detailSubInk(theme))
        canvas.drawText("TOP PROCESSES", rLeft, py, p.textPaint); py += dp(14f)
        for (proc in m.processes.topCpu.take(4)) {
            if (py > body.bottom) break
            t.configure(p.textPaint, theme.monoFamily, false, 9.5f, detailInk(theme))
            canvas.drawText(t.fit(proc.name, p.textPaint, body.right - rLeft - dp(54f)), rLeft, py, p.textPaint)
            t.configure(p.textPaint, theme.monoFamily, true, 9.5f, if (theme.style == "maximalism") 0xFFFFED66.toInt() else theme.accent, Paint.Align.RIGHT)
            canvas.drawText(String.format(Locale.US, "%.1f%%", proc.cpuPct), body.right, py, p.textPaint)
            py += dp(14f)
        }
    }

    private fun renderMemDetail(canvas: Canvas, p: Primitives, t: Typography, theme: ThemeTokens, state: DashboardState?, area: RectF) {
        val top = drawDetailHeader(canvas, p, t, theme, area, "UNIFIED MEMORY", "net_detail", "NET →")
        val m = state?.metrics; val mem = m?.memory
        if (mem == null || !mem.available || mem.totalBytes <= 0L) {
            t.configure(p.textPaint, theme.monoFamily, false, 12f, theme.textMuted, Paint.Align.CENTER)
            canvas.drawText("Waiting for memory telemetry…", area.centerX(), area.centerY(), p.textPaint); return
        }
        val gb = 1024.0 * 1024.0 * 1024.0
        val tot = mem.totalBytes.toFloat().coerceAtLeast(1f)
        t.configure(p.textPaint, if (theme.style == "retro_terminal") theme.monoFamily else theme.fontFamily, true, 26f, theme.textPrimary)
        canvas.drawText(String.format(Locale.US, "%.1f / %.1f GB", mem.usedBytes / gb, mem.totalBytes / gb), area.left, top + dp(24f), p.textPaint)
        t.configure(p.textPaint, theme.monoFamily, true, 10f, if (mem.pressureLevel == 1) theme.success else theme.warning, Paint.Align.RIGHT)
        canvas.drawText("PRESSURE: ${mem.pressureLabel}", area.right, top + dp(22f), p.textPaint)
        val bar = RectF(area.left, top + dp(38f), area.right, top + dp(56f))
        p.drawStackedBar(canvas, bar, floatArrayOf(mem.wiredBytes / tot, mem.activeBytes / tot, mem.compressedBytes / tot), intArrayOf(theme.error, theme.accent, theme.warning), p.withAlpha(theme.textMuted, 40), if (theme.style == "minimal" || theme.style == "neo_brutalism") 0f else 8f)
        val hRect = RectF(area.left, bar.bottom + dp(18f), area.left + area.width() * 0.50f, area.bottom - dp(8f))
        p.drawChart(canvas, hRect, m.history.mem, m.history.mem.size, theme.accentSecondary, theme.graphStyle)
        var py = hRect.top + dp(10f); val px = hRect.right + dp(16f)
        for (proc in m.processes.topMem.take(5)) {
            if (py > area.bottom) break
            t.configure(p.textPaint, theme.monoFamily, false, 9.5f, theme.textPrimary)
            canvas.drawText(t.fit(proc.name, p.textPaint, area.right - px - dp(60f)), px, py, p.textPaint)
            t.configure(p.textPaint, theme.monoFamily, true, 9.5f, theme.accentSecondary, Paint.Align.RIGHT)
            canvas.drawText(String.format(Locale.US, "%.0f MB", proc.residentBytes / (1024.0 * 1024.0)), area.right, py, p.textPaint)
            py += dp(16f)
        }
    }

    private fun renderNetDetail(canvas: Canvas, p: Primitives, t: Typography, theme: ThemeTokens, state: DashboardState?, area: RectF) {
        val top = drawDetailHeader(canvas, p, t, theme, area, "NETWORK", "storage_detail", "SSD →")
        val m = state?.metrics; val net = m?.network
        if (net == null || !net.available) {
            t.configure(p.textPaint, theme.monoFamily, false, 12f, theme.textMuted, Paint.Align.CENTER)
            canvas.drawText("No active interface", area.centerX(), area.centerY(), p.textPaint); return
        }
        t.configure(p.textPaint, theme.monoFamily, true, 12f, theme.accent)
        canvas.drawText("↓ ${fmtRate(net.downBps)}", area.left, top + dp(18f), p.textPaint)
        t.configure(p.textPaint, theme.monoFamily, true, 12f, theme.success)
        canvas.drawText("↑ ${fmtRate(net.upBps)}", area.left + dp(150f), top + dp(18f), p.textPaint)
        t.configure(p.textPaint, theme.monoFamily, false, 9.2f, theme.textMuted, Paint.Align.RIGHT)
        canvas.drawText(net.iface, area.right, top + dp(18f), p.textPaint)
        p.drawDualChart(canvas, RectF(area.left, top + dp(32f), area.right, area.bottom - dp(12f)), m.history.netDown, m.history.netUp, theme.accent, theme.success, theme.graphStyle)
    }

    private fun renderStorageDetail(canvas: Canvas, p: Primitives, t: Typography, theme: ThemeTokens, state: DashboardState?, area: RectF) {
        val top = drawDetailHeader(canvas, p, t, theme, area, "SSD STORAGE", "gpu_detail", "GPU →")
        val m = state?.metrics; val st = m?.storage
        if (st == null || !st.capAvailable) {
            t.configure(p.textPaint, theme.monoFamily, false, 12f, theme.textMuted, Paint.Align.CENTER)
            canvas.drawText("Waiting for storage telemetry…", area.centerX(), area.centerY(), p.textPaint); return
        }
        val gb = 1024.0 * 1024.0 * 1024.0
        t.configure(p.textPaint, if (theme.style == "retro_terminal") theme.monoFamily else theme.fontFamily, true, 24f, theme.textPrimary)
        canvas.drawText(String.format(Locale.US, "%.1f / %.1f GB (%.0f%%)", st.usedBytes / gb, st.totalBytes / gb, st.usedPct), area.left, top + dp(24f), p.textPaint)
        p.drawProgressBar(canvas, area.left, top + dp(38f), area.right, top + dp(52f), (st.usedPct / 100.0).toFloat(), theme.accent, p.withAlpha(theme.textMuted, 45), if (theme.style == "minimal" || theme.style == "neo_brutalism") 0f else 6f)
        t.configure(p.textPaint, theme.monoFamily, false, 9.8f, theme.textSecondary)
        canvas.drawText("R ${fmtRate(st.readBps)}   •   W ${fmtRate(st.writeBps)}", area.left, top + dp(70f), p.textPaint)
        p.drawDualChart(canvas, RectF(area.left, top + dp(84f), area.right, area.bottom - dp(10f)), m.history.diskRead, m.history.diskWrite, theme.accent, theme.warning, theme.graphStyle)
    }

    private fun renderGpuDetail(canvas: Canvas, p: Primitives, t: Typography, theme: ThemeTokens, state: DashboardState?, area: RectF) {
        val top = drawDetailHeader(canvas, p, t, theme, area, "GPU & THERMALS", "cpu_detail", "CPU →")
        val m = state?.metrics; val gpu = m?.gpu; val th = m?.thermal
        val gStr = if (gpu != null && gpu.available && gpu.utilPct >= 0) "${gpu.utilPct}%" else "N/A"
        t.configure(p.textPaint, if (theme.style == "retro_terminal") theme.monoFamily else theme.fontFamily, true, 28f, theme.textPrimary)
        canvas.drawText("GPU $gStr", area.left, top + dp(26f), p.textPaint)
        val tempStr = if (th != null && th.sensorsAvailable) String.format(Locale.US, "%s %.1f°C • %s", th.selectedSensor, th.selectedCelsius, th.pressureLabel) else (th?.pressureLabel ?: "—")
        t.configure(p.textPaint, theme.monoFamily, true, 9.8f, theme.warning, Paint.Align.RIGHT)
        canvas.drawText(tempStr, area.right, top + dp(22f), p.textPaint)
        p.drawChart(canvas, RectF(area.left, top + dp(44f), area.right, area.bottom - dp(18f)), m?.history?.gpu ?: FloatArray(0), m?.history?.gpu?.size ?: 0, theme.success, theme.graphStyle)
        t.configure(p.textPaint, theme.monoFamily, false, 8.6f, theme.textMuted)
        canvas.drawText("IOAccelerator (experimental) • Power/Freq: privileged • Fan RPM: unsupported", area.left, area.bottom - dp(2f), p.textPaint)
    }

    private fun renderDiagnostics(canvas: Canvas, p: Primitives, t: Typography, theme: ThemeTokens, state: DashboardState?, area: RectF) {
        val top = drawDetailHeader(canvas, p, t, theme, area, "DIAGNOSTICS", "cpu_detail", "CPU →")
        val s = state ?: return
        val hw = s.hardware
        var y = top + dp(14f); val lh = dp(16f)
        val lines = listOf(
            "Mac: ${s.host.hostName} (${s.host.hostModel}) • ${s.host.hostOS}",
            "Vivo: ${hw.model} • API ${hw.sdkInt} • ${hw.screenWidth}x${hw.screenHeight}@${hw.densityDpi}dpi",
            "GPU: ${hw.glesRenderer} (${hw.glesVersion})",
            String.format(Locale.US, "Battery: %d%% %s • %.1f°C • Link: %s", s.battery.percent, if (s.battery.charging) "CHG" else "BAT", s.battery.tempC, s.linkState.name),
            String.format(Locale.US, "RTT: last %.2f | avg %.2f | max %.2f ms (n=%d)", s.rtt.lastMs, s.rtt.avgMs, s.rtt.maxMs, s.rtt.samples),
            "Last Action: ${s.lastActionResult}"
        )
        for (line in lines) {
            t.configure(p.textPaint, theme.monoFamily, false, 9.6f, theme.textSecondary)
            canvas.drawText(t.fit(line, p.textPaint, area.width()), area.left, y, p.textPaint)
            y += lh
        }
        val gap = dp(10f); val bw = (area.width() - gap) * 0.5f; val bt = area.bottom - dp(40f)
        drawBtn(canvas, p, t, theme, RectF(area.left, bt, area.left + bw, area.bottom), "PING MAC", "local.ping", "bolt", accent = true)
        drawBtn(canvas, p, t, theme, RectF(area.left + bw + gap, bt, area.right, area.bottom), "TEST ACTION", "dockpanel.test.ping_mac", "bolt")
    }

    // -------------------------------------------------------------------------
    // Touch Routing (Zero Swipe Leakage Inside Controls / Touchpad!)
    // -------------------------------------------------------------------------
    fun onTouch(event: MotionEvent, pageId: String, callbacks: WidgetCallbacks): Boolean {
        val x = event.x; val y = event.y
        val action = event.actionMasked

        if (pageId == "touchpad" && padArea.contains(x, y) && action == MotionEvent.ACTION_DOWN) {
            tpLastX = x; tpLastY = y; tpDownX = x; tpDownY = y; tpDownMs = SystemClock.uptimeMillis()
            tpMoved = 0f; tpMaxPtr = 1; tpAccDx = 0f; tpAccDy = 0f; tpLabel = "TRACKING"
            tpCursorX = ((x - padArea.left) / padArea.width().coerceAtLeast(1f)).coerceIn(0f, 1f)
            tpCursorY = ((y - padArea.top) / padArea.height().coerceAtLeast(1f)).coerceIn(0f, 1f)
            callbacks.onRequestRedraw()
            return true
        }

        if (action == MotionEvent.ACTION_POINTER_DOWN && pageId == "touchpad") {
            tpMaxPtr = maxOf(tpMaxPtr, event.pointerCount)
            if (event.pointerCount == 2) {
                tpLastX = (event.getX(0) + event.getX(1)) / 2f
                tpLastY = (event.getY(0) + event.getY(1)) / 2f
                tpLabel = "2-FINGER"
            }
            return true
        }

        if (draggingVol && (action == MotionEvent.ACTION_MOVE || action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL)) {
            val pct = (((x - volTrackRect.left) / volTrackRect.width().coerceAtLeast(1f)) * 100f).toInt().coerceIn(0, 100)
            localVolPct = pct
            val nowMs = SystemClock.uptimeMillis()
            if (action != MotionEvent.ACTION_MOVE || nowMs - lastVolSendMs >= 55L) {
                callbacks.onActionWithParams("audio.set_volume", mapOf("volume" to pct.toString()))
                lastVolSendMs = nowMs
            }
            if (action != MotionEvent.ACTION_MOVE) draggingVol = false
            callbacks.onRequestRedraw()
            return true
        }

        if (pageId == "touchpad" && action == MotionEvent.ACTION_MOVE && tpLabel != "READY" && !tpHeldLeft) {
            val count = event.pointerCount
            val cx = if (count >= 2) (event.getX(0) + event.getX(1)) / 2f else x
            val cy = if (count >= 2) (event.getY(0) + event.getY(1)) / 2f else y
            val dx = cx - tpLastX; val dy = cy - tpLastY
            tpLastX = cx; tpLastY = cy; tpMoved += abs(dx) + abs(dy); tpAccDx += dx; tpAccDy += dy
            tpCursorX = ((cx - padArea.left) / padArea.width().coerceAtLeast(1f)).coerceIn(0f, 1f)
            tpCursorY = ((cy - padArea.top) / padArea.height().coerceAtLeast(1f)).coerceIn(0f, 1f)
            val nowMs = SystemClock.uptimeMillis()
            if (nowMs - tpLastSendMs >= 16L && (abs(tpAccDx) >= 0.4f || abs(tpAccDy) >= 0.4f)) {
                if (count >= 2) {
                    callbacks.onTouchpadEvent("scroll", tpAccDx * 1.4f, tpAccDy * 1.4f, 0, 0)
                    tpLabel = "SCROLL"
                } else {
                    callbacks.onTouchpadEvent("move", tpAccDx * tpSens, tpAccDy * tpSens, 0, 0)
                }
                tpAccDx = 0f; tpAccDy = 0f; tpLastSendMs = nowMs
            }
            callbacks.onRequestRedraw()
            return true
        }

        if (action == MotionEvent.ACTION_DOWN) {
            for (h in hits) {
                if (h.rect.contains(x, y)) {
                    if (h.kind == "vol_slider") { draggingVol = true; return true }
                    if (h.kind == "tp_left") { tpHeldLeft = true; callbacks.onHaptic(false); callbacks.onTouchpadEvent("btn_down", 0f, 0f, 0, 1); callbacks.onRequestRedraw(); return true }
                    if (h.kind == "tp_right") { callbacks.onHaptic(false); callbacks.onTouchpadEvent("click", 0f, 0f, 1, 1); return true }
                    return true
                }
            }
            return pageId == "touchpad"
        }

        if (action == MotionEvent.ACTION_UP) {
            if (tpHeldLeft) { tpHeldLeft = false; callbacks.onTouchpadEvent("btn_up", 0f, 0f, 0, 1); callbacks.onRequestRedraw(); return true }
            for (h in hits) {
                if (h.rect.contains(x, y)) {
                    callbacks.onHaptic(false)
                    when (h.kind) {
                        "tab" -> { controlTab = h.id.toIntOrNull() ?: 0; callbacks.onRequestRedraw() }
                        "nav" -> callbacks.onNavigate(h.id)
                        "sens_m" -> { tpSens = (tpSens - 0.3f).coerceAtLeast(0.6f); callbacks.onRequestRedraw() }
                        "sens_p" -> { tpSens = (tpSens + 0.3f).coerceAtMost(4.0f); callbacks.onRequestRedraw() }
                        "focus_toggle" -> { focusRunning = !focusRunning; focusLastTickMs = SystemClock.uptimeMillis(); callbacks.onRequestRedraw() }
                        "focus_reset" -> { focusRunning = false; focusRemainSec = focusTotalSec; callbacks.onRequestRedraw() }
                        "action" -> {
                            if (h.confirm) {
                                val t = SystemClock.uptimeMillis()
                                if (pendingConfirmId == h.id && t < confirmExpireMs) {
                                    pendingConfirmId = null
                                    callbacks.onAction(h.id)
                                } else {
                                    pendingConfirmId = h.id; confirmExpireMs = t + 3500L
                                    callbacks.onRequestRedraw()
                                }
                            } else {
                                callbacks.onAction(h.id)
                            }
                        }
                    }
                    return true
                }
            }
            if (pageId == "touchpad" && tpLabel != "READY") {
                val dt = SystemClock.uptimeMillis() - tpDownMs
                if (tpMoved < dp(10f) && dt < 260L) {
                    if (tpMaxPtr >= 2) { callbacks.onTouchpadEvent("click", 0f, 0f, 1, 1); tpLabel = "RIGHT CLICK" }
                    else {
                        val t = SystemClock.uptimeMillis()
                        val c = if (t - tpLastTapMs < 280L) 2 else 1
                        tpLastTapMs = t
                        callbacks.onTouchpadEvent("click", 0f, 0f, 0, c)
                        tpLabel = if (c == 2) "DOUBLE CLICK" else "CLICK"
                    }
                    callbacks.onHaptic(false)
                } else {
                    tpLabel = "READY"
                }
                callbacks.onRequestRedraw()
                return true
            }
        }
        if (action == MotionEvent.ACTION_CANCEL && pageId == "touchpad") {
            tpHeldLeft = false; tpLabel = "READY"; callbacks.onTouchpadEvent("cancel", 0f, 0f, 0, 0); callbacks.onRequestRedraw(); return true
        }
        return false
    }

    private fun fmtRate(bps: Double): String = when {
        bps >= 1024.0 * 1024.0 -> String.format(Locale.US, "%.2f MB/s", bps / (1024.0 * 1024.0))
        bps >= 1024.0 -> String.format(Locale.US, "%.0f KB/s", bps / 1024.0)
        else -> String.format(Locale.US, "%.0f B/s", bps)
    }
}
