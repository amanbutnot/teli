# DockPanel Profile Format (`dockpanel.profile.v1`)

Profiles are managed by `core/internal/profiles/manager.go` and persisted atomically to:
`~/Library/Application Support/DockPanel/profiles.json` (mode `0600`).

## Built-In Starter Profiles

| ID | Name | Default Theme | Active Page | Notes |
|---|---|---|---|---|
| `builtin.system_monitor` | System Monitor | `expressive_dark` | `system` | Balanced CPU, memory, GPU, network & thermal overview |
| `builtin.control_deck` | Control Deck | `expressive_dark` | `controls` | Opens directly on Controls |
| `builtin.developer` | Developer Workspace | `monochrome` | `system` | Monochrome instrumentation w/ dot-grid overlay |
| `builtin.minimal_desk` | Minimal Desk Display | `expressive_dark` | `system` | Large clock (`7×6`) with CPU (`5×3`) & Memory (`5×3`) |

Built-in profiles cannot be deleted (`Store.Delete` rejects them).

## `.dockpanel` Export Package Schema

```json
{
  "format": "dockpanel.profile.v1",
  "schemaVersion": 1,
  "exportedAt": 1798651709000,
  "name": "Minimal Desk Display",
  "description": "Large clock with CPU & memory glance",
  "config": {
    "schemaVersion": 1,
    "revision": 1,
    "profileName": "Minimal Desk Display",
    "activeThemeId": "expressive_dark",
    "activePageId": "system",
    "orientationMode": "auto",
    "nav": { "showLabels": true, "showIndicators": true, "compact": false },
    "perf": { "profile": "balanced", "targetAnimFps": 30, "showDebugOverlay": false },
    "pages": [ ... ]
  }
}
```

## Validation & Safety

- `format` must equal `"dockpanel.profile.v1"`.
- `schemaVersion` must equal `dashboard.SchemaVersion` (`1`).
- `dashboard.Validate(config)` enforces grid bounds, non-empty IDs, duplicate detection, and collision-free placement across **both** landscape and portrait layouts before import or activation.
- Imported profiles always enter as non-built-in (`builtIn: false`) with a freshly generated ID (`prof.<hex>`).
- Activating a profile bumps `revision` and pushes an atomic `config_sync` to the connected Vivo 1609 without reinstalling the APK.
