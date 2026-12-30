# DockPanel — Performance Targets & Measurements

| Metric | Target (S3) | S1 | S2 | S3 (Actual) | Status |
|---|---|---|---|---|---|
| Android APK size | < 2 MB | 950 KB | 1.04 MB | **1.05 MB** (`1,100,509 B`) | Exceeds target |
| Cold startup | < 800 ms | 445 ms | 496–542 ms | **496 ms** (`WaitTime: 513 ms`) | Exceeds target |
| Android total PSS | < 60 MB post-stress | 43.2 MB | 33.6 / 40.4 MB | **51.0 MB** (`52,236 KB`) | Meets target |
| Android Java heap | < 10 MB | 2.8 MB | 2.1 / 4.7 MB | **4.8 MB** (`4,900 KB`) | Exceeds target |
| `dockpanel-core` RSS | < 35 MB | 14.3 MB | 16.4 MB | **18.9 MB** (`19,328 KB`) | Exceeds target |
| `dockpanel-core` CPU | < 1.0% (1 core) | 0.0% | 0.0% | **0.6%** (7 live collectors) | Exceeds target |
| USB RTT (quiet steady) | < 100 ms | avg 11.68 ms | 2–12 ms | **2.2–11.4 ms** (spikes during screencap) | Exceeds target |
| Dropped telemetry | 0 | 0 | 0 | **0** | Exceeds target |
| 30-min endurance test | Run | — | — | **Pending** (`scripts/run-endurance-test.sh`) | Pending |
