package metrics

import (
	"math"
	"sort"
	"strings"
	"sync"
	"sync/atomic"
	"time"
)

const HistoryCapacity = 3600 // Up to 1 hour at 1s granularity (compact float32 = 14 KB/series)

type Engine struct {
	host StaticHostRef
	caps *CapabilityRegistry

	mu       sync.RWMutex
	settings CollectorSettings
	seq      atomic.Int64

	cpu       CPUSnapshot
	mem       MemorySnapshot
	gpu       GPUSnapshot
	thermal   ThermalSnapshot
	storage   StorageSnapshot
	network   NetworkSnapshot
	processes ProcessesSnapshot

	// Prior counters for delta calculation
	prevCPU      []RawCPUTicks
	prevCPUTs    time.Time
	prevStoreR   uint64
	prevStoreW   uint64
	prevStoreTs  time.Time
	prevNetRx    uint64
	prevNetTx    uint64
	prevNetIface string
	prevNetTs    time.Time
	prevProcs    map[int]uint64
	prevProcsTs  time.Time

	// Bounded ring buffers
	histCPU     *RingHistory
	histMem     *RingHistory
	histGPU     *RingHistory
	histNetDown *RingHistory
	histNetUp   *RingHistory
	histDiskR   *RingHistory
	histDiskW   *RingHistory
	histTemp    *RingHistory

	// Overlap guards (one bit per collector)
	runningCPU  atomic.Bool
	runningMem  atomic.Bool
	runningGPU  atomic.Bool
	runningThm  atomic.Bool
	runningSto  atomic.Bool
	runningNet  atomic.Bool
	runningProc atomic.Bool

	onUpdate func(Snapshot)
	stopCh   chan struct{}
	onceStop sync.Once
}

type StaticHostRef struct {
	PerfCores    int
	EffCores     int
	BootTimeUnix int64
}

func NewEngine(host StaticHostRef, onUpdate func(Snapshot)) *Engine {
	return &Engine{
		host: host,
		caps: NewCapabilityRegistry(),
		settings: CollectorSettings{
			Profile:           "balanced",
			GPUEnabled:        true,
			TempSensorsEnable: true,
			SelectedSensor:    "PMU tdie1",
			SelectedNetIface:  "",
			NetUnit:           "MB/s",
		},
		prevProcs:   make(map[int]uint64, 512),
		histCPU:     NewRingHistory(HistoryCapacity),
		histMem:     NewRingHistory(HistoryCapacity),
		histGPU:     NewRingHistory(HistoryCapacity),
		histNetDown: NewRingHistory(HistoryCapacity),
		histNetUp:   NewRingHistory(HistoryCapacity),
		histDiskR:   NewRingHistory(HistoryCapacity),
		histDiskW:   NewRingHistory(HistoryCapacity),
		histTemp:    NewRingHistory(HistoryCapacity),
		onUpdate:    onUpdate,
		stopCh:      make(chan struct{}),
	}
}

func (e *Engine) Start() {
	// Perform initial baseline sampling synchronously so first Snapshot has real data fast.
	e.collectCPU()
	e.collectMem()
	e.collectGPU()
	e.collectThermal()
	e.collectStorage(true)
	e.collectNetwork()
	e.collectProcesses()

	go e.loop("cpu", func() time.Duration { return e.intervalFor("cpu") }, &e.runningCPU, e.collectCPU)
	go e.loop("mem", func() time.Duration { return e.intervalFor("mem") }, &e.runningMem, e.collectMem)
	go e.loop("gpu", func() time.Duration { return e.intervalFor("gpu") }, &e.runningGPU, e.collectGPU)
	go e.loop("thermal", func() time.Duration { return e.intervalFor("thermal") }, &e.runningThm, e.collectThermal)
	go e.loop("storage", func() time.Duration { return e.intervalFor("storage") }, &e.runningSto, func() { e.collectStorage(false) })
	go e.loop("net", func() time.Duration { return e.intervalFor("net") }, &e.runningNet, e.collectNetwork)
	go e.loop("proc", func() time.Duration { return e.intervalFor("proc") }, &e.runningProc, e.collectProcesses)

	// Periodic broadcast tick aligned to 1s (balanced) / 2s (eco) / 750ms (high)
	go func() {
		capTick := 0
		for {
			dur := e.intervalFor("broadcast")
			select {
			case <-e.stopCh:
				return
			case <-time.After(dur):
				capTick++
				if capTick >= 30 {
					capTick = 0
					e.collectStorage(true)
				}
				if e.onUpdate != nil {
					e.onUpdate(e.Snapshot(nil, 48))
				}
			}
		}
	}()
}

func (e *Engine) Stop() {
	e.onceStop.Do(func() {
		close(e.stopCh)
	})
}

func (e *Engine) intervalFor(kind string) time.Duration {
	e.mu.RLock()
	defer e.mu.RUnlock()
	return e.intervalForLocked(kind)
}

func (e *Engine) intervalForLocked(kind string) time.Duration {
	prof := e.settings.Profile
	switch prof {
	case "eco":
		switch kind {
		case "cpu", "net", "storage", "gpu", "broadcast":
			return 2 * time.Second
		case "mem":
			return 4 * time.Second
		case "thermal":
			return 6 * time.Second
		case "proc":
			return 8 * time.Second
		}
	case "high":
		switch kind {
		case "cpu", "net", "storage", "gpu":
			return 750 * time.Millisecond
		case "broadcast":
			return 750 * time.Millisecond
		case "mem":
			return 1500 * time.Millisecond
		case "thermal":
			return 2 * time.Second
		case "proc":
			return 3 * time.Second
		}
	}
	// balanced default
	switch kind {
	case "cpu", "net", "storage", "gpu", "broadcast":
		return 1 * time.Second
	case "mem":
		return 2 * time.Second
	case "thermal":
		return 3 * time.Second
	case "proc":
		return 4 * time.Second
	}
	return 2 * time.Second
}

func (e *Engine) loop(_ string, getInterval func() time.Duration, guard *atomic.Bool, fn func()) {
	for {
		d := getInterval()
		select {
		case <-e.stopCh:
			return
		case <-time.After(d):
			if !guard.CompareAndSwap(false, true) {
				// Prevent overlapping collector runs.
				continue
			}
			func() {
				defer guard.Store(false)
				fn()
			}()
		}
	}
}

func (e *Engine) GetSettings() CollectorSettings {
	e.mu.RLock()
	defer e.mu.RUnlock()
	return e.settings
}

func (e *Engine) UpdateSettings(next CollectorSettings) {
	if next.Profile != "eco" && next.Profile != "balanced" && next.Profile != "high" {
		next.Profile = "balanced"
	}
	if next.NetUnit == "" {
		next.NetUnit = "MB/s"
	}
	e.mu.Lock()
	ifaceChanged := e.settings.SelectedNetIface != next.SelectedNetIface
	e.settings = next
	if ifaceChanged {
		e.prevNetIface = ""
	}
	e.mu.Unlock()
	e.collectGPU()
	e.collectThermal()
}

func (e *Engine) collectCPU() {
	now := time.Now()
	ticks, ok := readCPUTicks()
	load, loadOK := readLoadAvg()
	if !ok || len(ticks) == 0 {
		e.caps.Update("cpu.total", AvailTempUnavail, 0, "host_processor_info failed", int(e.intervalFor("cpu").Milliseconds()))
		return
	}

	e.mu.Lock()
	defer e.mu.Unlock()

	snap := CPUSnapshot{
		CoreCount: len(ticks),
		PerfCores: e.host.PerfCores,
		EffCores:  e.host.EffCores,
		TS:        now.UnixMilli(),
	}
	if loadOK {
		snap.Load1, snap.Load5, snap.Load15 = load[0], load[1], load[2]
	}

	if len(e.prevCPU) == len(ticks) && !e.prevCPUTs.IsZero() && now.Sub(e.prevCPUTs) < 30*time.Second {
		perCore := make([]float64, len(ticks))
		var totUser, totSys, totIdle, totNice uint64
		valid := true
		for i := range ticks {
			du := deltaUint(ticks[i].User, e.prevCPU[i].User)
			ds := deltaUint(ticks[i].System, e.prevCPU[i].System)
			di := deltaUint(ticks[i].Idle, e.prevCPU[i].Idle)
			dn := deltaUint(ticks[i].Nice, e.prevCPU[i].Nice)
			total := du + ds + di + dn
			if total == 0 {
				valid = false
				break
			}
			perCore[i] = clampPct(float64(du+ds+dn) * 100.0 / float64(total))
			totUser += du
			totSys += ds
			totIdle += di
			totNice += dn
		}
		allTot := totUser + totSys + totIdle + totNice
		if valid && allTot > 0 {
			snap.Available = true
			snap.UserPct = clampPct(float64(totUser+totNice) * 100.0 / float64(allTot))
			snap.SystemPct = clampPct(float64(totSys) * 100.0 / float64(allTot))
			snap.IdlePct = clampPct(float64(totIdle) * 100.0 / float64(allTot))
			snap.TotalPct = clampPct(float64(totUser+totSys+totNice) * 100.0 / float64(allTot))
			snap.PerCorePct = perCore
			e.cpu = snap
			e.histCPU.Push(float32(snap.TotalPct))
			ms := int(e.intervalForLocked("cpu").Milliseconds())
			e.caps.Update("cpu.total", AvailAvailable, snap.TS, "", ms)
			e.caps.Update("cpu.per_core", AvailAvailable, snap.TS, "", ms)
		}
	}
	e.prevCPU = ticks
	e.prevCPUTs = now
}

func (e *Engine) collectMem() {
	now := time.Now()
	m, ok := readMemStats()
	if !ok || m.TotalBytes == 0 {
		e.caps.Update("memory.unified", AvailTempUnavail, 0, "host_statistics64 failed", int(e.intervalFor("mem").Milliseconds()))
		return
	}
	used := m.ActiveBytes + m.WiredBytes + m.CompressedBytes
	if used > m.TotalBytes {
		used = m.TotalBytes
	}
	avail := m.TotalBytes - used
	pLabel := pressureLevelLabel(m.PressureLevel)
	snap := MemorySnapshot{
		Available:       true,
		TotalBytes:      m.TotalBytes,
		UsedBytes:       used,
		UsedPct:         clampPct(float64(used) * 100.0 / float64(m.TotalBytes)),
		AvailableBytes:  avail,
		ActiveBytes:     m.ActiveBytes,
		InactiveBytes:   m.InactiveBytes,
		WiredBytes:      m.WiredBytes,
		CompressedBytes: m.CompressedBytes,
		FreeBytes:       m.FreeBytes,
		SwapTotalBytes:  m.SwapTotalBytes,
		SwapUsedBytes:   m.SwapUsedBytes,
		PressureLevel:   m.PressureLevel,
		PressureLabel:   pLabel,
		TS:              now.UnixMilli(),
	}
	e.mu.Lock()
	e.mem = snap
	e.histMem.Push(float32(snap.UsedPct))
	e.mu.Unlock()
	ms := int(e.intervalFor("mem").Milliseconds())
	e.caps.Update("memory.unified", AvailAvailable, snap.TS, "", ms)
	e.caps.Update("memory.pressure", AvailAvailable, snap.TS, "", ms)
}

func (e *Engine) collectGPU() {
	now := time.Now()
	e.mu.RLock()
	enabled := e.settings.GPUEnabled
	e.mu.RUnlock()

	if !enabled {
		e.mu.Lock()
		e.gpu = GPUSnapshot{Available: false, Enabled: false, UtilPct: -1, Source: "disabled", TS: now.UnixMilli()}
		e.mu.Unlock()
		e.caps.Update("gpu.utilization", AvailDisabled, 0, "Disabled in settings", 0)
		return
	}

	g, ok := readGPUStats()
	if !ok || g.DeviceUtilPct < 0 {
		e.mu.Lock()
		e.gpu = GPUSnapshot{Available: false, Enabled: true, UtilPct: -1, Source: "IOAccelerator", LastError: "PerformanceStatistics unavailable", TS: now.UnixMilli()}
		e.mu.Unlock()
		e.caps.Update("gpu.utilization", AvailUnsupported, 0, "IOAccelerator stats unavailable", 0)
		return
	}

	snap := GPUSnapshot{
		Available:     true,
		Enabled:       true,
		Model:         g.Model,
		UtilPct:       g.DeviceUtilPct,
		RendererPct:   g.RendererUtilPct,
		TilerPct:      g.TilerUtilPct,
		InUseMemBytes: g.InUseMemBytes,
		AllocMemBytes: g.AllocMemBytes,
		Source:        "IOAccelerator PerformanceStatistics",
		TS:            now.UnixMilli(),
	}
	e.mu.Lock()
	e.gpu = snap
	e.histGPU.Push(float32(snap.UtilPct))
	e.mu.Unlock()
	e.caps.Update("gpu.utilization", AvailAvailable, snap.TS, "", int(e.intervalFor("gpu").Milliseconds()))
}

func (e *Engine) collectThermal() {
	now := time.Now()
	e.mu.RLock()
	sensorsOn := e.settings.TempSensorsEnable
	selected := e.settings.SelectedSensor
	e.mu.RUnlock()

	state := readThermalState()
	snap := ThermalSnapshot{
		PressureAvailable: state >= 0,
		PressureLevel:     state,
		PressureLabel:     thermalStateLabel(state),
		SensorsEnabled:    sensorsOn,
		SelectedSensor:    selected,
		FanRPMAvailable:   false,
		TS:                now.UnixMilli(),
	}
	if state >= 0 {
		e.caps.Update("thermal.pressure", AvailAvailable, snap.TS, "", int(e.intervalFor("thermal").Milliseconds()))
	} else {
		e.caps.Update("thermal.pressure", AvailUnsupported, 0, "NSProcessInfo thermalState unavailable", 0)
	}

	if !sensorsOn {
		e.caps.Update("thermal.sensors", AvailDisabled, 0, "Disabled in settings", 0)
	} else {
		rawSensors, ok := readTempSensors()
		if ok && len(rawSensors) > 0 {
			list := make([]SensorReading, len(rawSensors))
			foundSelected := false
			for i, s := range rawSensors {
				list[i] = SensorReading{Name: s.Name, Celsius: math.Round(s.Celsius*10) / 10}
				if s.Name == selected {
					snap.SelectedCelsius = list[i].Celsius
					foundSelected = true
				}
			}
			if !foundSelected {
				// Pick first die sensor honestly if available, else first sensor, always keeping exact name.
				pick := list[0]
				for _, s := range list {
					if strings.Contains(strings.ToLower(s.Name), "tdie") {
						pick = s
						break
					}
				}
				snap.SelectedSensor = pick.Name
				snap.SelectedCelsius = pick.Celsius
			}
			snap.SensorsAvailable = true
			snap.Sensors = list
			e.caps.Update("thermal.sensors", AvailAvailable, snap.TS, "", int(e.intervalFor("thermal").Milliseconds()))
		} else {
			e.caps.Update("thermal.sensors", AvailUnsupported, 0, "No readable IOHID temp sensors", 0)
		}
	}

	e.mu.Lock()
	e.thermal = snap
	if snap.SensorsAvailable {
		e.histTemp.Push(float32(snap.SelectedCelsius))
	}
	e.mu.Unlock()
}

func (e *Engine) collectStorage(includeCap bool) {
	now := time.Now()
	s, ok := readStorageStats()
	if !ok {
		return
	}
	e.mu.Lock()
	defer e.mu.Unlock()

	snap := e.storage
	snap.TS = now.UnixMilli()
	if includeCap && s.CapOK && s.TotalBytes > 0 {
		snap.CapAvailable = true
		snap.TotalBytes = s.TotalBytes
		snap.UsedBytes = s.UsedBytes
		snap.AvailBytes = s.AvailBytes
		snap.UsedPct = clampPct(float64(s.UsedBytes) * 100.0 / float64(s.TotalBytes))
		e.caps.Update("storage.capacity", AvailAvailable, snap.TS, "", 30000)
	}
	if s.IOOK {
		if !e.prevStoreTs.IsZero() && now.After(e.prevStoreTs) {
			dt := now.Sub(e.prevStoreTs).Seconds()
			if dt > 0.1 && dt < 30.0 {
				dr := deltaUint(s.BytesRead, e.prevStoreR)
				dw := deltaUint(s.BytesWritten, e.prevStoreW)
				snap.IOAvailable = true
				snap.ReadBps = float64(dr) / dt
				snap.WriteBps = float64(dw) / dt
				snap.TotalRead = s.BytesRead
				snap.TotalWritten = s.BytesWritten
				e.histDiskR.Push(float32(snap.ReadBps / (1024 * 1024)))
				e.histDiskW.Push(float32(snap.WriteBps / (1024 * 1024)))
				e.caps.Update("storage.throughput", AvailAvailable, snap.TS, "", int(e.intervalForLocked("storage").Milliseconds()))
			}
		}
		e.prevStoreR = s.BytesRead
		e.prevStoreW = s.BytesWritten
		e.prevStoreTs = now
	}
	e.storage = snap
}

func (e *Engine) collectNetwork() {
	now := time.Now()
	ifaces, ok := readNetIfaces()
	if !ok || len(ifaces) == 0 {
		e.caps.Update("network.throughput", AvailTempUnavail, 0, "getifaddrs failed", 0)
		return
	}

	e.mu.Lock()
	defer e.mu.Unlock()

	summaries := make([]NetworkIfaceSummary, 0, len(ifaces))
	var chosen *RawNetIface
	pref := e.settings.SelectedNetIface

	for i := range ifaces {
		f := &ifaces[i]
		if f.IsLoopback {
			continue
		}
		if f.Up || f.Name == pref {
			summaries = append(summaries, NetworkIfaceSummary{
				Name: f.Name, Up: f.Up, IsLoopback: f.IsLoopback, RxBytes: f.RxBytes, TxBytes: f.TxBytes,
			})
		}
		if pref != "" && f.Name == pref {
			chosen = f
		}
	}
	if chosen == nil {
		// Pick active physical interface (en0/en1/...) with highest cumulative traffic, ignoring virtual tunnels.
		for i := range ifaces {
			f := &ifaces[i]
			if !f.Up || f.IsLoopback || !isPrimaryNetName(f.Name) {
				continue
			}
			if chosen == nil || (f.RxBytes+f.TxBytes) > (chosen.RxBytes+chosen.TxBytes) {
				chosen = f
			}
		}
	}
	if chosen == nil {
		e.network = NetworkSnapshot{Available: false, Interfaces: summaries, Unit: e.settings.NetUnit, TS: now.UnixMilli()}
		e.caps.Update("network.throughput", AvailTempUnavail, 0, "No active network interface", 0)
		return
	}

	snap := NetworkSnapshot{
		Available:  true,
		Interface:  chosen.Name,
		Up:         chosen.Up,
		TotalRx:    chosen.RxBytes,
		TotalTx:    chosen.TxBytes,
		Unit:       e.settings.NetUnit,
		Interfaces: summaries,
		TS:         now.UnixMilli(),
	}

	if e.prevNetIface == chosen.Name && !e.prevNetTs.IsZero() {
		dt := now.Sub(e.prevNetTs).Seconds()
		if dt > 0.1 && dt < 30.0 {
			drx := deltaUint(chosen.RxBytes, e.prevNetRx)
			dtx := deltaUint(chosen.TxBytes, e.prevNetTx)
			snap.DownBps = float64(drx) / dt
			snap.UpBps = float64(dtx) / dt
			e.histNetDown.Push(float32(snap.DownBps / (1024 * 1024)))
			e.histNetUp.Push(float32(snap.UpBps / (1024 * 1024)))
		}
	}
	e.prevNetIface = chosen.Name
	e.prevNetRx = chosen.RxBytes
	e.prevNetTx = chosen.TxBytes
	e.prevNetTs = now
	e.network = snap
	e.caps.Update("network.throughput", AvailAvailable, snap.TS, "", int(e.intervalForLocked("net").Milliseconds()))
}

func (e *Engine) collectProcesses() {
	now := time.Now()
	procs, ok := readProcesses()
	if !ok || len(procs) == 0 {
		return
	}

	e.mu.Lock()
	defer e.mu.Unlock()

	var dtNs float64
	if !e.prevProcsTs.IsZero() && now.After(e.prevProcsTs) {
		dtNs = float64(now.Sub(e.prevProcsTs).Nanoseconds())
	}

	entries := make([]ProcessEntry, 0, len(procs))
	newMap := make(map[int]uint64, len(procs))
	for _, p := range procs {
		newMap[p.PID] = p.CPUTimeNs
		var cpuPct float64
		if dtNs > 1e8 {
			if prevNs, exists := e.prevProcs[p.PID]; exists && p.CPUTimeNs >= prevNs {
				cpuPct = float64(p.CPUTimeNs-prevNs) * 100.0 / dtNs
			}
		}
		entries = append(entries, ProcessEntry{
			PID:           p.PID,
			Name:          p.Name,
			CPUPct:        math.Round(cpuPct*10) / 10,
			ResidentBytes: p.ResidentBytes,
		})
	}
	e.prevProcs = newMap
	e.prevProcsTs = now

	byCPU := make([]ProcessEntry, len(entries))
	copy(byCPU, entries)
	sort.Slice(byCPU, func(i, j int) bool { return byCPU[i].CPUPct > byCPU[j].CPUPct })
	if len(byCPU) > 8 {
		byCPU = byCPU[:8]
	}

	byMem := make([]ProcessEntry, len(entries))
	copy(byMem, entries)
	sort.Slice(byMem, func(i, j int) bool { return byMem[i].ResidentBytes > byMem[j].ResidentBytes })
	if len(byMem) > 8 {
		byMem = byMem[:8]
	}

	e.processes = ProcessesSnapshot{
		Available: true,
		TopCPU:    byCPU,
		TopMem:    byMem,
		Note:      "Per-core CPU% (may exceed 100% on 10-core M4)",
		TS:        now.UnixMilli(),
	}
	e.caps.Update("processes.top", AvailAvailable, now.UnixMilli(), "", int(e.intervalForLocked("proc").Milliseconds()))
}

func (e *Engine) Snapshot(subscribed []string, maxPoints int) Snapshot {
	e.mu.RLock()
	defer e.mu.RUnlock()

	uptime := int64(0)
	if e.host.BootTimeUnix > 0 {
		uptime = time.Now().Unix() - e.host.BootTimeUnix
		if uptime < 0 {
			uptime = 0
		}
	}
	if maxPoints <= 0 {
		maxPoints = 48
	}

	wantAll := len(subscribed) == 0
	want := func(key string) bool {
		if wantAll {
			return true
		}
		for _, s := range subscribed {
			if s == key {
				return true
			}
		}
		return false
	}

	snap := Snapshot{
		Seq:          e.seq.Add(1),
		TS:           time.Now().UnixMilli(),
		UptimeSec:    uptime,
		Settings:     e.settings,
		Capabilities: e.caps.List(),
		Subscribed:   subscribed,
	}
	if want("cpu") || want("cpu_detail") {
		snap.CPU = e.cpu
		snap.History.CPU = e.histCPU.DownsamplePeak(maxPoints)
	}
	if want("memory") || want("mem_detail") {
		snap.Memory = e.mem
		snap.History.Mem = e.histMem.DownsamplePeak(maxPoints)
	}
	if want("gpu") || want("gpu_detail") {
		snap.GPU = e.gpu
		snap.History.GPU = e.histGPU.DownsamplePeak(maxPoints)
	}
	if want("thermal") || want("gpu_detail") {
		// Only include full sensor list on detail/Studio requests to keep overview compact.
		th := e.thermal
		if !wantAll && !want("gpu_detail") {
			th.Sensors = nil
		}
		snap.Thermal = th
		snap.History.Temp = e.histTemp.DownsamplePeak(maxPoints)
	}
	if want("storage") || want("storage_detail") {
		snap.Storage = e.storage
		snap.History.DiskRead = e.histDiskR.DownsamplePeak(maxPoints)
		snap.History.DiskWr = e.histDiskW.DownsamplePeak(maxPoints)
	}
	if want("network") || want("net_detail") {
		ns := e.network
		if !wantAll && !want("net_detail") {
			ns.Interfaces = nil
		}
		snap.Network = ns
		snap.History.NetDown = e.histNetDown.DownsamplePeak(maxPoints)
		snap.History.NetUp = e.histNetUp.DownsamplePeak(maxPoints)
	}
	if want("processes") || want("cpu_detail") || want("mem_detail") {
		snap.Processes = e.processes
	}
	return snap
}

func deltaUint(cur, prev uint64) uint64 {
	if cur >= prev {
		return cur - prev
	}
	return 0 // Counter reset
}

func clampPct(v float64) float64 {
	if math.IsNaN(v) || math.IsInf(v, 0) || v < 0 {
		return 0
	}
	if v > 100 {
		return 100
	}
	return math.Round(v*10) / 10
}

func pressureLevelLabel(level int) string {
	switch level {
	case 1:
		return "NORMAL"
	case 2:
		return "WARN"
	case 4:
		return "CRITICAL"
	default:
		return "UNKNOWN"
	}
}

func thermalStateLabel(state int) string {
	switch state {
	case 0:
		return "NOMINAL"
	case 1:
		return "FAIR"
	case 2:
		return "SERIOUS"
	case 3:
		return "CRITICAL"
	default:
		return "UNAVAILABLE"
	}
}

func isPrimaryNetName(name string) bool {
	return strings.HasPrefix(name, "en")
}
