#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
ADB="${ADB:-$HOME/Library/Android/sdk/platform-tools/adb}"
APK="$ROOT/releases/DockPanel-Android.apk"

if [ ! -f "$APK" ]; then
  "$ROOT/scripts/build-android.sh"
fi

if [ -n "${DOCKPANEL_ADB_SERIAL:-}" ]; then
  SERIAL="$DOCKPANEL_ADB_SERIAL"
else
  SERIAL="$("$ADB" devices -l | awk '/usb:/ && /1609/ && $2=="device" {print $1; exit}')"
fi

if [ -z "$SERIAL" ]; then
  echo "ERROR: No authorized USB Vivo 1609 found." >&2
  exit 1
fi

echo "Installing $APK to $SERIAL..."
"$ADB" -s "$SERIAL" install -r "$APK"
"$ROOT/scripts/adb-setup.sh"
"$ADB" -s "$SERIAL" shell am start -n com.dockpanel.android/.MainActivity
