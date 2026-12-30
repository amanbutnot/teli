# Session 07 — Test Results

## Automated Unit & Build Checks
- `go test -race ./...`: **PASS** (including `core/internal/ambient/manager_test.go`: 16-entry catalog, validation rejections, atomic JSON persistence round-trip).
- Go Core build (`core/bin/dockpanel-core`, `8.7 MB` / `9,107,042 B`): **PASS** (benign Xcode 26 `LC_DYSYMTAB` / duplicate `-lobjc` linker warnings).
- Android APK (`releases/DockPanel-Android.apk`, `1,208,827 B`, v1+v2 signed): **PASS** (0 errors, 0 warnings).
- macOS Studio (`releases/DockPanel-Studio.app`, `3.7 MB` ARM64, ad-hoc signed, `9.24 s`): **PASS** (0 errors, 0 warnings).

## Live Device Tests (Vivo 1609, `S8GYPJ6599999999`, `1280×720` @ 320 dpi)
All 16 screensavers launched via authenticated Core REST API, benchmarked, and visually captured:
- Full raw benchmark log: [per-screensaver.txt](file:///Users/aman/Projects/Personal/teli/checkpoints/session-07/benchmarks/per-screensaver.txt)
- 4×4 contact sheet inspected: [16-screensaver-contact-sheet.png](file:///Users/aman/Projects/Personal/teli/checkpoints/session-07/screenshots/16-screensaver-contact-sheet.png)
- Variant/overlay inspection: [17-flip-clock-ivory-overlay.png](file:///Users/aman/Projects/Personal/teli/checkpoints/session-07/screenshots/17-flip-clock-ivory-overlay.png) (flagged white-on-ivory contrast issue in `KNOWN_ISSUES.md`).
- Individual inspections confirmed: `09-dvd-bounce.png`, `10-constellations.png`, `13-music-visualizer.png` (`DEMO WAVE` + `Mac audio capture not enabled`).
- Live 12 s showcase recording: [s07-screensavers-showcase.mp4](file:///Users/aman/Projects/Personal/teli/checkpoints/session-07/recordings/s07-screensavers-showcase.mp4) (`3,001,415 B`, stop RPC `2.0 ms`).
- **32-switch stress smoke test** (2 full cycles × 16 savers, `9.72 s`):
  - Before: PSS `69,440 KB` (`67.8 MB`), EGL `4,800 KB` (`4.7 MB`), GL `25,472 KB` (`24.9 MB`), Battery `26.0°C`, `macIdleSec: 0.007 s`
  - After: PSS `71,021 KB` (`69.4 MB`, `+1.5 MB`), EGL `4,200 KB` (`4.1 MB`, `-0.6 MB`), GL `29,264 KB` (`28.6 MB`), Battery `26.0°C`, `macIdleSec: 3.65 s`
  - Stop RPC latency: **`1.5 ms`**
  - Final state: `active: false`, `state: DASHBOARD_ACTIVE`, `thermalGuard: false`

## Not Run / Pending
- **30–60 minute unattended endurance soak tests** (ordinary dashboard, Liquid Glass, sustained `liquid_metal` / `rain_on_glass`): **PENDING**.
- **Thermal guard live trigger (`>= 42°C` / `>= 46°C`)**: **NOT TRIGGERED** (device stayed cool at `25.0–26.0°C`).
- **Live macOS Accessibility cursor/shortcut verification**: **PENDING** (`AXIsProcessTrusted() == false` from Session 04–06.5).
