# Session 08 — Media, Utilities, Actions & Audio Notes

- **Media (`core/internal/media/provider.go`):** Native Spotify & Apple Music metadata/control via timeout-guarded `osascript` (`1.5 s`), detecting `-1743` Automation permission denial honestly without crashing. Exposed at `GET /api/media` and `POST /api/media/cmd`.
- **Utilities (`core/internal/utilities/manager.go`):**
  - **Focus Pomodoro:** Server-authoritative end timestamp (`EndUnixMs`), Start/Pause/Reset/Skip, daily session counter, atomic `utilities.json` persistence (`go test -race` passed).
  - **Quick Notes & Reminders:** Full CRUD persisted locally in `utilities.json`.
  - **Weather:** Key-less **Open-Meteo** API with manual city/lat/lon, 15-min cache, honest offline/unconfigured states (zero fabricated temperatures).
- **Audio Visualization:** Live macOS system audio capture (ScreenCaptureKit / Core Audio tap) requires Screen & System Audio Recording permission (`CGPreflightScreenCaptureAccess() == false`). `music_visualizer` remains honestly labeled `DEMO WAVE`, `phosphor_scope` `SIGNAL: PROCEDURAL`.
- **Display Security:** Loopback-only `:8767` over serial-scoped `adb reverse`, zero cloud relay, zero automatic recording, explicit permission checks.
