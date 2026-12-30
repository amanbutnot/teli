package com.dockpanel.android.theme

object ThemeCatalog {
    const val EXPRESSIVE_DARK_ID = "expressive_dark"
    const val MONOCHROME_ID = "monochrome"

    val expressiveDark = ThemeTokens(
        id = EXPRESSIVE_DARK_ID,
        name = "Expressive Dark",
        style = "expressive",
        background = 0xFF101318.toInt(),
        surface = 0xFF1B2029.toInt(),
        surfaceElevated = 0xFF242B37.toInt(),
        surfaceAccent = 0xFF1F2E3D.toInt(),
        textPrimary = 0xFFF3F6FA.toInt(),
        textSecondary = 0xFFB8C4D4.toInt(),
        textMuted = 0xFF7D8A9E.toInt(),
        accent = 0xFF7CC4FA.toInt(),
        accentSecondary = 0xFFC4B5FD.toInt(),
        success = 0xFF7FE2B9.toInt(),
        warning = 0xFFF7C57C.toInt(),
        error = 0xFFF28B82.toInt(),
        border = 0xFF2E3746.toInt(),
        navBackground = 0xFF161A22.toInt(),
        navActive = 0xFF243547.toInt(),
        navInactive = 0xFF7D8A9E.toInt(),
        cardCornerRadiusDp = 18f,
        buttonCornerRadiusDp = 16f,
        borderWidthDp = 0f,
        outerPaddingDp = 10f,
        widgetSpacingDp = 7f,
        widgetPaddingDp = 11f,
        showCardBorders = false,
        useTonalSurfaces = true,
        dotGridOverlay = false,
        graphStyle = "smooth_fill",
        buttonStyle = "pill",
        navStyle = "pill_bar",
        fontFamily = "sans-serif",
        monoFamily = "monospace",
        animationDurationMs = 220
    )

    val monochrome = ThemeTokens(
        id = MONOCHROME_ID,
        name = "Monochrome",
        style = "monochrome",
        background = 0xFF000000.toInt(),
        surface = 0xFF0B0B0D.toInt(),
        surfaceElevated = 0xFF141417.toInt(),
        surfaceAccent = 0xFF120909.toInt(),
        textPrimary = 0xFFF5F5F7.toInt(),
        textSecondary = 0xFFA1A1AA.toInt(),
        textMuted = 0xFF63636B.toInt(),
        accent = 0xFFFF3B30.toInt(),
        accentSecondary = 0xFFE4E4E7.toInt(),
        success = 0xFFF5F5F7.toInt(),
        warning = 0xFFFF9F0A.toInt(),
        error = 0xFFFF3B30.toInt(),
        border = 0xFF27272B.toInt(),
        navBackground = 0xFF050506.toInt(),
        navActive = 0xFFFF3B30.toInt(),
        navInactive = 0xFF63636B.toInt(),
        cardCornerRadiusDp = 6f,
        buttonCornerRadiusDp = 4f,
        borderWidthDp = 1f,
        outerPaddingDp = 10f,
        widgetSpacingDp = 6f,
        widgetPaddingDp = 10f,
        showCardBorders = true,
        useTonalSurfaces = false,
        dotGridOverlay = true,
        graphStyle = "sharp_step",
        buttonStyle = "rect_hairline",
        navStyle = "underline_tabs",
        fontFamily = "monospace",
        monoFamily = "monospace",
        animationDurationMs = 140
    )

    private val all = mapOf(
        EXPRESSIVE_DARK_ID to expressiveDark,
        MONOCHROME_ID to monochrome
    )

    fun byId(id: String?): ThemeTokens = all[id] ?: expressiveDark

    fun nextThemeId(currentId: String): String {
        return if (currentId == EXPRESSIVE_DARK_ID) MONOCHROME_ID else EXPRESSIVE_DARK_ID
    }
}
