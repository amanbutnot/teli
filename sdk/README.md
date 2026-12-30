# DockPanel Widget SDK (`v0.8.0`)

Lightweight, capability-restricted manifest format for custom DockPanel widgets executed strictly on the Mac host (`dockpanel-core`) and rendered natively on Android API 23.

## Supported Data Sources
- `http_json` — read-only **loopback or explicitly approved HTTP GET** with timeout & bounded response size.
- `registered_action` — invokes a pre-registered macOS command ID (bounded stdout; zero arbitrary remote shell execution).
- `local_json` — reads a bounded JSON file under `~/Library/Application Support/DockPanel/widgets/`.
- `telemetry` — binds to an existing M4 metric key.

## Examples (`sdk/examples/`)
1. [dev-server-status.widget.json](examples/dev-server-status.widget.json)
2. [command-output.widget.json](examples/command-output.widget.json)
3. [local-json-chart.widget.json](examples/local-json-chart.widget.json)

## Security Rules
- No auto-execution of downloaded code.
- No unrestricted shell strings from Android.
- Bounded output buffers (`maxOutputBytes`) and explicit `permissions` declarations required.
