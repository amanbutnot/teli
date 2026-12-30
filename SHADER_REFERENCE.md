# Shader Reference (`LiquidGlassView.kt`)

All shaders target **OpenGL ES 2.0 (GLSL ES 1.00)** and were verified to compile & execute with zero errors on **Mali-T860 (`OpenGL ES 3.1 v1.r7p0-02rel0`)**.

| Shader | Precision | Uniforms | Role |
|---|---|---|---|
| `VERT_SHADER` | default | `attribute vec2 aPos` | Full-screen triangle-strip quad, outputs `vUv` |
| `FRAG_BG` | `mediump float` | `uRes`, `uTime`, `uMode` (`0`=Aurora, `1`=Pastel Silk, `2`=Sunset Prism, `3`=Optical Test Grid) | Procedural live backdrop |
| `FRAG_BLUR` | `mediump float` | `uTex`, `uDir` | Shared 9-tap separable Gaussian blur (`H` then `V`) |
| `FRAG_GLASS` | `highp float` | `uSharpTex`, `uBlurTex`, `uRes`, `uRefract`, `uThick`, `uDispersion`, `uHighlight`, `uOpacity`, `uBgMode`, `uTouch`, `uCount`, `uPanels[12]`, `uRadii[12]` | Rounded-box SDF refraction, chromatic dispersion, Fresnel specular rim, touch glow |
