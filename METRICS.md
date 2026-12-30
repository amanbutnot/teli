# DockPanel — Metrics Architecture & Collection Sources

## Architecture Decision
DockPanel Core (`core/internal/metrics/`) uses **in-process `CGO_ENABLED=1` native C/Objective-C bindings** inside the single `dockpanel-core` binary:
- Zero extra helper daemon processes.
- Zero repeated shell command execution (`top`, `vm_stat`, `ioreg`, etc. are NEVER spawned in monitoring loops).
- Microsecond Mach/IOKit/sysctl/libproc/getifaddrs/IOHID calls.
- Total idle overhead on Mac mini M4: **18.9 MB RSS, ~0.6% of one logical core**.

## Exact Metric Calculations
- **CPU (`cpu.total`, `cpu.per_core`):** Deltas between consecutive `host_processor_info(PROCESSOR_CPU_LOAD_INFO)` ticks (`user`, `system`, `nice`, `idle`). Topology `4P + 6E` verified via `sysctl hw.perflevel0/1.physicalcpu`.
- **Unified Memory (`memory.unified`):** `host_statistics64(HOST_VM_INFO64)`. `Used = Active + Wired + Compressed` (matches Activity Monitor App + Wired + Compressed convention without double-counting overlapping pools). Swap via `sysctl vm.swapusage`. Pressure via `sysctl kern.memorystatus_vm_pressure_level` (`1=NORMAL`, `2=WARN`, `4=CRITICAL`).
- **GPU (`gpu.utilization`):** Isolated, toggleable unprivileged `IOKit IOAccelerator` `PerformanceStatistics` collector (`Device Utilization %`, `Renderer Utilization %`, `Tiler Utilization %`, `In use system memory`, `Alloc system memory`). Classified as `experimental_ioregistry` (no root required, may change across macOS versions).
- **Thermal Pressure (`thermal.pressure`):** Public `NSProcessInfo.processInfo.thermalState` (`0=NOMINAL`, `1=FAIR`, `2=SERIOUS`, `3=CRITICAL`).
- **Thermal Sensors (`thermal.sensors`):** Isolated, toggleable unprivileged `IOHIDEventSystemClient` (`PrimaryUsagePage=0xff00`, `PrimaryUsage=5`) returning **40 real `PMU`/`PMU2` `tdie`/`tdev` sensors + `NAND CH0 temp`**. Default selected sensor displays its exact label (`PMU tdie1`) — never falsely renamed to "CPU Temp".
- **Storage (`storage.capacity`, `storage.throughput`):** `statfs("/System/Volumes/Data")` shared APFS container (`Used = Total - Avail`, preventing APFS volume double counting) + `IOBlockStorageDriver` `Statistics` (`Bytes (Read)`, `Bytes (Write)` deltas).
- **Network (`network.throughput`):** `getifaddrs(AF_LINK)` excluding loopback & virtual tunnels (`lo*`, `awdl*`, `llw*`, `utun*`, `bridge*`) by default; auto-selects busiest active physical `en*` interface (`en1` on this Mac mini).
- **Processes (`processes.top`):** `proc_listallpids` + `proc_pidinfo(PROC_PIDTASKINFO)` + `proc_name` (NO command-line arguments or environment variables collected!). Raw `pti_total_user + pti_total_system` Mach ticks converted to nanoseconds using `mach_timebase_info`. Reported using **per-core % convention** (may exceed 100% on 10-core M4).
