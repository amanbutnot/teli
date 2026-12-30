# DockPanel — Thermal Protection

Because the Vivo 1609 stays permanently USB-powered on a desk stand, battery temperature is continuously monitored via Android's `ACTION_BATTERY_CHANGED` telemetry (`latestBatTempC`).

## Two-Stage Guard (`MainActivity.kt`)
1. **Warning Threshold (`thermalWarnC`, default `42.0°C`):**
   - Automatically overrides requested quality profile to `eco` (`0.45×` GLES FBO / `66 ms` Canvas interval) when entering a screensaver.
2. **Limit Threshold (`thermalLimitC`, default `46.0°C`):**
   - Checked every `2000 ms` inside `idleWatchdog` while `SCREENSAVER_ACTIVE`.
   - Sets `thermalGuard = true` in reported `screensaver_state` and switches to the ultra-lightweight `dot_matrix_clock` (`mono`).

## Verified Ambient Thermals (Session 07)
- Individual benchmark sweep (16 screensavers): constant **`25.0°C`** across all 16 captures.
- 32-switch rapid stress smoke test (2 full cycles, `9.72 s`): **`26.0°C` → `26.0°C`** (`+0.0°C`).
- Note: Multi-hour sustained thermal soak testing under `liquid_metal` / `rain_on_glass` remains **pending** before v1.0 release.
