# DockPanel — Audio Visualizer Status

## Current Implementation (`music_visualizer`)
- Located in [CanvasScreensaversB.kt](file:///Users/aman/Projects/Personal/teli/android/app/src/main/java/com/dockpanel/android/ambient/CanvasScreensaversB.kt).
- Supports 3 visual modes: `circular` (radial frequency bars), `bars`, and `oscilloscope`.
- **Honest Demo Labeling:** Because macOS system-audio loopback capture (e.g., ScreenCaptureKit / Core Audio tap) has not yet been implemented, the visualizer renders a deterministic synthetic wave and explicitly displays:
  - Center label: `DEMO WAVE`
  - Footer notice: `Mac audio capture not enabled`
- Never misrepresents synthetic animation as live Mac audio.

## Planned Integration (Session 08+)
- Add opt-in macOS ScreenCaptureKit or Core Audio process tap inside a native bridge (explicit Screen/System Audio Recording permission prompt).
- Compute compact 32-band FFT + RMS peak on the Mac and stream over `dockpanel.v1` binary frames (~20–30 Hz, droppable telemetry lane) with automatic fallback to `DEMO WAVE` when silent or unauthorized.
