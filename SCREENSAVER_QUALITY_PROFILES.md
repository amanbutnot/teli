# DockPanel — Screensaver Quality Profiles

Targeted for **Vivo 1609** (MediaTek MT6750, Mali-T860 GPU, `1280×720` @ 320 dpi, ~61 Hz).

| Profile | GLES 2.0 Internal FBO Scale | GLES Render Size (1280×720) | Canvas Frame Interval | Target FPS |
|---|---|---|---|---|
| `eco` | `0.45×` | `576×324` | `66 ms` | ~15 FPS |
| `balanced` (default) | `0.65×` | `832×468` | `33 ms` | ~30 FPS |
| `high` | `0.85×` | `1088×612` | `22 ms` | ~45 FPS |
| `auto` | Falls back to `balanced` (`eco` when `batteryTempC >= thermalWarnC`) | Dynamic | Dynamic | Adaptive |

## Measured Balanced-Profile Results (Vivo 1609)
- **GLES 2.0 (`832×468` → bilinear blit):** `26.3 FPS` (`rain_on_glass`) to **`64.9 FPS`** (`fluid_dynamics`), `1.1–1.7 ms` submit time, `55.9–64.2 MB` total PSS, `8.8–9.4 MB` EGL mtrack.
- **Canvas:** `26.3 FPS` (`generative_art`) to `35.1 FPS` (`dot_matrix_clock`), `45.2–59.6 MB` total PSS, `4.1–4.7 MB` EGL mtrack.
- All 16 measured at `25.0°C` battery temperature (and `26.0°C` unchanged across the 32-switch smoke test).
