# DockPanel — Ambient Display Engine (`v0.7.0`)

## Architecture Overview
The Ambient Display subsystem (`android/app/src/main/java/com/dockpanel/android/ambient/`) runs as an independent presentation layer above `DashboardView` inside `MainActivity`, backed by `core/internal/ambient/manager.go` on macOS and controlled via `AmbientStudioView.swift` in DockPanel Studio.

It never replaces `DashboardView`, never recreates the `Activity`, and pauses any dashboard `LiquidGlassView` while a screensaver is active so there is never dual GPU contention on the Vivo 1609's Mali-T860.

## Explicit State Machine (`AmbientState`)
Defined in [AmbientModels.kt](file:///Users/aman/Projects/Personal/teli/android/app/src/main/java/com/dockpanel/android/ambient/AmbientModels.kt):
- `DASHBOARD_ACTIVE` — normal interactive dashboard.
- `DASHBOARD_IDLE` — defined in enum (reserved for future pre-dim transition).
- `SCREENSAVER_ENTERING` — defined in enum (reserved for fade-in transitions).
- `SCREENSAVER_ACTIVE` — either `CanvasScreensaverView` or `GLScreensaverView` running.
- `SCREENSAVER_EXITING` — defined in enum (reserved for fade-out transitions).
- `THERMAL_PROTECTION` — defined in enum; runtime guard currently triggers an automatic switch to lightweight `dot_matrix_clock` (`mono`) when battery temperature `>= thermalLimitC` (default `46.0°C`) and forces `eco` quality when `>= thermalWarnC` (default `42.0°C`).

## Dual Reusable Runners
- **`CanvasScreensaverView.kt`** — Single hardware-accelerated `View` hosting all 11 Canvas screensavers (`CanvasScreensaversA.kt` + `CanvasScreensaversB.kt`), plus optional top-right overlay (`none`, `clock`, `clock_cpu`, `clock_temp`).
- **`GLScreensaverView.kt`** — Single reusable `GLSurfaceView` (OpenGL ES 2.0, `RGBA8888`, `preserveEGLContextOnPause = true`) compiling all 5 GPU shaders once and rendering into a resolution-scaled offscreen FBO before blitting full-screen.

## Fast Return & Touch Routing
- Non-interactive savers exit immediately on tap (`exitOnTap = true`) restoring `DASHBOARD_ACTIVE` and previous brightness (if `nightDim` was enabled) with **1.5–2.0 ms** RPC stop latency and zero `Activity` recreation.
- Interactive savers (`zen_garden`, `fluid_dynamics`, `constellations`) pass touch coordinates to the simulation and exit on a top-edge tap (`y < 48 dp` on Canvas savers) or Studio `Stop`.

## Session 06.5 `ThemeOverviewRenderer.kt` Audit
Flagship landscape `system` page compositions in `ThemeOverviewRenderer.kt` are intentionally hardcoded bespoke Canvas art-direction routines to preserve the crafted S6.5 visuals; secondary, detail, and portrait pages remain fully editable through Studio's grid editor. Migrating the 7 bespoke overview compositions into editable declarative layout templates remains a dedicated future task.
