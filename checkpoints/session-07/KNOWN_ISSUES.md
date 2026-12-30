# Session 07 Revised — Known Issues & Honest Limitations

1. **Mali-T860 `GL mtrack` growth across extended theme/saver switching:**
   - Observed during sequential 14-signature capture: `EGL mtrack` stayed cleanly flat (`4.1 MB` Canvas / `8.8–9.4 MB` GLES 2.0), while `GL mtrack` climbed from `22.4 MB` → `38.8 MB` (PSS `56.0` → `74.5 MB`, well under `110 MB`). Likely HWUI/Mali driver shader/display-list cache accumulation; warrants dedicated profiling during the unattended endurance soak test.
2. **Initial `glass_orbits` state ping reports `0.0 FPS`:**
   - Switching into a GLES saver fires an immediate `sendScreensaverState` before the first 2 s watchdog tick reports the real steady-state FPS (`65.4 FPS` confirmed at `t = 4.5 s`).
3. **Honest procedural / demo scope:**
   - `music_visualizer` renders `DEMO WAVE` (`Mac audio capture not enabled`).
   - `phosphor_scope` renders `SIGNAL: PROCEDURAL`.
   - `ghost_terminal` explicitly labels itself `[SIMULATION / READOUT]` / `NO COMMANDS EXECUTED`.
   - `earth` is procedural FBM; `fluid_dynamics` is curl-noise approximation.
4. **Prior-session pending items:**
   - macOS **Accessibility permission** (`AXIsProcessTrusted() == false`) still awaits user grant to verify live Touchpad cursor movement, keyboard shortcuts, and media keys.
   - **30–60 minute unattended endurance & thermal soak tests** remain pending.
   - Full `mac_idle` / `both` / `either` auto-triggering inside Android `idleWatchdog` remains pending (live `macIdleSec` is reported accurately to Core & Studio).
