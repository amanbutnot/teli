# Session 08 — Display Architecture

## Multi-Port Loopback Isolation
- `127.0.0.1:8765` — Control WebSocket (`dockpanel.v1`, JSON telemetry & low-latency touchpad/action lane)
- `127.0.0.1:8766` — Authenticated Studio REST API (`X-DockPanel-Token` + CSRF `Origin` 403)
- `127.0.0.1:8767` — **Dedicated binary H.264 stream** (`core/internal/display/server.go`), forwarded via `adb -s S8GYPJ6599999999 reverse tcp:8767 tcp:8767`

Video frames never share a queue with telemetry, touchpad events, or heartbeats.

## Capture & Decode Pipeline
1. **macOS Capture (`macos/NativeBridge/DisplayCapture/DockPanelDisplayCapture.swift`):** Public `ScreenCaptureKit` (`SCShareableContent`, `SCStream`) enumerating displays and windows after user grants Screen Recording permission (`CGPreflightScreenCaptureAccess()`).
2. **macOS Encoding:** `VideoToolbox` real-time H.264 (`Baseline 3.1`, zero B-frames, `MaxKeyFrameInterval = 2×fps`).
3. **Go Core Relay (`core/internal/display/server.go`):** Bounded 4-frame per-client TCP channel dropping obsolete frames non-blockingly (`TCP_NODELAY`).
4. **Android Decode (`android/.../display/DisplayStreamClient.kt`):** Hardware `MediaCodec` (`OMX.MTK.VIDEO.DECODER.AVC`, API 23, max `1920×1088`, `adaptive-playback`).

## Mode Status
- **Mode A (Extended Virtual Display):** Blocked / OS-restricted on unsigned `macOS 26.5.2` CLI (`CGVirtualDisplay` returns `isOnline=0, isActive=0`). See [VIRTUAL_DISPLAY_FEASIBILITY.md](VIRTUAL_DISPLAY_FEASIBILITY.md).
- **Mode B (Screen Mirror) & Mode C (Dedicated Window):** Architecture built and port `:8767` verified; awaiting Screen Recording grant on macOS for live pixel capture.
- **Mode D (Absolute Touch Input):** Mapped through existing `CGEvent` layer; awaiting Accessibility grant on macOS.
