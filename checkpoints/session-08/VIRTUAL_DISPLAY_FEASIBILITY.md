# Session 08 — Virtual Display Feasibility Proof (`macOS 26.5.2`)

Tested live on **Mac mini M4 (`Mac16,10`, macOS 26.5.2)** with 2 connected `1920×1080` displays (`id=2` at `(0,0)` and `id=1` at `(1920,0)`).

## Exact Experimental Results (4 Live Objective-C Probes)
1. **Runtime class check:** All 4 private ObjC classes (`CGVirtualDisplay`, `CGVirtualDisplayDescriptor`, `CGVirtualDisplayMode`, `CGVirtualDisplaySettings`) are **`PRESENT`**.
2. **Creation & mode config:** `initWithDescriptor:` succeeds and `applySettings:` returns **`1`**, allocating sequential `CGDirectDisplayID`s (`4 → 5 → 6 → 7`) with pixel dimensions `1280×720`.
3. **Origin arrangement:** `CGBeginDisplayConfiguration` + `CGConfigureDisplayOrigin(cfg, id, 3840, 0)` + `CGCompleteDisplayConfiguration(cfg, kCGConfigureForSession)` all return **`0` (`kCGErrorSuccess`)**, updating `CGDisplayBounds(id)` to **`(3840, 0, 1280, 720)`**.
4. **Blocker found:** Even with full sRGB color primaries (`redPrimary`/`greenPrimary`/`bluePrimary`/`whitePoint`) and a 2-second run-loop wait, WindowServer reports:
   ```text
   ok=1 id=7 isOnline=0 isActive=0 isAsleep=0
   cfg err: begin=0 origin=0 complete=0
   AFTER cfg: isOnline=0 isActive=0 bounds=(3840,0,1280,720)
   [DURING] online=2 active=2
   ```
   The virtual display is **not promoted into `CGGetOnlineDisplayList` or `CGGetActiveDisplayList`** from an unsigned ad-hoc CLI process on `macOS 26.5.2`.

## Decision (Honest Engineering Call)
- **Extended Desktop (`Mode A`)** is marked **Blocked / OS-restricted on unsigned `macOS 26.5.2` CLI** — NOT falsely claimed complete! We still expose clean virtual-display lifecycle scaffolding inside `macos/NativeBridge/DisplayCapture/` so it can be re-tested when signed inside a proper macOS app bundle or with DriverKit.
- **Screen Mirror (`Mode B`)** and **Dedicated Window (`Mode C`)** proceed immediately via public **`ScreenCaptureKit` + `VideoToolbox` H.264 + port `8767` binary transport + Android `OMX.MTK.VIDEO.DECODER.AVC` hardware decoding**.
