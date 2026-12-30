# Next Session: Session 07 — Screensaver Engine & 16 Animated Screensavers

Do **not** start Session 7 until the user explicitly approves.

## Recommended Scope
1. Build a lightweight **Screensaver Engine** with idle timeout detection, wake-on-touch, thermal throttle guard, and low-CPU scheduling (reusing the `LiquidGlassView` EGL/GLES2 lifecycle for GPU-accelerated savers).
2. Implement the **16 mandatory animated screensavers** tuned for MT6750 / Mali-T860 at stable 30 FPS (eco 15–20 FPS).
3. Add **Screensaver Studio** controls in `DockPanel Studio` (gallery, live preview, idle timeout, burn-in pixel shifting, schedule).
4. Pool/trim GL resources cleanly across rapid theme/screensaver switches to eliminate the `+11.3 MB` 50-switch Mali-T860 GL mtrack churn noted in Session 06.
5. Run the pending 30-minute endurance & thermal soak tests when approved.
