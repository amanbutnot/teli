# Next Session — Session 3: Mac System Monitoring Engine

Wait for explicit user approval before starting Session 3.

## Planned Scope for Session 3
1. Real Apple Silicon Mac metrics collection via native APIs (`NativeBridge` Swift helper or direct Mach/IOKit calls — zero repeated shell spawning!):
   - Overall CPU, per-core CPU, P-core vs E-core utilization (`4P+6E` on M4), load averages, top CPU processes.
   - Unified memory (total, used, available, compressed, wired, swap, memory pressure, top memory processes).
   - Storage capacity + read/write throughput.
   - Network interface upload/download speeds + totals.
   - Investigate GPU utilization & thermal sensor availability without requiring root; report `unavailable` + diagnostic explanation wherever OS restricts unprivileged access (NEVER fabricate!).
   - Uptime, active foreground app, lock/sleep state, user inactivity.
2. Subscription-based delta telemetry (`metrics_subscribe` / `metrics_frame` / `metrics_delta`) with bounded droppable queues (500–1,000 ms interval).
3. Wire live Mac metrics into System Overview gauges/sparklines (replacing `S3` unavailable state!) + add a Detailed Hardware Monitor page with per-core P/E bars and expandable widgets.
4. Refine toast positioning so it never overlaps numeric labels.
