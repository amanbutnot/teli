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
| 30-min endurance tests | Run | Pending | Pending | **Pending** (`scripts/run-endurance-test.sh`) | Pending |