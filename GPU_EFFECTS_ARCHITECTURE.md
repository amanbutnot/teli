# GPU Effects Architecture (`v0.6.0`)

DockPanel uses a **hybrid rendering architecture** that preserves Canvas speed for ordinary UI while isolating GPU shader effects behind an optional `GLSurfaceView` layer:

```text
FrameLayout (MainActivity)
├── [index 0, ONLY when theme.glassEnabled == true] LiquidGlassView (OpenGL ES 2.0, WHEN_DIRTY)
│     ├── Pass 1: FRAG_BG    -> bgFbo    (75% High / 50% Balanced / 35% Eco)
│     ├── Pass 2: FRAG_BLUR  -> tmpFbo -> blurFbo (38% High / 25% Balanced / 20% Eco)
│     └── Pass 3: FRAG_GLASS -> Default Framebuffer (single-quad SDF compositor)
└── [top layer] DashboardView (Hardware-accelerated Android Canvas, idle-free)
```

## Reuse for Session 07 Screensavers

Because `LiquidGlassView` already wraps EGL14/GLES2 setup, shader compilation with error reporting, FBO allocation/teardown, and `onPause`/`onResume` handling, Session 07's GPU-accelerated screensavers can reuse this exact lifecycle pattern without duplicating EGL contexts.
