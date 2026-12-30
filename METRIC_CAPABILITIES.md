# DockPanel — Metric Capabilities Matrix (Mac mini M4, macOS 26.5.2)

| Metric ID | Name | Unit | Source | Interval | Availability | Permission | Reliability |
|---|---|---|---|---|---|---|---|
| `cpu.total` | CPU Utilization | % | Mach `host_processor_info` | 1000 ms | **Available** | None | `public_api` |
| `cpu.per_core` | Per-Core CPU (10 cores) | % | Mach `host_processor_info` + `sysctl` | 1000 ms | **Available** | None | `public_api` |
| `memory.unified` | Unified Memory | bytes | Mach `host_statistics64` + `sysctl` | 2000 ms | **Available** | None | `public_api` |
| `memory.pressure` | Memory Pressure | level | `sysctl kern.memorystatus_vm_pressure_level` | 2000 ms | **Available** | None | `public_api` |
| `gpu.utilization` | GPU Utilization & Mem | % / B | IOKit `IOAccelerator` `PerformanceStatistics` | 1000 ms | **Available** (toggleable) | None | `experimental_ioregistry` |
| `thermal.pressure` | Thermal Pressure | state | `NSProcessInfo.thermalState` | 3000 ms | **Available** | None | `public_api` |
| `thermal.sensors` | 40 PMU Die/Dev Temp Sensors | °C | `IOHIDEventSystemClient` (`0xff00/5`) | 3000 ms | **Available** (toggleable) | None | `experimental_iohid` |
| `storage.capacity` | APFS Container Capacity | bytes | `statfs(/System/Volumes/Data)` | 30000 ms | **Available** | None | `public_api` |
| `storage.throughput` | SSD Read/Write | B/s | IOKit `IOBlockStorageDriver` | 1000 ms | **Available** | None | `public_api` |
| `network.throughput` | Network Down/Up | B/s | `getifaddrs(AF_LINK)` | 1000 ms | **Available** | None | `public_api` |
| `processes.top` | Top CPU/RAM Processes | list | `libproc` (`proc_pidinfo` + `mach_timebase_info`) | 4000 ms | **Available** | None | `public_api` |
| `cpu.frequency_mhz` | CPU Current Frequency | MHz | `powermetrics` / `IOReport` | — | **Permission required** | root | `privileged_required` |
| `gpu.power_w` | GPU Power Draw | W | `powermetrics` / SMC | — | **Permission required** | root | `privileged_required` |
| `gpu.frequency_mhz` | GPU Frequency | MHz | `powermetrics` | — | **Permission required** | root | `privileged_required` |
| `thermal.fan_rpm` | Fan Speed | RPM | `AppleSMC` | — | **Unsupported** | privileged SMC | `privileged_required` |
