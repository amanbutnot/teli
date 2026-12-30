# Session 3 Known Issues

1. **30-minute endurance test pending:** Not completed within this interactive turn. Run `./scripts/run-endurance-test.sh 30` unattended to generate CSV memory/CPU/temp logs.
2. **Privileged/unsupported sensors on M4 without root:** CPU/GPU frequency, GPU power (W), and fan RPM are honestly classified as `permission_required` or `unsupported` (no `sudo`, no SIP changes).
3. **Experimental unprivileged collectors:** `IOAccelerator PerformanceStatistics` (`gpu.utilization`) and `IOHIDEventSystemClient` (`thermal.sensors`) are isolated and toggleable because Apple may change undocumented keys across future macOS versions.
4. **Go 1.25 + Xcode 26 linker cosmetic warning:** `ld: warning: malformed LC_DYSYMTAB` appears during cgo test linking; binaries execute cleanly and pass `-race`.
5. **Burst RTT spikes during concurrent `adb screencap`:** Single samples hit `122–188 ms` while quiet steady-state USB RTT stays `2–12 ms`.
6. **Deprecated `FLAG_IGNORE_GLOBAL_SETTING` warning:** Intentionally retained for reliable API 23 Funtouch OS haptics.
