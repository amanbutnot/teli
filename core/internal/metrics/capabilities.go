package metrics

import "sync"

type CapabilityRegistry struct {
	mu   sync.RWMutex
	list []MetricCapability
	idx  map[string]int
}

func NewCapabilityRegistry() *CapabilityRegistry {
	r := &CapabilityRegistry{
		idx: make(map[string]int),
	}
	defaults := []MetricCapability{
		{ID: "cpu.total", Name: "CPU Utilization", Unit: "%", DataType: "float", Source: "Mach host_processor_info", IntervalMs: 1000, Availability: AvailTempUnavail, Permission: "none", Reliability: RelPublicAPI},
		{ID: "cpu.per_core", Name: "Per-Core CPU (10 cores)", Unit: "%", DataType: "float[]", Source: "Mach host_processor_info", IntervalMs: 1000, Availability: AvailTempUnavail, Permission: "none", Reliability: RelPublicAPI, Notes: "Topology 4P+6E from sysctl hw.perflevel*"},
		{ID: "cpu.frequency_mhz", Name: "CPU Frequency", Unit: "MHz", DataType: "float", Source: "powermetrics / IOReport", IntervalMs: 0, Availability: AvailPermission, Permission: "root (powermetrics)", Reliability: RelPrivilegedOnly, Notes: "Requires elevated privileges; disabled by default"},
		{ID: "memory.unified", Name: "Unified Memory", Unit: "bytes", DataType: "object", Source: "Mach host_statistics64 + sysctl", IntervalMs: 2000, Availability: AvailTempUnavail, Permission: "none", Reliability: RelPublicAPI, Notes: "Used = Active + Wired + Compressed (matches Activity Monitor App+Wired+Compressed convention)"},
		{ID: "memory.pressure", Name: "Memory Pressure", Unit: "level", DataType: "int", Source: "sysctl kern.memorystatus_vm_pressure_level", IntervalMs: 2000, Availability: AvailTempUnavail, Permission: "none", Reliability: RelPublicAPI, Notes: "1=Normal, 2=Warn, 4=Critical"},
		{ID: "gpu.utilization", Name: "GPU Utilization", Unit: "%", DataType: "int", Source: "IOKit IOAccelerator PerformanceStatistics", IntervalMs: 1000, Availability: AvailTempUnavail, Permission: "none", Reliability: RelExperimentalIOReg, Notes: "Isolated unprivileged IORegistry collector; may change across macOS releases"},
		{ID: "gpu.power_w", Name: "GPU Power", Unit: "W", DataType: "float", Source: "powermetrics / SMC", IntervalMs: 0, Availability: AvailPermission, Permission: "root (powermetrics)", Reliability: RelPrivilegedOnly, Notes: "Unavailable without administrator access"},
		{ID: "gpu.frequency_mhz", Name: "GPU Frequency", Unit: "MHz", DataType: "float", Source: "powermetrics", IntervalMs: 0, Availability: AvailPermission, Permission: "root (powermetrics)", Reliability: RelPrivilegedOnly, Notes: "Unavailable without administrator access"},
		{ID: "thermal.pressure", Name: "Thermal Pressure", Unit: "state", DataType: "int", Source: "NSProcessInfo.thermalState", IntervalMs: 3000, Availability: AvailTempUnavail, Permission: "none", Reliability: RelPublicAPI, Notes: "0=Nominal, 1=Fair, 2=Serious, 3=Critical"},
		{ID: "thermal.sensors", Name: "SoC Die/Dev Temp Sensors", Unit: "°C", DataType: "sensor[]", Source: "IOHIDEventSystemClient (0xff00/5)", IntervalMs: 3000, Availability: AvailTempUnavail, Permission: "none", Reliability: RelExperimentalIOHID, Notes: "Unprivileged PMU tdie/tdev sensors; exact die-to-block mapping undocumented by Apple"},
		{ID: "thermal.fan_rpm", Name: "Fan Speed", Unit: "RPM", DataType: "int", Source: "AppleSMC", IntervalMs: 0, Availability: AvailUnsupported, Permission: "privileged SMC client", Reliability: RelPrivilegedOnly, Notes: "Unprivileged AppleSMCKeysEndpoint does not expose fan RPM on M4"},
		{ID: "storage.capacity", Name: "SSD Capacity (APFS Container)", Unit: "bytes", DataType: "object", Source: "statfs(/System/Volumes/Data)", IntervalMs: 30000, Availability: AvailTempUnavail, Permission: "none", Reliability: RelPublicAPI, Notes: "Shared APFS container used = total - avail (no double counting)"},
		{ID: "storage.throughput", Name: "SSD Read/Write Throughput", Unit: "B/s", DataType: "object", Source: "IOKit IOBlockStorageDriver", IntervalMs: 1000, Availability: AvailTempUnavail, Permission: "none", Reliability: RelPublicAPI},
		{ID: "network.throughput", Name: "Network Throughput", Unit: "B/s", DataType: "object", Source: "getifaddrs AF_LINK", IntervalMs: 1000, Availability: AvailTempUnavail, Permission: "none", Reliability: RelPublicAPI, Notes: "Excludes loopback and virtual tunnels by default"},
		{ID: "processes.top", Name: "Top Processes", Unit: "list", DataType: "process[]", Source: "libproc proc_listallpids + proc_pidinfo", IntervalMs: 3000, Availability: AvailTempUnavail, Permission: "none", Reliability: RelPublicAPI, Notes: "Per-core CPU% convention (may exceed 100% on 10-core M4); no argv/env captured"},
	}
	for i, c := range defaults {
		r.list = append(r.list, c)
		r.idx[c.ID] = i
	}
	return r
}

func (r *CapabilityRegistry) Update(id string, avail Availability, ts int64, errMsg string, intervalMs int) {
	r.mu.Lock()
	defer r.mu.Unlock()
	i, ok := r.idx[id]
	if !ok {
		return
	}
	r.list[i].Availability = avail
	if ts > 0 {
		r.list[i].LastSampleTS = ts
	}
	r.list[i].LastError = errMsg
	if intervalMs > 0 {
		r.list[i].IntervalMs = intervalMs
	}
}

func (r *CapabilityRegistry) List() []MetricCapability {
	r.mu.RLock()
	defer r.mu.RUnlock()
	out := make([]MetricCapability, len(r.list))
	copy(out, r.list)
	return out
}
