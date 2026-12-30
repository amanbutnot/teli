# Session 05 Test Results

| Test | Command / Method | Result |
|---|---|---|
| Go Core unit & race tests | `CGO_ENABLED=1 go test -race -timeout 20s ./...` | **PASS** (actions, adb, assets, auth, dashboard, hub, metrics, profiles, protocol) |
| Android build & APK signing | `./scripts/build-android.sh` + `apksigner verify --verbose` | **PASS** (`1,113,589 B`, v1=true, v2=true) |
| macOS Studio release build | `./scripts/build-macos.sh` (`swift build -c release`) | **PASS** (`9.33 s`, 0 errors, 0 warnings, ad-hoc signed) |
| Live Core v0.5.0 ↔ Vivo v0.5.0 WS handshake | `GET /api/status` | **PASS** (`core=0.5.0 connected=True app=0.5.0`) |
| Unauthenticated `POST /api/theme` | HTTP request without `X-DockPanel-Token` | **PASS** (`HTTP 401`) |
| Unauthenticated `GET /api/device/screenshot` | HTTP request without `X-DockPanel-Token` | **PASS** (`HTTP 401`) |
| Cross-origin CSRF `Origin` header | `POST /api/theme` with `Origin: https://evil.example` | **PASS** (`HTTP 403`) |
| Authenticated `POST /api/ping` | `POST /api/ping` with `X-DockPanel-Token` | **PASS** (`HTTP 200`) |
| Asset import + path traversal sanitization | `POST /api/assets/import` (`../../evil.png`) | **PASS** (`HTTP 200`, sanitized to `evil.png`, SHA-256 stored) |
| Asset SHA-256 deduplication | Re-import identical PNG as `dup.png` | **PASS** (`HTTP 200`, `deduped: true`) |
| Asset magic-byte rejection | Import `"not a png"` as `fake.png` | **PASS** (`HTTP 400`) |
| Profiles list / export / import / delete | `/api/profiles*` | **PASS** (4 built-ins, `dockpanel.profile.v1`, round-trip OK) |
| Live profile switch (`Minimal Desk`, `Developer`) | `/api/profiles/activate` + Vivo screenshot | **PASS** (no APK reinstall) |
| Live custom page + theme override | `/api/config` (`Lab`, `#C4B5FD`, `24 dp` radius) | **PASS** (`applyMs: 5 ms`, verified visually) |
| Portrait toast overlap fix | `controls` + `portrait` + `POST /api/message` | **PASS** (`04-portrait-controls-toast.png`, zero overlap) |
| Android cold startup | `adb -s S8GYPJ6599999999 shell am start -S -W` | **PASS** (`TotalTime: 455 ms`, `WaitTime: 526 ms`) |
| Android memory (`dumpsys meminfo`) | `adb shell dumpsys meminfo com.dockpanel.android` | **PASS** (`TOTAL PSS: 48,267 KB` / `47.1 MB`) |
| 30-minute unattended endurance test | `./scripts/run-endurance-test.sh 30` | **PENDING** (not run in this session) |
| macOS Studio GUI screenshots | Not captured (avoids unrequested Screen Recording prompt) | **SKIPPED** (documented honestly) |
| Live Touchpad / Shortcut injection | `AXIsProcessTrusted() == false` | **PENDING** (awaits user Accessibility grant) |
