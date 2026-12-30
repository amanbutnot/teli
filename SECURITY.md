# DockPanel — Security & Privacy

## Core Principles
1. **Local-First & Zero Cloud:** No accounts, no analytics, no telemetry, no external servers. Core features operate 100% offline.
2. **Loopback-Only Primary Transport:** `dockpanel-core` binds strictly to `127.0.0.1` (`8765` WS, `8766` Studio control API). Communication crosses the physical USB cable via `adb -s <serial> reverse`.
3. **CSPRNG Bearer Token Auth (Session 5):**
   - `core/internal/auth/token.go` generates a 32-byte cryptographically random hex token on first run and stores it at `~/Library/Application Support/DockPanel/.studio-token` with strict mode `0600`.
   - All mutating Studio HTTP endpoints (`POST`) and `GET /api/device/screenshot` require `X-DockPanel-Token`, verified with `crypto/subtle.ConstantTimeCompare`.
   - Missing or invalid tokens return `HTTP 401`.
   - Verified live in Session 05: unauthenticated `POST /api/theme` → `401`, unauthenticated `GET /api/device/screenshot` → `401`, authenticated `POST /api/ping` → `200`.
4. **CSRF Cross-Origin Protection (Session 4+):** Any request carrying an `Origin` header to `/api/*` or `/ws` is rejected with `HTTP 403`. Verified live in Session 05.
5. **No Arbitrary Remote Shell Execution:** Clients can only invoke pre-registered `actionId` values defined on the Mac.
6. **Asset Upload Hardening (Session 5):** PNG/JPEG/WebP magic-byte verification, `4 MB` cap, `filepath.Base` name sanitization, SHA-256 content-addressed filenames (prevents path traversal).
7. **Input & Resource Bounds:** WebSocket frames are size-capped (`256 KiB` JSON / `1 MiB` binary), queues are bounded, and duplicate action IDs are deduplicated.
8. **Minimal Permissions:**
   - **Android:** `INTERNET` (for `127.0.0.1` WebSocket over ADB reverse) only. No storage, location, camera, contacts, or Play Services permissions.
   - **macOS:** Standard user process, zero admin/sudo privileges. Accessibility is requested only when user explicitly invokes Touchpad/Shortcuts/Media keys.
   - **Mac Idle Detection (Session 07):** Uses public `CGEventSourceSecondsSinceLastEventType` (`kCGAnyInputEventType`) — zero keylogging, zero typed content capture, zero extra permissions required.
9. **Ambient REST Auth (Session 07):** All mutating screensaver endpoints (`POST /api/screensavers/{start,stop,step,config}`) enforce `X-DockPanel-Token` and CSRF `Origin` rejection.
10. **Signing Keys & Tokens:** Never committed to version control.