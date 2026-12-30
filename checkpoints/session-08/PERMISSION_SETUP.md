# Session 08 — macOS Permission Setup Guide

Current live probe on **Mac mini M4 (`macOS 26.5.2`)**:
- `AXIsProcessTrusted()`: **`false`** (Accessibility NOT granted)
- `CGPreflightScreenCaptureAccess()`: **`false`** (Screen & System Audio Recording NOT granted)

## Required User Grants (Never Bypassed)
1. **Accessibility** — required for Touchpad cursor movement, clicks, scrolling, keyboard shortcuts, Desktop switching, and media key injection.
   - Open: **System Settings → Privacy & Security → Accessibility**
   - Add & enable: `core/bin/dockpanel-core` (and/or `releases/DockPanel-Studio.app` when launched from Studio).
2. **Screen & System Audio Recording** — required for ScreenCaptureKit Screen Mirror, Dedicated Window streaming, and optional system-audio visualization.
   - Open: **System Settings → Privacy & Security → Screen & System Audio Recording**
   - Add & enable: `releases/DockPanel-Studio.app` (and `dockpanel-core` if running capture helper).
3. **Automation (Apple Events)** — macOS will prompt automatically the first time Studio or Core queries Spotify or Apple Music playback metadata.

Both permissions are surfaced live in **DockPanel Studio → Permissions / Display Manager** with one-click shortcuts to System Settings.
