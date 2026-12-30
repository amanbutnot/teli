# DockPanel — Screensaver Renderer API

## Canvas Contract (`CanvasSaver`)
All 11 Canvas screensavers live in [CanvasScreensaversA.kt](file:///Users/aman/Projects/Personal/teli/android/app/src/main/java/com/dockpanel/android/ambient/CanvasScreensaversA.kt) and [CanvasScreensaversB.kt](file:///Users/aman/Projects/Personal/teli/android/app/src/main/java/com/dockpanel/android/ambient/CanvasScreensaversB.kt) and run inside [CanvasScreensaverView.kt](file:///Users/aman/Projects/Personal/teli/android/app/src/main/java/com/dockpanel/android/ambient/CanvasScreensaverView.kt):
- `onResize(width: Float, height: Float, density: Float)` — recompute layout metrics or regenerate particle arrays only on size/ID changes.
- `update(dt: Float, elapsed: Float)` — advance simulation (`dt` clamped to `[0.004, 0.2] s`).
- `draw(canvas: Canvas, width: Float, height: Float, density: Float, elapsed: Float, params: ScreensaverParams)` — zero heavy allocations per frame.
- `onTouch(x: Float, y: Float, active: Boolean)` — optional hook for interactive savers (`zen_garden`, `constellations`).

Frame scheduling uses `postDelayed` targeting:
- `eco`: `66 ms` (~15 FPS)
- `balanced`: `33 ms` (~30 FPS)
- `high`: `22 ms` (~45 FPS)
- `dot_matrix_clock` (non-eco/non-high): `500 ms`

## OpenGL ES 2.0 Contract (`GLScreensaverView`)
All 5 GPU flagships share a single [GLScreensaverView.kt](file:///Users/aman/Projects/Personal/teli/android/app/src/main/java/com/dockpanel/android/ambient/GLScreensaverView.kt) instance:
- EGL config: `RGBA8888`, 0 depth, 0 stencil, `preserveEGLContextOnPause = true`.
- Shaders compiled once in `onSurfaceCreated` into `programs[id]`.
- Internal FBO size scales by `qualityScale` (`0.45` Eco, `0.65` Balanced, `0.85` High), clamped to `>= 160×90`, then blitted cleanly to the full viewport (`FS_BLIT`).
- Uniforms exposed to fragment shaders: `uRes`, `uTime`, `uVariant`, `uTouch` (`vec3` normalized `x, y, active`).
- Tracks EMA `measuredFps` and per-frame GPU/CPU submit `lastFrameMs` (reported back to Go Core every 2 s).
