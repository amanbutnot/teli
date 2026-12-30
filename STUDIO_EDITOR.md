# DockPanel Studio Editor Architecture (`v0.5.0`)

`DockPanel Studio` is a native ARM64 macOS application built with **SwiftUI** and **AppKit** (`macos/DockPanelStudio/`). No Electron, WebView, Chromium, or browser-based editor components are used.

## Workspace Layout

| Area | Module | Responsibilities |
|---|---|---|
| Top Toolbar | `DashboardEditorView.swift` | Undo/Redo (`⌘Z`/`⌘⇧Z`), Landscape/Portrait switcher, Preview mode (`Live`, `Sample`, `Offline`, `Stale`), Grid & Snap toggles, Zoom slider (`0.75×–1.60×`), Draft vs debounced Live Edit switch, **Apply to Device** (`⌘S`) |
| Left Sidebar | `DashboardEditorView.swift` | Page Manager (create, reorder, switch) + searchable, category-filtered Widget Library |
| Center Canvas | `PreviewCanvasView.swift` | Interactive Android-matched logical canvas (`640×360 dp` / `360×640 dp`), dot-grid overlay, click & Shift-click selection, drag-to-move with grid snap, bottom-right resize handle, collision highlight |
| Right Inspector | `PropertyInspectorView.swift` | Context-sensitive widget/page inspector: X/Y/ColSpan/RowSpan steppers, Title, Metric/Subtitle settings, Global → Page → Widget theme overrides with reset-to-inherited |
| Bottom Status | `DashboardEditorView.swift` | Device connection dot, logical dp resolution, validation error banner, sync status (`In Sync`, `Unsaved Draft`, `Applying…`, `Applied rev N`, `Device Offline`, validation error) |

## Additional Native Views (`ManagersViews.swift`)

- **Profiles** — Manage 4 built-in starter profiles + create/delete custom profiles + native `NSSavePanel`/`NSOpenPanel` `.dockpanel` export/import.
- **Themes** — Switch between `Expressive Dark` and `Monochrome`, toggle compact navigation, reduced motion, and haptic feedback.
- **Assets** — Import PNG/JPEG/WebP images (magic-byte verified, 4 MB cap, SHA-256 deduplicated).
- **Actions & Macros** — Search and run registered Mac actions/macros, inspect execution history, check Accessibility status and open System Settings.
- **Device Manager** — Live specs, RTT percentiles, serial-scoped ADB repair/restart, orientation control, invalid-config rollback test, and **on-demand** live Vivo screenshot capture (no polling).
- **System Monitoring** — Live M4 telemetry cards and full Capability Registry.
- **Protocol Log** — Rolling event log of WS/ADB/config messages.

## Undo / Redo & Editing Modes

- Bounded 40-step snapshot stack (`EditorStore.swift`).
- Continuous drag/resize operations checkpoint **once** on drag start so a single gesture yields a single undo step.
- **Draft mode (default):** local preview edits never touch the phone until **Apply to Device**.
- **Live Edit mode (opt-in):** valid changes debounce by `350 ms` and push automatically via `POST /api/config`.
