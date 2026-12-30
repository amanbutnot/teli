package com.dockpanel.android.theme

import android.graphics.Color
import org.json.JSONObject

data class ThemeTokens(
    val id: String,
    val name: String,
    val style: String,
    val background: Int,
    val surface: Int,
    val surfaceElevated: Int,
    val surfaceAccent: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val textMuted: Int,
    val accent: Int,
    val accentSecondary: Int,
    val success: Int,
    val warning: Int,
    val error: Int,
    val border: Int,
    val navBackground: Int,
    val navActive: Int,
    val navInactive: Int,
    val cardCornerRadiusDp: Float,
    val buttonCornerRadiusDp: Float,
    val borderWidthDp: Float,
    val outerPaddingDp: Float,
    val widgetSpacingDp: Float,
    val widgetPaddingDp: Float,
    val showCardBorders: Boolean,
    val useTonalSurfaces: Boolean,
    val dotGridOverlay: Boolean,
    val graphStyle: String,
    val buttonStyle: String,
    val navStyle: String,
    val fontFamily: String,
    val monoFamily: String,
    val animationDurationMs: Int
) {
    fun withOverrides(overrides: JSONObject?): ThemeTokens {
        if (overrides == null || overrides.length() == 0) return this
        return copy(
            background = parseColorOr(overrides, "background", background),
            surface = parseColorOr(overrides, "surface", surface),
            surfaceElevated = parseColorOr(overrides, "surfaceElevated", surfaceElevated),
            surfaceAccent = parseColorOr(overrides, "surfaceAccent", surfaceAccent),
            textPrimary = parseColorOr(overrides, "textPrimary", textPrimary),
            textSecondary = parseColorOr(overrides, "textSecondary", textSecondary),
            textMuted = parseColorOr(overrides, "textMuted", textMuted),
            accent = parseColorOr(overrides, "accent", accent),
            accentSecondary = parseColorOr(overrides, "accentSecondary", accentSecondary),
            success = parseColorOr(overrides, "success", success),
            warning = parseColorOr(overrides, "warning", warning),
            error = parseColorOr(overrides, "error", error),
            border = parseColorOr(overrides, "border", border),
            navBackground = parseColorOr(overrides, "navBackground", navBackground),
            navActive = parseColorOr(overrides, "navActive", navActive),
            navInactive = parseColorOr(overrides, "navInactive", navInactive),
            cardCornerRadiusDp = overrides.optDouble("cardCornerRadiusDp", cardCornerRadiusDp.toDouble()).toFloat(),
            buttonCornerRadiusDp = overrides.optDouble("buttonCornerRadiusDp", buttonCornerRadiusDp.toDouble()).toFloat(),
            borderWidthDp = overrides.optDouble("borderWidthDp", borderWidthDp.toDouble()).toFloat(),
            widgetPaddingDp = overrides.optDouble("widgetPaddingDp", widgetPaddingDp.toDouble()).toFloat(),
            showCardBorders = if (overrides.has("showCardBorders")) overrides.optBoolean("showCardBorders", showCardBorders) else showCardBorders,
            useTonalSurfaces = if (overrides.has("useTonalSurfaces")) overrides.optBoolean("useTonalSurfaces", useTonalSurfaces) else useTonalSurfaces,
            dotGridOverlay = if (overrides.has("dotGridOverlay")) overrides.optBoolean("dotGridOverlay", dotGridOverlay) else dotGridOverlay,
            graphStyle = overrides.optString("graphStyle", graphStyle),
            buttonStyle = overrides.optString("buttonStyle", buttonStyle),
            navStyle = overrides.optString("navStyle", navStyle),
            fontFamily = overrides.optString("fontFamily", fontFamily),
            monoFamily = overrides.optString("monoFamily", monoFamily),
            animationDurationMs = overrides.optInt("animationDurationMs", animationDurationMs)
        )
    }

    fun resolveTone(tone: String?): Int {
        return when (tone) {
            "secondary" -> accentSecondary
            "success" -> success
            "warning" -> warning
            "error" -> error
            else -> accent
        }
    }

    companion object {
        private fun parseColorOr(obj: JSONObject, key: String, fallback: Int): Int {
            if (!obj.has(key)) return fallback
            val s = obj.optString(key, "")
            if (s.isEmpty()) return fallback
            return try {
                Color.parseColor(s)
            } catch (_: Throwable) {
                fallback
            }
        }
    }
}
