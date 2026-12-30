# DockPanel — Protocol Specification (`dockpanel.v1`)

## Overview
- **Protocol Name:** `dockpanel.v1`
- **Protocol Version:** `1` (integer major; minor capability flags inside `hello` / `hello_ack`)
- **Transport:** Persistent WebSocket (RFC 6455) over USB (`adb -s <serial> reverse tcp:<port> tcp:<port>` → `ws://127.0.0.1:<port>/ws`).
- **Default Port:** `8765` (configurable).
- **Framing:** Compact UTF-8 JSON text frames for control/state/telemetry; binary frames reserved for high-frequency streams (audio bands, touchpad deltas, asset chunks, mirroring in later sessions).
- **Max Frame Size (v1):** `256 KiB` for JSON control messages; `1 MiB` for binary asset chunks.

## Envelope Structure
Every JSON message shares a flat, low-overhead envelope:

```json
{
  "v": 1,
  "type": "hello",
  "id": "req-0001",
  "ts": 1798649000123,
  "replyTo": "",
  "payload": {}
}
```

| Field | Type | Required | Description |
|---|---|---|---|
| `v` | int | Yes | Protocol version (`1`). |
| `type` | string | Yes | Message type identifier. |
| `id` | string | Yes | Unique message/request identifier for ack, correlation, and duplicate-action prevention. |
| `ts` | int64 | Yes | Sender Unix timestamp in milliseconds (used for staleness detection, not sole RTT). |
| `replyTo` | string | No | Request `id` being acknowledged or answered. |
| `payload` | object | No | Type-specific JSON payload. |

## Session 1 Message Types

### Handshake & Capability Negotiation
- **`hello` (Android → Mac):**
  - `role`: `"android"`
  - `protocolVersion`: `1`
  - `minProtocolVersion`: `1`
  - `deviceId`: persistent app UUID or hardware identifier
  - `model`: `"vivo 1609"`
  - `manufacturer`: `"vivo"`
  - `androidVersion`: `"6.0"`
  - `sdkInt`: `23`
  - `appVersion`: `"0.1.0"`
  - `abi`: `"arm64-v8a"`
  - `screenWidth`: `1280`, `screenHeight`: `720`, `densityDpi`: `320`
  - `glesVersion`: runtime `GL_VERSION` string
  - `glesRenderer`: runtime `GL_RENDERER` string
  - `capabilities`: `["canvas", "gles2", "touch", "battery"]`
- **`hello_ack` (Mac → Android):**
  - `accepted`: `true`
  - `protocolVersion`: `1`
  - `serverVersion`: `"0.1.0"`
  - `hostName`: Mac hostname
  - `hostModel`: `"Mac16,10"`
  - `hostOS`: `"macOS 26.5.2"`
  - `heartbeatIntervalMs`: `2000`
  - `heartbeatTimeoutMs`: `7000`
  - `capabilities`: `["status", "ping", "echo", "action_stub"]`
  - `sessionId`: unique server-assigned session ID
  - `reason`: optional rejection reason if `accepted == false`

### Health & Latency Measurement
- **`ping` (Bidirectional):** `{ "seq": 42, "clientMonotonicNs": 123456789 }`
- **`pong` (Bidirectional):** `{ "seq": 42, "clientMonotonicNs": 123456789, "serverTs": 1798649000125 }`
  - RTT is computed strictly using the sender's monotonic clock (`nowNs - clientMonotonicNs`) to avoid clock skew between Android and macOS.

### Status & Test Messages
- **`host_status` (Mac → Android, periodic/on-demand):**
  - `hostName`, `hostOS`, `cpuCount`, `memTotalBytes`, `uptimeSec`, `coreVersion`, `connectedClients`, `adbSerial`, `adbState`, `lastRttMs`, `seq`
- **`device_status` (Android → Mac, periodic/on-demand):**
  - `batteryPct`, `charging`, `batteryTempC`, `batteryVoltageMv`, `uptimeSec`, `appMemMb`, `orientation`, `renderFps`, `screenOn`
- **`action` (Android → Mac):**
  - `actionId`: registered action ID (e.g. `"dockpanel.test.ping_mac"` or `"dockpanel.test.echo"`)
  - `params`: optional small object
- **`action_result` (Mac → Android):**
  - `actionId`, `ok`, `message`, `deduped`, `durationMs`
- **`ack` (Bidirectional):** `{ "ok": true, "message": "" }`
- **`error` (Bidirectional):** `{ "code": "UNSUPPORTED_VERSION", "message": "...", "fatal": false }`

## Session 2 Message Types (Implemented)
- **`config_sync` (Mac → Android):** Full validated `DashboardConfig` JSON (`schemaVersion: 1`, `revision`, `activeThemeId`, `activePageId`, `orientationMode`, `nav`, `perf`, `pages` with separate `landscape`/`portrait` grids).
- **`config_ack` (Android → Mac):** `{ "revision": 2, "ok": true, "applied": true, "rolledBack": false, "applyMs": 11, "error": "" }`. Malformed/out-of-bounds/colliding/unknown-version configs return `ok: false, rolledBack: true` while preserving last-known-good state.
- **`theme_update` (Mac → Android):** `{ "themeId": "monochrome" }`
- **`navigate` (Mac → Android):** `{ "pageId": "controls" }`

## Session 3 Message Types (Implemented)
- **`metrics_subscribe` (Android → Mac):** `{ "topics": ["cpu", "memory", "gpu", "thermal", "network"], "maxPoints": 40 }`. Sends `["none"]` on non-telemetry pages (`media`, `focus`, `touchpad`).
- **`metrics_frame` (Mac → Android, droppable telemetry lane):** Compact subscription-filtered `metrics.Snapshot` including `seq`, `ts`, `uptimeSec`, requested subsystem blocks, peak-downsampled `history` arrays (`-1` marks gaps), `settings`, and `capabilities`.

## Session 4 Message Types (Implemented)
- **`control_state` (Mac → Android, 1s/on-change):** `{ "audio": { "volumePct": 63, "muted": false, "deviceName": "..." }, "accessibilityOk": false, "apps": [{ "name": "Finder", "installed": true, "running": true }] }`
- **`touchpad_event` (Android → Mac, low-latency lane):** `{ "kind": "move|scroll|btn_down|btn_up|click|cancel", "dx": 4.2, "dy": -1.5, "button": 0, "count": 1, "seq": 12 }`

## Session 7 Message Types (Implemented — `v0.7.0`)
- **`screensaver_cmd` (Mac → Android):** `{ "action": "start|stop|step", "id": "earth", "variant": "cinematic", "quality": "balanced", "overlay": "none", "greeting": "hello", "seed": 42, "delta": 1 }`
- **`screensaver_cfg` (Mac → Android):** Full validated `ambient.Config` synced automatically on startup and `POST /api/screensavers/config`.
- **`screensaver_state` (Android → Mac, every 2 s while active + on start/stop):** `{ "active": true, "state": "SCREENSAVER_ACTIVE", "currentId": "earth", "currentVariant": "cinematic", "measuredFps": 62.2, "frameTimeMs": 1.7, "batteryTempC": 25.0, "thermalGuard": false }`. Go Core enriches responses with live `macIdleSec`.
- **Authenticated Studio REST endpoints (`X-DockPanel-Token` required for POST):** `GET /api/screensavers`, `POST /api/screensavers/start`, `POST /api/screensavers/stop`, `POST /api/screensavers/step`, `POST /api/screensavers/config`.

## Planned Message Types (Sessions 8–11)
- `media_state` / `media_cmd`
- `asset_meta` / binary `asset_chunk` / `asset_ack`
- `notification`
- `automation_event`
- `mirror_start` / `mirror_stop` / binary `mirror_frame`

## Reliability Rules
1. **Bounded Queues:** Core maintains separate bounded channels: priority control (`64` messages) and droppable telemetry (`16` messages). When full, oldest telemetry frames are dropped rather than blocking actions.
2. **Duplicate Action Prevention:** Core tracks the last `512` `action` message IDs within a sliding window and returns `action_result` with `deduped: true` without re-executing.
3. **Stale Data Detection:** Telemetry frames carry `ts`; clients mark metrics stale if no update arrives within `3 × interval`.
4. **Exponential Backoff:** Android reconnects starting at `250 ms` up to `5000 ms` with jitter, resetting immediately upon successful `hello_ack`.
