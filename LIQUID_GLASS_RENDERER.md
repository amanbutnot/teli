# DockPanel Real-Time Liquid Glass Renderer (`v0.6.0`)

Implemented in `android/app/src/main/java/com/dockpanel/android/render/LiquidGlassView.kt` using **OpenGL ES 2.0** (`EGL_CONTEXT_CLIENT_VERSION = 2`) for verified compatibility on Android 6.0 / API 23 and the **MediaTek MT6750 / Mali-T860** GPU.

## Why It Is Genuine Optical Refraction (Not Fake Translucency)

1. **Pass 1 (`FRAG_BG` → `bgFbo`)**: Renders a live procedural background (or the controlled `optical_grid` checkerboard/lines/orbs test pattern) into an offscreen RGBA texture.
2. **Pass 2 (`FRAG_BLUR` → `tmpFbo` → `blurFbo`)**: Shared 9-tap separable Gaussian blur (horizontal then vertical) at reduced resolution (`20%–38%`). Reused across every glass widget and the bottom nav bar.
3. **Pass 3 (`FRAG_GLASS` → screen)**: Single full-screen quad evaluates the rounded-box **Signed Distance Field (`sdRoundBox`)** across up to 12 panels (`uPanels[12]`, `uRadii[12]`), computes analytic edge normals, bends UV sampling coordinates (`-norm * bendProfile * uRefract`), applies optional RGB **chromatic dispersion**, blends sharp refracted edges with the shared blurred interior, adds **Fresnel specular rim lighting** (top-left key + bottom-right bounce), and responds to touch with an optical glow.
4. **Sharp Canvas Overlay (`DashboardView`)**: Clears transparently (`PorterDuff.Mode.CLEAR`) and draws razor-sharp typography, sparklines, icons, and controls above the live GL surface.

## Proof on Actual Vivo 1609 Hardware

- `checkpoints/session-06/screenshots/03-liquid-glass-aurora.png` (`51.0 MB` PSS, Balanced)
- `checkpoints/session-06/screenshots/04-liquid-glass-optical-test.png` (`57.5 MB` PSS, High + `optical_grid` — unmistakably bends straight cyan grid lines and pink/green/yellow orbs with visible R/G/B edge dispersion)
- `checkpoints/session-06/screenshots/13-liquid-glass-portrait.png` (true `720×1280` portrait)

## Lifecycle & Zero Idle Overhead

- `LiquidGlassView` uses `RENDERMODE_WHEN_DIRTY` — static pages incur zero continuous GPU redraw loop.
- Lazily attached to `FrameLayout` strictly when `theme.glassEnabled == true`.
- Removed and paused immediately when switching to any of the 6 ordinary themes.
- Zero CPU↔GPU readbacks; zero `saveLayerAlpha`.
