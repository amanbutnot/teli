# Contributing to DockPanel

## Branch & Commit Discipline
- Keep `main` at verified release checkpoints tagged `vX.Y.Z`.
- Develop on feature branches (e.g., `feature/session-08-functional-display`).
- Use clear, atomic Conventional Commits (`feat(...)`, `fix(...)`, `test(...)`, `docs(...)`).
- Never force-push or rewrite committed history.

## Verification Requirements
- Go Core: `cd core && go test -race ./... && go build -o bin/dockpanel-core ./cmd/dockpanel-core`
- Android: `./scripts/build-android.sh` (API 23 compatible, zero Compose/WebView/Play Services)
- macOS Studio: `./scripts/build-macos.sh` (native ARM64 SwiftUI)
- Always scope ADB commands to the target device serial (`adb -s <serial>`) and never restart the global ADB server.

## Security Hygiene
Never commit `.studio-token`, signing keys, personal notes, local credentials, or sensitive screenshots/logs.
