# DockPanel Asset Management (`v0.5.0`)

Implemented in `core/internal/assets/manager.go` and exposed through authenticated Studio REST endpoints.

## Storage Location

- Directory: `~/Library/Application Support/DockPanel/assets/`
- Manifest: `~/Library/Application Support/DockPanel/assets/manifest.json` (atomic temp-file rename, mode `0600`)
- Stored files: `<sha256>.<ext>` (`.png`, `.jpg`, or `.webp`)

## Security & Validation Rules

1. **Magic-byte verification** — Rejects files solely based on extension spoofing; inspects real file headers:
   - PNG: `89 50 4E 47 0D 0A 1A 0A`
   - JPEG: `FF D8 FF`
   - WebP: `RIFF....WEBP`
2. **Size limit** — Hard cap of `4 MB` (`MaxAssetBytes = 4 * 1024 * 1024`).
3. **Path sanitization** — User-supplied names are stripped via `filepath.Base(...)` for display metadata only; on-disk paths always use the hex SHA-256 hash.
4. **Deduplication** — Identical content hashes return the existing manifest entry with `"deduped": true` without duplicating bytes on disk.

## REST Endpoints

- `GET /api/assets` — List imported assets (metadata only).
- `POST /api/assets/import` (requires `X-DockPanel-Token`) — Accepts either JSON `{ "name": "...", "dataBase64": "..." }` or raw binary body with `X-Asset-Name`.

## Verified Behavior (Session 05)

- Imported `../../evil.png` (76 B PNG) → sanitized to `evil.png`, stored under SHA-256 `6a1ec5c732d1...`, `deduped: false`.
- Re-imported identical bytes as `dup.png` → `deduped: true`.
- Imported invalid bytes (`"not a png"`) → rejected with `HTTP 400`.
