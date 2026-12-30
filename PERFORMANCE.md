# DockPanel — Performance Targets & Measurements

## Engineering Targets vs. Session 1 Actuals
| Metric | Target | Session 1 Actual (Measured) | Status |
|---|---|---|---|
| Android APK size | < 20 MB | **950 KB** (972,574 bytes) | Exceeds target (21× under) |
| Android dashboard memory (PSS) | < 80 MB | **43.2 MB** (`44,282 KB`, incl. GL/EGL) | Exceeds target (36.8 MB headroom) |
| Android Java heap | — | **2.8 MB** (`2,812 KB`) | Excellent |
| Android cold startup | < 3,000 ms | **445 ms** (`WaitTime: 469 ms`) | Exceeds target (6.7× faster) |
| Android normal rendering | Stable 30 FPS | Event-driven redraws (~3.6 fps during ping burst) | Continuous rendering benchmark in S2 |
| Touch-to-action / USB RTT | < 100 ms | **avg 11.68 ms** (`min 2.03 ms`, `max 75.34 ms`, Mac n=45) | Exceeds target |
| USB reconnection after ADB ready | < 5 s | Backoff 250 ms → 5,000 ms (full reconnect test in S10) | Pending stress test |
| `dockpanel-core` idle RAM | < 50 MB | **14.3 MB** (`14,656 KB`, 0.0% CPU) | Exceeds target |
| `DockPanelStudio` RSS | — | **116.8 MB** (0.8% CPU) | Normal native SwiftUI app |
| Continuous operation | 24/7 | Not yet tested | Endurance tests in S12 |

All measurements captured on live **Vivo 1609 (`S8GYPJ6599999999`)** and **Mac mini M4 (`Mac16,10`)** on **2026-12-30**.
