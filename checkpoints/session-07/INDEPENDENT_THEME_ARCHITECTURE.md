# Session 07 — Independent Theme Architecture

## Separation of Concerns
1. **Functional Data & Actions:** `DashboardState`, `ControlState`, `MetricsSnapshot`, registered action IDs, and `Focus` timer state remain identical across all 7 themes.
2. **Chrome & Navigation Geometry (`ThemeChrome.kt`):** Navigation placement (`LEFT_RAIL`, `TOP_STRIP`, `BOTTOM_FLOATING`, `BOTTOM_FULL`), status bar visibility, and motion language (`SPRING`, `OPTICAL`, `STEPPED`, `TACTILE_SNAP`, `TERMINAL_REDRAW`, `QUIET_FADE`, `CHOREOGRAPHED`) are decoupled from widget rendering.
3. **Overview Compositions (`ThemeOverviewRenderer.kt`):** 7 hand-crafted landscape System Overview compositions cleanly offset by `tb.content.left` for left-rail themes.
4. **Multi-Page Compositions (`ThemePageRenderer.kt`):** Independent theme-native layouts for `controls`, `media`, `focus`, `touchpad`, `cpu_detail`, `mem_detail`, `net_detail`, `storage_detail`, `gpu_detail`, and `diagnostics`.
5. **Studio Customization Preservation:** Setting `config.themeApplyMode = "appearance_only"` keeps the user's custom Studio grid widgets untouched and applies theme tokens only; `"recommended_layout"` activates the full independent theme product experience.
6. **Optical Surface Integration:** `ThemePageRenderer.computeGlassPanels(...)` feeds exact per-page lens rectangles to `LiquidGlassView` so real GLES 2.0 refraction works across every screen when Liquid Glass is active.
