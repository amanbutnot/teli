# Session 1 Test Results

## Automated Tests (Go Core)
Command: `cd core && go test -race -v ./...`
- `TestParseDevicesAndSelectOnlyVivoUSB`: **PASS** (0.00s) — selects USB `vivo_1609`, rejects wireless `SM_S936B` when Vivo absent.
- `TestHubHandshakePingActionAndDedup`: **PASS** (0.03s) — verifies RFC 6455 upgrade, `hello`/`hello_ack`, `ping`/`pong`, sliding-window duplicate action suppression (`deduped=true` on 2nd send), and non-fatal error reply on malformed JSON.
- `TestHubRejectsVersionMismatch`: **PASS** (0.03s) — cleanly rejects protocol version `99` with `accepted: false`.
- `TestEncodeDecodeRoundTrip`: **PASS** (0.00s).
- `TestDecodeRejectsMalformedAndBadVersion`: **PASS** (0.00s) — empty, invalid JSON, bad version, missing type, missing id, huge id.

## Hardware Tests (Vivo 1609, `S8GYPJ6599999999`, Android 6.0 / API 23)
- APK signature verification (`apksigner`): **PASS** (v1 JAR signing = `true`, v2 = `true`).
- APK install (`adb -s S8GYPJ6599999999 install -r`): **PASS** (`Success`, 972,574 bytes pushed).
- Cold start (`am start -W`): **PASS** (`ThisTime: 445 ms`, `TotalTime: 445 ms`, `WaitTime: 469 ms`).
- USB reverse forwarding: **PASS** (`tcp:8765 tcp:8765` active on Vivo only; `SM_S936B` untouched).
- Runtime GPU probe: **PASS** (`Mali-T860`, `OpenGL ES 3.1 v1.r7p0-02rel0.a6c0939b3050616905647b55b149c24b`).
- Bidirectional Mac → Vivo message (`POST /api/message`): **PASS** (`ok: true`, displayed in Vivo event log).
- Bidirectional Vivo touch → Mac action (`input tap 640 648`): **PASS** (`dockpanel.test.ping_mac -> true`, result displayed on Vivo).
- Rapid ping burst (20 pings + heartbeats, 45 total samples): **PASS** (`min 2.03 ms`, `avg 11.68 ms`, `max 75.34 ms`, `droppedTelemetry: 0`).
- Memory profiling (`dumpsys meminfo`): **PASS** (`44,282 KB` total PSS, `2,812 KB` Java heap).
- Landscape visual inspection (`vivo-landscape.png`): **PASS** (no text clipping, no overlap, high contrast, readable 48dp+ buttons).
- Portrait physical verification: **Not verified on device in Session 1** (Funtouch OS 3.0 kept `mCurrentRotation=1` while resting horizontally on desk stand; portrait branch is implemented in `DockPanelView.kt` and will be tested physically/via explicit orientation toggle in Session 2).

## macOS Tests (Mac16,10, Apple M4, macOS 26.5.2)
- Native ARM64 `dockpanel-core` build: **PASS** (`Mach-O 64-bit executable arm64`, 8.1 MB, 14.3 MB RSS idle).
- Native ARM64 `DockPanel-Studio.app` release build & ad-hoc sign: **PASS** (8.14s build, 798 KB binary + bundled Core).
- Launch verification: **PASS** (`DockPanelStudio` running alongside `dockpanel-core`).
