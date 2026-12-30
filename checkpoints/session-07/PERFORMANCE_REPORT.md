# Session 07 — Performance Report (`v0.7.0` Revised)

## Build & Startup Metrics (Vivo 1609, `S8GYPJ6599999999`)
- **Android APK (`releases/DockPanel-Android.apk`):** `1,371,064 B` (`1.31 MB`, v1+v2 signed) — includes 7 independent multi-page design systems, GLES 2.0 Liquid Glass across every page, **and 30 screensavers**!
- **Cold startup:** `511 ms` (`WaitTime: 573 ms`, improved vs `571 ms` in S6.5!)
- **Go Core (`core/bin/dockpanel-core`):** `8.7 MB` (`go test -race ./...` all green)
- **DockPanel Studio (`releases/DockPanel-Studio.app`):** `3.7 MB` native ARM64 SwiftUI

## Universal 16 Screensavers (`benchmarks/per-screensaver.txt`)
- **11 Canvas:** `26.3–35.1 FPS` | `45.2–59.6 MB` PSS | EGL `4.1–4.7 MB` | `25.0°C`
- **5 GLES 2.0 (`0.65×` FBO):** `26.3–64.9 FPS` (`1.1–1.7 ms`) | `55.9–64.2 MB` PSS | EGL `8.8–9.4 MB` | `25.0°C`

## Signature 14 Screensavers (`benchmarks/signature-14-screensavers.txt`)
| Screensaver | Renderer | Steady-State FPS | Frame ms | PSS | EGL | GL | Temp |
|---|---|---|---|---|---|---|---|
| `expressive_playground` | Canvas | 23.4 | — | 56.0 MB | 4.1 MB | 22.4 MB | 26.0°C |
| `elastic_clock` | Canvas | 29.1 | — | 59.1 MB | 4.7 MB | 25.5 MB | 26.0°C |
| `glass_orbits` | GLES 2.0 | **65.4** | 12.1 ms | 68.9 MB | 9.4 MB | 27.9 MB | 26.0°C |
| `liquid_time` | GLES 2.0 + Clock | **63.0** | 15.3 ms | 69.8 MB | 8.8 MB | 29.3 MB | 26.0°C |
| `glyph_symphony` | Canvas | 30.0 | — | 65.0 MB | 4.1 MB | 29.3 MB | 26.0°C |
| `dot_field` | Canvas | 29.6 | — | 66.6 MB | 4.1 MB | 30.8 MB | 26.0°C |
| `brutal_motion` | Canvas | 29.7 | — | 66.5 MB | 4.1 MB | 30.8 MB | 26.0°C |
| `poster_clock` | Canvas | 31.0 | — | 67.0 MB | 4.1 MB | 31.4 MB | 26.0°C |
| `ghost_terminal` | Canvas | 29.6 | — | 67.1 MB | 4.1 MB | 31.4 MB | 26.0°C |
| `phosphor_scope` | Canvas | 30.2 | — | 70.7 MB | 4.1 MB | 34.5 MB | 26.0°C |
| `still_time` | Canvas | 29.6 | — | 70.0 MB | 4.1 MB | 34.5 MB | 26.0°C |
| `one_line` | Canvas | 31.2 | — | 70.8 MB | 4.1 MB | 35.0 MB | 26.0°C |
| `graphic_chaos` | Canvas | 29.9 | — | 74.5 MB | 4.1 MB | 38.8 MB | 26.0°C |
| `chromatic_kaleidoscope` | Canvas | 32.2 | — | 74.5 MB | 4.1 MB | 38.8 MB | 26.0°C |

## Memory Trend Note (Honest Finding)
Across sequential testing of all 14 signature savers after 24 theme/page captures, `EGL mtrack` stayed cleanly flat (`4.1 MB` Canvas, `8.8–9.4 MB` GLES 2.0), while `GL mtrack` grew from `22.4 MB` → `38.8 MB` (Mali-T860 HWUI driver display-list / shader cache growth similar to Session 6's 50-switch test). All 30 savers remained well under the `110 MB` advanced-saver target (`45.2–74.5 MB` PSS). Long-duration 30–60 min endurance soak testing remains **pending**.
