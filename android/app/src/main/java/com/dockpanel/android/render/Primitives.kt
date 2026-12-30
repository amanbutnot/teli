package com.dockpanel.android.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.dockpanel.android.theme.ThemeTokens
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Reusable zero-allocation Canvas drawing primitives for widgets, gauges, charts, and icons.
 */
class Primitives(private val density: Float) {
    private fun dp(v: Float): Float = v * density

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    val tmpRect = RectF()
    val tmpPath = Path()
    val fillPath = Path()

    fun drawDotGrid(canvas: Canvas, width: Float, height: Float, color: Int) {
        val step = dp(16f)
        fillPaint.color = color
        val r = dp(0.9f)
        var y = step / 2f
        while (y < height) {
            var x = step / 2f
            while (x < width) {
                canvas.drawCircle(x, y, r, fillPaint)
                x += step
            }
            y += step
        }
    }

    fun drawSurface(canvas: Canvas, rect: RectF, theme: ThemeTokens, elevated: Boolean = false) {
        val r = dp(theme.cardCornerRadiusDp)
        fillPaint.color = if (elevated) theme.surfaceElevated else theme.surface
        canvas.drawRoundRect(rect, r, r, fillPaint)
        if (theme.showCardBorders && theme.borderWidthDp > 0f) {
            strokePaint.style = Paint.Style.STROKE
            strokePaint.strokeWidth = dp(theme.borderWidthDp)
            strokePaint.color = theme.border
            canvas.drawRoundRect(rect, r, r, strokePaint)
        }
    }

    fun drawArcGauge(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        fraction: Float,
        activeColor: Int,
        trackColor: Int,
        strokeDp: Float,
        rounded: Boolean,
        startDeg: Float = 140f,
        sweepDeg: Float = 260f
    ) {
        val st = dp(strokeDp)
        tmpRect.set(cx - radius, cy - radius, cx + radius, cy + radius)
        strokePaint.style = Paint.Style.STROKE
        strokePaint.strokeWidth = st
        strokePaint.strokeCap = if (rounded) Paint.Cap.ROUND else Paint.Cap.BUTT
        strokePaint.color = trackColor
        canvas.drawArc(tmpRect, startDeg, sweepDeg, false, strokePaint)

        val clamped = fraction.coerceIn(0f, 1f)
        if (clamped > 0.001f) {
            strokePaint.color = activeColor
            canvas.drawArc(tmpRect, startDeg, sweepDeg * clamped, false, strokePaint)
        }
    }

    fun drawProgressBar(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        fraction: Float,
        activeColor: Int,
        trackColor: Int,
        radiusDp: Float
    ) {
        val r = dp(radiusDp)
        tmpRect.set(left, top, right, bottom)
        fillPaint.color = trackColor
        canvas.drawRoundRect(tmpRect, r, r, fillPaint)
        val clamped = fraction.coerceIn(0f, 1f)
        if (clamped > 0.005f) {
            tmpRect.set(left, top, left + (right - left) * clamped, bottom)
            fillPaint.color = activeColor
            canvas.drawRoundRect(tmpRect, r, r, fillPaint)
        }
    }

    fun drawChart(
        canvas: Canvas,
        rect: RectF,
        values: FloatArray,
        count: Int,
        color: Int,
        graphStyle: String
    ) {
        if (count < 2 || rect.height() < dp(8f)) {
            strokePaint.style = Paint.Style.STROKE
            strokePaint.strokeWidth = dp(1f)
            strokePaint.color = withAlpha(color, 70)
            canvas.drawLine(rect.left, rect.bottom - dp(2f), rect.right, rect.bottom - dp(2f), strokePaint)
            return
        }
        var maxV = 1f
        for (i in 0 until count) {
            if (values[i] > maxV) maxV = values[i]
        }
        maxV *= 1.15f

        tmpPath.reset()
        fillPath.reset()
        val stepX = rect.width() / (count - 1).coerceAtLeast(1)
        var prevX = rect.left
        var prevY = rect.bottom
        for (i in 0 until count) {
            val px = rect.left + i * stepX
            val py = rect.bottom - (values[i] / maxV).coerceIn(0f, 1f) * rect.height()
            if (i == 0) {
                tmpPath.moveTo(px, py)
                fillPath.moveTo(px, rect.bottom)
                fillPath.lineTo(px, py)
            } else if (graphStyle == "sharp_step") {
                tmpPath.lineTo(px, prevY)
                tmpPath.lineTo(px, py)
                fillPath.lineTo(px, prevY)
                fillPath.lineTo(px, py)
            } else {
                val midX = (prevX + px) / 2f
                tmpPath.cubicTo(midX, prevY, midX, py, px, py)
                fillPath.cubicTo(midX, prevY, midX, py, px, py)
            }
            prevX = px
            prevY = py
        }
        fillPath.lineTo(rect.right, rect.bottom)
        fillPath.close()

        fillPaint.color = withAlpha(color, if (graphStyle == "sharp_step") 22 else 44)
        canvas.drawPath(fillPath, fillPaint)

        strokePaint.style = Paint.Style.STROKE
        strokePaint.strokeWidth = dp(if (graphStyle == "sharp_step") 1.5f else 2f)
        strokePaint.strokeCap = if (graphStyle == "sharp_step") Paint.Cap.SQUARE else Paint.Cap.ROUND
        strokePaint.color = color
        canvas.drawPath(tmpPath, strokePaint)
    }

    fun drawDualChart(
        canvas: Canvas,
        rect: RectF,
        seriesA: FloatArray,
        seriesB: FloatArray,
        colorA: Int,
        colorB: Int,
        graphStyle: String
    ) {
        val n = maxOf(seriesA.size, seriesB.size)
        if (n < 2 || rect.height() < dp(8f)) {
            strokePaint.style = Paint.Style.STROKE
            strokePaint.strokeWidth = dp(1f)
            strokePaint.color = withAlpha(colorA, 70)
            canvas.drawLine(rect.left, rect.bottom - dp(2f), rect.right, rect.bottom - dp(2f), strokePaint)
            return
        }
        var maxV = 0.25f
        for (v in seriesA) if (v > maxV) maxV = v
        for (v in seriesB) if (v > maxV) maxV = v
        maxV *= 1.15f

        drawChartWithMax(canvas, rect, seriesA, maxV, colorA, graphStyle, true)
        drawChartWithMax(canvas, rect, seriesB, maxV, colorB, graphStyle, false)
    }

    private fun drawChartWithMax(
        canvas: Canvas,
        rect: RectF,
        values: FloatArray,
        maxV: Float,
        color: Int,
        graphStyle: String,
        withFill: Boolean
    ) {
        if (values.size < 2) return
        tmpPath.reset()
        fillPath.reset()
        val stepX = rect.width() / (values.size - 1).coerceAtLeast(1)
        var started = false
        var prevX = rect.left
        var prevY = rect.bottom
        for (i in values.indices) {
            val raw = values[i]
            if (raw < 0f) {
                started = false
                continue
            }
            val px = rect.left + i * stepX
            val py = rect.bottom - (raw / maxV).coerceIn(0f, 1f) * rect.height()
            if (!started) {
                tmpPath.moveTo(px, py)
                if (withFill) {
                    fillPath.moveTo(px, rect.bottom)
                    fillPath.lineTo(px, py)
                }
                started = true
            } else if (graphStyle == "sharp_step") {
                tmpPath.lineTo(px, prevY)
                tmpPath.lineTo(px, py)
                if (withFill) {
                    fillPath.lineTo(px, prevY)
                    fillPath.lineTo(px, py)
                }
            } else {
                val midX = (prevX + px) / 2f
                tmpPath.cubicTo(midX, prevY, midX, py, px, py)
                if (withFill) fillPath.cubicTo(midX, prevY, midX, py, px, py)
            }
            prevX = px
            prevY = py
        }
        if (withFill && started) {
            fillPath.lineTo(prevX, rect.bottom)
            fillPath.close()
            fillPaint.color = withAlpha(color, if (graphStyle == "sharp_step") 22 else 36)
            canvas.drawPath(fillPath, fillPaint)
        }
        strokePaint.style = Paint.Style.STROKE
        strokePaint.strokeWidth = dp(if (graphStyle == "sharp_step") 1.5f else 1.8f)
        strokePaint.strokeCap = if (graphStyle == "sharp_step") Paint.Cap.SQUARE else Paint.Cap.ROUND
        strokePaint.color = color
        canvas.drawPath(tmpPath, strokePaint)
    }

    fun drawBarChart(
        canvas: Canvas,
        rect: RectF,
        values: FloatArray,
        primaryColor: Int,
        secondaryColor: Int,
        trackColor: Int,
        splitIdx: Int,
        radiusDp: Float
    ) {
        val n = values.size
        if (n == 0) return
        val gap = dp(4f)
        val barW = ((rect.width() - gap * (n - 1)) / n).coerceAtLeast(dp(3f))
        val r = dp(radiusDp)
        for (i in 0 until n) {
            val l = rect.left + i * (barW + gap)
            val right = l + barW
            tmpRect.set(l, rect.top, right, rect.bottom)
            fillPaint.color = trackColor
            canvas.drawRoundRect(tmpRect, r, r, fillPaint)
            val frac = (values[i] / 100f).coerceIn(0f, 1f)
            if (frac > 0.01f) {
                val h = rect.height() * frac
                tmpRect.set(l, rect.bottom - h, right, rect.bottom)
                fillPaint.color = if (i < splitIdx) secondaryColor else primaryColor
                canvas.drawRoundRect(tmpRect, r, r, fillPaint)
            }
        }
    }

    fun drawStackedBar(
        canvas: Canvas,
        rect: RectF,
        fractions: FloatArray,
        colors: IntArray,
        trackColor: Int,
        radiusDp: Float
    ) {
        val r = dp(radiusDp)
        fillPaint.color = trackColor
        canvas.drawRoundRect(rect, r, r, fillPaint)
        canvas.save()
        tmpPath.reset()
        tmpPath.addRoundRect(rect, r, r, Path.Direction.CW)
        canvas.clipPath(tmpPath)
        var x = rect.left
        for (i in fractions.indices) {
            val w = rect.width() * fractions[i].coerceIn(0f, 1f)
            if (w > 0.5f) {
                fillPaint.color = colors[i]
                canvas.drawRect(x, rect.top, x + w, rect.bottom, fillPaint)
                x += w
            }
        }
        canvas.restore()
    }

    fun drawRotaryKnob(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        fraction: Float,
        theme: ThemeTokens,
        active: Boolean
    ) {
        val rounded = theme.buttonStyle == "pill"
        drawArcGauge(
            canvas, cx, cy, radius,
            fraction,
            if (active) theme.success else theme.accent,
            withAlpha(theme.textMuted, 60),
            strokeDp = if (rounded) 5.5f else 3f,
            rounded = rounded
        )
        val innerR = radius * 0.72f
        fillPaint.color = theme.surfaceElevated
        canvas.drawCircle(cx, cy, innerR, fillPaint)
        if (theme.showCardBorders) {
            strokePaint.style = Paint.Style.STROKE
            strokePaint.strokeWidth = dp(1f)
            strokePaint.color = theme.border
            canvas.drawCircle(cx, cy, innerR, strokePaint)
        }
        val angleRad = Math.toRadians((140f + 260f * fraction.coerceIn(0f, 1f)).toDouble())
        val ix = cx + cos(angleRad).toFloat() * (innerR * 0.62f)
        val iy = cy + sin(angleRad).toFloat() * (innerR * 0.62f)
        strokePaint.style = Paint.Style.STROKE
        strokePaint.strokeWidth = dp(2.4f)
        strokePaint.strokeCap = Paint.Cap.ROUND
        strokePaint.color = theme.textPrimary
        canvas.drawLine(cx, cy, ix, iy, strokePaint)
    }

    fun drawToggleSwitch(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        on: Boolean,
        theme: ThemeTokens
    ) {
        val w = dp(46f)
        val h = dp(26f)
        val r = if (theme.buttonStyle == "pill") h / 2f else dp(4f)
        tmpRect.set(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f)
        fillPaint.color = if (on) theme.accent else theme.surfaceElevated
        canvas.drawRoundRect(tmpRect, r, r, fillPaint)
        if (theme.showCardBorders) {
            strokePaint.style = Paint.Style.STROKE
            strokePaint.strokeWidth = dp(1f)
            strokePaint.color = if (on) theme.accent else theme.border
            canvas.drawRoundRect(tmpRect, r, r, strokePaint)
        }
        val pad = dp(3.5f)
        val thumbR = h / 2f - pad
        val tx = if (on) tmpRect.right - pad - thumbR else tmpRect.left + pad + thumbR
        fillPaint.color = if (on) 0xFFFFFFFF.toInt() else theme.textSecondary
        canvas.drawCircle(tx, cy, thumbR, fillPaint)
    }

    fun drawIcon(canvas: Canvas, name: String, cx: Float, cy: Float, sizeDp: Float, color: Int) {
        val r = dp(sizeDp) / 2f
        strokePaint.style = Paint.Style.STROKE
        strokePaint.strokeWidth = dp(1.7f)
        strokePaint.strokeCap = Paint.Cap.ROUND
        strokePaint.strokeJoin = Paint.Join.ROUND
        strokePaint.color = color
        fillPaint.color = color

        when (name) {
            "grid" -> {
                val g = r * 0.2f
                val s = r - g
                tmpRect.set(cx - r, cy - r, cx - g, cy - g); canvas.drawRoundRect(tmpRect, dp(1.5f), dp(1.5f), strokePaint)
                tmpRect.set(cx + g, cy - r, cx + r, cy - g); canvas.drawRoundRect(tmpRect, dp(1.5f), dp(1.5f), strokePaint)
                tmpRect.set(cx - r, cy + g, cx - g, cy + r); canvas.drawRoundRect(tmpRect, dp(1.5f), dp(1.5f), strokePaint)
                tmpRect.set(cx + g, cy + g, cx + r, cy + r); canvas.drawRoundRect(tmpRect, dp(1.5f), dp(1.5f), strokePaint)
                val _unused = s
            }
            "sliders" -> {
                for (i in -1..1) {
                    val y = cy + i * r * 0.65f
                    canvas.drawLine(cx - r, y, cx + r, y, strokePaint)
                    val kx = cx + (when (i) { -1 -> -0.35f; 0 -> 0.4f; else -> -0.1f }) * r
                    canvas.drawCircle(kx, y, dp(2.2f), fillPaint)
                }
            }
            "music" -> {
                canvas.drawCircle(cx - r * 0.4f, cy + r * 0.55f, r * 0.3f, strokePaint)
                canvas.drawCircle(cx + r * 0.55f, cy + r * 0.35f, r * 0.3f, strokePaint)
                tmpPath.reset()
                tmpPath.moveTo(cx - r * 0.1f, cy + r * 0.55f)
                tmpPath.lineTo(cx - r * 0.1f, cy - r * 0.65f)
                tmpPath.lineTo(cx + r * 0.85f, cy - r * 0.85f)
                tmpPath.lineTo(cx + r * 0.85f, cy + r * 0.35f)
                canvas.drawPath(tmpPath, strokePaint)
            }
            "clock" -> {
                canvas.drawCircle(cx, cy, r * 0.92f, strokePaint)
                canvas.drawLine(cx, cy, cx, cy - r * 0.5f, strokePaint)
                canvas.drawLine(cx, cy, cx + r * 0.42f, cy + r * 0.18f, strokePaint)
            }
            "touch" -> {
                tmpRect.set(cx - r, cy - r * 0.72f, cx + r, cy + r * 0.72f)
                canvas.drawRoundRect(tmpRect, dp(3f), dp(3f), strokePaint)
                canvas.drawCircle(cx, cy - r * 0.08f, dp(2f), fillPaint)
            }
            "bolt" -> {
                tmpPath.reset()
                tmpPath.moveTo(cx + r * 0.15f, cy - r)
                tmpPath.lineTo(cx - r * 0.55f, cy + r * 0.08f)
                tmpPath.lineTo(cx + r * 0.05f, cy + r * 0.08f)
                tmpPath.lineTo(cx - r * 0.15f, cy + r)
                tmpPath.lineTo(cx + r * 0.55f, cy - r * 0.08f)
                tmpPath.lineTo(cx - r * 0.05f, cy - r * 0.08f)
                tmpPath.close()
                canvas.drawPath(tmpPath, strokePaint)
            }
            "palette" -> {
                canvas.drawCircle(cx, cy, r * 0.9f, strokePaint)
                canvas.drawCircle(cx - r * 0.3f, cy - r * 0.2f, dp(1.4f), fillPaint)
                canvas.drawCircle(cx + r * 0.25f, cy - r * 0.25f, dp(1.4f), fillPaint)
                canvas.drawCircle(cx + r * 0.3f, cy + r * 0.25f, dp(1.4f), fillPaint)
            }
            "pulse" -> {
                tmpPath.reset()
                tmpPath.moveTo(cx - r, cy)
                tmpPath.lineTo(cx - r * 0.45f, cy)
                tmpPath.lineTo(cx - r * 0.2f, cy - r * 0.65f)
                tmpPath.lineTo(cx + r * 0.2f, cy + r * 0.65f)
                tmpPath.lineTo(cx + r * 0.45f, cy)
                tmpPath.lineTo(cx + r, cy)
                canvas.drawPath(tmpPath, strokePaint)
            }
            "lock" -> {
                tmpRect.set(cx - r * 0.65f, cy - r * 0.1f, cx + r * 0.65f, cy + r * 0.85f)
                canvas.drawRoundRect(tmpRect, dp(2f), dp(2f), strokePaint)
                tmpRect.set(cx - r * 0.4f, cy - r * 0.8f, cx + r * 0.4f, cy + r * 0.1f)
                canvas.drawArc(tmpRect, 180f, 180f, false, strokePaint)
            }
            "camera" -> {
                tmpRect.set(cx - r * 0.9f, cy - r * 0.55f, cx + r * 0.9f, cy + r * 0.7f)
                canvas.drawRoundRect(tmpRect, dp(2f), dp(2f), strokePaint)
                canvas.drawCircle(cx, cy + r * 0.08f, min(r * 0.35f, dp(5f)), strokePaint)
            }
            "play" -> {
                tmpPath.reset()
                tmpPath.moveTo(cx - r * 0.4f, cy - r * 0.65f)
                tmpPath.lineTo(cx + r * 0.65f, cy)
                tmpPath.lineTo(cx - r * 0.4f, cy + r * 0.65f)
                tmpPath.close()
                canvas.drawPath(tmpPath, fillPaint)
            }
            "prev" -> {
                canvas.drawLine(cx - r * 0.6f, cy - r * 0.6f, cx - r * 0.6f, cy + r * 0.6f, strokePaint)
                tmpPath.reset()
                tmpPath.moveTo(cx + r * 0.55f, cy - r * 0.6f)
                tmpPath.lineTo(cx - r * 0.35f, cy)
                tmpPath.lineTo(cx + r * 0.55f, cy + r * 0.6f)
                tmpPath.close()
                canvas.drawPath(tmpPath, fillPaint)
            }
            "next" -> {
                canvas.drawLine(cx + r * 0.6f, cy - r * 0.6f, cx + r * 0.6f, cy + r * 0.6f, strokePaint)
                tmpPath.reset()
                tmpPath.moveTo(cx - r * 0.55f, cy - r * 0.6f)
                tmpPath.lineTo(cx + r * 0.35f, cy)
                tmpPath.lineTo(cx - r * 0.55f, cy + r * 0.6f)
                tmpPath.close()
                canvas.drawPath(tmpPath, fillPaint)
            }
            else -> {
                canvas.drawCircle(cx, cy, r * 0.7f, strokePaint)
            }
        }
    }

    fun withAlpha(color: Int, alpha: Int): Int {
        return (color and 0x00FFFFFF) or ((alpha.coerceIn(0, 255)) shl 24)
    }
}
