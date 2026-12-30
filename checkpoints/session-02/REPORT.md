# Session 2 Checkpoint Report — Native Rendering Engine, Responsive Layout & Dashboard Foundation

## 1. What Was Implemented
- **Session 1 Issue Fixes:**
  - Fixed Mac friendly hostname using `scutil --get ComputerName` → displays **`Aman’s Mac mini`** instead of `192.168.1.101`.
  - Clearly distinguished in-app `App Java+Native PSS (excl. GL)` from ADB `dumpsys meminfo` total PSS.
  - Delayed initial handshake ping by 350 ms to avoid overlapping startup draw/EGL warm-up.
  - Added reversible `orientationMode` (`auto` / `landscape` / `portrait`) synced via `config_sync`, enabling verified **true `720×1280` portrait capture** on Vivo 1609 despite Funtouch OS 3.0 desk-stand lock.
- **Versioned Schemas (`protocol/schema/v1/` & `assets/themes/`):**
  - `theme.schema.json`, `config.schema.json`, `expressive_dark.json`, `monochrome.json`.
- **Go Core v0.2.0 (`core/`):**
  - Added `core/internal/dashboard/config.go` with strict schema, bounds, and widget-collision validation, atomic persistence (`~/Library/Application Support/DockPanel/dashboard.json`), and separate default **landscape (12×6)** and **portrait (6×10)** profiles.
  - Extended protocol with `config_sync`, `config_ack`, `theme_update`, `navigate`.
  - Added REST control endpoints: `/api/config`, `/api/config/reset`, `/api/config/send-invalid`, `/api/theme`, `/api/page`, `/api/orientation`, `/api/options`.
- **Modular Android Rendering Engine (`android/` v0.2.0):**
  - Replaced monolithic `DockPanelView.kt` with cleanly separated modules:
    - `theme/`: `ThemeTokens`, `ThemeCatalog`, `ThemeResolver` (Global → Page → Widget inheritance + caching).
    - `layout/`: `ConfigModels` (validation + default profiles), `LayoutEngine` (deterministic dp→px logical grid).
    - `render/`: `Typography`, `Primitives` (zero-allocation surfaces, arc gauges, progress bars, smooth/step charts, rotary knobs, toggle switches, crisp vector `Path` icons, dot-grid), `AnimationScheduler` (30 FPS capped, reduced-motion aware, idle-free), `PerfTracker`.
    - `widgets/`: `WidgetContracts` + 11 lifecycle-managed widgets (`system_clock`, `mac_status`, `metric_gauge`, `metric_sparkline`, `action_button`, `slider_control`, `knob_control`, `toggle_control`, `media_deck`, `placeholder_card`, `diagnostics_panel`).
    - `core/ConfigStore.kt`: Atomic local persistence for last-known-good config + local control values.
    - `ui/DashboardView.kt`: Compact status bar (`26dp`), bottom nav bar (`44dp` land / `48dp` port), gesture arbitration (sliders/knobs claim touches so they never trigger page swipes!), horizontal swipe navigation, and toast feedback.
- **Native macOS `DockPanel Studio` v0.2.0 (`macos/DockPanelStudio/`):**
  - Added **Dashboard Config** sidebar pane with live Theme switcher, Page selector, Orientation mode, Behavior toggles, Reset Default, Invalid-Config Rollback tester, and live `config_ack` readout.

## 2. Two Distinct Built-In Themes
- **Expressive Dark (`expressive_dark`)**: Warm charcoal `#101318`, borderless tonal rounded surfaces (`18dp` radius), pastel sky/mint/lavender/peach accents, smooth filled bezier charts, thick rounded arc gauges, pill bottom nav highlight.
- **Monochrome (`monochrome`)**: Pure OLED black `#000000`, subtle dot-grid background overlay, crisp `1dp` hairline borders (`6dp` radius), monospace tabular typography, surgical `#FF3B30` signal-red accent, sharp-step square charts, underline active tab bar.

## 3. Performance Optimization Caught During QA
Initial 16-transition stress testing revealed `canvas.saveLayerAlpha(...)` doubled HWUI `GL mtrack` on Mali-T860 (`15.1 MB → 34.1 MB`, `slow: 17`). Removing `saveLayerAlpha` and using clip + translate produced dramatic improvements:
- **Post-16-transition `GL mtrack`:** `34.1 MB → 16.4 MB` (**−51%**)
- **Post-16-transition Native Heap:** `14.7 MB → 7.0 MB` (**−51%**)
- **Post-16-transition Total PSS:** `65.2 MB → 40.4 MB` (**−24.8 MB / −38%**)
- **Slow frames during optimization pass:** `17 → 0` (**0 slow frames!**)

## 4. Measured Results vs. Targets
| Metric | Session 2 Target | Actual Measured | Status |
|---|---|---|---|
| Android APK size | < 3 MB | **1.04 MB** (`1,086,381 B`) | Exceeds target |
| Cold startup | < 800 ms | **496–542 ms** (`WaitTime: 518–582 ms`) | Exceeds target |
| Total Android PSS (baseline) | < 60 MB | **33.6 MB** (`34,429 KB`) | Exceeds target |
| Total Android PSS (after 16 transitions) | < 60 MB | **40.4 MB** (`41,369 KB`) | Exceeds target |
| Java Heap | < 12 MB | **2.1 MB idle / 4.7 MB post-stress** | Exceeds target |
| Slow frames (>33.3 ms) | Low | **0** (after `saveLayerAlpha` fix) | Exceeds target |
| `dockpanel-core` RSS | < 50 MB | **16.4 MB** (`16,832 KB`, 0.0% CPU) | Exceeds target |
| Invalid config rollback | Safe reject | **`ok: false, rolledBack: true`** | Verified live |
| Dropped telemetry | 0 | **0** | Exceeds target |
| Config sync apply latency | Low | **11 ms** | Verified live |

## 5. Screenshots Captured (Real Vivo 1609)
Under `checkpoints/session-02/screenshots/`:
- `01-expressive-system.png` / `01-expressive-system-polished.png`
- `02-expressive-system-preview.png` (explicit `PREVIEW` badges)
- `03-monochrome-system.png`
- `04-controls-expressive.png` / `04-controls-expressive-polished.png` (slider `83%`, dial `100%`)
- `05-controls-monochrome.png`
- `06-media-expressive.png`
- `07-focus-expressive.png`
- `08-touchpad-expressive.png`
- `09-diagnostics.png` / `09-diagnostics-polished.png` (`slow: 0`)
- `10-portrait-system.png` (**true `720×1280` portrait**)
