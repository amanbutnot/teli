# Session 08 — Known Issues & Honest Blockers

1. **Extended Virtual Display (`Mode A`) blocked on unsigned `macOS 26.5.2` CLI:**
   - `CGVirtualDisplay` creates `CGDirectDisplayID`s (`4..7`) and accepts `CGConfigureDisplayOrigin`, but WindowServer leaves `isOnline=0 / isActive=0` (see [VIRTUAL_DISPLAY_FEASIBILITY.md](VIRTUAL_DISPLAY_FEASIBILITY.md)).
2. **macOS Permissions awaiting user grant:**
   - `AXIsProcessTrusted() == false` (blocks live Touchpad cursor/clicks/scroll/shortcuts/media keys).
   - `CGPreflightScreenCaptureAccess() == false` (blocks live `ScreenCaptureKit` Mirror/Window capture and system audio visualization).
3. **No Git remote configured:**
   - `git remote -v` is empty; ask user before creating any private GitHub repository.
4. **Android UI follow-ups:**
   - Fullscreen Android `Display` tab and live on-phone `Notes`/`Reminders`/`Weather`/`Media` rendering remain to be wired into `ThemePageRenderer.kt` once permissions allow live streaming validation.
5. **30-minute unattended endurance tests:**
   - Still pending (`scripts/run-endurance-test.sh`).
