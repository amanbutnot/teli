# DockPanel — Performance Targets & Measurements

| Metric | Target (S6) | S4 | S5 | S6 (Actual) | Status |
|---|---|---|---|---|---|
| Android APK size | < 8 MB | 1.06 MB | 1.06 MB | **1.14 MB** (`1,192,057 B`) | Far below target |
| Cold startup (`TotalTime`) | < 800 ms | 506 ms | 455 ms | **507–548 ms** (`WaitTime: 564–575 ms`) | Exceeds target |
| `material3_expressive` PSS | < 70 MB | — | 47.1 MB | **50.4 MB** (`51,575 KB`) | Exceeds target |
| `liquid_glass` (Balanced) PSS | < 100 MB | — | — | **51.0 MB** (`52,175 KB`, EGL `5.3 MB`, GL `16.8 MB`) | Far below target |
| `liquid_glass_high` PSS | < 100 MB | — | — | **56.6 MB** (`57,922 KB`, EGL `7.6 MB`, GL `19.2 MB`) | Far below target |
| `liquid_glass_eco` PSS | < 100 MB | — | — | **53.5 MB** (`54,807 KB`, EGL `7.0 MB`, GL `16.9 MB`) | Far below target |
| `nothing_os` PSS | < 70 MB | — | — | **65.0 MB** (`59.3 MB` Light) | Meets target |
| `neo_brutalism` PSS | < 70 MB | — | — | **58.0 MB** (`59,374 KB`) | Exceeds target |
| `retro_terminal` PSS | < 70 MB | — | — | **54.0–58.0 MB** (`55,250–59,386 KB`) | Exceeds target |
| `minimal_monochrome` PSS | < 70 MB | — | — | **51.1–52.4 MB** (`52,310–53,626 KB`) | Exceeds target |
| `maximalism` PSS | < 70 MB | — | — | **56.0–56.8 MB** (`57,377–58,155 KB`) | Exceeds target |
| 50-Switch Test (`minimal_monochrome`) | Monitor | — | — | `60.3 MB → 71.9 MB` (`+11.3 MB` transient GL mtrack; EGL `4.7 MB`) | Documented (see `KNOWN_ISSUES.md`) |
| **Session 07 Revised (`v0.7.0`)** | | | | | |
| APK size (`v0.7.0`, 7 independent themes + 30 savers) | < 8 MB | 1.13 MB (S6.5) | — | **1.31 MB** (`1,371,064 B`) | Far below target |
| Cold startup (`TotalTime`) | < 800 ms | 571 ms (S6.5) | — | **511 ms** (`WaitTime: 573 ms`) | Exceeds target |
| Universal savers (16: 11 Canvas + 5 GLES 2.0) | >= 24 FPS / < 80 MB | — | — | **26.3–64.9 FPS** \| **45.2–64.2 MB** PSS | Exceeds target |
| Signature savers (14: 12 Canvas + 2 GLES 2.0) | >= 24 FPS / < 110 MB | — | — | **23.4–65.4 FPS** (`glass_orbits` `65.4`, `liquid_time` `63.0`) \| **56.0–74.5 MB** PSS | Exceeds target |
| Stop RPC return latency | < 200 ms | — | — | **1.5–2.0 ms** | Exceeds target |
| Go Core / Studio binaries (`v0.7.0`) | Lightweight | — | — | `8.7 MB` / `3.7 MB` native ARM64 | Lean |
| 30–60 min endurance tests | Run | Pending | Pending | **Pending** (not yet run) | Pending |