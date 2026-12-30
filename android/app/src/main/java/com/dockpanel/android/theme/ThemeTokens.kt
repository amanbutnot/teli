package com.dockpanel.android.theme

import android.graphics.Color
import org.json.JSONObject

/**
 * Expanded v2 theme token specification covering all seven DockPanel design systems,
 * their variants, and Real Liquid Glass optical shader parameters.
 */
data class ThemeTokens(
    val id: String,
    val baseId: String,
    val name: String,
    val style: String, // expressive, liquid_glass, nothing, neo_brutalism, retro_terminal, minimal, maximalism
    val variant: String = "default",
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
    val graphStyle: String, // smooth_fill, sharp_step, dot_matrix, ascii_bar, brutal_thick, minimal_thin, maximal_bold
    val buttonStyle: String, // pill, rect_hairline, brutal_shadow, terminal_bracket, glass_pill, industrial_square, maximal_block
    val navStyle: String, // pill_bar, underline_tabs, glass_bar, nothing_dots, brutal_tabs, terminal_cmd, minimal_text, maximal_blocks
    val fontFamily: String,
    val monoFamily: String,
    val animationDurationMs: Int,
    // Advanced v2 surface/decoration tokens
    val hardShadowOffsetDp: Float = 0f,
    val hardShadowColor: Int = Color.BLACK,
    val scanlineAlpha: Int = 0,          // Retro Terminal CRT scanlines (0..80)
    val glowIntensity: Float = 0f,       // Subtle phosphor / highlight glow
    val dotSizeDp: Float = 2.0f,         // Nothing OS dot-matrix dot radius
    val dotSpacingDp: Float = 5.2f,      // Nothing OS dot-matrix spacing
    val patternStyle: String = "none",   // none, checker, stripes, memphis, halftone
    val patternDensity: Float = 0.5f,
    val cardPalette: IntArray? = null,   // Optional per-card rotating palette (Neo Brutalism, Maximalism, M3 Expressive)
    val glassEnabled: Boolean = false,
    val glassBackground: String = "flowing_aurora", // flowing_aurora, pastel_silk, sunset_prism, optical_grid
    val glassQuality: String = "balanced",          // eco, balanced, high
    val glassRefraction: Float = 0.042f,
    val glassBlur: Float = 1.6f,
    val glassThickness: Float = 0.34f,
    val glassDispersion: Float = 0.012f,
    val glassHighlight: Float = 0.72f,
    val glassOpacity: Float = 0.24f,
    val isLightTheme: Boolean = false
) {
    fun cardColorAt(index: Int): Int {
        val pal = cardPalette
        if (pal == null || pal.isEmpty()) return surface
        return pal[index.mod(pal.size)]
    }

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
            animationDurationMs = overrides.optInt("animationDurationMs", animationDurationMs),
            hardShadowOffsetDp = overrides.optDouble("hardShadowOffsetDp", hardShadowOffsetDp.toDouble()).toFloat(),
            scanlineAlpha = overrides.optInt("scanlineAlpha", scanlineAlpha),
            glowIntensity = overrides.optDouble("glowIntensity", glowIntensity.toDouble()).toFloat(),
            patternStyle = overrides.optString("patternStyle", patternStyle),
            patternDensity = overrides.optDouble("patternDensity", patternDensity.toDouble()).toFloat(),
            glassBackground = overrides.optString("glassBackground", glassBackground),
            glassQuality = overrides.optString("glassQuality", glassQuality),
            glassRefraction = overrides.optDouble("glassRefraction", glassRefraction.toDouble()).toFloat(),
            glassBlur = overrides.optDouble("glassBlur", glassBlur.toDouble()).toFloat(),
            glassThickness = overrides.optDouble("glassThickness", glassThickness.toDouble()).toFloat(),
            glassDispersion = overrides.optDouble("glassDispersion", glassDispersion.toDouble()).toFloat(),
            glassHighlight = overrides.optDouble("glassHighlight", glassHighlight.toDouble()).toFloat(),
            glassOpacity = overrides.optDouble("glassOpacity", glassOpacity.toDouble()).toFloat()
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
