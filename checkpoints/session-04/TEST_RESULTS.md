# Session 4 Test Results

## Automated Tests (`go test -race -timeout 15s ./...`)
- `dockpanel/core/internal/actions`: **PASS** (unknown action, disabled action, echo, recursive macro guard)
- `dockpanel/core/internal/adb`: **PASS**
- `dockpanel/core/internal/dashboard`: **PASS**
- `dockpanel/core/internal/hub`: **PASS**
- `dockpanel/core/internal/metrics`: **PASS**
- `dockpanel/core/internal/protocol`: **PASS**

## Live Hardware Tests (Vivo 1609 + Mac mini M4)
- APK v1+v2 signatures (`apksigner`): **PASS** (`1,113,443 B`)
- Cold startup (`am start -W`): **PASS** (`506 ms`)
- Cross-origin CSRF rejection (`Origin: https://evil.example`): **PASS** (`HTTP 403`)
- Core Audio set/verify/restore (`CMF Buds 2 Plus`): **PASS** (`63% → 42%` in `6 ms`, verified via `osascript`, restored `63%`)
- Installed app discovery & running state: **PASS** (9 installed, 4 running: Finder/Antigravity/Blender/Spotify; VS Code/Codex accurately missing)
- Touchpad event dispatch + permission detection: **PASS** (9 events, `53 µs` server proc, honestly returned `permission_required` with `AX_OK=False`)
- All 8 screenshots visually verified (`01`–`08` under `checkpoints/session-04/screenshots/`).
- Unrelated `SM_S936B` wireless device: untouched.

## Not Completed / Pending
- Actual cursor movement & keyboard shortcut injection require the user to grant **Accessibility** permission to `dockpanel-core` in **System Settings → Privacy & Security → Accessibility** (button provided in Studio!).
- Lock Mac / Sleep Mac actions were intentionally NOT triggered to avoid disrupting the active desktop session.
- 30-minute continuous endurance soak test: **Pending** (`./scripts/run-endurance-test.sh 30`).
