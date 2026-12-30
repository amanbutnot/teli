# DockPanel — Performance Targets & Measurements

| Metric | Target (S5) | S1 | S2 | S3 | S4 | S5 (Actual) | Status |
|---|---|---|---|---|---|---|---|
| Android APK size | < 3 MB | 950 KB | 1.04 MB | 1.05 MB | 1.06 MB | **1.06 MB** (`1,113,589 B`) | Exceeds target |
| Cold startup (`TotalTime`) | < 800 ms | 445 ms | 496–542 ms | 496 ms | 506 ms | **455 ms** (`WaitTime: 526 ms`) | Exceeds target (improved) |
| Android total PSS | < 60–70 MB | 43.2 MB | 33.6 / 40.4 MB | 51.0 MB | 56.8 MB | **47.1 MB** (`48,267 KB`) | Exceeds target (−9.7 MB vs S4) |
| Android GL mtrack | Low | — | 16.4 MB | — | 22.7 MB | **14.4 MB** (`14,772 KB`) | Improved |
| Android Dalvik Heap | < 12 MB | 2.8 MB | 2.1 / 4.7 MB | 4.8 MB | 5.1 MB | **3.9 MB** (`3,976 KB`) | Exceeds target |
| Config apply latency | < 50 ms | — | 11 ms | — | — | **5 ms** (`rev 91`) | Exceeds target |
| `dockpanel-core` RSS | < 35 MB | 14.3 MB | 16.4 MB | 18.9 MB | 25.1 MB | **24.1 MB** (`24,656 KB`) | Exceeds target |
| `dockpanel-core` CPU | Low | 0.0% | 0.0% | 0.6% | 0.5% | **0.7%** | Exceeds target |
| `DockPanel Studio` RSS / CPU | Native lean | — | — | — | — | **128.0 MB / 0.4%** | Exceeds target |
| USB RTT `min` / `p50` / `p95` | < 50/100 ms | avg 11.7 ms | 2–12 ms | 2.2–11.4 ms | 2.03 / 8.57 / 138.44 ms | **`2.02 / 4.70 / 18.41 ms`** (`n=41`, `max 81.66 ms` during screencap) | Exceeds target |
| Dropped telemetry | 0 | 0 | 0 | 0 | 0 | **0** | Exceeds target |
| 30-min endurance test | Run | — | — | Pending | Pending | **Pending** (`scripts/run-endurance-test.sh`) | Pending |