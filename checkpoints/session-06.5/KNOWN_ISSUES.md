# Session 06.5 Known Issues & Deferred Items

1. **30-Minute Endurance Tests Pending:** Unattended ordinary and sustained Liquid Glass 30-minute soak tests remain pending.
2. **Accessibility Permission Pending:** `AXIsProcessTrusted()` is `false` on the host Mac; Touchpad pointer, shortcuts, and NX media keys require user authorization in **System Settings → Privacy & Security → Accessibility**.
3. **50-Switch GL Driver Pool Note:** Inherited from Session 06 (`GL mtrack` transient retention during rapid 140 ms theme churn). Pooling `LiquidGlassView` rather than recreating on switch is planned for Session 7.
4. **Custom Secondary Pages:** Bespoke compositions cover the flagship landscape **System Overview** (`system` page); secondary/detail/portrait pages continue using the customizable grid engine so all Studio editing stays intact.
5. **Studio GUI Screenshots Skipped:** Avoided triggering an unrequested macOS Screen Recording prompt.
