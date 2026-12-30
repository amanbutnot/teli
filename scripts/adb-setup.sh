#!/usr/bin/env bash
set -euo pipefail
ADB="${ADB:-$HOME/Library/Android/sdk/platform-tools/adb}"
PORT="${DOCKPANEL_PORT:-8765}"

if [ -n "${DOCKPANEL_ADB_SERIAL:-}" ]; then
  SERIAL="$DOCKPANEL_ADB_SERIAL"
else
  SERIAL="$("$ADB" devices -l | awk '/usb:/ && /1609/ && $2=="device" {print $1; exit}')"
fi

if [ -z "$SERIAL" ]; then
  echo "ERROR: No authorized USB Vivo 1609 found. Set DOCKPANEL_ADB_SERIAL to override." >&2
  "$ADB" devices -l >&2
  exit 1
fi

echo "Configuring USB reverse on serial=$SERIAL (tcp:$PORT -> tcp:$PORT)..."
"$ADB" -s "$SERIAL" reverse "tcp:$PORT" "tcp:$PORT"
"$ADB" -s "$SERIAL" reverse --list
