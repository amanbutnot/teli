# Session 08 — Virtual Display Research (macOS 26.5.2)

- **Public macOS API?** macOS does **not** expose a public `CGVirtualDisplay` API for creating virtual extended monitors from ordinary user-space applications without a DriverKit/virtual display entitlement.
- **Private CoreGraphics classes (`CGVirtualDisplay*`):** Open-source projects (e.g., BetterDisplay / DeskPad-style tools) use undocumented Objective-C classes `CGVirtualDisplayDescriptor`, `CGVirtualDisplayMode`, `CGVirtualDisplaySettings`, and `CGVirtualDisplay`.
- **Risk & Stability:** Because these are private APIs, WindowServer behavior varies across macOS major releases and code-signing identities. We strictly refuse to disable SIP, install kernel extensions, or weaken OS security.
- **Companion Capture API:** `ScreenCaptureKit` (`SCShareableContent`, `SCStream`, `SCContentFilter`) IS a supported public framework on macOS 26.5.2 and pairs directly with `VideoToolbox` hardware H.264 encoding (`VTCompressionSession`).
- **Android Decoder Hardware:** Verified on Vivo 1609 (`/system/etc/media_codecs_mediatek_video.xml`): **`OMX.MTK.VIDEO.DECODER.AVC`** (`video/avc`), max **`1920×1088`**, `adaptive-playback`, `can-swap-width-height`, physical refresh **`61.02 Hz`**.
