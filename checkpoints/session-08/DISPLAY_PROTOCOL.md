# Session 08 — Display Binary Protocol (`:8767`, v1)

16-byte big-endian header followed by raw H.264 Annex-B NAL payload (zero base64, zero JSON):

| Offset | Size | Field | Value / Semantics |
|---|---|---|---|
| `0` | 2 B | `magic` | `"DP"` (`0x44 0x50`) |
| `2` | 1 B | `version` | `1` |
| `3` | 1 B | `flags` | `bit0 = KEYFRAME`, `bit1 = SPS_PPS_CONFIG`, `bit2 = STREAM_RESET` |
| `4` | 4 B | `seq` | Monotonic frame sequence number (`uint32`) |
| `8` | 4 B | `ptsMs` | Presentation timestamp in ms (`uint32`) |
| `12` | 4 B | `payloadLen` | Payload length in bytes (`<= 4 MiB`) |

Verified round-trip via `core/internal/display/server_test.go` (`go test -race`).
