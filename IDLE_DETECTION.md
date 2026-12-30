# DockPanel — Idle Detection

## Phone Inactivity (Android)
- `MainActivity.dispatchTouchEvent` updates `lastTouchMs = SystemClock.elapsedRealtime()` on every touch event.
- `idleWatchdog` checks every `2000 ms`; when `ambientState == DASHBOARD_ACTIVE && saverParams.idleEnabled && idleSec >= saverParams.idleTimeoutSec`, it automatically enters the configured screensaver (`flip_clock` / `black` by default after `300 s`).
- Default behavior keeps the screensaver running while the user works on the Mac (`activationMode: "phone_idle"`).

## Mac Inactivity (macOS Native)
- Implemented in [native_darwin.m](file:///Users/aman/Projects/Personal/teli/core/internal/control/native_darwin.m) via `dp_mac_idle_seconds()`, exposed to Go as `MacIdleSeconds()` in [native_darwin.go](file:///Users/aman/Projects/Personal/teli/core/internal/control/native_darwin.go).
- Uses the **public Core Graphics API** `CGEventSourceSecondsSinceLastEventType(kCGEventSourceStateCombinedSessionState, kCGAnyInputEventType)`.
- Zero keylogging, zero typed content inspection, zero Accessibility permission required for reading idle duration.
- Exposed live in `GET /api/screensavers` (`state.macIdleSec`) and displayed inside **DockPanel Studio → Ambient Display**.

## Supported Config Fields
`activationMode` accepts `"phone_idle"`, `"mac_idle"`, `"both"`, `"either"`, or `"manual"` in `core/internal/ambient/manager.go` (`idleTimeoutSec` validated to `5..86400`).

> [!NOTE]
> Automatic Android-side switching based on `mac_idle`, `both`, or `either` is wired in the config schema and Studio selector; the current Android watchdog enforces `phone_idle` directly while Mac idle seconds are reported live to Core and Studio.
