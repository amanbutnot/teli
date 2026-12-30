# Session 4 Endurance Test Status

**Status:** **PENDING** (full 30-minute continuous soak test did not elapse during this interactive turn).

Completed in Session 4:
- Live streaming + volume control + touchpad + 8-screenshot suite completed cleanly (`dropped: 0`).
- Android v0.4.0 PSS: **56.8 MB** (`58,155 KB`, Java heap **5.1 MB**).
- Go Core v0.4.0 RSS: **25.1 MB** (`25,680 KB`, **0.5% CPU**).
- Quiet RTT percentiles (n=51): **`min 2.03 ms` | `p50 8.57 ms` | `p95 138.44 ms` | `p99 168.70 ms`**.

Run unattended:
```bash
./scripts/run-endurance-test.sh 30
```
