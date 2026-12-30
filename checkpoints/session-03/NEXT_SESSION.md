# Next Session — Session 4: Control Deck & Touchpad

Wait for explicit user approval before starting Session 4.

## Planned Scope for Session 4
1. Implement registered **Action Engine** on Mac (`NativeBridge` + Go Core): app launch/activate, open file/folder/URL, keyboard shortcuts (Accessibility permission prompt), shell commands/scripts (pre-registered on Mac ONLY — never arbitrary strings from client!), volume/mute, media controls, lock/sleep, screenshot, page switch, theme switch.
2. Implement **macros** (sequential steps, delays, timeouts, stop-on-error, cancellation, execution history).
3. Upgrade **Control Deck** widgets (live buttons, toggle states, confirmation dialogs, haptic/sound feedback, real volume/brightness knobs & sliders).
4. Implement low-latency **Touchpad mode** (`CGEvent` relative move, tap, double tap, drag, right click, 2-finger scroll, coalesced pointer deltas, obvious exit button).
