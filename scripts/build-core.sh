#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT/core"
echo "Building DockPanel Core (Go ARM64)..."
go test -race ./...
mkdir -p bin
go build -o bin/dockpanel-core ./cmd/dockpanel-core
ls -lh bin/dockpanel-core
