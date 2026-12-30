package com.dockpanel.android.render

import android.graphics.Canvas
import android.graphics.Paint

/**
 * Original lightweight 5x7 dot-matrix numeral & symbol renderer for Nothing OS.
 * Avoids redistributing any proprietary dot-matrix fonts while delivering crisp
 * pixel-industrial display typography at arbitrary DPI on API 23+.
 */
object DotMatrixFont {
    private val glyphs: Map<Char, IntArray> = mapOf(
        '0' to intArrayOf(0b01110, 0b10001, 0b10011, 0b10101, 0b11001, 0b10001, 0b01110),
        '1' to intArrayOf(0b00100, 0b01100, 0b00100, 0b00100, 0b00100, 0b00100, 0b01110),
        '2' to intArrayOf(0b01110, 0b10001, 0b00001, 0b00110, 0b01000, 0b10000, 0b11111),
        '3' to intArrayOf(0b11110, 0b00001, 0b00001, 0b01110, 0b00001, 0b00001, 0b11110),
        '4' to intArrayOf(0b00010, 0b00110, 0b01010, 0b10010, 0b11111, 0b00010, 0b00010),
        '5' to intArrayOf(0b11111, 0b10000, 0b11110, 0b00001, 0b00001, 0b10001, 0b01110),
        '6' to intArrayOf(0b01110, 0b10000, 0b11110, 0b10001, 0b10001, 0b10001, 0b01110),
        '7' to intArrayOf(0b11111, 0b00001, 0b00010, 0b00100, 0b01000, 0b01000, 0b01000),
        '8' to intArrayOf(0b01110, 0b10001, 0b10001, 0b01110, 0b10001, 0b10001, 0b01110),
        '9' to intArrayOf(0b01110, 0b10001, 0b10001, 0b01111, 0b00001, 0b00010, 0b01100),
        '%' to intArrayOf(0b11001, 0b11010, 0b00100, 0b00100, 0b00100, 0b01011, 0b10011),
        ':' to intArrayOf(0b00000, 0b00100, 0b00100, 0b00000, 0b00100, 0b00100, 0b00000),
        '.' to intArrayOf(0b00000, 0b00000, 0b00000, 0b00000, 0b00000, 0b01100, 0b01100),
        '°' to intArrayOf(0b01100, 0b10010, 0b01100, 0b00000, 0b00000, 0b00000, 0b00000),
        '-' to intArrayOf(0b00000, 0b00000, 0b00000, 0b11111, 0b00000, 0b00000, 0b00000),
        '—' to intArrayOf(0b00000, 0b00000, 0b00000, 0b11111, 0b00000, 0b00000, 0b00000),
        ' ' to intArrayOf(0, 0, 0, 0, 0, 0, 0)
    )

    fun measureWidth(text: String, dotStepPx: Float): Float {
        if (text.isEmpty()) return 0f
        var w = 0f
        for (i in text.indices) {
            val cols = if (text[i] == '.' || text[i] == ':' || text[i] == '°') 3 else 5
            w += cols * dotStepPx
            if (i < text.length - 1) w += dotStepPx * 1.4f
        }
        return w
    }

    fun drawText(
        canvas: Canvas,
        text: String,
        left: Float,
        top: Float,
        heightPx: Float,
        color: Int,
        offColor: Int,
        paint: Paint
    ): Float {
        val step = heightPx / 7f
        val r = step * 0.37f
        var x = left
        for (ch in text) {
            val rows = glyphs[ch] ?: glyphs[' ']!!
            val isNarrow = ch == '.' || ch == ':' || ch == '°'
            val colStart = if (isNarrow) 1 else 0
            val colEnd = if (isNarrow) 3 else 4
            for (row in 0..6) {
                val bits = rows[row]
                val cy = top + row * step + step * 0.5f
                for (col in colStart..colEnd) {
                    val on = ((bits shr (4 - col)) and 1) == 1
                    val cx = x + (col - colStart) * step + step * 0.5f
                    if (on) {
                        paint.color = color
                        canvas.drawCircle(cx, cy, r, paint)
                    } else if (offColor != 0 && ch != ' ') {
                        paint.color = offColor
                        canvas.drawCircle(cx, cy, r * 0.72f, paint)
                    }
                }
            }
            val cols = (colEnd - colStart + 1)
            x += cols * step + step * 1.4f
        }
        return x
    }
}
