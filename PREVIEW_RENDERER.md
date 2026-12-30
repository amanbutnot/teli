# DockPanel Preview Renderer Parity (`v0.5.0`)

`PreviewCanvasView.swift` mirrors the exact deterministic logical-dp layout algorithm in `android/app/src/main/java/com/dockpanel/android/layout/LayoutEngine.kt`.

## Shared Geometry Specification

| Parameter | Landscape (`12×6`) | Portrait (`6×10`) |
|---|---|---|
| Logical canvas | `640 × 360 dp` | `360 × 640 dp` |
| Status bar height | `26 dp` | `28 dp` |
| Nav bar height (normal / compact) | `44 dp` / `36 dp` | `48 dp` / `36 dp` |
| Content top offset | `statusH + 4 dp` | `statusH + 4 dp` |
| Content bottom offset | `height - navH - 6 dp` | `height - navH - 6 dp` |
| Outer padding (`Expressive Dark` / `Monochrome`) | `10 dp` / `10 dp` | `10 dp` / `10 dp` |
| Widget gap (`Expressive Dark` / `Monochrome`) | `7 dp` / `6 dp` | `7 dp` / `6 dp` |
| Card corner radius | `18 dp` / `6 dp` | `18 dp` / `6 dp` |

## Preview Modes

- **Live** — Displays real-time Apple Silicon M4 metrics from `GET /api/metrics`.
- **Sample** — Displays explicitly labeled sample values with an orange banner so sample data is never mistaken for live telemetry.
- **Offline** — Displays unavailable (`—`) / `OFFLINE` states with red status dot.
- **Stale** — Displays `STALE` badges with warning status dot.

## Known Platform-Specific Differences

- Text metrics differ slightly between macOS SF Pro / SF Mono and Android 6 Roboto / Droid Sans Mono (typically `< 1–2 dp` in baseline alignment).
- Chart curves on Android (`Primitives.kt`) use Canvas cubic path smoothing (`smooth_fill`) or sharp step lines (`sharp_step`), while the Studio preview draws a simplified sparkline placeholder for fast interactive dragging.
- On-demand **Capture Device Screenshot** inside **Device Manager** allows exact visual verification against the real Vivo 1609 framebuffer without polling.
