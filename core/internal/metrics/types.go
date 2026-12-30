package metrics

type Availability string

const (
	AvailAvailable   Availability = "available"
	AvailUnsupported Availability = "unsupported"
	AvailPermission  Availability = "permission_required"
	AvailTempUnavail Availability = "temporarily_unavailable"
	AvailStale       Availability = "stale"
	AvailDisabled    Availability = "disabled"
)

type Reliability string

const (
	RelPublicAPI            Reliability = "public_api"
	RelExperimentalIOReg    Reliability = "experimental_ioregistry"
	RelExperimentalIOHID    Reliability = "experimental_iohid"
	RelDerived              Reliability = "derived"
	RelPrivilegedOnly       Reliability = "privileged_required"
)

type MetricCapability struct {
	ID           string       `json:"id"`
	Name         string       `json:"name"`
	Unit         string       `json:"unit"`
	DataType     string       `json:"dataType"`
	Source       string       `json:"source"`
	IntervalMs   int          `json:"intervalMs"`
	Availability Availability `json:"availability"`
	LastSampleTS int64        `json:"lastSampleTs,omitempty"`
	LastError    string       `json:"lastError,omitempty"`
	Permission   string       `json:"permission"`
	Reliability  Reliability  `json:"reliability"`
	Notes        string       `json:"notes,omitempty"`
}

type CPUSnapshot struct {
	Available    bool      `json:"available"`
	TotalPct     float64   `json:"totalPct"`
	UserPct      float64   `json:"userPct"`
	SystemPct    float64   `json:"systemPct"`
	IdlePct      float64   `json:"idlePct"`
	CoreCount    int       `json:"coreCount"`
	PerfCores    int       `json:"perfCores"`
	EffCores     int       `json:"effCores"`
	PerCorePct   []float64 `json:"perCorePct"`
	Load1        float64   `json:"load1"`
	Load5        float64   `json:"load5"`
	Load15       float64   `json:"load15"`
	FreqMhzAvail bool      `json:"freqMhzAvail"`
	TS           int64     `json:"ts"`
}

type MemorySnapshot struct {
	Available       bool    `json:"available"`
	TotalBytes      uint64  `json:"totalBytes"`
	UsedBytes       uint64  `json:"usedBytes"`
	UsedPct         float64 `json:"usedPct"`
	AvailableBytes  uint64  `json:"availableBytes"`
	ActiveBytes     uint64  `json:"activeBytes"`
	InactiveBytes   uint64  `json:"inactiveBytes"`
	WiredBytes      uint64  `json:"wiredBytes"`
	CompressedBytes uint64  `json:"compressedBytes"`
	FreeBytes       uint64  `json:"freeBytes"`
	SwapTotalBytes  uint64  `json:"swapTotalBytes"`
	SwapUsedBytes   uint64  `json:"swapUsedBytes"`
	PressureLevel   int     `json:"pressureLevel"` // 1=normal, 2=warn, 4=critical
	PressureLabel   string  `json:"pressureLabel"`
	TS              int64   `json:"ts"`
}

type GPUSnapshot struct {
	Available       bool   `json:"available"`
	Enabled         bool   `json:"enabled"`
	Model           string `json:"model"`
	UtilPct         int    `json:"utilPct"` // -1 if unavailable
	RendererPct     int    `json:"rendererPct"`
	TilerPct        int    `json:"tilerPct"`
	InUseMemBytes   uint64 `json:"inUseMemBytes"`
	AllocMemBytes   uint64 `json:"allocMemBytes"`
	Source          string `json:"source"`
	PowerAvail      bool   `json:"powerAvail"`
	FreqAvail       bool   `json:"freqAvail"`
	TempAvail       bool   `json:"tempAvail"`
	LastError       string `json:"lastError,omitempty"`
	TS              int64  `json:"ts"`
}

type SensorReading struct {
	Name    string  `json:"name"`
	Celsius float64 `json:"celsius"`
}

type ThermalSnapshot struct {
	PressureAvailable bool            `json:"pressureAvailable"`
	PressureLevel     int             `json:"pressureLevel"` // 0=Nominal,1=Fair,2=Serious,3=Critical
	PressureLabel     string          `json:"pressureLabel"`
	SensorsAvailable  bool            `json:"sensorsAvailable"`
	SensorsEnabled    bool            `json:"sensorsEnabled"`
	SelectedSensor    string          `json:"selectedSensor"`
	SelectedCelsius   float64         `json:"selectedCelsius"`
	Sensors           []SensorReading `json:"sensors,omitempty"`
	FanRPMAvailable   bool            `json:"fanRpmAvailable"`
	TS                int64           `json:"ts"`
}

type StorageSnapshot struct {
	CapAvailable  bool    `json:"capAvailable"`
	IOAvailable   bool    `json:"ioAvailable"`
	TotalBytes    uint64  `json:"totalBytes"`
	UsedBytes     uint64  `json:"usedBytes"`
	AvailBytes    uint64  `json:"availBytes"`
	UsedPct       float64 `json:"usedPct"`
	ReadBps       float64 `json:"readBps"`
	WriteBps      float64 `json:"writeBps"`
	TotalRead     uint64  `json:"totalRead"`
	TotalWritten  uint64  `json:"totalWritten"`
	TS            int64   `json:"ts"`
}

type NetworkIfaceSummary struct {
	Name       string `json:"name"`
	Up         bool   `json:"up"`
	IsLoopback bool   `json:"isLoopback"`
	RxBytes    uint64 `json:"rxBytes"`
	TxBytes    uint64 `json:"txBytes"`
}

type NetworkSnapshot struct {
	Available  bool                  `json:"available"`
	Interface  string                `json:"interface"`
	Up         bool                  `json:"up"`
	DownBps    float64               `json:"downBps"`
	UpBps      float64               `json:"upBps"`
	TotalRx    uint64                `json:"totalRx"`
	TotalTx    uint64                `json:"totalTx"`
	Unit       string                `json:"unit"` // MB/s, KB/s, Mbps, B/s
	Interfaces []NetworkIfaceSummary `json:"interfaces,omitempty"`
	TS         int64                 `json:"ts"`
}

type ProcessEntry struct {
	PID           int     `json:"pid"`
	Name          string  `json:"name"`
	CPUPct        float64 `json:"cpuPct"` // per-core convention (may exceed 100%)
	ResidentBytes uint64  `json:"residentBytes"`
}

type ProcessesSnapshot struct {
	Available bool           `json:"available"`
	TopCPU    []ProcessEntry `json:"topCpu"`
	TopMem    []ProcessEntry `json:"topMem"`
	Note      string         `json:"note"` // Explains per-core CPU% convention
	TS        int64          `json:"ts"`
}

type HistorySeries struct {
	CPU      []float32 `json:"cpu,omitempty"`
	Mem      []float32 `json:"mem,omitempty"`
	GPU      []float32 `json:"gpu,omitempty"`
	NetDown  []float32 `json:"netDown,omitempty"`
	NetUp    []float32 `json:"netUp,omitempty"`
	DiskRead []float32 `json:"diskRead,omitempty"`
	DiskWr   []float32 `json:"diskWr,omitempty"`
	Temp     []float32 `json:"temp,omitempty"`
}

type CollectorSettings struct {
	Profile           string `json:"profile"` // eco, balanced, high
	GPUEnabled        bool   `json:"gpuEnabled"`
	TempSensorsEnable bool   `json:"tempSensorsEnabled"`
	SelectedSensor    string `json:"selectedSensor"`
	SelectedNetIface  string `json:"selectedNetIface"` // empty = auto
	NetUnit           string `json:"netUnit"`          // MB/s, KB/s, Mbps, B/s
}

type Snapshot struct {
	Seq          int64              `json:"seq"`
	TS           int64              `json:"ts"`
	UptimeSec    int64              `json:"uptimeSec"`
	CPU          CPUSnapshot        `json:"cpu"`
	Memory       MemorySnapshot     `json:"memory"`
	GPU          GPUSnapshot        `json:"gpu"`
	Thermal      ThermalSnapshot    `json:"thermal"`
	Storage      StorageSnapshot    `json:"storage"`
	Network      NetworkSnapshot    `json:"network"`
	Processes    ProcessesSnapshot  `json:"processes"`
	History      HistorySeries      `json:"history"`
	Settings     CollectorSettings  `json:"settings"`
	Capabilities []MetricCapability `json:"capabilities"`
	Subscribed   []string           `json:"subscribed,omitempty"`
}
