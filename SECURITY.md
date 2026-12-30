# DockPanel — Security & Privacy

## Core Principles
1. **Local-First & Zero Cloud:** No accounts, no analytics, no telemetry, no external servers. Core features operate 100% offline.
2. **Loopback-Only Primary Transport:** `dockpanel-core` binds strictly to `127.0.0.1` (`8765` WS, `8766` Studio control API). Communication crosses the physical USB cable via `adb -s <serial> reverse`.
3. **No Arbitrary Remote Shell Execution:** Clients can only invoke pre-registered `actionId` values defined on the Mac.
4. **Input & Resource Bounds:** WebSocket frames are size-capped (`256 KiB` JSON / `1 MiB` binary), queues are bounded, and duplicate action IDs are deduplicated.
5. **Minimal Permissions:**
   - **Android (Session 1):** `INTERNET` (required for `127.0.0.1` WebSocket over ADB reverse) only. No storage, location, camera, contacts, or Play Services permissions.
   - **macOS (Session 1):** Standard user process, zero admin/sudo privileges, zero Accessibility or Screen Recording prompts required until touchpad (S4) or mirroring (S11) is explicitly enabled.
6. **Signing Keys:** Never committed to version control.
