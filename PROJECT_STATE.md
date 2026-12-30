# DockPanel — Project State

**Current Session:** Session 07 (`v0.7.0`) — **COMPLETE (awaiting user approval before Session 08)**  
**Target Android Device:** Vivo 1609 (Android 6.0 / API 23, Funtouch OS 3.0, MT6750 8×A53, `1280×720` @ 320 dpi, `Mali-T860` GLES 3.1, Serial `S8GYPJ6599999999`)  
**Target Host:** Apple Mac mini (`Mac16,10`, Apple M4 [4P+6E], 16 GB RAM, macOS 26.5.2, ARM64, `Aman’s Mac mini`)  

## Completed (Sessions 1–07)
- **Sessions 1–5:** Monorepo, `dockpanel.v1`, Go Core, API 23 Canvas engine, native cgo M4 metrics, Action/Macro engine, Touchpad, CSRF & `.studio-token` auth, modular macOS **DockPanel Studio**, Profiles (`.dockpanel`), Assets (SHA-256 dedup).
- **Session 6 (`d1dfd78`):** 7-theme architecture, `DotMatrixFont`, initial GLES 2.0 `LiquidGlassView`, Studio Theme Gallery.
- **Session 06.5 (`d197dfb`, `v0.6.1`):** Art-direction overhaul — 7 distinct bespoke landscape compositions (`ThemeOverviewRenderer.kt`), refined macOS Tahoe-style Liquid Glass (`twilight_silk`, `alpine_mist`, `dispersion=0.0` default), Studio Liquid Glass Material Laboratory.
- **Session 07 (`v0.7.0`):** **Premium Ambient Display Engine & 16 Screensavers** — 11 Canvas + 5 real GLES 2.0 shaders (single reusable `GLSurfaceView` w/ resolution-scaled FBO), explicit `AmbientState` state machine, phone + native public Core Graphics Mac idle detection (`CGEventSourceSecondsSinceLastEventType`), two-stage thermal guard (`42°C` eco / `46°C` fallback), night dimming, Go Core `core/internal/ambient` (`ambient.json` atomic persistence + authenticated REST endpoints), and **DockPanel Studio Ambient Display** gallery/editor.
- **Verified Metrics (`v0.7.0`):** APK **1.15 MB** (`1,208,827 B`, `+24 KB` vs S6.5), cold start **568 ms** (`WaitTime: 592 ms`), all 16 savers **45.2–64.2 MB PSS**, GLES 2.0 **26.3–64.9 FPS** (`1.1–1.7 ms`), Canvas **26.3–35.1 FPS**, stop RPC **1.5–2.0 ms**, 32-switch smoke test `+1.5 MB` PSS / `-0.6 MB` EGL / `26.0°C` unchanged, Go Core `8.7 MB`, Studio `3.7 MB`.

## Pending
- Grant macOS Accessibility permission to `dockpanel-core` for live Touchpad/shortcut/media-key injection (`AXIsProcessTrusted() == false`).
- 30–60 minute unattended endurance & thermal soak tests (ordinary dashboard, Liquid Glass, sustained GLES 2.0 screensaver).
- Live macOS system audio capture for `music_visualizer` (currently explicit `DEMO WAVE`).
- Optional variant reset when switching savers without specifying `variant` + luminance-aware overlay text on light screensavers (see [KNOWN_ISSUES.md](file:///Users/aman/Projects/Personal/teli/checkpoints/session-07/KNOWN_ISSUES.md)).

## Next Gate
Awaiting explicit user approval of Session 07 before starting **Session 08**.
