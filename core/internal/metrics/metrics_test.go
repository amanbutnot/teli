package metrics

import (
	"testing"
)

func TestRingHistoryBoundsAndPeakDownsample(t *testing.T) {
	r := NewRingHistory(6)
	for _, v := range []float32{1, 9, 2, 3, 12, 4} {
		r.Push(v)
	}
	if r.Len() != 6 {
		t.Fatalf("expected len 6, got %d", r.Len())
	}
	ds := r.DownsamplePeak(3)
	if len(ds) != 3 {
		t.Fatalf("expected 3 points, got %d", len(ds))
	}
	// Buckets: [1,9]->9, [2,3]->3, [12,4]->12
	if ds[0] != 9 || ds[1] != 3 || ds[2] != 12 {
		t.Fatalf("unexpected peaks: %+v", ds)
	}
	// Overflow retains newest
	r.Push(5)
	tail := r.Tail(2)
	if tail[0] != 4 || tail[1] != 5 {
		t.Fatalf("unexpected tail after wrap: %+v", tail)
	}
}

func TestRingHistoryPreservesGaps(t *testing.T) {
	r := NewRingHistory(4)
	r.Push(-1)
	r.Push(-1)
	r.Push(5)
	r.Push(6)
	ds := r.DownsamplePeak(2)
	if ds[0] != -1 || ds[1] != 6 {
		t.Fatalf("expected gap preserved at index 0, got %+v", ds)
	}
}

func TestDeltaUintHandlesCounterReset(t *testing.T) {
	if got := deltaUint(100, 40); got != 60 {
		t.Fatalf("expected 60, got %d", got)
	}
	if got := deltaUint(5, 100); got != 0 {
		t.Fatalf("expected 0 on counter reset, got %d", got)
	}
}

func TestLiveNativeCollectorsOnMac(t *testing.T) {
	e := NewEngine(StaticHostRef{PerfCores: 4, EffCores: 6}, nil)
	e.collectCPU()
	e.collectMem()
	e.collectGPU()
	e.collectThermal()
	e.collectStorage(true)
	e.collectNetwork()
	e.collectProcesses()

	snap := e.Snapshot(nil, 24)
	if !snap.Memory.Available || snap.Memory.TotalBytes == 0 {
		t.Fatalf("expected real memory stats, got %+v", snap.Memory)
	}
	if !snap.Storage.CapAvailable || snap.Storage.TotalBytes == 0 {
		t.Fatalf("expected real APFS storage capacity, got %+v", snap.Storage)
	}
	if !snap.Thermal.PressureAvailable {
		t.Fatalf("expected real thermal pressure state")
	}
	if !snap.Processes.Available || len(snap.Processes.TopMem) == 0 {
		t.Fatalf("expected real processes list")
	}
}
