# Next Session Candidates (Post-Session 07)

> Do **not** begin Session 08 without explicit user approval.

## Recommended Session 07.1 / Pre-08 Quick Polish (Optional)
- Make `CanvasScreensaverView` ambient overlay contrast luminance-aware (fixes `flip_clock/ivory` white-on-cream readout).
- Reset `variant` to `meta.defaultVariant` on `screensaver_cmd` start when omitted or invalid for the target saver.
- Add top-edge / double-tap exit gesture for GLES interactive `fluid_dynamics`.
- Wire full `mac_idle` / `both` / `either` activation mode logic into `idleWatchdog` (using `macIdleSec` pushed from Core).
- Run unattended 30–60 min endurance + thermal soak tests across dashboard, Liquid Glass, and sustained GLES 2.0 screensavers.

## Planned Session 08 Scope
- Productivity widgets: Clocks, Pomodoro, notes, reminders, weather.
- Media integration (Apple Music / Spotify metadata + playback controls).
- Opt-in macOS audio capture (`music_visualizer` real FFT mode replacing `DEMO WAVE`).
- Rule-based automation engine & notification cards.
