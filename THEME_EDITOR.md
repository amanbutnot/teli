# DockPanel Theme Editor & Inheritance (`v0.5.0`)

DockPanel uses a **3-tier inheritance model** shared across Android (`ThemeResolver.kt`) and macOS Studio (`ThemeModels.swift`):

1. **Global Theme** (`config.activeThemeId`: `expressive_dark` or `monochrome`)
2. **Page Theme Overrides** (`page.themeOverrides`)
3. **Widget Theme Overrides** (`widget.themeOverrides`)

## Supported Override Tokens

- `background` (hex color, e.g. `#12101A`)
- `surface` (hex color)
- `textPrimary` / `textSecondary` (hex color)
- `accent` (hex color, e.g. `#C4B5FD`)
- `border` (hex color)
- `cardCornerRadiusDp` (number, `0–28 dp`)
- `borderWidthDp` (number)
- `dotGridOverlay` (boolean)

## Inspector Inheritance UX

- Every overridable token clearly shows **Inherited** vs **Overridden**.
- Individual tokens provide a **Reset** button to revert back to the parent tier without flattening the config.
- **Reset All Widget Overrides** and **Reset Page Overrides** clear entire override maps atomically.

## Live Verification (Session 05)

Screenshot `checkpoints/session-05/screenshots/03-custom-override-page.png` confirms live deployment of:
- Page override: `accent: "#C4B5FD"`, `background: "#12101A"`
- Widget override on `M4 LAB CPU`: `accent: "#C4B5FD"`, `cardCornerRadiusDp: 24`

Delivered to Vivo 1609 in `~5 ms` without reinstalling the APK.

Full 7-theme expansion (`Liquid Glass`, `Nothing OS`, `Neo Brutalism`, `Retro Terminal`, `Cyberpunk HUD`, etc.) remains scheduled for **Session 6**.
