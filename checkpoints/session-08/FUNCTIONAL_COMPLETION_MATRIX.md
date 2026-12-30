# Session 08 — Functional Completion Matrix

Honest trace from Android UI → `dockpanel.v1` / `:8767` → Go Core → native macOS execution.

| Domain | Feature | Status | Notes |
|---|---|---|---|
| **Transport** | USB ADB reverse WS (`:8765`) | **Implemented & hardware verified** | Serial-scoped to `S8GYPJ6599999999`; ignores `SM_S936B` |
| **Transport** | Studio REST API (`:8766`) + `.studio-token` | **Implemented & hardware verified** | `X-DockPanel-Token` + CSRF `Origin` 403 |
| **Transport** | Dedicated binary H.264 stream (`:8767`) | Not implemented (target: 08C) | Port `8767` confirmed free |
| **Metrics** | CPU total + 10-core P/E + load + user/sys | **Implemented & hardware verified** | Mach `host_processor_info` |
| **Metrics** | Unified Memory, pressure, wired/active/compressed/swap | **Implemented & hardware verified** | Matches `vm_stat` / `sysctl` |
| **Metrics** | APFS Storage capacity & R/W throughput | **Implemented & hardware verified** | `statfs` + `IOBlockStorageDriver` |
| **Metrics** | Network throughput (`en1`, dual-line chart) | **Implemented & hardware verified** | `getifaddrs AF_LINK` |
| **Metrics** | GPU utilization & memory (unprivileged) | **Implemented & hardware verified** | `IOAccelerator` (experimental, no root) |
| **Metrics** | Thermal pressure + 40 PMU sensors | **Implemented & hardware verified** | `NSProcessInfo` + `IOHID` (experimental) |
| **Metrics** | Fan speed, CPU/GPU freq, GPU power | Unsupported / Permission req | Honestly labeled; no permanent root daemon |
| **Controls** | Core Audio volume & mute bidirectional sync | **Implemented & hardware verified** | Verified `63% -> 42% -> 63%` in 6 ms |
| **Controls** | App launcher & live running state dots | **Implemented & hardware verified** | `NSWorkspace` (9 detected) |
| **Controls** | Keyboard shortcuts, media keys, Lock/Sleep | **Implemented but permission blocked** | `AXIsProcessTrusted() == false` |
| **Controls** | Touchpad cursor, clicks, scroll, drag | **Implemented but permission blocked** | `53 µs` server proc; awaits AX grant |
| **Controls** | Custom registered command editor | Partially implemented (target: 08B) | CRUD exists in Actions API; full Studio editor in 08B |
| **Controls** | Editable macro engine | Partially implemented (target: 08B) | Sequential runner exists; Studio editor + delays in 08B |
| **Media** | Playback buttons (`prev`/`play_pause`/`next`) | **Implemented but permission blocked** | Uses CGEvent media keys (AX req) |
| **Media** | Track metadata (Spotify / Apple Music) & artwork | **Not implemented (target: 08B)** | Currently shows output device + S8 notice |
| **Audio Viz** | `music_visualizer` & `phosphor_scope` | **Demonstration only** | Honestly labeled `DEMO WAVE` / `SIGNAL: PROCEDURAL` |
| **Focus** | Pomodoro `25:00` countdown | **Partially implemented (target: 08B)** | Runs on-device today; persistence/breaks/history in 08B |
| **Utilities** | Quick Notes & Reminders | **Not implemented (target: 08B)** | Target: Core local JSON store + Android sync |
| **Utilities** | Weather widget (Mac-fetched, cached) | **Not implemented (target: 08B)** | Target: Open-Meteo (no key/subscription) |
| **Ambient** | 30 Screensavers (16 universal + 14 signature) | **Implemented & hardware verified** | `23.4–65.4 FPS`, `45.2–74.5 MB` PSS |
| **Ambient** | Phone/Mac idle activation modes | **Fixed in 08A** | Enforces `phone_idle`, `mac_idle`, `both`, `either`, `manual`, `disabled` |
| **Ambient** | Honest `fpsState` (`warming_up`/`measuring`/`ready`) | **Fixed in 08A** | No misleading `0.0 FPS` on enter |
| **Display** | Mode A: Extended Desktop (`CGVirtualDisplay`) | **Blocked / OS-restricted on macOS 26.5.2** | `applySettings=1` but `isOnline=0, isActive=0` from unsigned CLI (see `VIRTUAL_DISPLAY_FEASIBILITY.md`) |
| **Display** | Mode B: Screen Mirror (ScreenCaptureKit + VideoToolbox) | Not implemented (target: 08C) | Blocked on Screen Recording grant (`false`) for live capture |
| **Display** | Mode C: Dedicated Window capture | Not implemented (target: 08D) | Uses ScreenCaptureKit window picker |
| **Display** | Mode D: Absolute Touch Input | Not implemented (target: 08D) | Requires AX grant |
| **SDK** | Custom Widget SDK (`sdk/`) | Not implemented (target: 08E) | Manifest + 3 working examples |
| **QA** | 30-min unattended endurance tests | Not run (scripts ready) | Needs 30+ real elapsed minutes |
