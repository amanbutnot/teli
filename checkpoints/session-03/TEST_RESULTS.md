# Session 3 Test Results

## Automated Tests (`go test -race -timeout 15s ./...`)
- `dockpanel/core/internal/adb`: **PASS** (1.45s)
- `dockpanel/core/internal/dashboard`: **PASS** (1.65s)
- `dockpanel/core/internal/hub`: **PASS** (1.66s)
- `dockpanel/core/internal/metrics`: **PASS** (1.52s) — ring buffer bounds, peak downsampling, gap preservation, counter reset, live native M4 collectors
- `dockpanel/core/internal/protocol`: **PASS** (1.63s)

## Physical Vivo 1609 Tests (`S8GYPJ6599999999`, Android 6.0 / API 23)
- APK v1+v2 signatures (`apksigner`): **PASS**
- In-place install preserving data (`adb install -r`): **PASS** (`1,100,509 B`)
- Cold start (`am start -W`): **PASS** (`496 ms`, `WaitTime: 513 ms`)
- Live Overview (`Expressive Dark` & `Monochrome`): **PASS**
- Live CPU Detail (10 M4 per-core bars `6E+4P`, history, `mach_timebase_info`-accurate top CPU procs): **PASS** (`03-cpu-detail-live-procs.png`)
- Live Memory Detail (stacked composition, pressure, swap, top RAM procs): **PASS** (`05-memory-detail.png`)
- Live Network Detail (dual-line `en1` Down/Up + cumulative Rx/Tx): **PASS** (`06-network-detail.png`)
- Live Storage Detail (APFS container + R/W): **PASS** (`07-storage-detail.png`)
- Live GPU & Thermal Detail (`IOAccelerator` + `PMU tdie1` + `NOMINAL` + honest fan/power/freq): **PASS** (`08-gpu-thermal-detail.png`)
- True `720×1280` live Portrait Overview: **PASS** (`09-portrait-overview-live.png`)
- GPU Collector Disabled / Unavailable state (`— N/A`, never fake `0%`): **PASS** (`10-gpu-unavailable-state.png`)
- Stale / Offline state after stopping Core + automatic reconnect on restart: **PASS** (`11-stale-offline-state.png`, `reconnected: True`, `dropped: 0`)
- Memory after live telemetry + page/theme/orientation switches: **PASS** (`51.0 MB` total PSS, `4.8 MB` Java heap)
- Unrelated `SM_S936B` wireless device: untouched.

## Pending / Not Completed
- 30-minute continuous unattended endurance test: **Pending** (`./scripts/run-endurance-test.sh 30` ready).
- macOS Studio screenshot: skipped to avoid triggering an unrequested Screen Recording permission prompt.
