package com.dockpanel.android.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.dockpanel.android.layout.PageConfig
import com.dockpanel.android.theme.ThemeTokens
import java.util.Locale
import kotlin.math.min

enum class NavPosition {
    LEFT_RAIL,
    BOTTOM_FLOATING,
    BOTTOM_FULL,
    TOP_STRIP
}

enum class MotionLanguage {
    SPRING,
    OPTICAL,
    STEPPED,
    TACTILE_SNAP,
    TERMINAL_REDRAW,
    QUIET_FADE,
    CHOREOGRAPHED
}

data class ThemeChromeSpec(
    val navPosition: NavPosition,
    val motion: MotionLanguage,
    val navRailWidthDp: Float = 0f,
    val navBarHeightDp: Float = 44f,
    val hideStatusBarOnBespoke: Boolean = false,
    val defaultStatusHeightDp: Float = 26f
)

data class ThemeBounds(
    val statusBar: RectF,
    val navBar: RectF,
    val content: RectF
)

/**
 * Defines completely distinct navigation geometry, placement, status bar chrome,
 * and motion language for each of the seven DockPanel design systems.
 * Even in grayscale silhouette, every theme occupies a different screen architecture.
 */
object ThemeChrome {

    fun specFor(theme: ThemeTokens, isLandscape: Boolean): ThemeChromeSpec {
        return when (theme.style) {
            "nothing" -> if (isLandscape) {
                ThemeChromeSpec(
                    navPosition = NavPosition.LEFT_RAIL,
                    motion = MotionLanguage.STEPPED,
                    navRailWidthDp = 66f,
                    hideStatusBarOnBespoke = false,
                    defaultStatusHeightDp = 22f
                )
            } else {
                ThemeChromeSpec(NavPosition.BOTTOM_FULL, MotionLanguage.STEPPED, navBarHeightDp = 48f)
            }
            "minimal" -> if (isLandscape) {
                ThemeChromeSpec(
                    navPosition = NavPosition.LEFT_RAIL,
                    motion = MotionLanguage.QUIET_FADE,
                    navRailWidthDp = 58f,
                    hideStatusBarOnBespoke = true,
                    defaultStatusHeightDp = 20f
                )
            } else {
                ThemeChromeSpec(NavPosition.BOTTOM_FULL, MotionLanguage.QUIET_FADE, navBarHeightDp = 44f, hideStatusBarOnBespoke = true)
            }
            "neo_brutalism" -> if (isLandscape) {
                ThemeChromeSpec(
                    navPosition = NavPosition.TOP_STRIP,
                    motion = MotionLanguage.TACTILE_SNAP,
                    navBarHeightDp = 40f,
                    hideStatusBarOnBespoke = true,
                    defaultStatusHeightDp = 0f
                )
            } else {
                ThemeChromeSpec(NavPosition.TOP_STRIP, MotionLanguage.TACTILE_SNAP, navBarHeightDp = 44f, hideStatusBarOnBespoke = true)
            }
            "retro_terminal" -> ThemeChromeSpec(
                navPosition = NavPosition.BOTTOM_FULL,
                motion = MotionLanguage.TERMINAL_REDRAW,
                navBarHeightDp = if (isLandscape) 34f else 40f,
                hideStatusBarOnBespoke = true,
                defaultStatusHeightDp = 22f
            )
            "liquid_glass" -> ThemeChromeSpec(
                navPosition = NavPosition.BOTTOM_FLOATING,
                motion = MotionLanguage.OPTICAL,
                navBarHeightDp = if (isLandscape) 48f else 52f,
                hideStatusBarOnBespoke = true,
                defaultStatusHeightDp = 24f
            )
            "maximalism" -> ThemeChromeSpec(
                navPosition = NavPosition.BOTTOM_FULL,
                motion = MotionLanguage.CHOREOGRAPHED,
                navBarHeightDp = if (isLandscape) 46f else 50f,
                hideStatusBarOnBespoke = false,
                defaultStatusHeightDp = 24f
            )
            else -> ThemeChromeSpec( // Material 3 Expressive
                navPosition = NavPosition.BOTTOM_FLOATING,
                motion = MotionLanguage.SPRING,
                navBarHeightDp = if (isLandscape) 48f else 52f,
                hideStatusBarOnBespoke = false,
                defaultStatusHeightDp = 24f
            )
        }
    }

    fun computeBounds(
        w: Float,
        h: Float,
        density: Float,
        theme: ThemeTokens,
        compactNav: Boolean,
        isBespokeOverview: Boolean
    ): ThemeBounds {
        fun dp(v: Float) = v * density
        val isLand = w >= h
        val spec = specFor(theme, isLand)
        val hideStatus = (isBespokeOverview && spec.hideStatusBarOnBespoke) || spec.navPosition == NavPosition.TOP_STRIP
        val statusH = if (hideStatus) 0f else dp(spec.defaultStatusHeightDp)

        return when (spec.navPosition) {
            NavPosition.LEFT_RAIL -> {
                val railW = dp(if (compactNav) spec.navRailWidthDp - 12f else spec.navRailWidthDp)
                val nav = RectF(0f, 0f, railW, h)
                val status = RectF(railW, 0f, w, statusH)
                val content = RectF(railW, statusH, w, h)
                ThemeBounds(status, nav, content)
            }
            NavPosition.TOP_STRIP -> {
                val navH = dp(if (compactNav) spec.navBarHeightDp - 6f else spec.navBarHeightDp)
                val nav = RectF(0f, 0f, w, navH)
                val status = RectF(0f, 0f, 0f, 0f)
                val content = RectF(0f, navH, w, h)
                ThemeBounds(status, nav, content)
            }
            NavPosition.BOTTOM_FLOATING, NavPosition.BOTTOM_FULL -> {
                val navH = dp(if (compactNav) (spec.navBarHeightDp - 8f).coerceAtLeast(34f) else spec.navBarHeightDp)
                val nav = RectF(0f, h - navH, w, h)
                val status = RectF(0f, 0f, w, statusH)
                val content = RectF(0f, statusH, w, h - navH)
                ThemeBounds(status, nav, content)
            }
        }
    }

    fun floatingNavRect(navBar: RectF, viewW: Float, density: Float, style: String): RectF {
        fun dp(v: Float) = v * density
        return when (style) {
            "expressive" -> {
                // Asymmetric left-anchored expressive floating dock
                val dockW = min(viewW - dp(24f), dp(420f))
                RectF(dp(12f), navBar.top + dp(4f), dp(12f) + dockW, navBar.bottom - dp(6f))
            }
            "liquid_glass" -> {
                val capW = min(viewW - dp(32f), dp(460f))
                val cx = viewW * 0.5f
                RectF(cx - capW * 0.5f, navBar.top + dp(3f), cx + capW * 0.5f, navBar.bottom - dp(5f))
            }
            else -> RectF(navBar)
        }
    }

    fun drawNavigation(
        canvas: Canvas,
        p: Primitives,
        t: Typography,
        density: Float,
        theme: ThemeTokens,
        bounds: ThemeBounds,
        viewW: Float,
        viewH: Float,
        primaries: List<PageConfig>,
        activePageId: String?,
        pressedIdx: Int,
        compact: Boolean,
        hitRects: ArrayList<RectF>
    ) {
        fun dp(v: Float) = v * density
        if (primaries.isEmpty()) return
        while (hitRects.size < primaries.size) hitRects.add(RectF())
        val isLand = viewW >= viewH
        val spec = specFor(theme, isLand)

        when (spec.navPosition) {
            NavPosition.LEFT_RAIL -> drawLeftRail(canvas, p, t, density, theme, bounds.navBar, primaries, activePageId, pressedIdx, compact, hitRects)
            NavPosition.TOP_STRIP -> drawTopBrutalStrip(canvas, p, t, density, theme, bounds.navBar, primaries, activePageId, pressedIdx, hitRects)
            NavPosition.BOTTOM_FLOATING -> {
                val dock = floatingNavRect(bounds.navBar, viewW, density, theme.style)
                if (theme.style == "expressive") {
                    p.fillPaint.color = theme.navBackground
                    canvas.drawRoundRect(dock, dp(22f), dp(22f), p.fillPaint)
                }
                drawBottomTabs(canvas, p, t, density, theme, dock, primaries, activePageId, pressedIdx, compact, hitRects, floating = true)
            }
            NavPosition.BOTTOM_FULL -> {
                if (!theme.glassEnabled) {
                    p.fillPaint.color = theme.navBackground
                    canvas.drawRect(bounds.navBar, p.fillPaint)
                    p.strokePaint.style = Paint.Style.STROKE
                    p.strokePaint.strokeWidth = dp(if (theme.style == "maximalism") 2f else 1f)
                    p.strokePaint.color = theme.border
                    canvas.drawLine(bounds.navBar.left, bounds.navBar.top, bounds.navBar.right, bounds.navBar.top, p.strokePaint)
                }
                drawBottomTabs(canvas, p, t, density, theme, bounds.navBar, primaries, activePageId, pressedIdx, compact, hitRects, floating = false)
            }
        }
    }

    private fun drawLeftRail(
        canvas: Canvas,
        p: Primitives,
        t: Typography,
        density: Float,
        theme: ThemeTokens,
        rect: RectF,
        primaries: List<PageConfig>,
        activePageId: String?,
        pressedIdx: Int,
        compact: Boolean,
        hitRects: ArrayList<RectF>
    ) {
        fun dp(v: Float) = v * density
        val isNothing = theme.style == "nothing"
        p.fillPaint.color = if (isNothing) theme.navBackground else theme.background
        canvas.drawRect(rect, p.fillPaint)

        // Hairline / industrial right divider
        p.strokePaint.style = Paint.Style.STROKE
        p.strokePaint.strokeWidth = dp(if (isNothing) 1f else 0.75f)
        p.strokePaint.color = if (isNothing) theme.border else p.withAlpha(theme.textMuted, 60)
        canvas.drawLine(rect.right, rect.top, rect.right, rect.bottom, p.strokePaint)

        val topPad = dp(if (isNothing) 12f else 20f)
        val botPad = dp(if (isNothing) 12f else 18f)
        val availH = (rect.height() - topPad - botPad).coerceAtLeast(100f)
        val slotH = availH / primaries.size

        if (isNothing) {
            // Signature Nothing OS red power dot + index badge
            p.fillPaint.color = theme.accent
            canvas.drawCircle(rect.centerX(), dp(10f), dp(3.5f), p.fillPaint)
        } else {
            // Minimal Swiss index mark
            t.configure(p.textPaint, theme.monoFamily, true, 8.5f, theme.textMuted, Paint.Align.CENTER)
            canvas.drawText("01–05", rect.centerX(), dp(12f), p.textPaint)
        }

        for (i in primaries.indices) {
            val pg = primaries[i]
            val top = rect.top + topPad + i * slotH
            val bot = top + slotH
            hitRects[i].set(rect.left, top, rect.right, bot)
            val isActive = pg.id == activePageId
            val isPressed = i == pressedIdx
            val cy = (top + bot) * 0.5f

            if (isNothing) {
                if (isActive || isPressed) {
                    p.tmpRect.set(rect.left + dp(6f), top + dp(4f), rect.right - dp(6f), bot - dp(4f))
                    p.fillPaint.color = if (isActive) theme.surfaceElevated else p.withAlpha(theme.surfaceElevated, 140)
                    canvas.drawRoundRect(p.tmpRect, dp(10f), dp(10f), p.fillPaint)
                    // Signature Nothing OS red indicator dot
                    if (isActive) {
                        p.fillPaint.color = theme.accent
                        canvas.drawCircle(rect.left + dp(11f), cy, dp(2.8f), p.fillPaint)
                    }
                }
                val fg = if (isActive) theme.textPrimary else theme.navInactive
                p.drawIcon(canvas, pg.icon, rect.centerX() + (if (isActive) dp(2f) else 0f), cy - dp(if (compact) 0f else 6f), 16f, fg)
                if (!compact) {
                    t.configure(p.textPaint, theme.monoFamily, isActive, 7.6f, fg, Paint.Align.CENTER)
                    canvas.drawText(pg.title.take(4).uppercase(Locale.US), rect.centerX(), cy + dp(13f), p.textPaint)
                }
            } else {
                // Minimal Monochrome: whisper-quiet vertical bar + clean index/label
                if (isActive) {
                    p.fillPaint.color = theme.textPrimary
                    canvas.drawRect(rect.left, top + dp(12f), rect.left + dp(2f), bot - dp(12f), p.fillPaint)
                }
                val fg = if (isActive) theme.textPrimary else theme.textMuted
                t.configure(p.textPaint, theme.monoFamily, isActive, 7.5f, p.withAlpha(fg, 160), Paint.Align.CENTER)
                canvas.drawText("0${i + 1}", rect.centerX(), cy - dp(7f), p.textPaint)
                t.configure(p.textPaint, theme.fontFamily, isActive, 8.8f, fg, Paint.Align.CENTER)
                canvas.drawText(pg.title.take(5), rect.centerX(), cy + dp(8f), p.textPaint)
            }
        }
    }

    private fun drawTopBrutalStrip(
        canvas: Canvas,
        p: Primitives,
        t: Typography,
        density: Float,
        theme: ThemeTokens,
        rect: RectF,
        primaries: List<PageConfig>,
        activePageId: String?,
        pressedIdx: Int,
        hitRects: ArrayList<RectF>
    ) {
        fun dp(v: Float) = v * density
        // Bold comic/editorial top command rail
        p.fillPaint.color = theme.navBackground
        canvas.drawRect(rect, p.fillPaint)
        p.strokePaint.style = Paint.Style.STROKE
        p.strokePaint.strokeWidth = dp(2.2f)
        p.strokePaint.color = theme.border
        canvas.drawLine(rect.left, rect.bottom - dp(1f), rect.right, rect.bottom - dp(1f), p.strokePaint)

        val pad = dp(8f)
        val gap = dp(6f)
        val brandW = dp(62f)
        // Brand stamp block on left (high-contrast pop coral on black outline)
        p.tmpRect.set(pad, dp(5f), pad + brandW, rect.bottom - dp(7f))
        p.fillPaint.color = 0xFFFF5E5B.toInt()
        canvas.drawRect(p.tmpRect, p.fillPaint)
        p.strokePaint.strokeWidth = dp(2f)
        canvas.drawRect(p.tmpRect, p.strokePaint)
        t.configure(p.textPaint, theme.monoFamily, true, 9.5f, 0xFF000000.toInt(), Paint.Align.CENTER)
        canvas.drawText("DOCK!", p.tmpRect.centerX(), t.baselineY(p.tmpRect.centerY(), p.textPaint), p.textPaint)

        val startX = pad + brandW + dp(10f)
        val tabW = ((rect.right - pad - startX - gap * (primaries.size - 1)) / primaries.size).coerceAtLeast(40f)
        for (i in primaries.indices) {
            val pg = primaries[i]
            val l = startX + i * (tabW + gap)
            val r = l + tabW
            val tTop = dp(6f)
            val tBot = rect.bottom - dp(8f)
            hitRects[i].set(l, 0f, r, rect.bottom)
            val isActive = pg.id == activePageId
            val isPressed = i == pressedIdx
            val off = if (isPressed) dp(1f) else dp(2.5f)
            if (isActive) {
                p.fillPaint.color = theme.hardShadowColor
                canvas.drawRect(l + off, tTop + off, r + off, tBot + off, p.fillPaint)
            }
            p.tmpRect.set(l, tTop, r, tBot)
            p.fillPaint.color = if (isActive) theme.navActive else theme.surface
            canvas.drawRect(p.tmpRect, p.fillPaint)
            p.strokePaint.strokeWidth = dp(2f)
            p.strokePaint.color = theme.border
            canvas.drawRect(p.tmpRect, p.strokePaint)

            val fg = if (isActive) 0xFF000000.toInt() else theme.textPrimary
            t.configure(p.textPaint, theme.monoFamily, true, 9.6f, fg, Paint.Align.CENTER)
            canvas.drawText(pg.title.uppercase(Locale.US), p.tmpRect.centerX(), t.baselineY(p.tmpRect.centerY(), p.textPaint), p.textPaint)
        }
    }

    private fun drawBottomTabs(
        canvas: Canvas,
        p: Primitives,
        t: Typography,
        density: Float,
        theme: ThemeTokens,
        rect: RectF,
        primaries: List<PageConfig>,
        activePageId: String?,
        pressedIdx: Int,
        compact: Boolean,
        hitRects: ArrayList<RectF>,
        floating: Boolean
    ) {
        fun dp(v: Float) = v * density
        val tabW = rect.width() / primaries.size

        for (i in primaries.indices) {
            val pg = primaries[i]
            val l = rect.left + i * tabW
            val r = l + tabW
            hitRects[i].set(l, rect.top, r, rect.bottom)
            val isActive = pg.id == activePageId
            val isPressed = i == pressedIdx
            val cx = hitRects[i].centerX()

            when (theme.navStyle) {
                "pill_bar", "glass_bar" -> {
                    if (isActive || isPressed) {
                        p.tmpRect.set(l + dp(7f), rect.top + dp(5f), r - dp(7f), rect.bottom - dp(5f))
                        p.fillPaint.color = if (isActive) theme.navActive else p.withAlpha(theme.navActive, 120)
                        val rad = if (floating) dp(16f) else dp(12f)
                        canvas.drawRoundRect(p.tmpRect, rad, rad, p.fillPaint)
                    }
                }
                "terminal_cmd" -> {
                    if (isActive) {
                        p.tmpRect.set(l + dp(4f), rect.top + dp(5f), r - dp(4f), rect.bottom - dp(5f))
                        p.fillPaint.color = theme.navActive
                        canvas.drawRect(p.tmpRect, p.fillPaint)
                    }
                }
                "maximal_blocks" -> {
                    // Distinct alternating editorial poster colors on active/inactive blocks
                    val pal = theme.cardPalette
                    p.tmpRect.set(l + dp(3f), rect.top + dp(4f), r - dp(3f), rect.bottom - dp(4f))
                    p.fillPaint.color = if (isActive) theme.navActive else p.withAlpha(pal?.get(i.mod(pal.size)) ?: theme.surface, 200)
                    canvas.drawRoundRect(p.tmpRect, dp(if (isActive) 14f else 4f), dp(if (isActive) 14f else 4f), p.fillPaint)
                }
            }

            val color = when {
                theme.navStyle == "terminal_cmd" && isActive -> theme.background
                theme.navStyle == "maximal_blocks" && isActive -> 0xFF0B0B10.toInt()
                theme.navStyle == "maximal_blocks" -> 0xFFFFFFFF.toInt()
                theme.navStyle == "pill_bar" && isActive -> if (theme.isLightTheme) theme.textPrimary else theme.accent
                theme.navStyle == "glass_bar" && isActive -> if (theme.isLightTheme) theme.textPrimary else 0xFFFFFFFF.toInt()
                isActive -> theme.textPrimary
                else -> theme.navInactive
            }

            when {
                theme.navStyle == "terminal_cmd" -> {
                    val code = when (pg.id) {
                        "system" -> "SYS"
                        "controls" -> "CTL"
                        "media" -> "MED"
                        "focus" -> "FOC"
                        "touchpad" -> "PTR"
                        else -> pg.title.take(3).uppercase(Locale.US)
                    }
                    t.configure(p.textPaint, theme.monoFamily, isActive, 10.2f, color, Paint.Align.CENTER)
                    canvas.drawText("F${i + 1}:$code", cx, t.baselineY(hitRects[i].centerY(), p.textPaint), p.textPaint)
                }
                compact -> {
                    p.drawIcon(canvas, pg.icon, cx, hitRects[i].centerY(), 17f, color)
                }
                else -> {
                    p.drawIcon(canvas, pg.icon, cx, hitRects[i].centerY() - dp(5.5f), 14.5f, color)
                    t.configure(p.textPaint, theme.fontFamily, isActive, 8.6f, color, Paint.Align.CENTER)
                    canvas.drawText(pg.title, cx, hitRects[i].centerY() + dp(11.5f), p.textPaint)
                }
            }
        }
    }
}
