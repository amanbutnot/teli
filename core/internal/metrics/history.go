package metrics

// RingHistory is a bounded ring buffer storing float32 values with NaN representing gaps.
type RingHistory struct {
	buf   []float32
	head  int
	count int
}

func NewRingHistory(capacity int) *RingHistory {
	if capacity < 4 {
		capacity = 4
	}
	return &RingHistory{
		buf: make([]float32, capacity),
	}
}

func (r *RingHistory) Push(v float32) {
	r.buf[r.head] = v
	r.head = (r.head + 1) % len(r.buf)
	if r.count < len(r.buf) {
		r.count++
	}
}

func (r *RingHistory) Len() int {
	return r.count
}

// Tail returns the last n samples in chronological order.
func (r *RingHistory) Tail(n int) []float32 {
	if r.count == 0 || n <= 0 {
		return nil
	}
	if n > r.count {
		n = r.count
	}
	out := make([]float32, n)
	start := (r.head - n + len(r.buf)) % len(r.buf)
	for i := range n {
		out[i] = r.buf[(start+i)%len(r.buf)]
	}
	return out
}

// DownsamplePeak reduces the ring buffer to at most maxPoints while preserving bucket peaks.
// Negative values (-1) represent missing/gap samples and are preserved explicitly.
func (r *RingHistory) DownsamplePeak(maxPoints int) []float32 {
	if r.count == 0 || maxPoints <= 0 {
		return nil
	}
	if r.count <= maxPoints {
		return r.Tail(r.count)
	}
	all := r.Tail(r.count)
	out := make([]float32, maxPoints)
	n := len(all)
	for i := range maxPoints {
		lo := (i * n) / maxPoints
		hi := ((i + 1) * n) / maxPoints
		if hi <= lo {
			hi = lo + 1
		}
		if hi > n {
			hi = n
		}
		hasVal := false
		var peak float32
		for j := lo; j < hi; j++ {
			v := all[j]
			if v < 0 {
				continue
			}
			if !hasVal || v > peak {
				peak = v
				hasVal = true
			}
		}
		if hasVal {
			out[i] = peak
		} else {
			out[i] = -1
		}
	}
	return out
}
