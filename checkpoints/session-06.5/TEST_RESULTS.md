# Session 06.5 Test Results

| Check | Result |
|---|---|
| Android `v0.6.1` build (`build-android.sh`) | **PASS** (`1,184,530 B` / `1.13 MB`, 7 s incremental) |
| macOS Studio `v0.6.1` release build (`build-macos.sh`) | **PASS** (`9.19 s`, 0 errors, 0 warnings) |
| Live install on Vivo 1609 (no data wipe) | **PASS** (`TotalTime: 571 ms`, `WaitTime: 620 ms`) |
| Pass 1 + Pass 2 visual inspection of all 7 themes | **PASS** (all 4 surgical Pass 2 fixes verified in screenshots) |
| `Liquid Glass` Tahoe default (no neon borders, `dispersion=0.0`) | **PASS** (`02-liquid-glass-tahoe.png`, `02b-liquid-glass-alpine.png`) |
| Diagnostic `optical_grid` refraction still works | **PASS** (`02c-liquid-glass-diagnostic.png`, strictly diagnostic only) |
| Per-theme memory (`dumpsys meminfo`, all 7 themes) | **PASS** (`57.0–59.8 MB` total PSS, EGL `4.1–4.7 MB`) |
| 7-theme contact sheet & before-after PNG | **PASS** (`615 KB`, `887 KB`, real Vivo frames) |
| Live 7-theme demo recording | **PASS** (`1.6 MB` MP4) |
| 30-min unattended endurance soak (ordinary & Liquid Glass) | **PENDING** (not run in this session) |
| Accessibility-dependent controls | **PENDING** (`AXIsProcessTrusted() == false`) |
