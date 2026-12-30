# DockPanel — Ambient Configuration (`ambient.json`)

Persisted atomically (`write .tmp` + `rename`, mode `0600`) at:
`~/Library/Application Support/DockPanel/ambient.json`

Managed by [manager.go](file:///Users/aman/Projects/Personal/teli/core/internal/ambient/manager.go) and validated before saving or syncing over WebSocket (`screensaver_cfg`).

## Schema Fields
| Field | Type | Default | Constraints / Values |
|---|---|---|---|
| `activeId` | string | `"flip_clock"` | Must match one of the 16 IDs in `Catalog` |
| `activeVariant` | string | `"black"` | Saver-specific variant identifier |
| `qualityProfile` | string | `"balanced"` | `eco`, `balanced`, `high`, `auto` |
| `idleEnabled` | bool | `true` | Auto-enter after idle timeout |
| `idleTimeoutSec` | int | `300` | `5..86400` |
| `activationMode` | string | `"phone_idle"` | `phone_idle`, `mac_idle`, `both`, `either`, `manual` |
| `overlayMode` | string | `"none"` | `none`, `clock`, `clock_cpu`, `clock_temp` |
| `playlistMode` | string | `"single"` | `single`, `sequential`, `shuffle` |
| `playlistIds` | `[]string` | 6 flagships | Every entry validated against `Catalog` |
| `playlistIntervalSec` | int | `90` | `10..3600` |
| `nightDimEnabled` | bool | `false` | Dims screen brightness during saver |
| `nightBrightness` | float | `0.25` | `0.05..1.0` |
| `customGreeting` | string | `"hello"` | Text shown by `hello` screensaver |
| `genArtSeed` | int | `42` | Deterministic seed for `generative_art` |
| `exitOnTap` | bool | `true` | Single tap exits non-interactive savers |
| `thermalWarnC` | float | `42.0` | Downgrades quality to `eco` |
| `thermalLimitC` | float | `46.0` | Forces fallback to `dot_matrix_clock` |
| `favorites` | `[]string` | 4 flagships | User-starred screensaver IDs |
