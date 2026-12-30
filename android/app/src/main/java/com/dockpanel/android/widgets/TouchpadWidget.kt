package com.dockpanel.android.widgets

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.view.MotionEvent
import com.dockpanel.android.layout.WidgetConfig
import com.dockpanel.android.theme.ThemeTokens
import java.util.Locale
import kotlin.math.abs

fun registerTouchpadWidgets(registry: WidgetRegistry) {
    registry.register("touchpad_surface") { TouchpadWidget(it) }
}

/**
 * Full-screen low-latency relative touchpad with explicit gesture state machine:
 * 1-finger move, tap->left click, double tap, 2-finger tap->right click, 2-finger scroll,
 * dedicated L/R click buttons, sensitivity +/-, exit button, and safe button release on cancel.
 */
class TouchpadWidget(cfg: WidgetConfig) : BaseWidget(cfg) {
    private val exitRect = RectF()
    private val sensMinusRect = RectF()
    private val sensPlusRect = RectF()
    private val leftClickRect = RectF()
    private val rightClickRect = RectF()
    private val padArea = RectF()

    private var sensitivity = 1.6f
    private var lastX = 0f
    private var lastY = 0f
    private var downX = 0f
    private var downY = 0f
    private var downTimeMs = 0L
    private var movedDist = 0f
    private var maxPointers = 0
    private var leftHeld = false
    private var lastTapUpMs = 0L
    private var lastMoveSendMs = 0L
    private var accumDx = 0f
    private var accumDy = 0f
    private var stateLabel = "READY"

    override fun onHidden() {
        super.onHidden()
        leftHeld = false
    }

    override fun onDraw(canvas: Canvas, ctx: WidgetRenderContext, theme: ThemeTokens, state: WidgetState) {
        val p = ctx.primitives
        val t = ctx.typography
        val pad = ctx.dp(10f)
        val topH = ctx.dp(34f)
        val btnH = ctx.dp(42f)

        // Header strip
        val axOk = state.dashboard.controlState.accessibilityOk
        exitRect.set(bounds.left, bounds.top, bounds.left + ctx.dp(62f), bounds.top + topH)
        p.fillPaint.color = theme.surfaceElevated
        canvas.drawRoundRect(exitRect, ctx.dp(8f), ctx.dp(8f), p.fillPaint)
        t.configure(p.textPaint, theme.monoFamily, true, 9.5f, theme.accent, Paint.Align.CENTER)
        canvas.drawText("← EXIT", exitRect.centerX(), t.baselineY(exitRect.centerY(), p.textPaint), p.textPaint)

        sensPlusRect.set(bounds.right - ctx.dp(34f), bounds.top, bounds.right, bounds.top + topH)
        sensMinusRect.set(sensPlusRect.left - ctx.dp(40f), bounds.top, sensPlusRect.left - ctx.dp(4f), bounds.top + topH)
        p.fillPaint.color = theme.surfaceElevated
        canvas.drawRoundRect(sensMinusRect, ctx.dp(8f), ctx.dp(8f), p.fillPaint)
        canvas.drawRoundRect(sensPlusRect, ctx.dp(8f), ctx.dp(8f), p.fillPaint)
        t.configure(p.textPaint, theme.monoFamily, true, 14f, theme.textPrimary, Paint.Align.CENTER)
        canvas.drawText("−", sensMinusRect.centerX(), t.baselineY(sensMinusRect.centerY(), p.textPaint), p.textPaint)
        canvas.drawText("+", sensPlusRect.centerX(), t.baselineY(sensPlusRect.centerY(), p.textPaint), p.textPaint)

        t.configure(p.textPaint, theme.monoFamily, true, 9f, if (axOk) theme.success else theme.warning, Paint.Align.CENTER)
        val statusText = if (axOk) {
            String.format(Locale.US, "%s  •  SENS %.1fx", stateLabel, sensitivity)
        } else {
            "ENABLE ACCESSIBILITY ON MAC"
        }
        canvas.drawText(statusText, (exitRect.right + sensMinusRect.left) / 2f, t.baselineY(exitRect.centerY(), p.textPaint), p.textPaint)

        // Main touch surface
        padArea.set(bounds.left, bounds.top + topH + ctx.dp(8f), bounds.right, bounds.bottom - btnH - ctx.dp(8f))
        p.drawSurface(canvas, padArea, theme)
        p.drawDotGrid(canvas, padArea.width(), padArea.height(), p.withAlpha(theme.border, 0))
        // Subtle inner corner dots for tactile framing
        p.fillPaint.color = p.withAlpha(theme.textMuted, 70)
        canvas.drawCircle(padArea.left + pad, padArea.top + pad, ctx.dp(2f), p.fillPaint)
        canvas.drawCircle(padArea.right - pad, padArea.top + pad, ctx.dp(2f), p.fillPaint)
        canvas.drawCircle(padArea.left + pad, padArea.bottom - pad, ctx.dp(2f), p.fillPaint)
        canvas.drawCircle(padArea.right - pad, padArea.bottom - pad, ctx.dp(2f), p.fillPaint)

        t.configure(p.textPaint, theme.monoFamily, false, 10f, p.withAlpha(theme.textMuted, 160), Paint.Align.CENTER)
        canvas.drawText(
            if (axOk) "1-finger move • tap click • 2-finger scroll / right-click" else "Studio → Permissions → Open Accessibility Settings",
            padArea.centerX(), padArea.centerY(), p.textPaint
        )

        // Bottom L/R click buttons
        val gap = ctx.dp(8f)
        val bw = (bounds.width() - gap) / 2f
        val bt = bounds.bottom - btnH
        leftClickRect.set(bounds.left, bt, bounds.left + bw, bounds.bottom)
        rightClickRect.set(bounds.left + bw + gap, bt, bounds.right, bounds.bottom)

        p.fillPaint.color = if (leftHeld) theme.accent else theme.surfaceElevated
        canvas.drawRoundRect(leftClickRect, ctx.dp(10f), ctx.dp(10f), p.fillPaint)
        p.fillPaint.color = theme.surfaceElevated
        canvas.drawRoundRect(rightClickRect, ctx.dp(10f), ctx.dp(10f), p.fillPaint)

        t.configure(p.textPaint, theme.monoFamily, true, 10.5f, if (leftHeld) 0xFF071018.toInt() else theme.textPrimary, Paint.Align.CENTER)
        canvas.drawText("LEFT CLICK", leftClickRect.centerX(), t.baselineY(leftClickRect.centerY(), p.textPaint), p.textPaint)
        t.configure(p.textPaint, theme.monoFamily, true, 10.5f, theme.textPrimary, Paint.Align.CENTER)
        canvas.drawText("RIGHT CLICK", rightClickRect.centerX(), t.baselineY(rightClickRect.centerY(), p.textPaint), p.textPaint)
    }

    override fun onTouch(event: MotionEvent, ctx: WidgetRenderContext, state: WidgetState): Boolean {
        val x = event.x
        val y = event.y
        val action = event.actionMasked
        val count = event.pointerCount

        // Always claim touch inside touchpad so dashboard never swipes pages accidentally!
        when (action) {
            MotionEvent.ACTION_DOWN -> {
                if (exitRect.contains(x, y)) return true
                if (sensMinusRect.contains(x, y)) return true
                if (sensPlusRect.contains(x, y)) return true
                if (leftClickRect.contains(x, y)) {
                    leftHeld = true
                    ctx.callbacks.onHaptic(false)
                    ctx.callbacks.onTouchpadEvent("btn_down", 0f, 0f, 0, 1)
                    ctx.callbacks.onRequestRedraw()
                    return true
                }
                if (rightClickRect.contains(x, y)) {
                    ctx.callbacks.onHaptic(false)
                    ctx.callbacks.onTouchpadEvent("click", 0f, 0f, 1, 1)
                    return true
                }
                lastX = x; lastY = y; downX = x; downY = y
                downTimeMs = SystemClock.uptimeMillis()
                movedDist = 0f
                maxPointers = 1
                accumDx = 0f; accumDy = 0f
                stateLabel = "TRACKING"
                return true
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                maxPointers = maxOf(maxPointers, count)
                if (count == 2) {
                    lastX = (event.getX(0) + event.getX(1)) / 2f
                    lastY = (event.getY(0) + event.getY(1)) / 2f
                    stateLabel = "2-FINGER"
                }
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (leftHeld) return true
                val curX = if (count >= 2) (event.getX(0) + event.getX(1)) / 2f else x
                val curY = if (count >= 2) (event.getY(0) + event.getY(1)) / 2f else y
                val dx = curX - lastX
                val dy = curY - lastY
                lastX = curX; lastY = curY
                movedDist += abs(dx) + abs(dy)
                accumDx += dx
                accumDy += dy
                val now = SystemClock.uptimeMillis()
                if (now - lastMoveSendMs >= 16L && (abs(accumDx) >= 0.4f || abs(accumDy) >= 0.4f)) {
                    if (count >= 2) {
                        ctx.callbacks.onTouchpadEvent("scroll", accumDx * 1.4f, accumDy * 1.4f, 0, 0)
                        stateLabel = "SCROLL"
                    } else {
                        ctx.callbacks.onTouchpadEvent("move", accumDx * sensitivity, accumDy * sensitivity, 0, 0)
                    }
                    accumDx = 0f; accumDy = 0f
                    lastMoveSendMs = now
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                if (leftHeld) {
                    leftHeld = false
                    ctx.callbacks.onTouchpadEvent("btn_up", 0f, 0f, 0, 1)
                    ctx.callbacks.onRequestRedraw()
                    return true
                }
                if (exitRect.contains(x, y)) {
                    ctx.callbacks.onTouchpadEvent("cancel", 0f, 0f, 0, 0)
                    ctx.callbacks.onHaptic(false)
                    ctx.callbacks.onNavigate("system")
                    return true
                }
                if (sensMinusRect.contains(x, y)) {
                    sensitivity = (sensitivity - 0.3f).coerceAtLeast(0.6f)
                    ctx.callbacks.onHaptic(false)
                    ctx.callbacks.onRequestRedraw()
                    return true
                }
                if (sensPlusRect.contains(x, y)) {
                    sensitivity = (sensitivity + 0.3f).coerceAtMost(4.0f)
                    ctx.callbacks.onHaptic(false)
                    ctx.callbacks.onRequestRedraw()
                    return true
                }
                val dt = SystemClock.uptimeMillis() - downTimeMs
                if (movedDist < ctx.dp(10f) && dt < 260L) {
                    if (maxPointers >= 2) {
                        ctx.callbacks.onTouchpadEvent("click", 0f, 0f, 1, 1)
                        stateLabel = "RIGHT CLICK"
                    } else {
                        val now = SystemClock.uptimeMillis()
                        val clicks = if (now - lastTapUpMs < 280L) 2 else 1
                        lastTapUpMs = now
                        ctx.callbacks.onTouchpadEvent("click", 0f, 0f, 0, clicks)
                        stateLabel = if (clicks == 2) "DOUBLE CLICK" else "CLICK"
                    }
                    ctx.callbacks.onHaptic(false)
                } else {
                    stateLabel = "READY"
                }
                ctx.callbacks.onRequestRedraw()
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                leftHeld = false
                accumDx = 0f; accumDy = 0f
                stateLabel = "CANCELLED"
                ctx.callbacks.onTouchpadEvent("cancel", 0f, 0f, 0, 0)
                ctx.callbacks.onRequestRedraw()
                return true
            }
        }
        return true
    }
}
