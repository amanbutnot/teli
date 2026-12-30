# DockPanel — Smooth Metric Animation System

Implemented in [AnimatedMetric.kt](file:///Users/aman/Projects/Personal/teli/android/app/src/main/java/com/dockpanel/android/render/AnimatedMetric.kt):

- Separates **raw measured value**, **start/target**, and **displayed interpolated value**.
- **Smooth retargeting:** When a new telemetry frame arrives mid-transition, animation retargets directly from the currently displayed position (never snapping backward).
- **Zero overshoot:** Restrained cubic ease-out (`250 ms` CPU/GPU, `300 ms` Memory, `400 ms` Thermal).
- **Idle-free:** Runs at a capped ~30 FPS **only while a visible metric is moving**, stopping automatically the instant values settle.
- **Reduced motion:** Instant snap when `Calm Motion` (`reducedMotion`) is enabled.
- **No `saveLayerAlpha`:** Preserves the Session 2 Mali-T860 GL memory optimization.
