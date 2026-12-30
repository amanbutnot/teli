# DockPanel — Performance Targets & Measurements

| Metric | Target | Session 1 | Session 2 (Actual) | Status |
|---|---|---|---|---|
| Android APK size | < 3 MB (S2) / < 20 MB | 950 KB | **1.04 MB** (`1,086,381 B`) | Exceeds target |
| Android cold startup | < 800 ms (S2) / < 3 s | 445 ms | **496–542 ms** (`WaitTime: 518–582 ms`) | Exceeds target |
| Android total PSS (baseline) | < 60 MB (S2) / < 80 MB | 43.2 MB | **33.6 MB** (`34,429 KB`) | **−22% vs S1** |
| Android total PSS (after 16 transitions) | < 60 MB | — | **40.4 MB** (`41,369 KB`, post-fix) | **−38% vs pre-fix 65.2 MB** |
| Android GL mtrack (after 16 transitions) | Flat | 19.2 MB | **16.4 MB** (`16,772 KB`, no `saveLayerAlpha`) | Fixed (−51%) |
| Android Java heap | < 12 MB | 2.8 MB | **2.1 MB idle / 4.7 MB post-stress** | Exceeds target |
| Slow frames (>33.3 ms) | Minimal | — | **0** (post-`saveLayerAlpha` removal) | Exceeds target |
| USB RTT (quiet steady-state) | < 100 ms | avg 11.68 ms | **min 1.92–2.96 ms, quiet 3–12 ms** (burst spikes up to 195 ms during screencap) | Exceeds target |
| `dockpanel-core` idle RSS | < 50 MB | 14.3 MB | **16.4 MB** (`16,832 KB`, 0.0% CPU) | Exceeds target |
| Config sync apply latency | Low | — | **11 ms** | Verified live |
| Dropped telemetry | 0 | 0 | **0** | Exceeds target |

All measurements captured on live **Vivo 1609 (`S8GYPJ6599999999`)** and **Mac mini M4 (`Mac16,10`)** on **2026-12-30**.
