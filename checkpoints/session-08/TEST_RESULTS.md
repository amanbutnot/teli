# Session 08 — Test Results

- `cd core && go test -race ./...`: **PASS** (12/12 packages, including `display` binary header round-trip and `utilities` Focus/Notes/Reminders persistence).
- `releases/DockPanel-Android.apk` (`1,276,825 B`, API 23): **PASS** (`TotalTime: 520 ms`, `WaitTime: 583 ms`).
- `releases/DockPanel-Studio.app` (`4,360,080 B`, ARM64 SwiftUI): **PASS** (`9.42 s`, 0 errors / 0 warnings).
- Live Core `v0.8.0` smoke test:
  - `GET /api/permissions` → `accessibilityOk: false`, `macIdleSec: 62.67`
  - `GET /api/display` → `listening: true, port: 8767, virtualDisplayBlocked: true`
  - `GET /api/media` → `available: false, provider: "none"` (no player running)
  - `POST /api/utilities/focus` (`start`/`reset`) → `running: true, remainingSec: 1500`
  - `POST /api/utilities/notes` & `reminders` create → read → delete verified and cleaned up.
- Live `CGVirtualDisplay` probes (4 runs, `macOS 26.5.2`): `applySettings=1` (`id=4..7`), `CGConfigureDisplayOrigin` = `0`, `isOnline=0 / isActive=0` (cleanly returned to 2 physical displays).
- Vivo 1609 codec probe: **`OMX.MTK.VIDEO.DECODER.AVC`** (`video/avc`), `64×64` → `1920×1088`, `adaptive-playback`, refresh `61.02 Hz`.
