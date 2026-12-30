package metrics

/*
#cgo darwin CFLAGS: -O2
#cgo darwin LDFLAGS: -framework IOKit -framework CoreFoundation -framework Foundation
#include "native_darwin.h"
*/
import "C"

import "unsafe"

type RawCPUTicks struct {
	User, System, Idle, Nice uint64
}

type RawMemStats struct {
	TotalBytes      uint64
	FreeBytes       uint64
	ActiveBytes     uint64
	InactiveBytes   uint64
	WiredBytes      uint64
	CompressedBytes uint64
	PurgeableBytes  uint64
	ExternalBytes   uint64
	SwapTotalBytes  uint64
	SwapUsedBytes   uint64
	SwapFreeBytes   uint64
	PressureLevel   int
}

type RawGPUStats struct {
	DeviceUtilPct   int
	RendererUtilPct int
	TilerUtilPct    int
	InUseMemBytes   uint64
	AllocMemBytes   uint64
	Model           string
}

type RawStorageStats struct {
	TotalBytes   uint64
	AvailBytes   uint64
	UsedBytes    uint64
	BytesRead    uint64
	BytesWritten uint64
	CapOK        bool
	IOOK         bool
}

type RawNetIface struct {
	Name       string
	RxBytes    uint64
	TxBytes    uint64
	Up         bool
	IsLoopback bool
}

type RawProc struct {
	PID           int
	Name          string
	CPUTimeNs     uint64
	ResidentBytes uint64
}

type RawTempSensor struct {
	Name    string
	Celsius float64
}

func readCPUTicks() ([]RawCPUTicks, bool) {
	var buf [64]C.DPCPUTicks
	n := int(C.dp_read_cpu_ticks(&buf[0], 64))
	if n <= 0 {
		return nil, false
	}
	out := make([]RawCPUTicks, n)
	for i := range n {
		out[i] = RawCPUTicks{
			User:   uint64(buf[i].user),
			System: uint64(buf[i].system),
			Idle:   uint64(buf[i].idle),
			Nice:   uint64(buf[i].nice),
		}
	}
	return out, true
}

func readLoadAvg() ([3]float64, bool) {
	var arr [3]C.double
	if C.dp_read_loadavg(&arr[0]) != 0 {
		return [3]float64{}, false
	}
	return [3]float64{float64(arr[0]), float64(arr[1]), float64(arr[2])}, true
}

func readMemStats() (RawMemStats, bool) {
	var m C.DPMemStats
	if C.dp_read_mem_stats(&m) != 0 || m.ok == 0 {
		return RawMemStats{}, false
	}
	return RawMemStats{
		TotalBytes:      uint64(m.total_bytes),
		FreeBytes:       uint64(m.free_bytes),
		ActiveBytes:     uint64(m.active_bytes),
		InactiveBytes:   uint64(m.inactive_bytes),
		WiredBytes:      uint64(m.wired_bytes),
		CompressedBytes: uint64(m.compressed_bytes),
		PurgeableBytes:  uint64(m.purgeable_bytes),
		ExternalBytes:   uint64(m.external_bytes),
		SwapTotalBytes:  uint64(m.swap_total_bytes),
		SwapUsedBytes:   uint64(m.swap_used_bytes),
		SwapFreeBytes:   uint64(m.swap_free_bytes),
		PressureLevel:   int(m.pressure_level),
	}, true
}

func readGPUStats() (RawGPUStats, bool) {
	var g C.DPGPUStats
	if C.dp_read_gpu_stats(&g) != 0 || g.ok == 0 {
		return RawGPUStats{}, false
	}
	return RawGPUStats{
		DeviceUtilPct:   int(g.device_util_pct),
		RendererUtilPct: int(g.renderer_util_pct),
		TilerUtilPct:    int(g.tiler_util_pct),
		InUseMemBytes:   uint64(g.in_use_mem_bytes),
		AllocMemBytes:   uint64(g.alloc_mem_bytes),
		Model:           C.GoString(&g.model[0]),
	}, true
}

func readStorageStats() (RawStorageStats, bool) {
	var s C.DPStorageStats
	if C.dp_read_storage_stats(&s) != 0 {
		return RawStorageStats{}, false
	}
	return RawStorageStats{
		TotalBytes:   uint64(s.total_bytes),
		AvailBytes:   uint64(s.avail_bytes),
		UsedBytes:    uint64(s.used_bytes),
		BytesRead:    uint64(s.bytes_read),
		BytesWritten: uint64(s.bytes_written),
		CapOK:        s.cap_ok != 0,
		IOOK:         s.io_ok != 0,
	}, true
}

func readNetIfaces() ([]RawNetIface, bool) {
	var buf [64]C.DPNetIfStats
	n := int(C.dp_read_net_ifaces(&buf[0], 64))
	if n <= 0 {
		return nil, false
	}
	out := make([]RawNetIface, n)
	for i := range n {
		out[i] = RawNetIface{
			Name:       C.GoString(&buf[i].name[0]),
			RxBytes:    uint64(buf[i].rx_bytes),
			TxBytes:    uint64(buf[i].tx_bytes),
			Up:         buf[i].up != 0,
			IsLoopback: buf[i].is_loopback != 0,
		}
	}
	return out, true
}

func readProcesses() ([]RawProc, bool) {
	const maxProcs = 1024
	buf := make([]C.DPProcEntry, maxProcs)
	n := int(C.dp_read_processes((*C.DPProcEntry)(unsafe.Pointer(&buf[0])), maxProcs))
	if n <= 0 {
		return nil, false
	}
	out := make([]RawProc, n)
	for i := range n {
		out[i] = RawProc{
			PID:           int(buf[i].pid),
			Name:          C.GoString(&buf[i].name[0]),
			CPUTimeNs:     uint64(buf[i].cpu_time_ns),
			ResidentBytes: uint64(buf[i].resident_bytes),
		}
	}
	return out, true
}

func readThermalState() int {
	return int(C.dp_read_thermal_state())
}

func readTempSensors() ([]RawTempSensor, bool) {
	var buf [64]C.DPTempSensor
	n := int(C.dp_read_temp_sensors(&buf[0], 64))
	if n <= 0 {
		return nil, false
	}
	out := make([]RawTempSensor, n)
	for i := range n {
		out[i] = RawTempSensor{
			Name:    C.GoString(&buf[i].name[0]),
			Celsius: float64(buf[i].celsius),
		}
	}
	return out, true
}
