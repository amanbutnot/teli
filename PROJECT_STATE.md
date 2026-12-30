# DockPanel — Project State

**Current Session:** Session 1 — **COMPLETE (awaiting approval for Session 2)**  
**Target Android Device:** Vivo 1609 (Android 6.0 / API 23, Funtouch OS 3.0, MT6750 8-core ARM64, `1280×720` landscape @ 320 dpi, 61.02 Hz, `Mali-T860` GLES 3.1, ~2.78 GB RAM, Serial `S8GYPJ6599999999`)  
**Target Host:** Apple Mac mini (`Mac16,10`, Apple M4 10-core [4P+6E], 16 GB unified memory, macOS 26.5.2 Build 25F84, ARM64)  

## Completed (Session 1)
- Monorepo created matching mandatory layout + all root docs & `protocol/schema/v1/envelope.schema.json`.
- Zero-dependency Go background service `core/bin/dockpanel-core` (8.1 MB ARM64, **14.3 MB RSS** idle, `go test -race` PASS).
- Pure Kotlin + Android SDK Views/Canvas APK `releases/DockPanel-Android.apk` (**950 KB**, `minSdk 23`, v1+v2 signed, **445 ms** cold start, **43.2 MB** total PSS incl. GL/EGL).
- Native ARM64 SwiftUI macOS 26 app `releases/DockPanel-Studio.app` (798 KB binary + embedded Core + `MenuBarExtra` + `NativeBridge`).
- Live USB bidirectional WebSocket verified on Vivo 1609 (**avg RTT 11.68 ms**, min **2.03 ms**, n=45, 0 dropped telemetry).
- Checkpoint saved under `checkpoints/session-01/`.

## Open Minor Items (Carried to Session 2)
- Mac `os.Hostname()` returned `192.168.1.101`; switch to `scutil --get ComputerName` in Session 2.
- Verify portrait screenshot physically or via orientation toggle (Funtouch OS held landscape `rot=1` on desk stand).

## Next Gate
Awaiting user approval before beginning **Session 2 — Native renderer and dashboard foundation**.
