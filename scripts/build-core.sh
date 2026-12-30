#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT/core"
echo "Building DockPanel Core (Go ARM64, CGO enabled)..."
CGO_ENABLED=1 go test -race -timeout 20s ./...
mkdir -p bin
CGO_ENABLED=1 go build -o bin/dockpanel-core ./cmd/dockpanel-core
ls -lh bin/dockpanel-core
