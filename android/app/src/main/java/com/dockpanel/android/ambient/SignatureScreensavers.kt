package com.dockpanel.android.ambient

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.dockpanel.android.render.DotMatrixFont
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * 12 Canvas-backed Theme-Signature Screensavers (2 per Canvas theme + 0 GL conflict).
 * Paired with 2 GLES 2.0 Liquid Glass signature savers (glass_orbits, liquid_time) in GLScreensaverView
 * and the 16 universal screensavers -> 30 total selectable ambient experiences.
 */

// 17. Material 3 Expressive — Expressive Playground (interactive organic morphing shapes)
class ExpressivePlaygroundSaver : CanvasSaver {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private var tx = -999f; private var ty = -999f; private var touchOn = false
    private val baseColors = intArrayOf(0xFFD0BCFF.toInt(), 0xFF8CD3FF.toInt(), 0xFF8EE5B6.toInt(), 0xFFFFCF86.toInt(), 0xFFFFB4AB.toInt())

    override fun onTouch(x: Float, y: Float, active: Boolean) { tx = x; ty = y; touchOn = active }

    override fun draw(canvas: Canvas, width: Float, height: Float, density: Float, elapsed: Float, params: ScreensaverParams) {
        canvas.drawColor(0xFF131118.toInt())
        val baseR = min(width, height) * 0.21f
        for (i in 0..4) {
            val phase = elapsed * (0.28f + i * 0.05f) + i * 1.25f
            var cx = width * (0.22f + i * 0.14f) + sin(phase * 1.1f) * width * 0.07f
            var cy = height * (0.48f + cos(phase * 0.9f) * 0.22f)
            if (touchOn) {
                val dx = cx - tx; val dy = cy - ty; val d = hypot(dx, dy).coerceAtLeast(1f)
                if (d < width * 0.35f) {
                    val push = (1f - d / (width * 0.35f)) * 42f * density
                    cx += (dx / d) * push; cy += (dy / d) * push
                }
            }
            val r = baseR * (0.72f + 0.16f * sin(phase * 1.5f))
            val lobes = 4 + (i % 3)
            path.reset()
            for (k in 0..36) {
                val a = (k / 36f) * (PI.toFloat() * 2f)
                val wobble = 1f + 0.13f * sin(a * lobes + elapsed * 0.9f + i)
                val px = cx + cos(a) * r * wobble
                val py = cy + sin(a) * r * wobble
                if (k == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            paint.color = (baseColors[i] and 0x00FFFFFF) or 0xCC000000.toInt()
            paint.style = Paint.Style.FILL
            canvas.drawPath(path, paint)
        }
    }
}

// 18. Material 3 Expressive — Elastic Clock
class ElasticClockSaver : CanvasSaver {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { isFakeBoldText = true; textAlign = Paint.Align.CENTER }
    private val hhFmt = SimpleDateFormat("HH", Locale.US)
    private val mmFmt = SimpleDateFormat("mm", Locale.US)
    private val dayFmt = SimpleDateFormat("EEEE · MMM d", Locale.US)
    private val now = Date()

    override fun draw(canvas: Canvas, width: Float, height: Float, density: Float, elapsed: Float, params: ScreensaverParams) {
        now.time = System.currentTimeMillis()
        canvas.drawColor(0xFF14121A.toInt())
        val pulse = 1f + 0.025f * sin(elapsed * 1.8f)
        val rx = width * 0.23f * pulse
        val ry = height * 0.34f / pulse
        val rL = RectF(width * 0.28f - rx * 0.85f, height * 0.48f - ry, width * 0.28f + rx * 0.85f, height * 0.48f + ry)
        val rR = RectF(width * 0.72f - rx * 0.85f, height * 0.48f - ry, width * 0.72f + rx * 0.85f, height * 0.48f + ry)

        paint.style = Paint.Style.FILL
        paint.color = 0xFF332D46.toInt()
        canvas.drawRoundRect(rL, 58f * density, 58f * density, paint)
        paint.color = 0xFF203240.toInt()
        canvas.drawRoundRect(rR, 42f * density, 76f * density, paint)

        textPaint.textSize = min(width * 0.22f, height * 0.44f)
        val baseOff = (textPaint.descent() + textPaint.ascent()) * 0.5f
        textPaint.color = 0xFFD0BCFF.toInt()
        canvas.drawText(hhFmt.format(now), rL.centerX(), rL.centerY() - baseOff, textPaint)
        textPaint.color = 0xFF8CD3FF.toInt()
        canvas.drawText(mmFmt.format(now), rR.centerX(), rR.centerY() - baseOff, textPaint)

        textPaint.textSize = 13f * density; textPaint.color = 0xFFCCC2DC.toInt(); textPaint.isFakeBoldText = false
        canvas.drawText(dayFmt.format(now).uppercase(Locale.US), width * 0.5f, height * 0.90f, textPaint)
        textPaint.isFakeBoldText = true
    }
}

// 21. Nothing OS — Glyph Symphony (original DockPanel geometric light segments)
class GlyphSymphonySaver : CanvasSaver {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fmt = SimpleDateFormat("HH:mm", Locale.US)
    private val now = Date()

    override fun draw(canvas: Canvas, width: Float, height: Float, density: Float, elapsed: Float, params: ScreensaverParams) {
        canvas.drawColor(0xFF000000.toInt())
        val cx = width * 0.5f; val cy = height * 0.5f
        val r = min(width, height) * 0.34f
        val segs = 12
        for (i in 0 until segs) {
            val wave = ((sin(elapsed * 1.4f - i * 0.52f) + 1f) * 0.5f)
            val a = (i.toFloat() / segs) * 360f - 90f
            val isRed = i == 0 || i == 6
            val alpha = (38 + (wave * 217)).toInt().coerceIn(0, 255)
            paint.strokeWidth = (if (isRed) 5.5f else 4f) * density
            paint.color = if (isRed) Color.argb(alpha, 215, 25, 32) else Color.argb(alpha, 255, 255, 255)
            val rect = RectF(cx - r, cy - r, cx + r, cy + r)
            canvas.drawArc(rect, a + 4f, (360f / segs) - 8f, false, paint)
        }
        // Subtle outer diagonal light bars (original DockPanel geometry)
        val diagAlpha = (45 + ((sin(elapsed * 0.9f) + 1f) * 95)).toInt()
        paint.strokeWidth = 3f * density; paint.color = Color.argb(diagAlpha, 235, 235, 240)
        canvas.drawLine(cx - r * 1.6f, cy - r * 0.7f, cx - r * 1.25f, cy - r * 0.25f, paint)
        canvas.drawLine(cx + r * 1.6f, cy + r * 0.7f, cx + r * 1.25f, cy + r * 0.25f, paint)

        now.time = System.currentTimeMillis()
        val timeTxt = fmt.format(now)
        val dh = 28f * density
        DotMatrixFont.drawText(canvas, timeTxt, cx - DotMatrixFont.measureWidth(timeTxt, dh / 7f) * 0.5f, cy - dh * 0.5f, dh, 0xFFFFFFFF.toInt(), 0x22FFFFFF, fill)
    }
}

// 22. Nothing OS — Dot Field (interactive procedural dot-matrix wave field)
class DotFieldSaver : CanvasSaver {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var tx = -999f; private var ty = -999f; private var tAge = 99f

    override fun onTouch(x: Float, y: Float, active: Boolean) {
        if (active) { tx = x; ty = y; tAge = 0f }
    }
    override fun update(dt: Float, elapsed: Float) { tAge += dt }

    override fun draw(canvas: Canvas, width: Float, height: Float, density: Float, elapsed: Float, params: ScreensaverParams) {
        canvas.drawColor(0xFF050505.toInt())
        val step = 18f * density
        var y = step * 0.6f
        while (y < height) {
            var x = step * 0.6f
            while (x < width) {
                var w = (sin(x * 0.012f + elapsed * 1.3f) * cos(y * 0.014f - elapsed * 0.8f) + 1f) * 0.5f
                var red = false
                if (tAge < 2.2f) {
                    val d = hypot(x - tx, y - ty)
                    val rip = sin((d - tAge * 240f * density) * 0.045f)
                    if (rip > 0.7f && d < 280f * density) { w = 1f; red = true }
                }
                val r = (1.1f + w * 4.2f) * density
                paint.color = if (red || w > 0.90f) 0xFFD71920.toInt() else Color.argb((30 + w * 220).toInt().coerceIn(0, 255), 240, 240, 242)
                canvas.drawCircle(x, y, r, paint)
                x += step
            }
            y += step
        }
    }
}

// 23. Neo Brutalism — Brutal Motion (choreographed kinetic poster)
class BrutalMotionSaver : CanvasSaver {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    override fun draw(canvas: Canvas, width: Float, height: Float, density: Float, elapsed: Float, params: ScreensaverParams) {
        canvas.drawColor(0xFFFFF4D2.toInt())
        stroke.color = 0xFF000000.toInt(); stroke.strokeWidth = 4f * density
        val off = 9f * density
        val step = (elapsed * 0.55f).toInt()
        val snap = (elapsed * 0.55f) - step
        val ease = (1f - (1f - snap.coerceIn(0f, 1f)) * (1f - snap.coerceIn(0f, 1f)))
        val palette = intArrayOf(0xFFFF5E5B.toInt(), 0xFF00CECB.toInt(), 0xFFFFED66.toInt(), 0xFFB8A9FF.toInt())

        for (i in 0..3) {
            val s = min(width, height) * (0.28f - i * 0.03f)
            val ang = (step + i) * 1.15f + ease * 0.4f
            val cx = width * (0.22f + i * 0.19f) + sin(ang) * width * 0.04f
            val cy = height * 0.50f + cos(ang * 0.8f) * height * 0.16f
            val r = RectF(cx - s * 0.5f, cy - s * 0.5f, cx + s * 0.5f, cy + s * 0.5f)
            paint.color = 0xFF000000.toInt()
            if (i % 2 == 0) canvas.drawRect(r.left + off, r.top + off, r.right + off, r.bottom + off, paint)
            else canvas.drawCircle(cx + off, cy + off, s * 0.48f, paint)

            paint.color = palette[(i + step) % palette.size]
            if (i % 2 == 0) {
                canvas.drawRect(r, paint); canvas.drawRect(r, stroke)
            } else {
                canvas.drawCircle(cx, cy, s * 0.48f, paint); canvas.drawCircle(cx, cy, s * 0.48f, stroke)
            }
        }
    }
}

// 24. Neo Brutalism — Poster Clock
class PosterClockSaver : CanvasSaver {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = 0xFF000000.toInt() }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { isFakeBoldText = true; textAlign = Paint.Align.CENTER; color = 0xFF000000.toInt() }
    private val hhFmt = SimpleDateFormat("HH", Locale.US)
    private val mmFmt = SimpleDateFormat("mm", Locale.US)
    private val dateFmt = SimpleDateFormat("EEE · dd MMM", Locale.US)
    private val now = Date()

    override fun draw(canvas: Canvas, width: Float, height: Float, density: Float, elapsed: Float, params: ScreensaverParams) {
        now.time = System.currentTimeMillis()
        canvas.drawColor(0xFF00CECB.toInt())
        stroke.strokeWidth = 4.5f * density
        val off = 10f * density
        val rH = RectF(width * 0.06f, height * 0.12f, width * 0.48f, height * 0.78f)
        val rM = RectF(width * 0.52f, height * 0.22f, width * 0.94f, height * 0.88f)
        paint.color = 0xFF000000.toInt()
        canvas.drawRect(rH.left + off, rH.top + off, rH.right + off, rH.bottom + off, paint)
        canvas.drawRect(rM.left + off, rM.top + off, rM.right + off, rM.bottom + off, paint)
        paint.color = 0xFFFFED66.toInt(); canvas.drawRect(rH, paint); canvas.drawRect(rH, stroke)
        paint.color = 0xFFFF5E5B.toInt(); canvas.drawRect(rM, paint); canvas.drawRect(rM, stroke)

        text.textSize = min(rH.width() * 0.58f, rH.height() * 0.68f)
        val base = (text.descent() + text.ascent()) * 0.5f
        canvas.drawText(hhFmt.format(now), rH.centerX(), rH.centerY() - base, text)
        canvas.drawText(mmFmt.format(now), rM.centerX(), rM.centerY() - base, text)

        val badge = RectF(width * 0.06f, height * 0.83f, width * 0.34f, height * 0.93f)
        paint.color = 0xFFFFFFFF.toInt(); canvas.drawRect(badge, paint); canvas.drawRect(badge, stroke)
        text.textSize = 11f * density
        canvas.drawText(dateFmt.format(now).uppercase(Locale.US), badge.centerX(), badge.centerY() - (text.descent() + text.ascent()) * 0.5f, text)
    }
}

// 25. Retro Terminal — Ghost Terminal (explicitly labeled ambient readout, zero fake commands!)
class GhostTerminalSaver : CanvasSaver {
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = android.graphics.Typeface.MONOSPACE }
    private val scan = Paint().apply { color = 0x22000000 }
    private val fmt = SimpleDateFormat("HH:mm:ss  yyyy-MM-dd", Locale.US)
    private val now = Date()

    override fun draw(canvas: Canvas, width: Float, height: Float, density: Float, elapsed: Float, params: ScreensaverParams) {
        val isAmber = params.variant == "amber"
        val isWhite = params.variant == "white"
        val fg = when { isAmber -> 0xFFFFB000.toInt(); isWhite -> 0xFFE5E5E5.toInt(); else -> 0xFF33FF66.toInt() }
        val bg = when { isAmber -> 0xFF0C0802.toInt(); isWhite -> 0xFF0A0A0A.toInt(); else -> 0xFF020C04.toInt() }
        canvas.drawColor(bg)
        now.time = System.currentTimeMillis()
        val lines = listOf(
            "DOCKPANEL AMBIENT TERMINAL  [SIMULATION / READOUT]",
            "----------------------------------------------------",
            "TIME      : ${fmt.format(now)}",
            "DISPLAY   : VIVO 1609  1280x720  API 23  MALI-T860",
            "HOST      : MAC MINI M4  (LOCAL USB LINK)",
            "MODE      : AMBIENT IDLE — NO COMMANDS EXECUTED",
            "----------------------------------------------------",
            "  ____   ___   ____ _  ______   _    _   _ _____ _",
            " |  _ \\ / _ \\ / ___| |/ /  _ \\ / \\  | \\ | | ____| |",
            " | | | | | | | |   | ' /| |_) / _ \\ |  \\| |  _| | |",
            " | |_| | |_| | |___| . \\|  __/ ___ \\| |\\  | |___| |___",
            " |____/ \\___/ \\____|_|\\_\\_| /_/   \\_\\_| \\_|_____|_____|",
            "",
            "IDLE > ${if ((elapsed * 2).toInt() % 2 == 0) "█" else " "}"
        )
        text.textSize = 11.5f * density
        var y = 32f * density
        for (i in lines.indices) {
            text.color = if (i == 0 || i >= 13) fg else (fg and 0x00FFFFFF) or 0xCC000000.toInt()
            canvas.drawText(lines[i], 24f * density, y, text)
            y += 20f * density
        }
        var sy = 0f
        while (sy < height) { canvas.drawLine(0f, sy, width, sy, scan); sy += 4f * density }
    }
}

// 26. Retro Terminal — Phosphor Scope
class PhosphorScopeSaver : CanvasSaver {
    private val grid = Paint().apply { strokeWidth = 1f; color = 0x2233FF66 }
    private val wave = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = android.graphics.Typeface.MONOSPACE }
    private val path = Path()

    override fun draw(canvas: Canvas, width: Float, height: Float, density: Float, elapsed: Float, params: ScreensaverParams) {
        val isAmber = params.variant == "amber"
        val fg = if (isAmber) 0xFFFFB000.toInt() else 0xFF33FF66.toInt()
        canvas.drawColor(if (isAmber) 0xFF0A0601.toInt() else 0xFF020903.toInt())
        grid.color = (fg and 0x00FFFFFF) or 0x24000000
        val step = 40f * density
        var x = step; while (x < width) { canvas.drawLine(x, 0f, x, height, grid); x += step }
        var y = step; while (y < height) { canvas.drawLine(0f, y, width, y, grid); y += step }

        // Main Lissajous phosphor trace
        val cx = width * 0.5f; val cy = height * 0.52f; val rx = width * 0.34f; val ry = height * 0.34f
        path.reset()
        for (i in 0..220) {
            val t = (i / 220f) * PI.toFloat() * 2f
            val px = cx + sin(t * 3f + elapsed * 0.8f) * rx
            val py = cy + sin(t * 2f + elapsed * 0.5f) * ry
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        wave.strokeWidth = 5f * density; wave.color = (fg and 0x00FFFFFF) or 0x33000000
        canvas.drawPath(path, wave)
        wave.strokeWidth = 1.8f * density; wave.color = fg
        canvas.drawPath(path, wave)

        text.textSize = 10f * density; text.color = (fg and 0x00FFFFFF) or 0xBB000000.toInt()
        canvas.drawText("PHOSPHOR SCOPE  •  SIGNAL: PROCEDURAL", 18f * density, 22f * density, text)
    }
}

// 27. Minimal Monochrome — Still Time (pure Swiss gallery clock)
class StillTimeSaver : CanvasSaver {
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val timeFmt = SimpleDateFormat("HH:mm", Locale.US)
    private val dateFmt = SimpleDateFormat("EEEE  ·  MMMM d", Locale.US)
    private val now = Date()

    override fun draw(canvas: Canvas, width: Float, height: Float, density: Float, elapsed: Float, params: ScreensaverParams) {
        now.time = System.currentTimeMillis()
        val isWhite = params.variant == "white"
        val bg = if (isWhite) 0xFFFAFAFA.toInt() else if (params.variant == "charcoal") 0xFF141414.toInt() else 0xFF000000.toInt()
        val fg = if (isWhite) 0xFF111111.toInt() else 0xFFF5F5F5.toInt()
        val sub = if (isWhite) 0xFF777777.toInt() else 0xFF666666.toInt()
        canvas.drawColor(bg)
        text.color = fg; text.textSize = min(width * 0.25f, height * 0.56f); text.isFakeBoldText = false
        val base = (text.descent() + text.ascent()) * 0.5f
        canvas.drawText(timeFmt.format(now), width * 0.5f, height * 0.48f - base, text)
        text.color = sub; text.textSize = 11f * density
        canvas.drawText(dateFmt.format(now).uppercase(Locale.US), width * 0.5f, height * 0.80f, text)
    }
}

// 28. Minimal Monochrome — One Line (single continuous mathematical curve)
class OneLineSaver : CanvasSaver {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val path = Path()

    override fun draw(canvas: Canvas, width: Float, height: Float, density: Float, elapsed: Float, params: ScreensaverParams) {
        val isWhite = params.variant == "white"
        canvas.drawColor(if (isWhite) 0xFFFAFAFA.toInt() else 0xFF080808.toInt())
        paint.color = if (isWhite) 0xFF111111.toInt() else 0xFFECECEC.toInt()
        paint.strokeWidth = 1.6f * density
        val cx = width * 0.5f; val cy = height * 0.5f
        val rx = width * 0.36f; val ry = height * 0.36f
        path.reset()
        for (i in 0..360) {
            val t = (i / 360f) * PI.toFloat() * 4f
            val px = cx + sin(t * 1.5f + elapsed * 0.22f) * rx * (0.72f + 0.28f * cos(t * 0.5f))
            val py = cy + sin(t * 2.0f - elapsed * 0.16f) * ry
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        canvas.drawPath(path, paint)
    }
}

// 29. Maximalism — Graphic Chaos (curated choreographed editorial collage)
class GraphicChaosSaver : CanvasSaver {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { isFakeBoldText = true; textAlign = Paint.Align.CENTER }

    override fun draw(canvas: Canvas, width: Float, height: Float, density: Float, elapsed: Float, params: ScreensaverParams) {
        val scene = (elapsed * 0.22f).toInt() % 3
        val bg = intArrayOf(0xFF0E1428.toInt(), 0xFFFF006E.toInt(), 0xFF3A86FF.toInt())[scene]
        canvas.drawColor(bg)
        val pals = arrayOf(0xFFFFBE0B.toInt(), 0xFFFF006E.toInt(), 0xFF00F5D4.toInt(), 0xFF8338EC.toInt(), 0xFFFFFFFF.toInt())
        // Bold diagonal slash
        paint.color = pals[(scene + 1) % pals.size]
        val path = Path().apply {
            moveTo(0f, height * 0.72f); lineTo(width, height * 0.14f)
            lineTo(width, height * 0.38f); lineTo(0f, height * 0.96f); close()
        }
        canvas.drawPath(path, paint)
        // Floating editorial geometric discs
        for (i in 0..4) {
            paint.color = pals[(i + scene) % pals.size]
            val cx = width * (0.14f + i * 0.18f) + sin(elapsed * 0.9f + i) * 18f * density
            val cy = height * (0.28f + (i % 2) * 0.42f) + cos(elapsed * 0.7f + i) * 14f * density
            canvas.drawCircle(cx, cy, (22f + (i % 3) * 12f) * density, paint)
        }
        text.textSize = min(width * 0.13f, height * 0.28f)
        text.color = 0xFFFFFFFF.toInt()
        canvas.drawText(if (scene == 0) "MAX!" else if (scene == 1) "BOLD" else "PLAY", width * 0.5f, height * 0.56f, text)
    }
}

// 30. Maximalism — Chromatic Kaleidoscope
class ChromaticKaleidoscopeSaver : CanvasSaver {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pals = intArrayOf(0xFFFF006E.toInt(), 0xFF3A86FF.toInt(), 0xFFFFBE0B.toInt(), 0xFF00F5D4.toInt(), 0xFF8338EC.toInt())

    override fun draw(canvas: Canvas, width: Float, height: Float, density: Float, elapsed: Float, params: ScreensaverParams) {
        canvas.drawColor(0xFF0B0A16.toInt())
        val cx = width * 0.5f; val cy = height * 0.5f
        val maxR = min(width, height) * 0.44f
        val folds = 8
        for (ring in 0..3) {
            val r = maxR * (0.28f + ring * 0.22f)
            val rot = elapsed * (0.25f + ring * 0.11f) * (if (ring % 2 == 0) 1f else -1f)
            for (k in 0 until folds) {
                val a = rot + (k.toFloat() / folds) * (PI.toFloat() * 2f)
                val px = cx + cos(a) * r
                val py = cy + sin(a) * r
                paint.color = (pals[(k + ring) % pals.size] and 0x00FFFFFF) or 0xCC000000.toInt()
                canvas.save()
                canvas.translate(px, py)
                canvas.rotate((a * 180f / PI).toFloat() + elapsed * 20f)
                val s = (16f + ring * 7f) * density
                canvas.drawRoundRect(RectF(-s, -s * 0.42f, s, s * 0.42f), s * 0.3f, s * 0.3f, paint)
                canvas.restore()
            }
        }
    }
}

// Transparent clock layer floating above GLScreensaverView's optical rounded lens (liquid_time)
class LiquidTimeOverlaySaver : CanvasSaver {
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; color = 0xEEFFFFFF.toInt() }
    private val fmt = SimpleDateFormat("HH:mm", Locale.US)
    private val dateFmt = SimpleDateFormat("EEE  ·  MMM d", Locale.US)
    private val now = Date()

    override fun draw(canvas: Canvas, width: Float, height: Float, density: Float, elapsed: Float, params: ScreensaverParams) {
        canvas.drawColor(0x00000000, android.graphics.PorterDuff.Mode.CLEAR)
        now.time = System.currentTimeMillis()
        text.textSize = min(width * 0.16f, height * 0.34f)
        text.isFakeBoldText = false
        text.color = 0xF0FFFFFF.toInt()
        text.setShadowLayer(12f * density, 0f, 3f * density, 0x55000000)
        val base = (text.descent() + text.ascent()) * 0.5f
        canvas.drawText(fmt.format(now), width * 0.5f, height * 0.49f - base, text)
        text.clearShadowLayer()
        text.textSize = 11f * density
        text.color = 0xBBFFFFFF.toInt()
        canvas.drawText(dateFmt.format(now).uppercase(Locale.US), width * 0.5f, height * 0.72f, text)
    }
}
