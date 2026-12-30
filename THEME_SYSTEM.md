# DockPanel Theme System (`v0.6.0`)

DockPanel ships **7 genuinely distinct first-party design systems** rendered through a hybrid **Native Canvas + Optional OpenGL ES 2.0** pipeline (`android/app/src/main/java/com/dockpanel/android/theme/`).

## Design Principles

- **Zero proprietary assets or fonts** — original 5×7 dot-matrix vector engine (`DotMatrixFont.kt`), Android system fonts, and procedural Canvas/GLSL patterns.
- **Not a recolor switcher** — each theme alters geometry, typography, borders, shadows, chart types, navigation treatment, background decoration, and (for Liquid Glass) real-time GPU optics.
- **3-tier inheritance** — `Global Theme → Page Override → Widget Override`, cached per key in `ThemeResolver.kt`.
- **Legacy migration** — `expressive_dark` aliases cleanly to `material3_expressive`; `monochrome` aliases cleanly to `minimal_monochrome`. Cyberpunk HUD has been removed from the planned collection.

## Token Categories (`ThemeTokens.kt`)

| Category | Key Fields |
|---|---|
| Colors | `background`, `surface`, `surfaceElevated`, `surfaceAccent`, `textPrimary`, `textSecondary`, `textMuted`, `accent`, `accentSecondary`, `success`, `warning`, `error`, `border`, `navBackground`, `navActive`, `navInactive`, `cardPalette` |
| Geometry | `cardCornerRadiusDp`, `buttonCornerRadiusDp`, `borderWidthDp`, `outerPaddingDp`, `widgetSpacingDp`, `widgetPaddingDp`, `hardShadowOffsetDp`, `hardShadowColor` |
| Rendering Styles | `style`, `graphStyle`, `buttonStyle`, `navStyle`, `patternStyle`, `patternDensity`, `scanlineAlpha`, `glowIntensity`, `dotSizeDp`, `dotSpacingDp` |
| Optical Glass | `glassEnabled`, `glassBackground`, `glassQuality`, `glassRefraction`, `glassBlur`, `glassThickness`, `glassDispersion`, `glassHighlight`, `glassOpacity` |
| Metadata | `id`, `baseId`, `name`, `variant`, `isLightTheme`, `animationDurationMs` |
