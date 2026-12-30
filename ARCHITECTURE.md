# DockPanel — Architecture

## Design Philosophy
DockPanel is a dedicated, local-first touchscreen accessory pairing an old Android 6.0 phone (**Vivo 1609**) with an **Apple Mac mini M4** over USB. Unlike WebView-based dashboards (such as PhoneBox's WebView + JS grid), DockPanel renders natively on Android using **Traditional Views + Custom Canvas** (and **OpenGL ES 2.0** for suitable screensavers) to achieve low memory overhead, crisp 61 Hz-capable rendering, fast cold startup, and long-term thermal stability on MT6750 hardware.

## Monorepo Layout
```text
DockPanel/
  android/          Kotlin Android app (minSdk 23, Views + Canvas + GLES 2.0)
  macos/
    DockPanelStudio/  Native SwiftUI macOS 26 ARM64 desktop app & menu bar extra
    NativeBridge/     Native Swift package for macOS-specific frameworks
  core/             Go 1.25.3 background service (DockPanel Core)
  protocol/         Versioned JSON/binary protocol schemas & examples
  sdk/              Custom Widget SDK (Session 9)
  assets/           Shared themes, screensavers, icons, fonts
  scripts/          Reproducible build, install, ADB & test scripts
  tests/            Protocol, integration & regression tests
  docs/             Engineering & hardware notes
  checkpoints/      Per-session reports, screenshots, benchmarks, build-info
  releases/         Packaged APK, .app, .dmg, checksums, release notes
```

## Process & Service Boundaries
We intentionally avoid duplicating responsibilities between services:

1. **DockPanel Core (`core/`, Go binary `dockpanel-core`)**
   - Single authoritative background daemon on macOS.
   - Continues running when the `DockPanel Studio` window is closed.
   - Owns: WebSocket server (`127.0.0.1:8765`, configurable), ADB device discovery & `adb reverse` setup (strictly scoped by device serial), protocol negotiation, heartbeat/RTT health monitoring, bounded telemetry/action queues, request deduplication, config persistence (atomic writes), action registry execution, and local control API (`127.0.0.1:8766`) for Studio.
   - Zero external Go module dependencies in Session 1 (pure stdlib + RFC 6455 WebSocket implementation).

2. **DockPanel Studio (`macos/DockPanelStudio/`, SwiftUI + AppKit)**
   - Native Apple Silicon macOS 26 configuration app and `MenuBarExtra`.
   - Connects to `dockpanel-core` via localhost HTTP control API.
   - Can launch `dockpanel-core` on demand if it is not already running; closing the Studio window leaves Core and the menu bar status item active.

3. **NativeBridge (`macos/NativeBridge/`, Swift)**
   - Isolated module for Apple frameworks that Go cannot cleanly call without cgo overhead: host hardware metadata (`sysctl`/IOKit), Accessibility/CGEvent touchpad injection (Session 4), media control (Session 4/8), ScreenCaptureKit/VideoToolbox mirroring (Session 11).

4. **DockPanel Android (`android/`, Kotlin)**
   - Pure Android SDK + Kotlin stdlib (zero Compose, zero Play Services, zero OkHttp/Gson bloat).
   - Landscape-first responsive Canvas renderer sized for `720×1280 @ 320 dpi` (`640×360 dp` landscape, `360×640 dp` portrait).
   - Lightweight RFC 6455 `WebSocketClient` over `java.net.Socket` with bounded send queues, priority action lane, exponential backoff, heartbeats, and RTT probe tracking.
   - Captures real device/EGL/GLES 2.0 capabilities at runtime.

## Transport Architecture
- **Primary:** USB via `adb -s <serial> reverse tcp:8765 tcp:8765`.
  - Android connects to `ws://127.0.0.1:8765/ws`.
  - Never restarts the global ADB daemon unless explicitly triggered by diagnostics; never touches unrelated devices (such as wireless dev phones).
- **Fallback (Session 10):** Optional encrypted, authenticated local Wi-Fi transport sharing the exact same `dockpanel.v1` protocol. USB always takes priority and auto-reclaims on reconnect.

## Security Boundaries
- Server binds to `127.0.0.1` only by default (loopback).
- Touch actions reference registered action IDs — no arbitrary shell command strings from client.
- Bounded frame sizes and queue capacities prevent memory exhaustion from slow clients or telemetry bursts.
- Touch action messages always preempt lower-priority telemetry frames.

## Evaluation: Go Core vs. Pure Swift Service
Using Go for `dockpanel-core` keeps networking, protocol framing, ADB supervision, scheduling, bounded channels, and JSON validation simple, fast to compile, race-detectable (`go test -race`), and extremely lightweight (< 15 MB idle RSS). Pairing it with `NativeBridge` (Swift) only for macOS-only frameworks avoids duplicating protocol/connection logic while keeping native Apple API access clean.
