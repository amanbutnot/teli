# DockPanel — Personal Mac Touchscreen Companion

DockPanel transforms a permanently USB-connected **Vivo 1609** (Android 6.0 / API 23) into a dedicated hardware-monitoring, control-deck, touchpad, ambient smart-display, and optional companion-display accessory for an **Apple Mac mini M4** (`macOS 26.5.2`, ARM64).

- **Android App:** Native Kotlin, traditional `View` + `Canvas` + OpenGL ES 2.0 + `MediaCodec` (`minSdk 23`, ~1.3 MB APK, zero Compose/Flutter/WebView/Play Services).
- **macOS Studio:** Native ARM64 SwiftUI + AppKit (`DockPanel Studio`).
- **Background Core:** Lightweight Go service with native C/Objective-C macOS bridges (`Mach`, `IOKit`, `Core Audio`, `CGEvent`, `ScreenCaptureKit`, `VideoToolbox`).
- **Transport:** Local loopback WebSocket (`127.0.0.1:8765` control, `127.0.0.1:8766` Studio API, `127.0.0.1:8767` binary display stream) over serial-scoped `adb reverse`.

## Highlights
- **7 Independent Multi-Page Design Systems:** Material 3 Expressive, Liquid Glass (real GLES 2.0 refraction across every page), Nothing OS (left rail + dot matrix), Neo Brutalism (top `DOCK!` strip + hard shadows), Retro Terminal (`F1..F5` phosphor strip), Minimal Monochrome (slim Swiss left rail), Maximalism.
- **30 Screensavers:** 16 Universal (11 Canvas + 5 GLES 2.0) + 14 Theme-Signature (12 Canvas + 2 GLES 2.0 `glass_orbits` & `liquid_time`).
- **Real Apple Silicon M4 Telemetry:** Per-core P+E CPU, unified memory/pressure/swap, APFS storage, network, unprivileged GPU, PMU thermal sensors, top processes.
- **Control Deck, Macros, Touchpad & Utilities:** Core Audio sync, app launcher, custom actions, Focus Pomodoro, Notes, Reminders, Weather, and Media controls.

## Build & Run
See [BUILD_GUIDE.md](BUILD_GUIDE.md), [DEVICE_SETUP.md](DEVICE_SETUP.md), [ARCHITECTURE.md](ARCHITECTURE.md), and [SECURITY.md](SECURITY.md).
- Android: `./scripts/build-android.sh`
- Go Core: `cd core && go test -race ./... && go build -o bin/dockpanel-core ./cmd/dockpanel-core`
- macOS Studio: `./scripts/build-macos.sh`
