package com.dockpanel.android.theme

/**
 * First-party DockPanel Theme Collection (7 distinct design systems + variants + legacy aliases).
 * Zero proprietary branding or redistributed system fonts.
 */
object ThemeCatalog {
    // 7 Canonical Theme IDs
    const val EXPRESSIVE_ID = "material3_expressive"
    const val LIQUID_GLASS_ID = "liquid_glass"
    const val NOTHING_OS_ID = "nothing_os"
    const val NEO_BRUTALISM_ID = "neo_brutalism"
    const val RETRO_TERMINAL_ID = "retro_terminal"
    const val MINIMAL_MONO_ID = "minimal_monochrome"
    const val MAXIMALISM_ID = "maximalism"

    // Legacy compatibility aliases
    const val EXPRESSIVE_DARK_ID = "expressive_dark"
    const val MONOCHROME_ID = "monochrome"

    // Variants
    const val EXPRESSIVE_LIGHT_ID = "material3_expressive_light"
    const val NOTHING_LIGHT_ID = "nothing_os_light"
    const val NEO_BRUTALISM_DARK_ID = "neo_brutalism_dark"
    const val TERMINAL_AMBER_ID = "retro_terminal_amber"
    const val TERMINAL_WHITE_ID = "retro_terminal_white"
    const val MINIMAL_CHARCOAL_ID = "minimal_monochrome_charcoal"
    const val MINIMAL_WHITE_ID = "minimal_monochrome_white"
    const val MAXIMALISM_MEMPHIS_ID = "maximalism_memphis"
    const val MAXIMALISM_EDITORIAL_ID = "maximalism_editorial"
    const val GLASS_OPTICAL_TEST_ID = "liquid_glass_optical_test"
    const val GLASS_HIGH_ID = "liquid_glass_high"
    const val GLASS_ECO_ID = "liquid_glass_eco"

    // 1. Material 3 Expressive (Dark) — Organic tonal surfaces, expressive radii & confident color
    val material3Expressive = ThemeTokens(
        id = EXPRESSIVE_ID,
        baseId = EXPRESSIVE_ID,
        name = "Material 3 Expressive",
        style = "expressive",
        variant = "dark",
        background = 0xFF131118.toInt(),
        surface = 0xFF211E2B.toInt(),
        surfaceElevated = 0xFF2E293B.toInt(),
        surfaceAccent = 0xFF273447.toInt(),
        textPrimary = 0xFFF7F2FA.toInt(),
        textSecondary = 0xFFCCC2DC.toInt(),
        textMuted = 0xFF938A9E.toInt(),
        accent = 0xFFD0BCFF.toInt(),
        accentSecondary = 0xFF8CD3FF.toInt(),
        success = 0xFF8EE5B6.toInt(),
        warning = 0xFFFFCF86.toInt(),
        error = 0xFFFFB4AB.toInt(),
        border = 0xFF3A3447.toInt(),
        navBackground = 0xFF1C1924.toInt(),
        navActive = 0xFF4F378B.toInt(),
        navInactive = 0xFF9E94AD.toInt(),
        cardCornerRadiusDp = 24f,
        buttonCornerRadiusDp = 20f,
        borderWidthDp = 0f,
        outerPaddingDp = 10f,
        widgetSpacingDp = 8f,
        widgetPaddingDp = 12f,
        showCardBorders = false,
        useTonalSurfaces = true,
        dotGridOverlay = false,
        graphStyle = "smooth_fill",
        buttonStyle = "pill",
        navStyle = "pill_bar",
        fontFamily = "sans-serif",
        monoFamily = "monospace",
        animationDurationMs = 240,
        cardPalette = intArrayOf(
            0xFF242038.toInt(), // lavender-slate
            0xFF1D2936.toInt(), // ocean-tonal
            0xFF202D2A.toInt(), // sage-tonal
            0xFF2D2430.toInt(), // plum-tonal
            0xFF2E261E.toInt()  // amber-tonal
        )
    )

    // 1b. Material 3 Expressive (Light)
    val material3ExpressiveLight = material3Expressive.copy(
        id = EXPRESSIVE_LIGHT_ID,
        variant = "light",
        name = "Expressive Light",
        background = 0xFFFAF5F0.toInt(),
        surface = 0xFFFFFFFF.toInt(),
        surfaceElevated = 0xFFEDE4F7.toInt(),
        surfaceAccent = 0xFFE2F1FF.toInt(),
        textPrimary = 0xFF1D1B20.toInt(),
        textSecondary = 0xFF49454F.toInt(),
        textMuted = 0xFF79747E.toInt(),
        accent = 0xFF6750A4.toInt(),
        accentSecondary = 0xFF006399.toInt(),
        success = 0xFF1B7A4B.toInt(),
        warning = 0xFFB25E09.toInt(),
        error = 0xFFB3261E.toInt(),
        border = 0xFFD9D0E3.toInt(),
        navBackground = 0xFFF2ECF8.toInt(),
        navActive = 0xFFD8C6FF.toInt(),
        navInactive = 0xFF6B6573.toInt(),
        cardPalette = intArrayOf(
            0xFFEDE4F7.toInt(),
            0xFFDDF0FF.toInt(),
            0xFFDCF5E7.toInt(),
            0xFFFCE4EC.toInt(),
            0xFFFFEED9.toInt()
        ),
        isLightTheme = true
    )

    // 2. Real Liquid Glass — Refined macOS Tahoe-inspired optical elegance (zero neon borders, dispersion off by default!)
    val liquidGlass = ThemeTokens(
        id = LIQUID_GLASS_ID,
        baseId = LIQUID_GLASS_ID,
        name = "Liquid Glass",
        style = "liquid_glass",
        variant = "twilight",
        background = 0x00000000,
        surface = 0x16FFFFFF,
        surfaceElevated = 0x26FFFFFF,
        surfaceAccent = 0x2AFFFFFF,
        textPrimary = 0xFFFFFFFF.toInt(),
        textSecondary = 0xD8EEF4FA.toInt(),
        textMuted = 0xA4CBD6E2.toInt(),
        accent = 0xFFE6F0FA.toInt(),
        accentSecondary = 0xFFB8CBE0.toInt(),
        success = 0xFF8BE2C3.toInt(),
        warning = 0xFFF7CE82.toInt(),
        error = 0xFFF29AA2.toInt(),
        border = 0x28FFFFFF,
        navBackground = 0x00000000,
        navActive = 0x2EFFFFFF,
        navInactive = 0xA8E0E8F2.toInt(),
        cardCornerRadiusDp = 22f,
        buttonCornerRadiusDp = 18f,
        borderWidthDp = 0f,
        outerPaddingDp = 12f,
        widgetSpacingDp = 10f,
        widgetPaddingDp = 12f,
        showCardBorders = false,
        useTonalSurfaces = true,
        dotGridOverlay = false,
        graphStyle = "smooth_fill",
        buttonStyle = "glass_pill",
        navStyle = "glass_bar",
        fontFamily = "sans-serif",
        monoFamily = "monospace",
        animationDurationMs = 220,
        glassEnabled = true,
        glassBackground = "twilight_silk",
        glassQuality = "balanced",
        glassRefraction = 0.028f,
        glassBlur = 1.9f,
        glassThickness = 0.28f,
        glassDispersion = 0.0f, // Zero rainbow neon artifacts in production!
        glassHighlight = 0.56f,
        glassOpacity = 0.14f
    )

    val liquidGlassHigh = liquidGlass.copy(
        id = GLASS_HIGH_ID,
        name = "Liquid Glass (Alpine Light)",
        variant = "alpine_mist",
        glassBackground = "alpine_mist",
        glassQuality = "high",
        glassRefraction = 0.032f,
        glassBlur = 2.1f,
        glassDispersion = 0.0f,
        glassHighlight = 0.68f,
        glassOpacity = 0.22f,
        textPrimary = 0xFF0E141C.toInt(),
        textSecondary = 0xFF334150.toInt(),
        textMuted = 0xFF5A6878.toInt(),
        navActive = 0x330E141C.toInt(),
        navInactive = 0x991C2630.toInt(),
        isLightTheme = true
    )

    val liquidGlassEco = liquidGlass.copy(
        id = GLASS_ECO_ID,
        name = "Liquid Glass (Eco Dusk)",
        variant = "eco",
        glassBackground = "sunset_prism",
        glassQuality = "eco",
        glassRefraction = 0.022f,
        glassBlur = 1.4f,
        glassDispersion = 0.0f,
        glassHighlight = 0.42f
    )

    val liquidGlassOpticalTest = liquidGlass.copy(
        id = GLASS_OPTICAL_TEST_ID,
        name = "Liquid Glass (Diagnostic Grid)",
        variant = "optical_test",
        glassBackground = "optical_grid",
        glassQuality = "high",
        glassRefraction = 0.060f,
        glassBlur = 0.55f,
        glassDispersion = 0.016f, // Enabled ONLY in developer optical test mode
        glassHighlight = 0.78f,
        glassOpacity = 0.10f
    )

    // 3. Nothing OS — Industrial Dot-Matrix instrumentation with signature red accent
    val nothingOs = ThemeTokens(
        id = NOTHING_OS_ID,
        baseId = NOTHING_OS_ID,
        name = "Nothing OS",
        style = "nothing",
        variant = "dark",
        background = 0xFF000000.toInt(),
        surface = 0xFF0C0C0E.toInt(),
        surfaceElevated = 0xFF1A1A1E.toInt(),
        surfaceAccent = 0xFF1E0809.toInt(),
        textPrimary = 0xFFFFFFFF.toInt(),
        textSecondary = 0xFFB0B0B8.toInt(),
        textMuted = 0xFF6B6B73.toInt(),
        accent = 0xFFD71921.toInt(),
        accentSecondary = 0xFFFFFFFF.toInt(),
        success = 0xFFFFFFFF.toInt(),
        warning = 0xFFFF9500.toInt(),
        error = 0xFFD71921.toInt(),
        border = 0xFF2B2B30.toInt(),
        navBackground = 0xFF050506.toInt(),
        navActive = 0xFFD71921.toInt(),
        navInactive = 0xFF6B6B73.toInt(),
        cardCornerRadiusDp = 12f,
        buttonCornerRadiusDp = 24f,
        borderWidthDp = 1f,
        outerPaddingDp = 10f,
        widgetSpacingDp = 7f,
        widgetPaddingDp = 11f,
        showCardBorders = true,
        useTonalSurfaces = false,
        dotGridOverlay = true,
        graphStyle = "dot_matrix",
        buttonStyle = "industrial_square",
        navStyle = "nothing_dots",
        fontFamily = "monospace",
        monoFamily = "monospace",
        animationDurationMs = 150,
        dotSizeDp = 1.9f,
        dotSpacingDp = 5.0f
    )

    // 3b. Nothing OS (Light)
    val nothingOsLight = nothingOs.copy(
        id = NOTHING_LIGHT_ID,
        name = "Nothing Light",
        variant = "light",
        background = 0xFFF2F2F2.toInt(),
        surface = 0xFFFFFFFF.toInt(),
        surfaceElevated = 0xFFE4E4E7.toInt(),
        surfaceAccent = 0xFFFFEAEA.toInt(),
        textPrimary = 0xFF0D0D0F.toInt(),
        textSecondary = 0xFF45454C.toInt(),
        textMuted = 0xFF7D7D85.toInt(),
        accent = 0xFFD71921.toInt(),
        accentSecondary = 0xFF0D0D0F.toInt(),
        success = 0xFF0D0D0F.toInt(),
        border = 0xFFD0D0D6.toInt(),
        navBackground = 0xFFE8E8EB.toInt(),
        navActive = 0xFFD71921.toInt(),
        navInactive = 0xFF707078.toInt(),
        isLightTheme = true
    )

    // 4. Neo Brutalism — Bold outlines, solid color blocks, hard offset shadows
    val neoBrutalism = ThemeTokens(
        id = NEO_BRUTALISM_ID,
        baseId = NEO_BRUTALISM_ID,
        name = "Neo Brutalism",
        style = "neo_brutalism",
        variant = "pop",
        background = 0xFFFFF6E5.toInt(),
        surface = 0xFFFFD84D.toInt(),
        surfaceElevated = 0xFFFFFFFF.toInt(),
        surfaceAccent = 0xFFC9B8FF.toInt(),
        textPrimary = 0xFF0A0A0A.toInt(),
        textSecondary = 0xFF222222.toInt(),
        textMuted = 0xFF444444.toInt(),
        accent = 0xFF0A0A0A.toInt(),
        accentSecondary = 0xFFFF5E5B.toInt(),
        success = 0xFF00A86B.toInt(),
        warning = 0xFFFF5E5B.toInt(),
        error = 0xFFD62828.toInt(),
        border = 0xFF000000.toInt(),
        navBackground = 0xFFFFF6E5.toInt(),
        navActive = 0xFFFFD84D.toInt(),
        navInactive = 0xFF333333.toInt(),
        cardCornerRadiusDp = 4f,
        buttonCornerRadiusDp = 2f,
        borderWidthDp = 2.4f,
        outerPaddingDp = 10f,
        widgetSpacingDp = 9f,
        widgetPaddingDp = 10f,
        showCardBorders = true,
        useTonalSurfaces = false,
        dotGridOverlay = false,
        graphStyle = "brutal_thick",
        buttonStyle = "brutal_shadow",
        navStyle = "brutal_tabs",
        fontFamily = "sans-serif",
        monoFamily = "monospace",
        animationDurationMs = 95,
        hardShadowOffsetDp = 4f,
        hardShadowColor = 0xFF000000.toInt(),
        cardPalette = intArrayOf(
            0xFFFFD84D.toInt(), // yellow
            0xFFC9B8FF.toInt(), // lavender
            0xFF7CF2B8.toInt(), // mint
            0xFF84D9FF.toInt(), // sky
            0xFFFF9A8B.toInt()  // coral
        ),
        isLightTheme = true
    )

    // 4b. Neo Brutalism (Acid Dark Palette)
    val neoBrutalismDark = neoBrutalism.copy(
        id = NEO_BRUTALISM_DARK_ID,
        name = "Neo Brutalism (Acid)",
        variant = "acid",
        background = 0xFF141414.toInt(),
        navBackground = 0xFF141414.toInt(),
        navActive = 0xFFC8FF00.toInt(),
        navInactive = 0xFFCCCCCC.toInt(),
        hardShadowColor = 0xFFFFFFFF.toInt(),
        border = 0xFF000000.toInt(),
        cardPalette = intArrayOf(
            0xFFC8FF00.toInt(),
            0xFFFF70A6.toInt(),
            0xFF70D6FF.toInt(),
            0xFFFFD670.toInt(),
            0xFFFF9770.toInt()
        ),
        isLightTheme = true // Card interiors are bright!
    )

    // 5. Retro Terminal — Authentic Green Phosphor CRT (zero Cyberpunk neon!)
    val retroTerminal = ThemeTokens(
        id = RETRO_TERMINAL_ID,
        baseId = RETRO_TERMINAL_ID,
        name = "Retro Terminal",
        style = "retro_terminal",
        variant = "green",
        background = 0xFF040A05.toInt(),
        surface = 0xFF07130A.toInt(),
        surfaceElevated = 0xFF0C1F11.toInt(),
        surfaceAccent = 0xFF0F2B16.toInt(),
        textPrimary = 0xFF42FF7B.toInt(),
        textSecondary = 0xFF2CC95C.toInt(),
        textMuted = 0xFF1E8A40.toInt(),
        accent = 0xFF42FF7B.toInt(),
        accentSecondary = 0xFF9BFFB8.toInt(),
        success = 0xFF42FF7B.toInt(),
        warning = 0xFFD6FF4A.toInt(),
        error = 0xFFFF5F56.toInt(),
        border = 0xFF26B853.toInt(),
        navBackground = 0xFF030804.toInt(),
        navActive = 0xFF42FF7B.toInt(),
        navInactive = 0xFF207A3B.toInt(),
        cardCornerRadiusDp = 0f,
        buttonCornerRadiusDp = 0f,
        borderWidthDp = 1.2f,
        outerPaddingDp = 8f,
        widgetSpacingDp = 6f,
        widgetPaddingDp = 9f,
        showCardBorders = true,
        useTonalSurfaces = false,
        dotGridOverlay = false,
        graphStyle = "ascii_bar",
        buttonStyle = "terminal_bracket",
        navStyle = "terminal_cmd",
        fontFamily = "monospace",
        monoFamily = "monospace",
        animationDurationMs = 80,
        scanlineAlpha = 32,
        glowIntensity = 0.25f
    )

    // 5b. Retro Terminal (Amber Phosphor)
    val retroTerminalAmber = retroTerminal.copy(
        id = TERMINAL_AMBER_ID,
        name = "Terminal Amber",
        variant = "amber",
        background = 0xFF0B0702.toInt(),
        surface = 0xFF140D04.toInt(),
        surfaceElevated = 0xFF211607.toInt(),
        surfaceAccent = 0xFF2E1E09.toInt(),
        textPrimary = 0xFFFFB627.toInt(),
        textSecondary = 0xFFD9921A.toInt(),
        textMuted = 0xFF94610F.toInt(),
        accent = 0xFFFFB627.toInt(),
        accentSecondary = 0xFFFFDA7B.toInt(),
        success = 0xFFFFB627.toInt(),
        warning = 0xFFFF7A18.toInt(),
        border = 0xFFBA7C12.toInt(),
        navBackground = 0xFF080501.toInt(),
        navActive = 0xFFFFB627.toInt(),
        navInactive = 0xFF7D530C.toInt()
    )

    // 5c. Retro Terminal (White Phosphor)
    val retroTerminalWhite = retroTerminal.copy(
        id = TERMINAL_WHITE_ID,
        name = "Terminal White",
        variant = "white",
        background = 0xFF090A0B.toInt(),
        surface = 0xFF101214.toInt(),
        surfaceElevated = 0xFF1A1E21.toInt(),
        surfaceAccent = 0xFF23282C.toInt(),
        textPrimary = 0xFFEBF0EE.toInt(),
        textSecondary = 0xFFB0BAB6.toInt(),
        textMuted = 0xFF6D7673.toInt(),
        accent = 0xFFEBF0EE.toInt(),
        accentSecondary = 0xFFB8C4BF.toInt(),
        success = 0xFFEBF0EE.toInt(),
        border = 0xFF6A7370.toInt(),
        navBackground = 0xFF060708.toInt(),
        navActive = 0xFFEBF0EE.toInt(),
        navInactive = 0xFF5A6360.toInt()
    )

    // 6. Minimal Monochrome — Ultra-clean typography-led Swiss design (ZERO dots, ZERO borders, ZERO noise)
    val minimalMonochrome = ThemeTokens(
        id = MINIMAL_MONO_ID,
        baseId = MINIMAL_MONO_ID,
        name = "Minimal Monochrome",
        style = "minimal",
        variant = "black",
        background = 0xFF000000.toInt(),
        surface = 0xFF000000.toInt(),
        surfaceElevated = 0xFF121212.toInt(),
        surfaceAccent = 0xFF0E0E0E.toInt(),
        textPrimary = 0xFFFFFFFF.toInt(),
        textSecondary = 0xFF9E9E9E.toInt(),
        textMuted = 0xFF5C5C5C.toInt(),
        accent = 0xFFFFFFFF.toInt(),
        accentSecondary = 0xFFBDBDBD.toInt(),
        success = 0xFFE0E0E0.toInt(),
        warning = 0xFFBDBDBD.toInt(),
        error = 0xFFFFFFFF.toInt(),
        border = 0xFF262626.toInt(),
        navBackground = 0xFF000000.toInt(),
        navActive = 0xFFFFFFFF.toInt(),
        navInactive = 0xFF5C5C5C.toInt(),
        cardCornerRadiusDp = 0f,
        buttonCornerRadiusDp = 2f,
        borderWidthDp = 0f,
        outerPaddingDp = 14f,
        widgetSpacingDp = 12f,
        widgetPaddingDp = 8f,
        showCardBorders = false,
        useTonalSurfaces = false,
        dotGridOverlay = false,
        graphStyle = "minimal_thin",
        buttonStyle = "rect_hairline",
        navStyle = "minimal_text",
        fontFamily = "sans-serif-light",
        monoFamily = "sans-serif",
        animationDurationMs = 120
    )

    val minimalCharcoal = minimalMonochrome.copy(
        id = MINIMAL_CHARCOAL_ID,
        name = "Minimal Charcoal",
        variant = "charcoal",
        background = 0xFF141416.toInt(),
        surface = 0xFF141416.toInt(),
        surfaceElevated = 0xFF202024.toInt(),
        border = 0xFF2E2E32.toInt(),
        navBackground = 0xFF141416.toInt()
    )

    val minimalWhite = minimalMonochrome.copy(
        id = MINIMAL_WHITE_ID,
        name = "Minimal Paper White",
        variant = "white",
        background = 0xFFFFFFFF.toInt(),
        surface = 0xFFFFFFFF.toInt(),
        surfaceElevated = 0xFFF2F2F2.toInt(),
        textPrimary = 0xFF111111.toInt(),
        textSecondary = 0xFF555555.toInt(),
        textMuted = 0xFF8C8C8C.toInt(),
        accent = 0xFF111111.toInt(),
        accentSecondary = 0xFF444444.toInt(),
        success = 0xFF111111.toInt(),
        warning = 0xFF444444.toInt(),
        error = 0xFF111111.toInt(),
        border = 0xFFE0E0E0.toInt(),
        navBackground = 0xFFFFFFFF.toInt(),
        navActive = 0xFF111111.toInt(),
        navInactive = 0xFF9E9E9E.toInt(),
        isLightTheme = true
    )

    // 7. Maximalism — Composed Pop Art / Memphis / Editorial poster graphics
    val maximalism = ThemeTokens(
        id = MAXIMALISM_ID,
        baseId = MAXIMALISM_ID,
        name = "Maximalism",
        style = "maximalism",
        variant = "pop_art",
        background = 0xFF1E3AFF.toInt(),
        surface = 0xFFFFF4D6.toInt(),
        surfaceElevated = 0xFFFFFFFF.toInt(),
        surfaceAccent = 0xFFFF2E93.toInt(),
        textPrimary = 0xFF0B0B10.toInt(),
        textSecondary = 0xFF2A2A35.toInt(),
        textMuted = 0xFF525266.toInt(),
        accent = 0xFFFF2E93.toInt(),
        accentSecondary = 0xFF1E3AFF.toInt(),
        success = 0xFF00B86B.toInt(),
        warning = 0xFFFF6B00.toInt(),
        error = 0xFFFF2E93.toInt(),
        border = 0xFF0B0B10.toInt(),
        navBackground = 0xFF0B0B10.toInt(),
        navActive = 0xFFC8FF00.toInt(),
        navInactive = 0xFFFFFFFF.toInt(),
        cardCornerRadiusDp = 16f,
        buttonCornerRadiusDp = 12f,
        borderWidthDp = 2.6f,
        outerPaddingDp = 10f,
        widgetSpacingDp = 8f,
        widgetPaddingDp = 10f,
        showCardBorders = true,
        useTonalSurfaces = false,
        dotGridOverlay = false,
        graphStyle = "maximal_bold",
        buttonStyle = "maximal_block",
        navStyle = "maximal_blocks",
        fontFamily = "sans-serif",
        monoFamily = "monospace",
        animationDurationMs = 190,
        hardShadowOffsetDp = 3.5f,
        hardShadowColor = 0xFFFF2E93.toInt(),
        patternStyle = "memphis",
        patternDensity = 0.6f,
        cardPalette = intArrayOf(
            0xFFFFF4D6.toInt(), // warm cream
            0xFFC8FF00.toInt(), // acid green
            0xFFFF90E8.toInt(), // pop pink
            0xFF9BF6FF.toInt(), // electric cyan
            0xFFFFC857.toInt()  // tangerine gold
        ),
        isLightTheme = true
    )

    val maximalismMemphis = maximalism.copy(
        id = MAXIMALISM_MEMPHIS_ID,
        name = "Maximalism (Memphis)",
        variant = "memphis",
        background = 0xFFFF6B00.toInt(),
        hardShadowColor = 0xFF1E3AFF.toInt(),
        patternStyle = "stripes",
        cardPalette = intArrayOf(
            0xFFFFF4D6.toInt(),
            0xFFA0E7E5.toInt(),
            0xFFFFB5E8.toInt(),
            0xFFCAFFBF.toInt(),
            0xFFBDB2FF.toInt()
        )
    )

    val maximalismEditorial = maximalism.copy(
        id = MAXIMALISM_EDITORIAL_ID,
        name = "Maximalism (Editorial)",
        variant = "editorial",
        background = 0xFF120C1F.toInt(),
        hardShadowColor = 0xFFC8FF00.toInt(),
        patternStyle = "checker",
        patternDensity = 0.4f,
        cardPalette = intArrayOf(
            0xFFFFF4D6.toInt(),
            0xFFFFE5EC.toInt(),
            0xFFE2F0CB.toInt(),
            0xFFFFDFD3.toInt(),
            0xFFD8E2DC.toInt()
        )
    )

    // Backward-compatible property references for existing callers
    val expressiveDark: ThemeTokens get() = material3Expressive
    val monochrome: ThemeTokens get() = minimalMonochrome

    private val all = mapOf(
        EXPRESSIVE_ID to material3Expressive,
        EXPRESSIVE_DARK_ID to material3Expressive,
        EXPRESSIVE_LIGHT_ID to material3ExpressiveLight,
        LIQUID_GLASS_ID to liquidGlass,
        GLASS_HIGH_ID to liquidGlassHigh,
        GLASS_ECO_ID to liquidGlassEco,
        GLASS_OPTICAL_TEST_ID to liquidGlassOpticalTest,
        NOTHING_OS_ID to nothingOs,
        NOTHING_LIGHT_ID to nothingOsLight,
        NEO_BRUTALISM_ID to neoBrutalism,
        NEO_BRUTALISM_DARK_ID to neoBrutalismDark,
        RETRO_TERMINAL_ID to retroTerminal,
        TERMINAL_AMBER_ID to retroTerminalAmber,
        TERMINAL_WHITE_ID to retroTerminalWhite,
        MINIMAL_MONO_ID to minimalMonochrome,
        MONOCHROME_ID to minimalMonochrome,
        MINIMAL_CHARCOAL_ID to minimalCharcoal,
        MINIMAL_WHITE_ID to minimalWhite,
        MAXIMALISM_ID to maximalism,
        MAXIMALISM_MEMPHIS_ID to maximalismMemphis,
        MAXIMALISM_EDITORIAL_ID to maximalismEditorial
    )

    val primarySevenOrder = listOf(
        EXPRESSIVE_ID,
        LIQUID_GLASS_ID,
        NOTHING_OS_ID,
        NEO_BRUTALISM_ID,
        RETRO_TERMINAL_ID,
        MINIMAL_MONO_ID,
        MAXIMALISM_ID
    )

    fun byId(id: String?): ThemeTokens = all[id] ?: material3Expressive

    fun nextThemeId(currentId: String): String {
        val base = byId(currentId).baseId
        val idx = primarySevenOrder.indexOf(base)
        return if (idx < 0) EXPRESSIVE_ID else primarySevenOrder[(idx + 1) % primarySevenOrder.size]
    }
}
