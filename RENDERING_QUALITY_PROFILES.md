# Rendering Quality Profiles (`v0.6.0`)

| Profile | `bgFbo` Scale | `blurFbo` Scale | Chromatic Dispersion | Measured Total PSS (Vivo 1609) | EGL / GL mtrack |
|---|---|---|---|---|---|
| **High** (`liquid_glass_high`) | `0.75×` (`960×540`) | `0.38×` (`486×273`) | Enabled (`0.018`) | `56.6 MB` (`57,922 KB`) | `7.6 MB` / `19.2 MB` |
| **Balanced** (`liquid_glass`, default) | `0.50×` (`640×360`) | `0.25×` (`320×180`) | Enabled (`0.011`) | `51.0 MB` (`52,175 KB`) | `5.3 MB` / `16.8 MB` |
| **Eco** (`liquid_glass_eco`) | `0.35×` (`448×252`) | `0.20×` (`256×144`) | Disabled (`0.0`) | `53.5 MB` (`54,807 KB`) | `7.0 MB` / `16.9 MB` |
| **Optical Test** (`liquid_glass_optical_test`) | `0.75×` (`960×540`) | `0.38×` (`486×273`) | High (`0.022`, blur `0.65`) | `57.5 MB` (`58,889 KB`) | `8.2 MB` / `19.7 MB` |

Note: Ordinary themes (`Material 3 Expressive`, `Nothing OS`, `Neo Brutalism`, `Retro Terminal`, `Minimal Monochrome`, `Maximalism`) do **not** initialize `LiquidGlassView` at all and stay purely on hardware-accelerated Canvas.
