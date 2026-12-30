# Next Session — Session 2: Native Renderer & Dashboard Foundation

Wait for explicit user approval before starting Session 2.

## Planned Scope for Session 2
1. Fix Session 1 minor issues:
   - Use `scutil --get ComputerName` for friendly Mac host name.
   - Add a quick orientation verification toggle (or physical portrait capture) and validate both landscape (`640×360 dp`) and portrait (`360×640 dp`) layouts on the Vivo 1609.
   - Label `App PSS` accurately (distinguishing heap/native vs total incl. GL mtrack).
2. Implement the responsive grid **layout engine** with separate saved layouts for landscape and portrait.
3. Implement **widget renderer primitives** (KPI card, progress bar, sparkline, arc gauge, status badge, button, clock) with theme-token styling and zero per-frame allocations.
4. Implement **typography** hierarchy tuned for desk viewing distance on `720×1280 @ 320 dpi`.
5. Implement **horizontal swipe navigation** with compact auto-hideable navigation bar and page indicators (distinguishing swipes from widget gestures).
6. Implement **configuration synchronization** (`config_sync` / `config_ack`) with schema versioning, validation, atomic caching, and last-known-good fallback on Android.
7. Implement **rendering benchmarks** (frame time p50/p95, overdraw check, dirty-region redraw budget).
