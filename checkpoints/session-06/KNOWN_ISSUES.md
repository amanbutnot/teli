# Session 06 Known Issues & Deferred Items

1. **50-Switch Transient GL Pool Growth (`+11.3 MB`):** Rapidly churning across all 7 themes every `140 ms` (50 switches) moved `minimal_monochrome` from `60,297 KB` to `71,868 KB` (`GL mtrack` `23.8 MB → 31.9 MB`; `EGL mtrack` stayed cleanly bounded at `4.8 MB`). Cause: recreating/destroying `GLSurfaceView` repeatedly triggers transient Mali-T860 driver pool retention. Planned improvement in Session 7: reuse/toggle visibility or trim GL textures cleanly when leaving Liquid Glass.
2. **30-Minute Endurance Tests Pending:** Neither the general 30-minute soak test nor the sustained 30-minute Liquid Glass thermal soak has been executed yet.
3. **Accessibility Permission Pending:** `AXIsProcessTrusted()` remains `false` on the host Mac; Touchpad pointer, shortcuts, and NX media keys return `permission_required` until granted.
4. **macOS Studio GUI Screenshots Skipped:** Avoided triggering an unrequested macOS Screen Recording prompt.
5. **No Per-Theme Separate Starter Grid Layouts Yet:** All 7 themes currently share the refined asymmetric `12×6` / `6×10` grid with distinct per-theme geometry, surface, chart, typography, navigation, and background rendering. Distinct default layouts per theme can be added as starter profiles in Studio when desired.
6. **Benign Toolchain Warnings:** Go 1.25 + Xcode 26 linker cosmetic warnings (`LC_DYSYMTAB`, duplicate `-lobjc`) and Android API 23 `FLAG_IGNORE_GLOBAL_SETTING` deprecation.
