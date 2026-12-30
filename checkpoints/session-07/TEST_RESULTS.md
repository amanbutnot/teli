# Session 07 Revised — Test Results

## Automated Builds & Tests
- `cd core && go test -race ./...`: **PASS** (10/10 test packages green, including 30-saver catalog & persistence test).
- `core/bin/dockpanel-core` (`9,124,370 B` / `8.7 MB`): **PASS**.
- `releases/DockPanel-Android.apk` (`1,371,064 B` / `1.31 MB`, v1+v2 signed, cold start `511 ms` / `WaitTime: 573 ms`): **PASS** (0 compile errors).
- `releases/DockPanel-Studio.app` (`3,832,336 B` / `3.7 MB`, ARM64 SwiftUI, `8.08 s`): **PASS**.

## Real Vivo 1609 Visual & Benchmark Verification (`S8GYPJ6599999999`)
- **7-Theme × 6-Page Matrix (42 real screenshots):**
  - Color: [matrix-color-7x6.png](file:///Users/aman/Projects/Personal/teli/checkpoints/session-07/theme-comparison/matrix-color-7x6.png)
  - Grayscale silhouette check: [matrix-grayscale-7x6.png](file:///Users/aman/Projects/Personal/teli/checkpoints/session-07/theme-comparison/matrix-grayscale-7x6.png)
  - Confirmed all 3 visual bugs caught in Pass 1 are **fixed**: Nothing OS & Minimal Monochrome left vertical rails, Neo Brutalism active button & `DOCK!` stamp contrast, Maximalism detail contrast.
- **14 Theme-Signature Screensavers (2×7 sheet + full benchmark):**
  - Sheet: [signature-14-contact-sheet.png](file:///Users/aman/Projects/Personal/teli/checkpoints/session-07/screensaver-comparison/signature-14-contact-sheet.png)
  - Benchmark: [signature-14-screensavers.txt](file:///Users/aman/Projects/Personal/teli/checkpoints/session-07/benchmarks/signature-14-screensavers.txt)
  - Steady-state `glass_orbits`: **`65.4 FPS`** (`12.1 ms`, `twilight`, `26.0°C`)
  - Steady-state `liquid_time`: **`63.0 FPS`** (`15.3 ms`, `twilight`, `26.0°C`)
- **Luminance-aware overlay fix verified:** [15-flip-clock-ivory-overlay-fixed.png](file:///Users/aman/Projects/Personal/teli/checkpoints/session-07/screensaver-comparison/15-flip-clock-ivory-overlay-fixed.png) (`23:42 · CPU 21%` crisp dark ink on Warm Ivory).
- **Variant carryover fix verified:** Every signature saver reported its own clean default variant (`tonal`, `twilight`, `red`, `mono`, `pop`, `green`, `black`, `editorial`).
- **Live 12 s showcase recording:** [s07-revised-showcase.mp4](file:///Users/aman/Projects/Personal/teli/checkpoints/session-07/recordings/s07-revised-showcase.mp4) (`5,296,022 B`, `stop RPC = 1.5 ms`).

## Pending / Not Run
- Unattended 30–60 min endurance & thermal soak tests (ordinary dashboard, Liquid Glass, mixed 30-saver playlist).
- Live macOS Accessibility cursor/shortcut verification (`AXIsProcessTrusted() == false`).
