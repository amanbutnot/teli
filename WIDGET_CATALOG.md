# DockPanel Widget Catalog (`v0.5.0`)

Defined in `macos/DockPanelStudio/Sources/DockPanelStudio/WidgetCatalog.swift` and rendered natively on Android in `android/app/src/main/java/com/dockpanel/android/widgets/`.

## Available Widgets

| Type ID | Name | Category | Default Span | Min Span | Notes |
|---|---|---|---|---|---|
| `cpu_hero` | CPU Hero | System | `6×3` | `4×2` | Large CPU %, sparkline, 10-core bars |
| `mem_hero` | Memory Hero | System | `6×3` | `4×2` | Horizontal stacked RAM bar, pressure & swap |
| `gpu_tile` | GPU Tile | System | `4×3` | `3×2` | Apple M4 GPU util % & history |
| `metric_sparkline` | Network Sparkline | System | `4×3` | `3×2` | Dual Down/Up throughput & chart |
| `thermal_tile` | Thermal Tile | System | `4×3` | `3×2` | SoC sensor °C & thermal pressure |
| `metric_gauge` | Metric Gauge | System | `3×3` | `2×2` | Compact circular gauge (`cpu`/`gpu`/`memory`/`thermal`) |
| `cpu_detail` | CPU Detail View | System | `12×6` | `6×4` | Full-page per-core P/E monitor |
| `mem_detail` | Memory Detail View | System | `12×6` | `6×4` | Full-page VM breakdown & swap |
| `net_detail` | Network Detail View | System | `12×6` | `6×4` | Interface throughput & cumulative bytes |
| `storage_detail` | Storage Detail View | System | `12×6` | `6×4` | APFS SSD capacity & I/O rates |
| `gpu_detail` | GPU & Thermal View | System | `12×6` | `6×4` | GPU renderer/tiler & thermal sensors |
| `control_deck` | Control Deck | Controls | `12×6` | `6×4` | `DECK`/`APPS`/`MACROS`, volume slider/knob |
| `touchpad_surface` | Touchpad Surface | Controls | `12×6` | `6×4` | Full-area relative Mac trackpad |
| `system_clock` | System Clock | Information | `6×3` | `4×2` | Large desk clock & date |
| `mac_status` | Mac Host Status | Information | `6×3` | `4×2` | Mac name, OS & uptime card |
| `placeholder_card` | Info / Note Card | Information | `4×3` | `2×2` | Customizable title, subtitle & badge |
| `diagnostics_panel` | Device Diagnostics | Information | `12×6` | `6×4` | RTT, memory, protocol & device info |

## Upcoming (Clearly Marked in Studio)

| Type ID | Name | Target Session |
|---|---|---|
| `media_deck` | Full Media Center | Session 8 |
| `pomodoro` | Pomodoro Timer | Session 8 |
| `weather` | Weather | Session 8 |
