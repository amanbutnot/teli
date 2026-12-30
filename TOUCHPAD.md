# DockPanel — Low-Latency Touchpad (`touchpad_surface`)

## Gestures Implemented
- **1-finger drag:** Relative pointer movement (`CGEventCreateMouseEvent`), clamped across all active display bounds.
- **Single tap:** Left click.
- **Double tap (< 280 ms):** Double click.
- **2-finger tap:** Right click.
- **2-finger drag:** Vertical & horizontal pixel scrolling (`CGEventCreateScrollWheelEvent2`).
- **Dedicated Left / Right Click buttons:** Including hold-to-drag on Left Click.
- **Adjustable sensitivity (`0.6x–4.0x`)** + obvious `← EXIT` button.

## Latency & Safety
- Movement deltas are coalesced at ~60 Hz (`16 ms`) on Android so outdated positions never queue up.
- Server-side `CGEvent` processing measured at **`53 µs` (`0.053 ms`)** per event on Mac mini M4.
- Held mouse buttons are automatically released on `cancel`, `← EXIT`, `onHidden`, and WebSocket disconnect!
- Requires macOS **Accessibility** permission; cleanly surfaces `PERMISSION_REQUIRED` / `ENABLE ACCESSIBILITY ON MAC` when untrusted.
