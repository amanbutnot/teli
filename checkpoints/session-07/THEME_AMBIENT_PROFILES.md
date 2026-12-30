# Session 07 — Theme Ambient Profiles

Every design system maps cleanly to two first-party signature screensavers while keeping all 16 universal screensavers independently selectable (**30 total experiences**):

| Theme | Signature 1 | Signature 2 | Overlay Adaptation |
|---|---|---|---|
| Material 3 Expressive | `expressive_playground` (interactive) | `elastic_clock` | Luminance-aware clean readout |
| Liquid Glass | `glass_orbits` (GLES 2.0, interactive) | `liquid_time` (GLES 2.0 + floating clock) | Luminance-aware clean readout |
| Nothing OS | `glyph_symphony` | `dot_field` (interactive) | Luminance-aware clean readout |
| Neo Brutalism | `brutal_motion` | `poster_clock` | Yellow outlined graphic stamp |
| Retro Terminal | `ghost_terminal` | `phosphor_scope` | Bracketed green phosphor `[HH:MM]` |
| Minimal Monochrome | `still_time` | `one_line` | Luminance-aware minimal type |
| Maximalism | `graphic_chaos` | `chromatic_kaleidoscope` | Luminance-aware clean readout |

- Luminance-aware overlay contrast automatically switches to dark ink (`#16161A`) on light surfaces (`flip_clock/ivory`, `flip_clock/white`, `zen_garden/warm_sand`, `zen_garden/white_stone`, `generative_art/editorial`, `still_time/white`, `one_line/white`, `brutal_motion`, `poster_clock`).
- Default variant resolution (`ambient.DefaultVariantFor`) eliminates the variant-carryover bug when starting a screensaver without specifying `variant`.
