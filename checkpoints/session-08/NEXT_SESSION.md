# Next Steps (Post-Session 08)

> Do **not** tag `v0.8.0` or start Session 09 until live permission-gated features and unattended endurance tests are completed.

1. **User grants macOS permissions** (via Studio → Display → Open Settings):
   - **Accessibility** → verify live Touchpad cursor movement, clicks, scroll, keyboard shortcuts, and media keys.
   - **Screen & System Audio Recording** → verify live `ScreenCaptureKit` Mirror & Dedicated Window H.264 streaming to Vivo `OMX.MTK.VIDEO.DECODER.AVC` over `:8767` + real system audio FFT visualizer.
2. **Optional Git remote:** Confirm whether to create a **private** GitHub repository (none currently configured).
3. **Wire fullscreen Android `Display` UI tab** across all 7 themes + live `Utilities` (Focus/Notes/Reminders/Weather) and `Media` metadata rendering on `ThemePageRenderer.kt`.
4. **Complete 30-minute unattended endurance soak tests** and investigate Mali-T860 `GL mtrack` growth.
