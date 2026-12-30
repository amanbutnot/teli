# DockPanel Design Research (`Session 06.5`)

Conducted before modifying any renderer code to replace generic bento-grid UI patterns with authentic, industry-grounded visual craft.

## 1. Apple Liquid Glass (iOS 26 / macOS Tahoe)
- **Core insight:** Liquid Glass is **exclusively for the floating navigation and control layer** — never slapped on every data card or content panel.
- **Optical realism:** Subtle lens curvature at bevels, soft directional specular sheen (bright top-left glint fading around corners), calm atmospheric backdrop, **no neon rainbow/RGB borders**, chromatic dispersion **off by default** (`0.0`).
- **Readability:** Deep muted atmospheric tones beneath floating controls + crisp un-refracted typography directly on the canvas + **one** cohesive floating glass navigation capsule with a raised refractive active pill.
- Sources: Apple HIG Liquid Glass documentation, iOS 26 / macOS Tahoe design guidelines, community optical critiques.

## 2. Google Material 3 Expressive
- **Core insight:** M3 Expressive relies on **shape contrast** (pairing bold circles, stadium pills, organic soft squircles, and asymmetrical feature zones — **never** five identical `24 dp` rounded rectangles).
- **Hierarchy:** Emphasized oversized display typography for hero metrics, tonal surface layering, purposeful negative space, restrained spring-inspired response, and integrated expressive navigation pills.

## 3. Nothing OS & Hardware Instrumentation
- **Core insight:** Inspired by 1960s/70s Braun & Swiss industrial instruments. Dot-matrix display type is **reserved strictly for focal hero numerals** (clock, primary percentages); supporting labels stay clean monospace/sans.
- **Red (`#D71921`) is an interrupt** — a mechanical status dot, active needle, or live indicator — never spread indiscriminately across charts or headings.
- **Geometry:** Circular analog-inspired dials, capsule gauges, crisp registration marks, stark monochrome discipline.

## 4. Neo Brutalism (Contemporary Print & Editorial)
- **Core insight:** Deliberate poster asymmetry, giant heavy display numerals dominating solid saturated slabs, crisp thick black ink outlines, hard `4 dp` solid offset shadows, high-contrast black-on-cream/yellow/lavender/mint/coral color blocking, and physical press displacement.

## 5. Retro Terminal (VT100 / Classic Unix `htop`)
- **Core insight:** Authentic terminals **do not have floating rounded cards**. They are **one unified full-bleed monospace phosphor screen** using aligned columns, ASCII segmented bars (`CPU [|||||||||.....]`), dual-column per-core readouts (`c00..c09`), classic status header, and function-key bottom bar (`F1:SYS F2:CTL ...`).

## 6. Minimal Monochrome (Dieter Rams / Swiss International Typographic Style)
- **Core insight:** Less, but better. Remove all boxes, drop shadows, dot grids, and redundant labels. Build hierarchy purely from **dramatic scale contrast** (commanding light-weight clock + oversized CPU numeral), strict vertical/horizontal typographic grid alignment, hairline `1 px` rules, and generous negative space.

## 7. Maximalism (Editorial Poster / Memphis Print)
- **Core insight:** Intentional graphic composition — **not** random bright boxes + polka dots everywhere. Use a clear focal point (giant angled/oversized display typography), bold layered color planes, selective geometric stamps/checker strips, and crisp high-contrast ink readout strips so legibility stays effortless from 40–80 cm.
