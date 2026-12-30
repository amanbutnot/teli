# Session 07 — Known Issues & Honest Limitations

1. **White overlay text on light screensaver backgrounds (Minor Visual):**
   - Verified in [17-flip-clock-ivory-overlay.png](file:///Users/aman/Projects/Personal/teli/checkpoints/session-07/screenshots/17-flip-clock-ivory-overlay.png): `CanvasScreensaverView.kt` draws the top-right ambient overlay (`23:31 · CPU 18%`) using fixed `0x99FFFFFF` which is low-contrast against light variants (`flip_clock/ivory`, `flip_clock/white`, `zen_garden/warm_sand`, `generative_art/editorial`). Fix: choose dark ink or a subtle translucent backdrop pill when the active variant is light.
2. **Variant carryover when starting a saver without an explicit `variant` (Minor Bug):**
   - Observed in the 32-switch smoke test: calling `POST /api/screensavers/start` with `{"id": "generative_art"}` and no `variant` retained the previous `currentVariant: "red_led"` from `dot_matrix_clock` (harmlessly falls back to default palette, but reported state is inaccurate). Fix: resolve `variant` against the target saver's default when omitted.
3. **Android-side `activationMode` enforcement:**
   - Schema & Studio expose `phone_idle`, `mac_idle`, `both`, `either`, and `manual`, and live `macIdleSec` is reported accurately via `CGEventSourceSecondsSinceLastEventType`, but Android's `idleWatchdog` currently enforces only `phone_idle`.
4. **Honest procedural / demo scope:**
   - `music_visualizer` renders `DEMO WAVE` (`Mac audio capture not enabled`) — no live macOS audio tap yet.
   - `earth` is procedural FBM (not live satellite imagery / cloud cover).
   - `fluid_dynamics` is multi-octave curl-noise (procedural approximation, not full Navier-Stokes grid solver).
5. **Interactive saver exit gesture:**
   - Canvas interactive savers (`zen_garden`, `constellations`) exit cleanly on a top-edge tap (`y < 48 dp`). GLES interactive saver (`fluid_dynamics`) currently relies on Studio `Stop` rather than a dedicated gesture handler.
6. **Hardcoded S6.5 landscape `system` overview compositions:**
   - Audited `ThemeOverviewRenderer.kt`: bespoke landscape overview layouts are intentionally hardcoded Canvas art-direction routines; secondary, detail, and portrait pages remain editable in Studio's grid editor.
7. **Outstanding prior-session items:**
   - macOS **Accessibility permission** (`AXIsProcessTrusted() == false`) still requires user grant to verify live Touchpad cursor movement, shortcuts, and media keys.
   - **30–60 minute unattended endurance & thermal soak tests** remain pending.
