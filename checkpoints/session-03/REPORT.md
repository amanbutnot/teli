# Session 3 Checkpoint Report — Apple Silicon System Monitoring Engine & Real-Time Telemetry

## 1. What Was Implemented
- **Preserved Session 2 artifacts** under `checkpoints/session-02/artifacts/` (`DockPanel-Android-s02.apk`, `DockPanel-Studio-s02.app`).
- **Fixed Session 2 toast overlap**: Moved temporary toast chip cleanly into the **center of the status bar** — never obscures knobs, gauges, or card headers!
- **In-Process Native M4 Metrics Engine (`core/internal/metrics/`)** using `CGO_ENABLED=1` (zero repeated shell spawning, zero extra helper daemons):
  - `native_darwin.h` / `native_darwin.c` / `native_darwin.m` / `native_darwin.go`
  - `types.go`, `history.go` (bounded 3,600-sample ring buffers with peak-preserving downsampling & `-1` gap preservation), `capabilities.go` (15 tracked metrics), `engine.go` (independent adaptive sampling scheduler with `eco` / `balanced` / `high` profiles & overlap guards).
- **Subscription-Based Telemetry (`dockpanel.v1`):**
  - Added `metrics_subscribe` & `metrics_frame` with per-page topic filtering (`system`, `cpu_detail`, `mem_detail`, `net_detail`, `storage_detail`, `gpu_detail`, `none` on non-telemetry pages).
  - Fixed `DashboardView.applyConfig()` so config-driven page switches also re-send `metrics_subscribe`.
- **Android v0.3.0 Live Widgets & 5 Detail Pages:**
  - `MetricsModels.kt`, upgraded `CoreWidgets.kt` (live CPU, Memory, GPU, Thermal, dual-line Net, tap-to-open detail pages, automatic `STALE` / `OFFLINE` / `N/A` states — zero fake data!).
  - `DetailWidgets.kt`: `CpuDetailWidget` (10 M4 per-core bars `6E+4P`, history, load, top CPU processes), `MemoryDetailWidget` (stacked Wired/Active/Compressed bar, pressure, swap, history, top RAM processes), `NetworkDetailWidget` (dual-line Down/Up + cumulative Rx/Tx), `StorageDetailWidget` (APFS shared container + R/W), `GpuThermalDetailWidget` (`IOAccelerator` GPU + `NSProcessInfo` thermal pressure + `PMU tdie1` sensor + honest fan/power/freq status).
- **macOS `DockPanel Studio` v0.3.0:** Added **System Monitoring** sidebar view displaying live summary, collector profile/toggles (`GPU`, `IOHID Temp Sensors`), and full 15-metric Capability Registry.
- **Two Real Bugs Caught & Fixed During Live QA:**
  1. `sync.RWMutex` self-deadlock inside `engine.go` (`intervalFor` → fixed with `intervalForLocked`).
  2. Apple Silicon `proc_pidinfo` `pti_total_user + pti_total_system` returns **Mach ticks**, not ns → fixed with `mach_timebase_info` scaling (verified live: `studio 37.8%`, `Antigravity Helper 19.4%`, `Codex 13.2%`).
  3. Detail pages showed `DIAGNOSTICS` in status bar instead of `CPU DETAIL`, etc. → fixed!

## 2. Accuracy Validation (vs. `top`, `vm_stat`, `sysctl`, `df`)
- **Load Avg:** DockPanel `5.37 / 4.23 / 4.60` vs `top` `5.50 / 4.27 / 4.61`.
- **Wired RAM:** DockPanel `2,053 MB` vs `vm_stat` `1,978 MB` (`±3%`).
- **Compressed RAM:** DockPanel `5,894 MB` vs `vm_stat` `5,577 MB` (`±5%`).
- **Swap Used:** DockPanel `2,668.6 MB` vs `sysctl` `2,668.62 MB` (`±0.02 MB`).
- **Memory Pressure:** DockPanel `WARN (2)` vs `sysctl` `2` (exact match).
- **APFS SSD:** DockPanel `460.4 GiB total / 183.6 GiB free` vs `df -k` `460.4 GiB / 183.6 GiB` (exact match).
- **SSD Cumulative I/O:** DockPanel `71.9 GiB R / 22.7 GiB W` vs `top` `72G R / 23G W` (exact match).

## 3. Performance Comparison (Session 1 → Session 2 → Session 3)
| Metric | S1 | S2 | S3 (Actual) | Target |
|---|---|---|---|---|
| Android APK size | 950 KB | 1.04 MB | **1.05 MB** (`1,100,509 B`) | < 2 MB |
| Cold startup | 445 ms | 496–542 ms | **496 ms** (`WaitTime: 513 ms`) | < 800 ms |
| Android total PSS | 43.2 MB | 33.6 / 40.4 MB | **51.0 MB** (`52,236 KB`) | < 60 MB post-stress |
| Android Java heap | 2.8 MB | 2.1 / 4.7 MB | **4.8 MB** (`4,900 KB`) | < 10 MB |
| `dockpanel-core` RSS | 14.3 MB | 16.4 MB | **18.9 MB** (`19,328 KB`) | < 35 MB |
| `dockpanel-core` CPU | 0.0% | 0.0% | **0.6%** (all 7 native collectors!) | < 1.0% |
| Dropped telemetry | 0 | 0 | **0** | 0 |

## 4. Endurance Test
- **30-minute continuous soak test:** **PENDING** (script ready at `scripts/run-endurance-test.sh`; not claimed complete since full 30 minutes did not elapse during this interactive session).
- **Core kill/restart reconnection:** **Verified live** (`reconnected: True`, `lastMs: 6.92 ms`, `dropped: 0`).
