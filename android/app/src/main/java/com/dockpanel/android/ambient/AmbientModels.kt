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
    val defaultVariant: String
)

object ScreensaverCatalog {
    val all = listOf(
        SaverMeta("hello", "Hello", false, false, "classic"),
        SaverMeta("flip_clock", "Flip Clock", false, false, "black"),
        SaverMeta("liquid_metal", "Liquid Metal", true, false, "chrome"),
        SaverMeta("aurora", "Aurora", true, false, "arctic_green"),
        SaverMeta("digital_rain", "Digital Rain", false, false, "green"),
        SaverMeta("zen_garden", "Zen Garden", false, true, "warm_sand"),
        SaverMeta("earth", "Earth", true, false, "cinematic"),
        SaverMeta("fluid_dynamics", "Fluid Dynamics", true, true, "neon_ink"),
        SaverMeta("dvd_bounce", "DVD Bounce", false, false, "classic"),
        SaverMeta("constellations", "Constellations", false, true, "deep_space"),
        SaverMeta("pixel_world", "Pixel World", false, false, "rainy_city"),
        SaverMeta("kinetic_sculpture", "Kinetic Sculpture", false, false, "ceramic"),
        SaverMeta("music_visualizer", "Music Visualizer", false, false, "circular"),
        SaverMeta("rain_on_glass", "Rain on Glass", true, false, "city_bokeh"),
        SaverMeta("dot_matrix_clock", "Dot Matrix Clock", false, false, "mono"),
        SaverMeta("generative_art", "Generative Art", false, false, "editorial")
    )

    fun byId(id: String): SaverMeta = all.firstOrNull { it.id == id } ?: all[1]

    fun step(currentId: String, delta: Int): SaverMeta {
        val idx = all.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
        return all[(idx + delta).mod(all.size)]
    }
}
