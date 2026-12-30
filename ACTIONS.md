# DockPanel — Action Engine (`core/internal/actions/`)

Every executable action is **registered on the Mac** inside `~/Library/Application Support/DockPanel/actions.json`. Android only sends `{ actionId, params }` — arbitrary shell commands from clients are NEVER executed.

## Action Categories (24 Default Actions)
- **Audio (Core Audio, no root/AX):** `audio.set_volume` (0–100%), `audio.toggle_mute`. Verified live on `CMF Buds 2 Plus` (`63% → 42% → 63%`, `6 ms`).
- **Apps (`NSWorkspace`, live running state):** `Finder`, `Safari`, `Google Chrome`, `Terminal`, `Antigravity`, `Blender`, `Godot`, `Spotify`, `Music` (installed on this Mac mini M4); `Visual Studio Code` and `Codex` cleanly detected as missing.
- **Media (`NSEvent` NX media keys, requires Accessibility):** `media.play_pause`, `media.next`, `media.prev`.
- **Desktop & Shortcuts (`CGEvent`, requires Accessibility):** `desktop.prev_space` (`Ctrl+←`), `desktop.next_space` (`Ctrl+→`), `desktop.mission_control` (`Ctrl+↑`), `system.lock_mac` (`Ctrl+Cmd+Q`, 2-tap confirm).
- **System:** `system.screenshot_region` (`/usr/sbin/screencapture -i -c`, Screen Recording prompt if needed), `system.sleep_mac` (`pmset sleepnow`, confirm required — never auto-tested).
- **Diagnostics:** `dockpanel.test.ping_mac`, `dockpanel.test.echo`.

## Safety Guarantees
- Structured results (`completed`, `failed`, `permission_required`, `timed_out`, `disabled`).
- Sliding-window deduplication prevents replayed duplicate execution.
- Bounded execution history (last 60 results) & bounded command output (4 KiB max).
- Strict timeouts (max 30s) & direct `exec.CommandContext` executable + argument arrays.
