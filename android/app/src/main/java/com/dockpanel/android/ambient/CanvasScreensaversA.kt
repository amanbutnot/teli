package com.dockpanel.android.ambient

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

interface CanvasSaver {
    fun onResize(w: Float, h: Float, density: Float) {}
    fun onTouch(x: Float, y: Float, active: Boolean) {}
    fun update(dt: Float, elapsed: Float) {}
    fun draw(canvas: Canvas, w: Float, h: Float, density: Float, elapsed: Float, params: ScreensaverParams)
}

// 1. HELLO — True stroke-by-stroke cursive vector handwriting using PathMeasure
class HelloSaver : CanvasSaver {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }
    private val fullPath = Path()
    private val drawPath = Path()
    private val measure = PathMeasure()
    private var totalLen = 0f
    private var builtW = 0f
    private var builtH = 0f

    private fun buildHelloCursive(w: Float, h: Float) {
        fullPath.reset()
        val s = min(w / 520f, h / 240f)
        val ox = w * 0.5f - 210f * s
        val oy = h * 0.54f
        fun px(x: Float) = ox + x * s
        fun py(y: Float) = oy + y * s

        // Flowing continuous cursive "hello" vector spline
        fullPath.moveTo(px(8f), py(10f))
        // h
        fullPath.cubicTo(px(42f), py(-18f), px(64f), py(-78f), px(52f), py(-86f))
        fullPath.cubicTo(px(36f), py(-94f), px(28f), py(-18f), px(34f), py(22f))
        fullPath.cubicTo(px(46f), py(-18f), px(82f), py(-28f), px(84f), py(12f))
        fullPath.cubicTo(px(86f), py(32f), px(110f), py(24f), px(124f), py(-2f))
        // e
        fullPath.cubicTo(px(142f), py(-28f), px(162f), py(-32f), px(158f), py(-16f))
        fullPath.cubicTo(px(154f), py(0f), px(122f), py(-6f), px(124f), py(16f))
        fullPath.cubicTo(px(126f), py(32f), px(168f), py(26f), px(188f), py(-14f))
        // l1
        fullPath.cubicTo(px(212f), py(-62f), px(218f), py(-86f), px(204f), py(-84f))
        fullPath.cubicTo(px(188f), py(-82f), px(184f), py(8f), px(204f), py(24f))
        fullPath.cubicTo(px(222f), py(36f), px(246f), py(8f), px(262f), py(-20f))
        // l2
        fullPath.cubicTo(px(282f), py(-62f), px(286f), py(-86f), px(272f), py(-84f))
        fullPath.cubicTo(px(256f), py(-82f), px(252f), py(8f), px(272f), py(24f))
        fullPath.cubicTo(px(292f), py(34f), px(316f), py(12f), px(328f), py(-12f))
        // o
        fullPath.cubicTo(px(344f), py(-36f), px(382f), py(-24f), px(378f), py(8f))
        fullPath.cubicTo(px(374f), py(36f), px(330f), py(32f), px(328f), py(4f))
        fullPath.cubicTo(px(326f), py(-24f), px(368f), py(-30f), px(398f), py(-12f))
        fullPath.cubicTo(px(412f), py(-4f), px(422f), py(-8f), px(428f), py(-16f))

        measure.setPath(fullPath, false)
        totalLen = measure.length
        builtW = w; builtH = h
    }

    override fun draw(canvas: Canvas, w: Float, h: Float, density: Float, elapsed: Float, params: ScreensaverParams) {
        if (w != builtW || h != builtH) buildHelloCursive(w, h)
        val bg = when (params.variant) {
            "pastel" -> 0xFF1A1622.toInt()
            "monochrome" -> 0xFF000000.toInt()
            else -> 0xFF07080B.toInt()
        }
        canvas.drawColor(bg)

        val cycle = elapsed % 5.6f
        val progress = when {
            cycle < 2.8f -> (cycle / 2.8f)
            cycle < 4.5f -> 1f
            else -> 1f - ((cycle - 4.5f) / 1.1f)
        }.coerceIn(0f, 1f)

        val inkColor = when (params.variant) {
            "rainbow" -> Color.HSVToColor(floatArrayOf((elapsed * 32f) % 360f, 0.58f, 0.96f))
            "pastel" -> Color.HSVToColor(floatArrayOf((280f + sin(elapsed * 0.4f) * 55f + 360f) % 360f, 0.34f, 0.96f))
            "monochrome" -> 0xFFF4F4F4.toInt()
            else -> 0xFFFFFFFF.toInt()
        }

        // Faint guide trace behind stroke for luxury ink feel
        paint.strokeWidth = 13f * density * 0.5f
        paint.color = (inkColor and 0x00FFFFFF) or 0x16000000
        canvas.drawPath(fullPath, paint)

        // Progressive cumulative arc-length handwriting stroke
        drawPath.reset()
        measure.getSegment(0f, totalLen * progress, drawPath, true)
        paint.strokeWidth = 10.5f * density * 0.5f
        paint.color = inkColor
        canvas.drawPath(drawPath, paint)

        // Subtle greeting sub-label (supports नमस्ते, bonjour, hola, custom text!)
        val greets = arrayOf("welcome", "नमस्ते", "bonjour", "hola")
        val greetTxt = if (params.greeting.isNotBlank() && params.greeting != "hello") params.greeting
                       else greets[((elapsed / 5.6f).toInt()) % greets.size]
        textPaint.textSize = 13f * density
        textPaint.color = (inkColor and 0x00FFFFFF) or 0x88000000.toInt()
        val alphaFade = if (cycle in 1.8f..4.6f) 1f else 0.4f
        textPaint.alpha = (alphaFade * 150).toInt()
        canvas.drawText(greetTxt, w * 0.5f, h * 0.78f, textPaint)
    }
}

// 2. FLIP CLOCK — True split-flap mechanical clock with upper cosine flip & hinge occlusion
class FlipClockSaver : CanvasSaver {
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val digitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val cardRect = RectF()
    private val fmtTime = SimpleDateFormat("HHmmss", Locale.US)
    private val fmtDate = SimpleDateFormat("EEEE  ·  MMM d", Locale.US)
    private val nowDate = Date()

    private var lastStr = ""
    private var prevStr = ""
    private val flipStart = FloatArray(6) { -10f }

    override fun draw(canvas: Canvas, w: Float, h: Float, density: Float, elapsed: Float, params: ScreensaverParams) {
        nowDate.time = System.currentTimeMillis()
        val cur = fmtTime.format(nowDate)
        if (lastStr.isEmpty()) { lastStr = cur; prevStr = cur }
        if (cur != lastStr) {
            for (i in 0..5) {
                if (cur[i] != lastStr[i]) flipStart[i] = elapsed
            }
            prevStr = lastStr
            lastStr = cur
        }

        val (bg, cardBg, fg, hinge) = when (params.variant) {
            "ivory" -> intArrayOf(0xFFEDE6DA.toInt(), 0xFFFFFBF4.toInt(), 0xFF1A1714.toInt(), 0xFFD0C6B6.toInt())
            "industrial" -> intArrayOf(0xFF1A1C1F.toInt(), 0xFF2B2F36.toInt(), 0xFFE8ECF2.toInt(), 0xFF101214.toInt())
            "airport" -> intArrayOf(0xFF0A0A0C.toInt(), 0xFF17171B.toInt(), 0xFFFFC93C.toInt(), 0xFF000000.toInt())
            "white" -> intArrayOf(0xFFF5F5F7.toInt(), 0xFFFFFFFF.toInt(), 0xFF111111.toInt(), 0xFFDCDCE0.toInt())
            else -> intArrayOf(0xFF050506.toInt(), 0xFF141518.toInt(), 0xFFF2F3F5.toInt(), 0xFF000000.toInt())
        }
        canvas.drawColor(bg)

        val d = density
        val cardH = min(h * 0.56f, 200f * d * 0.85f)
        val cardW = cardH * 0.72f
        val gap = 10f * d
        val pairGap = 24f * d
        val totalW = cardW * 4 + gap * 2 + pairGap
        val startX = (w - totalW) * 0.5f
        val topY = (h - cardH) * 0.44f

        val xs = floatArrayOf(startX, startX + cardW + gap, startX + cardW * 2 + gap + pairGap, startX + cardW * 3 + gap * 2 + pairGap)
        for (i in 0..3) {
            val animDur = 0.42f
            val t = ((elapsed - flipStart[i]) / animDur).coerceIn(0f, 1f)
            val oldCh = if (t < 1f) prevStr[i].toString() else cur[i].toString()
            val newCh = cur[i].toString()
            drawFlapCard(canvas, xs[i], topY, cardW, cardH, oldCh, newCh, t, cardBg, fg, hinge, d)
        }

        // Colon dots
        val colX = startX + cardW * 2 + gap + pairGap * 0.5f
        bgPaint.color = fg
        val secPulse = if ((System.currentTimeMillis() / 500L) % 2L == 0L) 210 else 65
        bgPaint.alpha = secPulse
        canvas.drawCircle(colX, topY + cardH * 0.36f, 4.5f * d, bgPaint)
        canvas.drawCircle(colX, topY + cardH * 0.64f, 4.5f * d, bgPaint)
        bgPaint.alpha = 255

        metaPaint.textSize = 11f * d
        metaPaint.color = (fg and 0x00FFFFFF) or 0x88000000.toInt()
        canvas.drawText(fmtDate.format(nowDate).uppercase(Locale.US) + "  ·  ${cur.substring(4, 6)}s", w * 0.5f, topY + cardH + 34f * d, metaPaint)
    }

    private fun drawFlapCard(canvas: Canvas, x: Float, y: Float, w: Float, h: Float, oldCh: String, newCh: String, t: Float, cardBg: Int, fg: Int, hinge: Int, d: Float) {
        val r = 10f * d
        val midY = y + h * 0.5f
        cardRect.set(x, y, x + w, y + h)
        bgPaint.color = cardBg
        canvas.drawRoundRect(cardRect, r, r, bgPaint)

        digitPaint.textSize = h * 0.68f
        digitPaint.color = fg
        val fm = digitPaint.fontMetrics
        val baseY = midY - (fm.ascent + fm.descent) * 0.5f

        // Static top half = next digit, static bottom half = old digit (until flap crosses midpoint)
        canvas.save(); canvas.clipRect(x, y, x + w, midY)
        canvas.drawText(newCh, x + w * 0.5f, baseY, digitPaint)
        canvas.restore()

        canvas.save(); canvas.clipRect(x, midY, x + w, y + h)
        canvas.drawText(if (t < 0.5f) oldCh else newCh, x + w * 0.5f, baseY, digitPaint)
        canvas.restore()

        // Animated rotating split flap
        if (t < 1f) {
            val scaleY = abs(cos(t * Math.PI)).toFloat()
            canvas.save()
            canvas.translate(x + w * 0.5f, midY)
            canvas.scale(1f, scaleY)
            canvas.translate(-(x + w * 0.5f), -midY)
            if (t < 0.5f) {
                canvas.clipRect(x, y, x + w, midY)
                bgPaint.color = cardBg; canvas.drawRoundRect(cardRect, r, r, bgPaint)
                canvas.drawText(oldCh, x + w * 0.5f, baseY, digitPaint)
                bgPaint.color = ((1f - scaleY) * 110).toInt() shl 24
                canvas.drawRect(x, y, x + w, midY, bgPaint)
            } else {
                canvas.clipRect(x, midY, x + w, y + h)
                bgPaint.color = cardBg; canvas.drawRoundRect(cardRect, r, r, bgPaint)
                canvas.drawText(newCh, x + w * 0.5f, baseY, digitPaint)
                bgPaint.color = ((1f - scaleY) * 90).toInt() shl 24
                canvas.drawRect(x, midY, x + w, y + h, bgPaint)
            }
            canvas.restore()
        }

        // Crisp central mechanical hinge slit
        bgPaint.color = hinge
        canvas.drawRect(x, midY - 1.5f * d, x + w, midY + 1.5f * d, bgPaint)
    }
}

// 3. DIGITAL RAIN — Pre-cached falling phosphor columns with bright head glyphs
class DigitalRainSaver : CanvasSaver {
    private val glyphs = "0123456789ABCDEFGHJKLMNPQRSTUVWXYZ+-=<>*#:"
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = android.graphics.Typeface.MONOSPACE
        textAlign = Paint.Align.CENTER
    }
    private var cols = 0
    private var headY = FloatArray(0)
    private var speed = FloatArray(0)
    private var seed = IntArray(0)

    override fun onResize(w: Float, h: Float, density: Float) {
        val step = 14f * density
        cols = (w / step).toInt().coerceIn(8, 72)
        val rng = Random(1337)
        headY = FloatArray(cols) { rng.nextFloat() * h }
        speed = FloatArray(cols) { (38f + rng.nextFloat() * 95f) * density }
        seed = IntArray(cols) { rng.nextInt(1000) }
    }

    override fun update(dt: Float, elapsed: Float) {
        if (headY.isEmpty()) return
        for (i in 0 until cols) {
            headY[i] += speed[i] * dt
        }
    }

    override fun draw(canvas: Canvas, w: Float, h: Float, density: Float, elapsed: Float, params: ScreensaverParams) {
        if (cols == 0) onResize(w, h, density)
        canvas.drawColor(0xFF030604.toInt())
        val baseColor = when (params.variant) {
            "amber" -> 0xFFFFB020.toInt()
            "ice" -> 0xFF7BE8FF.toInt()
            "mono" -> 0xFFE5E5E5.toInt()
            else -> 0xFF39FF74.toInt()
        }
        val headColor = when (params.variant) {
            "amber" -> 0xFFFFF3CC.toInt()
            "ice" -> 0xFFFFFFFF.toInt()
            "mono" -> 0xFFFFFFFF.toInt()
            else -> 0xFFD8FFE2.toInt()
        }
        val step = w / cols
        val rowH = 15f * density
        paint.textSize = 11.5f * density
        val trail = 12

        for (i in 0 until cols) {
            if (headY[i] - trail * rowH > h) headY[i] = -rowH * (2 + (i % 5))
            val cx = i * step + step * 0.5f
            val baseRow = (headY[i] / rowH).toInt()
            for (k in 0 until trail) {
                val py = (baseRow - k) * rowH
                if (py < 0 || py > h + rowH) continue
                val gIdx = abs((seed[i] + baseRow - k + (elapsed * 3f).toInt() / (if (k == 0) 1 else 6))) % glyphs.length
                val ch = glyphs[gIdx].toString()
                if (k == 0) {
                    paint.color = headColor
                    paint.alpha = 255
                } else {
                    paint.color = baseColor
                    paint.alpha = ((1f - k.toFloat() / trail) * 210).toInt().coerceIn(0, 255)
                }
                canvas.drawText(ch, cx, py, paint)
            }
        }
    }
}

// 4. ZEN GARDEN — Meditative raked sand, concentric stone ripples & interactive touch rings
class ZenGardenSaver : CanvasSaver {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var rippleX = -1000f
    private var rippleY = -1000f
    private var rippleAge = 99f

    override fun onTouch(x: Float, y: Float, active: Boolean) {
        if (active) { rippleX = x; rippleY = y; rippleAge = 0f }
    }

    override fun update(dt: Float, elapsed: Float) { rippleAge += dt }

    override fun draw(canvas: Canvas, w: Float, h: Float, density: Float, elapsed: Float, params: ScreensaverParams) {
        val (sand, groove, stone, shadow) = when (params.variant) {
            "white_stone" -> intArrayOf(0xFFECEBE7.toInt(), 0xFFD4D2CB.toInt(), 0xFF7B7A76.toInt(), 0x26000000)
            "volcanic" -> intArrayOf(0xFF1C1B1E.toInt(), 0xFF2D2B30.toInt(), 0xFF4A484F.toInt(), 0x48000000)
            "ink" -> intArrayOf(0xFFF3F0E8.toInt(), 0xFFCBC5B8.toInt(), 0xFF1F1E1C.toInt(), 0x28000000)
            else -> intArrayOf(0xFFE7DFCF.toInt(), 0xFFCBC0AB.toInt(), 0xFF6B655D.toInt(), 0x2A000000)
        }
        canvas.drawColor(sand)

        // Horizontal slow-breathing raked sand waves
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.0f * density
        paint.color = groove
        val step = 11f * density
        var y = step * 0.5f
        while (y < h) {
            val phase = sin(elapsed * 0.16f + y * 0.01f) * 3.5f * density
            canvas.drawLine(0f, y + phase, w, y - phase * 0.5f, paint)
            y += step
        }

        // Two carefully composed garden stones with concentric raked ripples
        val stones = arrayOf(
            Triple(w * 0.34f, h * 0.52f, 34f * density),
            Triple(w * 0.68f, h * 0.42f, 22f * density)
        )
        for ((sx, sy, sr) in stones) {
            for (k in 1..6) {
                paint.style = Paint.Style.STROKE
                paint.color = groove
                paint.strokeWidth = 2.0f * density
                canvas.drawCircle(sx, sy, sr + k * 11f * density, paint)
            }
            paint.style = Paint.Style.FILL
            paint.color = shadow
            canvas.drawOval(sx - sr + 6f * density, sy - sr * 0.72f + 7f * density, sx + sr + 6f * density, sy + sr * 0.72f + 7f * density, paint)
            paint.color = stone
            canvas.drawOval(sx - sr, sy - sr * 0.72f, sx + sr, sy + sr * 0.72f, paint)
        }

        // Interactive touch ripple expanding gently through sand
        if (rippleAge < 3.5f) {
            val rad = rippleAge * 70f * density
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2.2f * density
            paint.color = groove
            paint.alpha = ((1f - rippleAge / 3.5f) * 220).toInt()
            canvas.drawCircle(rippleX, rippleY, rad, paint)
            canvas.drawCircle(rippleX, rippleY, rad * 0.65f, paint)
            paint.alpha = 255
        }
    }
}

// 5. DVD BOUNCE — Original DockPanel emblem with exact corner/edge collision counters
class DvdBounceSaver : CanvasSaver {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; isFakeBoldText = true }
    private var bx = 120f; private var by = 80f
    private var vx = 140f; private var vy = 108f
    private var hits = 0; private var corners = 0
    private var colorIdx = 0
    private val pal = intArrayOf(0xFF7CC4FA.toInt(), 0xFFD0BCFF.toInt(), 0xFF7FE2B9.toInt(), 0xFFFFB4AB.toInt(), 0xFFFFCF86.toInt())

    override fun onResize(w: Float, h: Float, density: Float) {
        vx = 95f * density; vy = 72f * density
        bx = w * 0.25f; by = h * 0.3f
    }

    override fun update(dt: Float, elapsed: Float) {
        bx += vx * dt; by += vy * dt
    }

    override fun draw(canvas: Canvas, w: Float, h: Float, density: Float, elapsed: Float, params: ScreensaverParams) {
        val bw = 112f * density; val bh = 48f * density
        var hx = false; var hy = false
        if (bx <= 0f) { bx = 0f; vx = abs(vx); hx = true }
        else if (bx + bw >= w) { bx = w - bw; vx = -abs(vx); hx = true }
        if (by <= 0f) { by = 0f; vy = abs(vy); hy = true }
        else if (by + bh >= h) { by = h - bh; vy = -abs(vy); hy = true }
        if (hx || hy) { hits++; colorIdx = (colorIdx + 1) % pal.size }
        if (hx && hy) corners++

        canvas.drawColor(0xFF000000.toInt())
        val col = if (params.variant == "mono") 0xFFFFFFFF.toInt() else pal[colorIdx]
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 2.2f * density; paint.color = col
        canvas.drawRoundRect(bx, by, bx + bw, by + bh, 12f * density, 12f * density, paint)
        txt.textSize = 13f * density; txt.color = col
        canvas.drawText("DOCKPANEL", bx + bw * 0.5f, by + bh * 0.62f, txt)

        txt.textSize = 9.5f * density; txt.color = 0x55FFFFFF
        canvas.drawText("HITS $hits   ·   CORNERS $corners", w * 0.5f, h - 14f * density, txt)
    }
}

// 6. CONSTELLATIONS — Bounded spatial particle network with touch attraction
class ConstellationsSaver : CanvasSaver {
    private val n = 48
    private var px = FloatArray(0); private var py = FloatArray(0)
    private var vx = FloatArray(0); private var vy = FloatArray(0)
    private var touchX = -1f; private var touchY = -1f; private var touching = false
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onResize(w: Float, h: Float, density: Float) {
        val rng = Random(77)
        px = FloatArray(n) { rng.nextFloat() * w }
        py = FloatArray(n) { rng.nextFloat() * h }
        vx = FloatArray(n) { (rng.nextFloat() - 0.5f) * 28f * density }
        vy = FloatArray(n) { (rng.nextFloat() - 0.5f) * 28f * density }
    }

    override fun onTouch(x: Float, y: Float, active: Boolean) {
        touchX = x; touchY = y; touching = active
    }

    override fun update(dt: Float, elapsed: Float) {
        if (px.isEmpty()) return
        for (i in 0 until n) {
            if (touching) {
                vx[i] += (touchX - px[i]) * 0.25f * dt
                vy[i] += (touchY - py[i]) * 0.25f * dt
            }
            px[i] += vx[i] * dt
            py[i] += vy[i] * dt
        }
    }

    override fun draw(canvas: Canvas, w: Float, h: Float, density: Float, elapsed: Float, params: ScreensaverParams) {
        if (px.isEmpty()) onResize(w, h, density)
        canvas.drawColor(0xFF04060B.toInt())
        val col = when (params.variant) {
            "gold" -> 0xFFFFD07B.toInt()
            "ice" -> 0xFF8BE4FF.toInt()
            "red" -> 0xFFFF453A.toInt()
            "minimal" -> 0xFFFFFFFF.toInt()
            else -> 0xFFB8D4FF.toInt()
        }
        val maxD = 88f * density
        val maxD2 = maxD * maxD
        paint.strokeWidth = 0.9f * density
        for (i in 0 until n) {
            if (px[i] < 0) { px[i] = 0f; vx[i] = abs(vx[i]) }
            if (px[i] > w) { px[i] = w; vx[i] = -abs(vx[i]) }
            if (py[i] < 0) { py[i] = 0f; vy[i] = abs(vy[i]) }
            if (py[i] > h) { py[i] = h; vy[i] = -abs(vy[i]) }
            for (j in i + 1 until n) {
                val dx = px[i] - px[j]; val dy = py[i] - py[j]
                val d2 = dx * dx + dy * dy
                if (d2 < maxD2) {
                    val alpha = ((1f - d2 / maxD2) * 140).toInt()
                    paint.color = (col and 0x00FFFFFF) or (alpha shl 24)
                    canvas.drawLine(px[i], py[i], px[j], py[j], paint)
                }
            }
        }
        paint.color = col
        for (i in 0 until n) {
            canvas.drawCircle(px[i], py[i], (1.8f + (i % 3) * 0.6f) * density, paint)
        }
    }
}
