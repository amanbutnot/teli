# Session 2 Known Issues

1. **Toast pill briefly overlaps bottom edge of widget content** (`04-controls-expressive-polished.png` briefly clipped `100%` under the `Synced rev 50` toast during its 2.6s display). Auto-dismisses cleanly; can refine with an auto-overlay or slight translucent bottom margin in Session 3.
2. **First-ping RTT occasional spike when ADB/screencap run concurrently**: Saw `161.94 ms`–`195.62 ms` single spikes when `screencap` or rapid config bursts competed with USB bandwidth, while quiet steady-state RTT stayed **`2–12 ms`**.
3. **Deprecated `HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING` compiler warning**: Kept intentionally for API 23 Vivo Funtouch OS compatibility (ensures haptic toggle actually works even if system touch vibration is disabled).
4. **30-minute continuous soak test not run during this interactive turn**: 16-transition rapid stress test passed cleanly at 40.4 MB PSS / `slow: 0`.
5. **Real Mac CPU/RAM/GPU/Network/Thermal metrics, Media, Pomodoro/Notes/Weather, Touchpad CGEvent, Actions/Macros, remaining 5 themes, and Screensavers**: Intentionally out of scope until Sessions 3–8.
