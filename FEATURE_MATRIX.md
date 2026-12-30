# DockPanel — Feature Matrix

Status values: `Not started` | `In progress` | `Implemented` | `Tested on emulator` | `Tested on actual device` | `Blocked` | `Unsupported` | `Deferred`

| Area | Feature | Status | Session | Notes |
|---|---|---|---|---|
| Foundation | Hardware detection (Vivo 1609 via ADB + EGL) | Tested on actual device | 1 | Verified API 23, MT6750, 1280×720@320dpi, Mali-T860 GLES 3.1, 3GB RAM |
| Foundation | Hardware detection (Mac mini M4, macOS 26.5.2) | Implemented | 1 | Mac16,10, 10 cores (4P+6E), 16 GB RAM |
| Foundation | Monorepo structure & root docs | Implemented | 1 | Matches mandatory layout |
| Transport | Versioned protocol `dockpanel.v1` | Tested on actual device | 1 | Go unit/race tests + live Vivo handshake |
| Transport | USB ADB reverse forwarding (serial-scoped) | Tested on actual device | 1 | Tracks `S8GYPJ6599999999`, ignores `SM_S936B` |
| Transport | Bidirectional WebSocket + RTT latency probes | Tested on actual device | 1 | avg 11.68 ms (min 2.03 ms, n=45) |
| Transport | Exponential backoff reconnection & heartbeats | Implemented | 1 | Full unplug/reboot recovery tested in S10 |
| Transport | Duplicate action prevention & bounded queues | Implemented | 1 | Unit tested with `go test -race` |
| Transport | Optional encrypted Wi-Fi fallback | Not started | 10 | Planned |
| Android | Minimal API 23 APK (Views + Custom Canvas) | Tested on actual device | 1 | 950 KB, v1+v2 signed, 445 ms cold start, 43.2 MB total PSS |
| Android | Runtime EGL / OpenGL ES capability probe | Tested on actual device | 1 | Reports `Mali-T860` / `OpenGL ES 3.1 v1.r7p0-02rel0` |
| Android | Landscape layout (Session 2 modular grid) | Tested on actual device | 2 | 12×6 grid, 640×360 dp, 10+ screenshots verified |
| Android | Portrait layout (Session 2 separate 6×10 grid) | Tested on actual device | 2 | True 720×1280 portrait verified (`10-portrait-system.png`) |
| Android | Modular rendering engine & widget lifecycle | Tested on actual device | 2 | `theme/`, `layout/`, `render/`, `widgets/`, `ui/` |
| Android | Swipe navigation & gesture arbitration | Tested on actual device | 2 | Slider (`83%`) & knob (`100%`) drag cleanly without swiping |
| Android | Two distinct themes (`Expressive Dark`, `Monochrome`) | Tested on actual device | 2 | Global → Page → Widget override inheritance |
| Android | Live config sync, validation, atomic save & rollback | Tested on actual device | 2 | Invalid `schemaVersion: 99` rejected (`rolledBack: true`) |
| Android | Animation scheduler (30 FPS cap, reduced motion) | Tested on actual device | 2 | Clip+translate, 0 slow frames, idle-free |
| Studio | Live Dashboard Config controls (Session 2) | Implemented | 2 | Theme, page, orientation, toggles, rollback test, `config_ack` |
| Metrics | Real CPU + 10-core (4P+6E) + load + history | Tested on actual device | 3 | Mach `host_processor_info` |
| Metrics | Unified memory, composition, swap & pressure | Tested on actual device | 3 | Matches `vm_stat` / `sysctl` |
| Metrics | Storage APFS capacity & R/W throughput | Tested on actual device | 3 | Matches `df -k` & `top` |
| Metrics | Network throughput (`en1`, dual-line chart) | Tested on actual device | 3 | `getifaddrs AF_LINK` |
| Metrics | GPU utilization & memory (unprivileged) | Tested on actual device | 3 | `IOAccelerator` (`experimental_ioregistry`, toggleable) |
| Metrics | Thermal pressure + 40 PMU temp sensors | Tested on actual device | 3 | `NSProcessInfo` + `IOHID` (`experimental_iohid`, toggleable) |
| Metrics | Top CPU & RAM processes (`mach_timebase_info`) | Tested on actual device | 3 | `libproc`, zero argv/env leakage |
| Metrics | CPU/GPU freq, GPU power, Fan RPM | Unsupported / Permission req | 3 | Honestly labeled (`root` / unsupported SMC) |
| Metrics | Subscription telemetry (`metrics_subscribe`/`frame`) | Tested on actual device | 3 | Per-page topics, stale/offline state |
| Studio | System Monitoring & Capability Registry view | Implemented | 3 | Profile selector + optional collector toggles |
| Control | Registered action engine (24 defaults, ID-only) | Tested on actual device | 4 | No arbitrary shell strings; dedup & history |
| Control | Core Audio volume/mute bidirectional sync | Tested on actual device | 4 | Verified `63% -> 42% -> 63%` in 6 ms (`CMF Buds 2 Plus`) |
| Control | App launcher (`NSWorkspace` + running state) | Tested on actual device | 4 | 9 installed detected, 4 running dots live |
| Control | Macros (`Dev Workspace`, `Game Dev`, `Focus`) | Implemented | 4 | Recursion guard & step engine unit-tested |
| Control | Keyboard shortcuts, media keys, lock/sleep | Implemented (AX req) | 4 | Awaits macOS Accessibility permission grant |
| Touchpad | Dedicated full-screen relative touchpad | Tested on actual device | 4 | `53 µs` server proc; awaits AX permission for cursor |
| Animation | Smooth retargeting metric animations | Tested on actual device | 4 | `AnimatedMetric.kt`, 30 FPS cap, idle-free |
| Security | CSRF `Origin` header rejection (`HTTP 403`) | Tested on actual device | 4 | Enforced on both `/api/*` and `/ws` |
| Studio | Actions, Touchpad, Permissions & RTT percentiles | Implemented | 4 | Open Accessibility Settings shortcut included |
| Studio | Native SwiftUI macOS 26 app shell & MenuBarExtra | Implemented | 1 | ARM64 `.app` built, launched, polling Core live |
| Studio | Visual Dashboard Builder (drag/move, resize, grid, snap, inspector) | Implemented | 5 | `DashboardEditorView`, `PreviewCanvasView`, `PropertyInspectorView`, 0-warning build |
| Studio | Widget Catalog (17 available + 3 upcoming) | Implemented | 5 | Searchable, category-filtered library |
| Studio | Grouped 40-step Undo/Redo + Draft / Live Edit | Implemented | 5 | `⌘Z` / `⌘⇧Z` / `⌘S`, 350 ms debounced live edit |
| Studio | Profiles Manager + `.dockpanel` Export/Import | Tested on actual device | 5 | 4 built-ins, CRUD, live profile switch on Vivo |
| Studio | Asset Manager (SHA-256 dedup, magic-byte validation, 4 MB cap) | Tested on actual device | 5 | Path traversal & spoof rejection verified live |
| Studio | Theme Override Editor (Global → Page → Widget + reset) | Tested on actual device | 5 | Purple `#C4B5FD` + `24dp` radius verified on Vivo (`03-custom-override-page.png`) |
| Studio | Device Manager + on-demand screenshot capture | Tested on actual device | 5 | Serial-scoped `/api/device/screenshot`, restart app, repair ADB |
| Security | CSPRNG `.studio-token` bearer auth (mode `0600`) | Tested on actual device | 5 | `HTTP 401` on unauth POST & screenshot, `HTTP 200` w/ token |
| Android | Portrait status-bar toast overlap fix | Tested on actual device | 5 | Verified `720×1280` capture (`04-portrait-controls-toast.png`) |
| Studio | Theme Studio Gallery (7 first-party design systems + 15 variants) | Tested on actual device | 6 | Replaced Cybersecurity/Cyberpunk placeholder with Maximalism |
| Themes | Material 3 Expressive (`dark`, `light`) | Tested on actual device | 6 | Rotating tonal pastel cards, `24 dp` radii, pill nav (`50.4 MB` PSS) |
| Themes | Real Liquid Glass (GLES 2.0 SDF refraction, blur, dispersion, Fresnel) | Tested on actual device | 6 | Verified w/ `optical_grid` test & portrait (`51.0–57.5 MB` PSS) |
| Themes | Nothing OS (`dark`, `light`, original 5×7 `DotMatrixFont`) | Tested on actual device | 6 | Dot-matrix numerals & dotted column graphs (`59.3–65.0 MB` PSS) |
| Themes | Neo Brutalism (`pop`, `acid`) | Tested on actual device | 6 | Thick black outlines, hard offset shadows, Neo Controls verified |
| Themes | Retro Terminal (`green`, `amber`, `white`) | Tested on actual device | 6 | Bracketed headers, scanlines, block histograms, `[SYST]` nav |
| Themes | Minimal Monochrome (`black`, `charcoal`, `white`) | Tested on actual device | 6 | Ultra-clean Swiss minimalism, zero borders/dots (`51.1–52.4 MB` PSS) |
| Themes | Maximalism (`pop_art`, `memphis`, `editorial`) | Tested on actual device | 6 | Procedural patterns, electric blue/pink/acid poster design |
| Themes | Independent multi-page compositions (`ThemeChrome` + `ThemePageRenderer`) | Tested on actual device | 7R | 7×6 color & grayscale matrices verified on Vivo 1609 (left rails, top strip, command strip, optical lenses on every page) |
| Screensavers | 30 total screensavers (16 universal + 14 theme-signature) | Tested on actual device | 7R | All 30 captured & benchmarked on Vivo 1609 (`23.4–65.4 FPS`, `45.2–74.5 MB` PSS) |
| Screensavers | Luminance-aware & theme-native ambient overlays | Tested on actual device | 7R | Fixed `flip_clock/ivory` white-on-cream contrast (`15-flip-clock-ivory-overlay-fixed.png`) |
| Screensavers | Explicit `AmbientState` machine & fast dashboard return | Tested on actual device | 7 | `1.5–2.0 ms` stop RPC; zero Activity recreation; pauses dashboard Liquid Glass |
| Screensavers | Variant reset fix (`ambient.DefaultVariantFor`) | Tested on actual device | 7R | Eliminated cross-saver variant carryover |
| Screensavers | Phone idle watchdog + public Core Graphics Mac idle readout | Tested on actual device | 7 | `CGEventSourceSecondsSinceLastEventType` (zero keylogger) live in Studio |
| Screensavers | Thermal protection guard (`42°C` eco / `46°C` `dot_matrix_clock`) & night dim | Implemented | 7 | Battery temp remained `25.0–26.0°C` during tests; live overheat trigger untested |
| Screensavers | `music_visualizer` live Mac audio tap | Deferred | 8 | Currently renders honest `DEMO WAVE` / `Mac audio capture not enabled` |
| Studio | Ambient Display Gallery, live playback, telemetry & settings (`v0.7.0`) | Implemented | 7 | `AmbientStudioView.swift` backed by authenticated `/api/screensavers/*` |
| Productivity | Clocks, Pomodoro, notes, reminders, weather | Not started | 8 | Planned |
| Media | Apple Music / Spotify integration + visualizer | Not started | 8 | Planned |
| Automation | Rule-based automation engine | Not started | 8 | Planned |
| SDK | Custom Widget SDK + sandboxed scripting | Not started | 9 | Planned |
| Reliability | Boot recovery, Funtouch OS guide, APK updater | Not started | 10 | Planned |
| Mirroring | Optional VideoToolbox + MediaCodec mirroring | Not started | 11 | Planned |
| Release | Signed APK, DMG installer, endurance QA | Not started | 12 | Planned |
