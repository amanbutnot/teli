package com.dockpanel.android.render

import android.graphics.Paint
import android.graphics.Typeface

/**
 * Desk-viewing-distance typography system with cached Typeface instances.
 */
class Typography(private val density: Float) {
    private fun dp(v: Float): Float = v * density

    private val sansNormal = Typeface.create("sans-serif", Typeface.NORMAL)
    private val sansMedium = Typeface.create("sans-serif-medium", Typeface.BOLD)
    private val monoNormal = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
    private val monoBold = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)

    fun configure(paint: Paint, family: String, bold: Boolean, sizeDp: Float, color: Int, align: Paint.Align = Paint.Align.LEFT) {
        paint.typeface = when (family) {
            "monospace" -> if (bold) monoBold else monoNormal
            else -> if (bold) sansMedium else sansNormal
        }
        paint.textSize = dp(sizeDp)
        paint.color = color
        paint.textAlign = align
        paint.fontFeatureSettings = if (family == "monospace") "tnum" else "tnum"
    }

    fun fit(text: String, paint: Paint, maxWidth: Float): String {
        if (maxWidth <= 0f || paint.measureText(text) <= maxWidth) return text
        var end = text.length
        val ellW = paint.measureText("…")
        while (end > 1 && paint.measureText(text, 0, end) + ellW > maxWidth) {
            end--
        }
        return if (end <= 1) "…" else text.substring(0, end) + "…"
    }

    fun baselineY(centerY: Float, paint: Paint): Float {
        return centerY - (paint.descent() + paint.ascent()) / 2f
    }
}
