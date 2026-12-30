package com.dockpanel.android.ambient

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import com.dockpanel.android.render.DotMatrixFont
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

// 7. PIXEL WORLD — Original crisp pixel-art rainy night city / mountain sunset / cozy cabin diorama
class PixelWorldSaver : CanvasSaver {
    private val paint = Paint() // Intentionally NO anti-aliasing for crisp pixel art!

    override fun draw(canvas: Canvas, w: Float, h: Float, density: Float, elapsed: Float, params: ScreensaverParams) {
        val ps = (w / 160f).coerceAtLeast(2f) // Crisp 160x90 logical pixel diorama
        val gw = (w / ps).toInt()
        val gh = (h / ps).toInt()
        fun px(x: Int, y: Int, bw: Int, bh: Int, c: Int) {
            paint.color = c
            canvas.drawRect(x * ps, y * ps, (x + bw) * ps, (y + bh) * ps, paint)
        }

        if (params.variant == "mountain_sunset") {
            // Layered warm sunset sky bands
            val bands = intArrayOf(0xFF1A102B.toInt(), 0xFF3E1F47.toInt(), 0xFF8C2D53.toInt(), 0xFFD95B43.toInt(), 0xFFF49E4C.toInt(), 0xFFFFD87A.toInt())
            for (i in bands.indices) px(0, i * 11, gw, 12, bands[i])
            // Sun disc
            px(gw / 2 - 12, 34, 24, 24, 0xFFFFF2B2.toInt())
            // Pixel mountains
            for (x in 0 until gw) {
                val m1 = 56 - ((sin(x * 0.08f) * 9f + cos(x * 0.21f) * 5f).toInt())
                val m2 = 66 - ((cos(x * 0.11f + 1.2f) * 8f).toInt())
                px(x, m1, 1, gh - m1, 0xFF281A33.toInt())
                px(x, m2, 1, gh - m2, 0xFF130D1C.toInt())
            }
            // Drifting clouds
            val cx = ((elapsed * 4f).toInt()) % (gw + 40) - 20
            px(cx, 18, 22, 4, 0xFFFFD099.toInt()); px(cx + 4, 15, 14, 3, 0xFFFFE5B8.toInt())
            return
        }

        // Rainy Night City Apartment Diorama (default)
        px(0, 0, gw, gh, 0xFF0A0F1E.toInt())
        px(0, gh - 16, gw, 16, 0xFF101522.toInt()) // street
        // Stars
        for (i in 0..18) {
            val sx = (i * 37) % gw; val sy = (i * 19) % 28
            px(sx, sy, 1, 1, if ((elapsed.toInt() + i) % 5 == 0) 0xFFFFFFFF.toInt() else 0x889AB2D8.toInt())
        }
        // Moon
        px(gw - 28, 12, 10, 10, 0xFFEDE8D5.toInt())

        // Layered skyline buildings with lit glowing windows
        val blds = intArrayOf(6, 30, 20, 26, 26, 44, 20, 18, 48, 24, 22, 40, 74, 36, 18, 20, 96, 26, 20, 34, 124, 20, 24, 30, 144, 24, 20, 38)
        for (i in blds.indices step 4) {
            val bx = blds[i]; val by = blds[i + 1]; val bw = blds[i + 2]
            px(bx, by, bw, gh - 16 - by, 0xFF141B2D.toInt())
            px(bx, by, bw, 1, 0xFF23304D.toInt())
            var wy = by + 4
            while (wy < gh - 20) {
                var wx = bx + 3
                while (wx < bx + bw - 3) {
                    val lit = ((wx * 7 + wy * 13 + i) % 5) != 0
                    val blink = ((wx + wy + (elapsed * 0.4f).toInt()) % 17) == 0
                    if (lit) {
                        val wc = if (blink) 0xFF7AD7FF.toInt() else if ((wx + wy) % 3 == 0) 0xFFFFD67A.toInt() else 0xFFFFB85C.toInt()
                        px(wx, wy, 3, 4, wc)
                    }
                    wx += 6
                }
                wy += 8
            }
        }
        // Passing warm car headlight + wet street reflection
        val carX = ((elapsed * 22f).toInt()) % (gw + 20) - 10
        px(carX, gh - 14, 7, 3, 0xFF222A3D.toInt())
        px(carX + 6, gh - 13, 2, 1, 0xFFFFF0A0.toInt())
        px(carX + 8, gh - 12, 8, 1, 0x44FFE080)
        // Diagonal falling pixel rain streaks
        for (i in 0..38) {
            val rx = ((i * 29 + (elapsed * 18f).toInt()) % gw)
            val ry = ((i * 17 + (elapsed * 64f).toInt()) % (gh - 8))
            px(rx, ry, 1, 4, 0x559AD0FF)
        }
    }
}

// 8. KINETIC SCULPTURE — 3D-projected interlocking orbital rings & pendulum wave gallery
class KineticSculptureSaver : CanvasSaver {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    override fun draw(canvas: Canvas, w: Float, h: Float, density: Float, elapsed: Float, params: ScreensaverParams) {
        val bg = if (params.variant == "ceramic") 0xFF141312.toInt() else 0xFF0A0C10.toInt()
        canvas.drawColor(bg)
        val cx = w * 0.5f; val cy = h * 0.5f
        val baseR = min(w, h) * 0.36f
        val colors = when (params.variant) {
            "pastel" -> intArrayOf(0xFFD0BCFF.toInt(), 0xFF8CD3FF.toInt(), 0xFF8EE5B6.toInt(), 0xFFFFCF86.toInt())
            "mono" -> intArrayOf(0xFFFFFFFF.toInt(), 0xFFCCCCCC.toInt(), 0xFF999999.toInt(), 0xFF666666.toInt())
            "brushed_metal" -> intArrayOf(0xFFE0E5EC.toInt(), 0xFFAAB4C2.toInt(), 0xFFD0D8E2.toInt(), 0xFF8892A0.toInt())
            else -> intArrayOf(0xFFF2EAE0.toInt(), 0xFFD9C7B4.toInt(), 0xFFC2A890.toInt(), 0xFF9E846E.toInt())
        }
        // 4 interlocking rotating 3D elliptical orbital rings
        for (i in 0..3) {
            val ang = elapsed * (0.28f + i * 0.11f) + i * 0.9f
            val r = baseR * (1f - i * 0.14f)
            val rx = r
            val ry = r * abs(cos(ang)).coerceAtLeast(0.16f)
            canvas.save()
            canvas.rotate(i * 42f + elapsed * 9f, cx, cy)
            paint.color = colors[i]
            paint.strokeWidth = (3.4f - i * 0.5f) * density
            canvas.drawOval(cx - rx, cy - ry, cx + rx, cy + ry, paint)
            // Orbital node sphere
            val nodeA = elapsed * (0.9f + i * 0.25f)
            paint.style = Paint.Style.FILL
            canvas.drawCircle(cx + cos(nodeA) * rx, cy + sin(nodeA) * ry, 5.5f * density, paint)
            paint.style = Paint.Style.STROKE
            canvas.restore()
        }
    }
}

// 9. MUSIC VISUALIZER — Explicitly labeled DEMO WAVE mode when Mac audio tap is unavailable
class MusicVisualizerSaver : CanvasSaver {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val lbl = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.MONOSPACE
        textAlign = Paint.Align.CENTER
    }

    override fun draw(canvas: Canvas, w: Float, h: Float, density: Float, elapsed: Float, params: ScreensaverParams) {
        canvas.drawColor(0xFF07080D.toInt())
        val cx = w * 0.5f; val cy = h * 0.5f
        val r0 = min(w, h) * 0.22f
        val bars = 40
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 4f * density
        paint.strokeCap = Paint.Cap.ROUND
        for (i in 0 until bars) {
            val a = (i.toDouble() / bars) * Math.PI * 2.0
            val amp = (sin(elapsed * 3.8 + i * 0.55) * 0.4 + cos(elapsed * 2.1 - i * 0.35) * 0.35 + 0.75).toFloat().coerceIn(0.1f, 1.4f)
            val len = amp * r0 * 0.85f
            paint.color = if (i % 2 == 0) 0xFF7CC4FA.toInt() else 0xFFD0BCFF.toInt()
            canvas.drawLine(
                cx + cos(a).toFloat() * r0, cy + sin(a).toFloat() * r0,
                cx + cos(a).toFloat() * (r0 + len), cy + sin(a).toFloat() * (r0 + len),
                paint
            )
        }
        lbl.textSize = 9.5f * density
        lbl.color = 0x99FFFFFF.toInt()
        canvas.drawText("DEMO WAVE", cx, cy + 4f * density, lbl)
        lbl.textSize = 8.5f * density
        lbl.color = 0x66FFFFFF
        canvas.drawText("Mac audio capture not enabled", cx, h - 14f * density, lbl)
    }
}

// 10. DOT MATRIX CLOCK — Elevated original 5x7 industrial LED wall clock
class DotMatrixClockSaver : CanvasSaver {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val meta = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.MONOSPACE
        textAlign = Paint.Align.CENTER
    }
    private val fmt = SimpleDateFormat("HH:mm", Locale.US)
    private val dFmt = SimpleDateFormat("EEE  ·  MMM d", Locale.US)
    private val dObj = Date()

    override fun draw(canvas: Canvas, w: Float, h: Float, density: Float, elapsed: Float, params: ScreensaverParams) {
        dObj.time = System.currentTimeMillis()
        val (bg, on, off) = when (params.variant) {
            "red_led" -> intArrayOf(0xFF050202.toInt(), 0xFFFF3026.toInt(), 0xFF230A09.toInt())
            "amber_led" -> intArrayOf(0xFF080501.toInt(), 0xFFFFB627.toInt(), 0xFF241806.toInt())
            "green_crt" -> intArrayOf(0xFF020703.toInt(), 0xFF42FF7B.toInt(), 0xFF0B2612.toInt())
            "white_led" -> intArrayOf(0xFF0A0A0C.toInt(), 0xFFFFFFFF.toInt(), 0xFF222226.toInt())
            else -> intArrayOf(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0xFF1A1A1E.toInt())
        }
        canvas.drawColor(bg)
        val txt = fmt.format(dObj)
        val dh = min(h * 0.48f, 150f * density * 0.8f)
        val tw = DotMatrixFont.measureWidth(txt, dh / 7f)
        DotMatrixFont.drawText(canvas, txt, (w - tw) * 0.5f, (h - dh) * 0.44f, dh, on, off, paint)

        meta.textSize = 11f * density
        meta.color = (on and 0x00FFFFFF) or 0x99000000.toInt()
        canvas.drawText(dFmt.format(dObj).uppercase(Locale.US), w * 0.5f, h * 0.78f, meta)
    }
}

// 11. GENERATIVE ART — Seeded deterministic harmonograph / Lissajous gallery art
class GenerativeArtSaver : CanvasSaver {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val path = Path()

    override fun draw(canvas: Canvas, w: Float, h: Float, density: Float, elapsed: Float, params: ScreensaverParams) {
        val (bg, c1, c2) = when (params.variant) {
            "blueprint" -> intArrayOf(0xFF0B2447.toInt(), 0xFFE6F4FF.toInt(), 0xFF66B2FF.toInt())
            "gold_ink" -> intArrayOf(0xFF0E0C09.toInt(), 0xFFE6C068.toInt(), 0xFFB88830.toInt())
            "mono" -> intArrayOf(0xFF050506.toInt(), 0xFFFFFFFF.toInt(), 0xFF777777.toInt())
            else -> intArrayOf(0xFFF6F1E8.toInt(), 0xFF1E3AFF.toInt(), 0xFFFF2E63.toInt())
        }
        canvas.drawColor(bg)
        val cx = w * 0.5f; val cy = h * 0.5f
        val rx = w * 0.34f; val ry = h * 0.36f
        val seed = params.seed.coerceAtLeast(1)
        val f1 = (2 + (seed % 3)).toFloat()
        val f2 = (3 + ((seed / 3) % 3)).toFloat()
        val phase = elapsed * 0.14f

        for (layer in 0..2) {
            path.reset()
            val pOff = layer * 0.38f + phase
            val steps = 260
            for (i in 0..steps) {
                val t = (i.toFloat() / steps) * (Math.PI * 2.0).toFloat()
                val damp = 1f - (i.toFloat() / steps) * 0.18f
                val x = cx + sin(t * f1 + pOff) * rx * damp
                val y = cy + sin(t * f2 + layer * 0.5f) * ry * damp
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            paint.color = if (layer == 0) c1 else c2
            paint.alpha = if (layer == 0) 210 else 130
            paint.strokeWidth = (1.6f - layer * 0.3f) * density
            canvas.drawPath(path, paint)
        }
        paint.alpha = 255
    }
}
