#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT/android"
echo "Building DockPanel Android APK (minSdk 23, Views + Canvas)..."
./gradlew :app:assembleDebug --no-daemon
APK="$ROOT/android/app/build/outputs/apk/debug/app-debug.apk"
mkdir -p "$ROOT/releases"
cp "$APK" "$ROOT/releases/DockPanel-Android.apk"
ls -lh "$ROOT/releases/DockPanel-Android.apk"
