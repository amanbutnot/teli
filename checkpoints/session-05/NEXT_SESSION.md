# Next Session: Session 06 — Seven Premium Themes & Theme Studio

Do **not** start Session 6 until the user explicitly approves.

## Planned Scope
1. Implement all 7 mandatory built-in themes (`Expressive Dark`, `Liquid Glass`, `Nothing OS`, `Neo Brutalism`, `Retro Terminal`, `Minimal Monochrome`, `Cyberpunk HUD`) with genuinely distinct geometry, typography, borders, charts, nav styles, and animation curves.
2. Expand **Theme Studio** in `DockPanel Studio` with full token editing, custom theme creation/duplication, and live preview parity.
3. Synchronize imported assets (icons/backgrounds) over the protocol to a bounded Android cache.
4. Tighten `cpu_hero` right-edge padding for 10-core bars under large corner radii (`≥ 22 dp`).
5. Capture real Vivo 1609 screenshots of all 7 themes (landscape & key portrait checks) and verify no FPS/PSS regressions.
6. Run the pending 30-minute endurance soak test (`./scripts/run-endurance-test.sh 30`) when approved.
