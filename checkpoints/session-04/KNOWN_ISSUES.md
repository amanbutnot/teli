# Session 4 Known Issues

1. **Accessibility permission not yet granted:** `AXIsProcessTrusted()` returned `False`, so Touchpad pointer movement, keyboard shortcuts, and NX media keys cleanly return `permission_required` until the user enables DockPanel in System Settings → Privacy & Security → Accessibility.
2. **Portrait toast width on narrow `360 dp` status bar:** In `08-portrait-control-deck.png`, `Synced rev 82` slightly crowds the left edge of `Aman Mac mini` during its brief 2.6s display. Easy clip/shorten refinement in Session 5.
3. **30-minute endurance soak test still pending:** Run `./scripts/run-endurance-test.sh 30` unattended.
4. **RTT tail spikes (`p95: 138 ms`):** Quiet `p50` is `8.57 ms`; occasional 100–200 ms tail spikes occur during heavy Mac/ADB activity or GC.
5. **Go 1.25 + Xcode 26 linker cosmetic warnings (`LC_DYSYMTAB` / duplicate `-lobjc`):** Binaries pass `-race` and execute cleanly.
6. **Lock/Sleep not triggered automatically** to avoid interrupting the user's session.
