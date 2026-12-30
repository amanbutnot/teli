package com.dockpanel.android.ambient

enum class AmbientState {
    DASHBOARD_ACTIVE,
    DASHBOARD_IDLE,
    SCREENSAVER_ENTERING,
    SCREENSAVER_ACTIVE,
    SCREENSAVER_EXITING,
    THERMAL_PROTECTION
}

data class ScreensaverParams(
    val id: String = "flip_clock",
    val variant: String = "black",
    val quality: String = "balanced", // eco | balanced | high | auto
    val overlay: String = "none",     // none | clock | clock_cpu | clock_temp
    val activationMode: String = "phone_idle", // phone_idle | mac_idle | both | either | manual | disabled
    val appearanceMode: String = "original", // original | follow_theme | custom
    val activeThemeStyle: String = "expressive",
    val greeting: String = "hello",
    val seed: Int = 42,
    val nightDim: Boolean = false,
    val nightBrightness: Float = 0.25f,
    val exitOnTap: Boolean = true,
    val idleEnabled: Boolean = true,
    val idleTimeoutSec: Int = 300,
    val thermalWarnC: Float = 42f,
    val thermalLimitC: Float = 46f
)

data class SaverMeta(
    val id: String,
    val name: String,
    val isGL: Boolean,
    val interactive: Boolean,
    val defaultVariant: String,
    val group: String = "universal", // universal | theme_id
    val isLightBg: Boolean = false
)

/**
 * Full 30-experience screensaver catalog:
 *   - 16 universal screensavers (original + theme-aware modes)
 *   - 14 theme-signature screensavers (2 per design system)
 */
object ScreensaverCatalog {
    val all = listOf(
        // 16 Universal
        SaverMeta("hello", "Hello", false, false, "classic", "universal"),
        SaverMeta("flip_clock", "Flip Clock", false, false, "black", "universal"),
        SaverMeta("liquid_metal", "Liquid Metal", true, false, "chrome", "universal"),
        SaverMeta("aurora", "Aurora", true, false, "arctic_green", "universal"),
        SaverMeta("digital_rain", "Digital Rain", false, false, "green", "universal"),
        SaverMeta("zen_garden", "Zen Garden", false, true, "warm_sand", "universal", isLightBg = true),
        SaverMeta("earth", "Earth", true, false, "cinematic", "universal"),
        SaverMeta("fluid_dynamics", "Fluid Dynamics", true, true, "neon_ink", "universal"),
        SaverMeta("dvd_bounce", "DVD Bounce", false, false, "classic", "universal"),
        SaverMeta("constellations", "Constellations", false, true, "deep_space", "universal"),
        SaverMeta("pixel_world", "Pixel World", false, false, "rainy_city", "universal"),
        SaverMeta("kinetic_sculpture", "Kinetic Sculpture", false, false, "ceramic", "universal"),
        SaverMeta("music_visualizer", "Music Visualizer", false, false, "circular", "universal"),
        SaverMeta("rain_on_glass", "Rain on Glass", true, false, "city_bokeh", "universal"),
        SaverMeta("dot_matrix_clock", "Dot Matrix Clock", false, false, "mono", "universal"),
        SaverMeta("generative_art", "Generative Art", false, false, "editorial", "universal", isLightBg = true),
        // 14 Theme-Signature (2 per theme)
        SaverMeta("expressive_playground", "Expressive Playground", false, true, "tonal", "material3_expressive"),
        SaverMeta("elastic_clock", "Elastic Clock", false, false, "tonal", "material3_expressive"),
        SaverMeta("glass_orbits", "Glass Orbits", true, true, "twilight", "liquid_glass"),
        SaverMeta("liquid_time", "Liquid Time", true, false, "twilight", "liquid_glass"),
        SaverMeta("glyph_symphony", "Glyph Symphony", false, false, "red", "nothing_os"),
        SaverMeta("dot_field", "Dot Field", false, true, "mono", "nothing_os"),
        SaverMeta("brutal_motion", "Brutal Motion", false, false, "pop", "neo_brutalism", isLightBg = true),
        SaverMeta("poster_clock", "Poster Clock", false, false, "pop", "neo_brutalism", isLightBg = true),
        SaverMeta("ghost_terminal", "Ghost Terminal", false, false, "green", "retro_terminal"),
        SaverMeta("phosphor_scope", "Phosphor Scope", false, false, "green", "retro_terminal"),
        SaverMeta("still_time", "Still Time", false, false, "black", "minimal_monochrome"),
        SaverMeta("one_line", "One Line", false, false, "black", "minimal_monochrome"),
        SaverMeta("graphic_chaos", "Graphic Chaos", false, false, "editorial", "maximalism"),
        SaverMeta("chromatic_kaleidoscope", "Chromatic Kaleidoscope", false, false, "pop", "maximalism")
    )

    fun byId(id: String): SaverMeta = all.firstOrNull { it.id == id } ?: all[1]

    fun step(currentId: String, delta: Int): SaverMeta {
        val idx = all.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
        return all[(idx + delta).mod(all.size)]
    }

    fun isLightSurface(id: String, variant: String): Boolean {
        return when {
            id == "flip_clock" && (variant == "ivory" || variant == "white") -> true
            id == "zen_garden" && (variant == "warm_sand" || variant == "white_stone") -> true
            id == "generative_art" && variant == "editorial" -> true
            id == "still_time" && variant == "white" -> true
            id == "one_line" && variant == "white" -> true
            id == "brutal_motion" || id == "poster_clock" -> true
            else -> false
        }
    }

    fun recommendedForTheme(themeStyle: String): String = when (themeStyle) {
        "expressive" -> "elastic_clock"
        "liquid_glass" -> "glass_orbits"
        "nothing" -> "glyph_symphony"
        "neo_brutalism" -> "poster_clock"
        "retro_terminal" -> "ghost_terminal"
        "minimal" -> "still_time"
        "maximalism" -> "chromatic_kaleidoscope"
        else -> "flip_clock"
    }
}
