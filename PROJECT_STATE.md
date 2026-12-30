# DockPanel — Project State

**Current Branch:** `feature/session-08-functional-display` (base tag `v0.7.0` @ `927066d` on `main`)  
**Release Status:** Session 08 functional foundation verified; **`v0.8.0` tag held** pending macOS Accessibility & Screen Recording grants + live streaming/endurance validation.  
**Target Hardware:** Vivo 1609 (API 23, `1280×720` @ `61.02 Hz`, `Mali-T860`, **`OMX.MTK.VIDEO.DECODER.AVC`** `1920×1088`) + Mac mini M4 (`Mac16,10`, `macOS 26.5.2`, ARM64).

## Preserved & New Capabilities
- **7 independent multi-page design systems** + **30 screensavers** (all intact, `v0.7.0` tagged on `main`).
- **Core `v0.8.0` (`9.4 MB`):** `:8765` WS + `:8766` Studio API + **`:8767` dedicated binary H.264 stream**, `utilities` (Focus Pomodoro, Notes, Reminders, Open-Meteo Weather), `media` (Spotify/Apple Music provider), `permissions`, idle activation modes (`phone_idle`, `mac_idle`, `both`, `either`, `manual`, `disabled`), honest `fpsState`.
- **Android `v0.8.0` (`1.22 MB`, cold start `520 ms`):** `DisplayStreamClient.kt` (`OMX.MTK.VIDEO.DECODER.AVC` hardware decoder).
- **Studio `v0.8.0` (`4.2 MB` ARM64):** `DisplayManagerView` + `UtilitiesStudioView` + permission shortcuts.
- **Widget SDK (`sdk/`):** Manifest spec + 3 capability-restricted example widgets.
- **Git remotes:** None configured (awaiting user instruction before creating a private remote).

See [checkpoints/session-08/REPORT.md](file:///Users/aman/Projects/Personal/teli/checkpoints/session-08/REPORT.md) and [FUNCTIONAL_COMPLETION_MATRIX.md](file:///Users/aman/Projects/Personal/teli/checkpoints/session-08/FUNCTIONAL_COMPLETION_MATRIX.md).
