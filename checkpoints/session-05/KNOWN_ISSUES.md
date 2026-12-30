# Session 05 Known Issues & Deferred Items

1. **Accessibility Permission Pending:** `AXIsProcessTrusted()` is `false` on this Mac. Touchpad cursor movement, keyboard shortcuts, and NX media keys return `permission_required` until the user grants Accessibility to `dockpanel-core` in **System Settings → Privacy & Security → Accessibility**.
2. **30-Minute Endurance Test Pending:** `./scripts/run-endurance-test.sh 30` has not yet been executed for a full 30-minute unattended soak.
3. **Minor Visual Tightness on `cpu_hero` with Large Corner Radius Override:** When `cardCornerRadiusDp` is overridden to `24 dp` (`03-custom-override-page.png`), the 10th per-core bar inside `M4 LAB CPU` sits very close to the widget's right edge. Will tighten horizontal bar padding in Session 6.
4. **Widget Library Drag-to-Canvas:** Adding widgets in Studio v0.5.0 currently works via click-to-place (auto-finds free grid slot), while moving and resizing existing widgets use full drag-and-drop with snap. Native drag-from-library-onto-grid-cell preview can be refined later.
5. **macOS Studio Screenshots Skipped:** Avoided triggering an unrequested macOS Screen Recording permission dialog.
6. **Benign Toolchain Warnings:**
   - Go 1.25 + Xcode 26 linker cosmetic warnings (`malformed LC_DYSYMTAB`, `ignoring duplicate libraries: '-lobjc'`).
   - Android API 23 deprecated `HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING` (retained intentionally for Funtouch OS haptic reliability).
7. **Unrelated Wireless ADB Device Present:** `SM_S936B` wireless ADB device remains untouched; all commands strictly target `-s S8GYPJ6599999999`.
