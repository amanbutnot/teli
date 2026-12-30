# DockPanel Studio — Ambient Display Editor (`v0.7.0`)

Implemented in [AmbientStudioView.swift](file:///Users/aman/Projects/Personal/teli/macos/DockPanelStudio/Sources/DockPanelStudio/AmbientStudioView.swift) and integrated into DockPanel Studio's main sidebar (`Ambient Display`).

## Features
- **16-Screensaver Gallery:** Category filter (`All`, `Lightweight`, `Moderate`, `GPU`), renderer badges (`CANVAS` / `GLES2`), interactive tag, and per-saver variant selector buttons.
- **Live Playback Controls:** `Prev`, `Start`, `Stop`, and `Next` triggering authenticated `POST /api/screensavers/{start,stop,step}` calls to Go Core (`X-DockPanel-Token`).
- **Live Device Telemetry Readout:** Displays active state, current screensaver/variant, measured FPS, frame submit ms, Vivo battery temperature, and live Mac idle seconds (`CGEventSourceSecondsSinceLastEventType`).
- **Settings Inspector:** Idle auto-start toggle & timeout, quality profile (`eco` / `balanced` / `high` / `auto`), ambient overlay (`none` / `clock` / `clock_cpu` / `clock_temp`), custom `hello` greeting text, `generative_art` seed, and night dimming controls persisted atomically to `ambient.json`.
