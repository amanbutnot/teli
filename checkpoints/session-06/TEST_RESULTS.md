# Session 06 Test Results

| Test | Method | Result |
|---|---|---|
| Android APK `v0.6.0` build + v1/v2 signing | `./scripts/build-android.sh` + `apksigner verify` | **PASS** (`1,192,057 B` / `1.14 MB`, v1=true, v2=true) |
| Go Core `v0.6.0` tests & build | `./scripts/build-core.sh` | **PASS** (all packages pass w/ `-race`) |
| macOS Studio `v0.6.0` release build | `./scripts/build-macos.sh` | **PASS** (`21.12 s`, 0 errors, 0 warnings) |
| Live Core v0.6.0 ↔ Vivo v0.6.0 WS sync | `GET /api/status` | **PASS** (`core=0.6.0 connected=True app=0.6.0`) |
| GLES 2.0 shader compile on Mali-T860 | Live `LiquidGlassView` execution | **PASS** (all 3 shaders compiled & rendered real refraction) |
| Optical refraction proof (`optical_grid`) | `04-liquid-glass-optical-test.png` | **PASS** (straight lines & orbs bend with RGB edge dispersion) |
| All 7 themes + key variants on Vivo | 17 real PNG captures (`01`–`14`) | **PASS** (visually verified after `drawBarChart` & toast fixes) |
| Live theme switching recording | `adb screenrecord` (`theme-switching-demo.mp4`) | **PASS** (`3.1 MB`) |
| Per-theme memory (`dumpsys meminfo`) | `benchmarks/per-theme-mem.txt` | **PASS** (`50.4–65.0 MB` ordinary; `51.0–57.5 MB` Liquid Glass) |
| 50-consecutive-theme-switch test | Python churn loop (140 ms interval) | **MEASURED** (`60.3 MB → 71.9 MB`, `+11.3 MB` transient GL pool; EGL stable `4.7 MB`) |
| 30-min endurance (ordinary + Liquid Glass) | `./scripts/run-endurance-test.sh 30` | **PENDING** (not run in this session) |
| Accessibility-dependent controls | `AXIsProcessTrusted() == false` | **PENDING** (awaits user Accessibility grant) |
