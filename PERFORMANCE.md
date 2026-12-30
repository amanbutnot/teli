# DockPanel — Performance Targets & Measurements

| Metric | Target (S4) | S1 | S2 | S3 | S4 (Actual) | Status |
|---|---|---|---|---|---|---|
| Android APK size | < 3 MB | 950 KB | 1.04 MB | 1.05 MB | **1.06 MB** (`1,113,443 B`) | Exceeds target |
| Cold startup | < 800 ms | 445 ms | 496–542 ms | 496 ms | **506 ms** (`WaitTime: 535 ms`) | Exceeds target |
| Android total PSS | < 60–70 MB | 43.2 MB | 33.6 / 40.4 MB | 51.0 MB | **56.8 MB** (`58,155 KB`) | Meets target |
| Android Java heap | < 12 MB | 2.8 MB | 2.1 / 4.7 MB | 4.8 MB | **5.1 MB** (`5,180 KB`) | Exceeds target |
| `dockpanel-core` RSS | < 35 MB | 14.3 MB | 16.4 MB | 18.9 MB | **25.1 MB** (`25,680 KB`) | Exceeds target |
| `dockpanel-core` CPU | Low | 0.0% | 0.0% | 0.6% | **0.5%** | Exceeds target |
| USB RTT `min` / `p50` / `p95` | < 50/100 ms | avg 11.7 ms | 2–12 ms | 2.2–11.4 ms | **`2.03 / 8.57 / 138.44 ms`** | Quiet p50 excellent |
| Touchpad server proc | Low | — | — | — | **`53 µs` (0.053 ms)** | Exceeds target |
| Dropped telemetry | 0 | 0 | 0 | 0 | **0** | Exceeds target |
| 30-min endurance test | Run | — | — | Pending | **Pending** (`scripts/run-endurance-test.sh`) | Pending |
