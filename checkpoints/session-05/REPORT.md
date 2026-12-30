# DockPanel — Session 05 Checkpoint Report

**Version:** `0.5.0` (Android `versionCode 5`, macOS Studio `0.5.0`, Go Core `0.5.0`)  
**Parent Commit:** `603a00d` (Session 04)

## Deliverables Completed
1. **Go Core `v0.5.0` (`core/`)**
   - Profile Manager (`core/internal/profiles/`) with 4 built-in starter profiles (`System Monitor`, `Control Deck`, `Developer Workspace`, `Minimal Desk Display`), CRUD, and validated `.dockpanel` (`dockpanel.profile.v1`) export/import.
   - Asset Manager (`core/internal/assets/`) with PNG/JPEG/WebP magic-byte verification, `4 MB` limit, `filepath.Base` sanitization, and SHA-256 content-hash deduplication.
   - CSPRNG Bearer Token Auth (`core/internal/auth/token.go`) generating 32 random bytes stored at `~/Library/Application Support/DockPanel/.studio-token` (`0600`), enforced via constant-time comparison on all mutating Studio endpoints and `GET /api/device/screenshot`.
   - Serial-scoped ADB `CaptureScreenshot()` and `RestartApp()`, plus macro upsert/delete REST endpoints.
   - All Go unit & race tests pass (`CGO_ENABLED=1 go test -race -timeout 20s ./...`).

2. **Android `v0.5.0` (`android/`)**
   - Fixed narrow `360 dp` portrait status-bar toast overlap in `DashboardView.kt` (hides right host/battery/clock & title while toast pill renders centered inside the status bar on portrait).
   - Bumped to `versionCode = 5`, `versionName = "0.5.0"`.
   - Built `releases/DockPanel-Android.apk` (`1,113,589 B`, `1.06 MB`), verified v1 + v2 signatures, installed over Session 4 without erasing data.

3. **Native macOS `DockPanel Studio v0.5.0` (`macos/DockPanelStudio/`)**
   - Modular SwiftUI + AppKit visual dashboard builder (zero Electron/WebView/React) built in `9.33 s` with **0 errors and 0 warnings**:
     - `Models.swift`, `CoreClient.swift` (auto-loads `.studio-token`), `ThemeModels.swift`, `WidgetCatalog.swift`, `EditorStore.swift` (40-step grouped Undo/Redo, collision validator, Draft vs debounced Live Edit), `PreviewCanvasView.swift` (exact Android `640×360 dp` / `360×640 dp` layout parity, drag/move, corner resize handle, zoom, grid/snap), `PropertyInspectorView.swift` (Global → Page → Widget overrides with reset-to-inherited), `DashboardEditorView.swift`, `ManagersViews.swift` (Profiles w/ `NSSavePanel`/`NSOpenPanel`, Themes, Assets, Actions & Macros, Device Manager w/ on-demand screenshot, System Monitoring, Protocol Log).
   - Fixed `scripts/build-macos.sh` `Info.plist` version strings (`0.5.0` / `5`).

4. **Preserved Session 4 Artifacts**
   - Saved in `checkpoints/session-04/artifacts/`: `DockPanel-Android-s04.apk`, `DockPanel-Studio-s04.app`.

5. **Verified On-Device Screenshots (`checkpoints/session-05/screenshots/`)**
   - `01-minimal-desk.png` (`1280×720`) — Live switch to `Minimal Desk Display` profile.
   - `02-developer-monochrome.png` (`1280×720`) — Live switch to `Developer Workspace` (Monochrome).
   - `03-custom-override-page.png` (`1280×720`) — Live custom user page (`Lab`) with `#C4B5FD` purple override & `24 dp` corner radius deployed without APK reinstall.
   - `04-portrait-controls-toast.png` (`720×1280`) — Portrait toast overlap fix confirmed (`Synced rev 89`).
   - `05-system-overview-restored.png` (`1280×720`) — Restored `System Monitor` baseline (`applyMs: 5 ms`).

## Performance Highlights (Measured)
- **APK:** `1.06 MB` (`1,113,589 B`)
- **Cold start:** `455 ms` `TotalTime` (`526 ms` `WaitTime`) — improved vs S4 (`506 ms`)
- **Android total PSS:** `47.1 MB` (`48,267 KB`) — **−9.7 MB vs S4 (`56.8 MB`)**
- **GL mtrack:** `14.4 MB` (`14,772 KB`) — improved vs S4 (`22.7 MB`)
- **Go Core RSS / CPU:** `24.1 MB` / `0.7%`
- **Studio RSS / CPU:** `128.0 MB` / `0.4%`
- **Config apply latency:** `5 ms`
- **USB RTT (`n=41`):** `min 2.02 ms`, `p50 4.70 ms`, `p95 18.41 ms`, `avg 9.20 ms`, `dropped: 0`

## Root Documentation Added/Updated
- New: `STUDIO_EDITOR.md`, `WIDGET_CATALOG.md`, `PROFILE_FORMAT.md`, `ASSET_MANAGEMENT.md`, `PREVIEW_RENDERER.md`, `THEME_EDITOR.md`.
- Updated: `PROJECT_STATE.md`, `SECURITY.md`, `PERFORMANCE.md`, `ROADMAP.md`, `FEATURE_MATRIX.md`.
