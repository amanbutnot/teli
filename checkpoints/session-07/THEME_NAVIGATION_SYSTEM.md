# Session 07 — Theme Navigation System (`ThemeChrome.kt`)

| Theme | Nav Placement | Dimensions (Landscape) | Status Bar | Motion Language | Visual Grammar |
|---|---|---|---|---|---|
| **Material 3 Expressive** | `BOTTOM_FLOATING` (left-anchored) | `420×48 dp` | Top `24 dp` | `SPRING` | Rounded pill dock (`22 dp`) |
| **Liquid Glass** | `BOTTOM_FLOATING` (centered) | `460×48 dp` | Hidden on overview | `OPTICAL` | Refractive GLES 2.0 capsule |
| **Nothing OS** | **`LEFT_RAIL`** | **`66 dp` wide** | Top `22 dp` (inset) | `STEPPED` | Red power dot + rounded slot + red indicator dot |
| **Neo Brutalism** | **`TOP_STRIP`** | **`40 dp` tall** | Integrated into rail | `TACTILE_SNAP` | Coral `DOCK!` stamp + outlined offset-shadow tabs |
| **Retro Terminal** | `BOTTOM_FULL` | `34 dp` tall | Hidden on overview | `TERMINAL_REDRAW` | `F1:SYS F2:CTL F3:MED F4:FOC F5:PTR` phosphor strip |
| **Minimal Monochrome** | **`LEFT_RAIL`** | **`58 dp` wide** | Hidden on overview | `QUIET_FADE` | `01–05` index + whisper-thin vertical bar |
| **Maximalism** | `BOTTOM_FULL` | `46 dp` tall | Top `24 dp` | `CHOREOGRAPHED` | Alternating pop color-block tabs with shifting radii |

## Implementation Lesson Caught Live
An initial bug checked `viewW >= (bounds.navBar.height() + bounds.content.height())`, causing `isLand` to evaluate `false` for `LEFT_RAIL` themes (`720 + 676 > 1280`). Fixed by passing explicit `viewH` into `ThemeChrome.drawNavigation(...)` and offsetting `drawStatusBar` left padding by `rect.left`.
