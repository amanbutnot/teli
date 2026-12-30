#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"

if [ ! -x "$ROOT/core/bin/dockpanel-core" ]; then
  "$ROOT/scripts/build-core.sh"
fi

echo "Building DockPanel Studio (Native macOS ARM64 SwiftUI)..."
cd "$ROOT/macos/DockPanelStudio"
swift build -c release

BIN="$ROOT/macos/DockPanelStudio/.build/release/DockPanelStudio"
APP="$ROOT/releases/DockPanel-Studio.app"
rm -rf "$APP"
mkdir -p "$APP/Contents/MacOS" "$APP/Contents/Resources"

cp "$BIN" "$APP/Contents/MacOS/DockPanelStudio"
cp "$ROOT/core/bin/dockpanel-core" "$APP/Contents/Resources/dockpanel-core"
chmod +x "$APP/Contents/MacOS/DockPanelStudio" "$APP/Contents/Resources/dockpanel-core"

cat > "$APP/Contents/Info.plist" <<'EOF'
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
  <key>CFBundleDevelopmentRegion</key>
  <string>en</string>
  <key>CFBundleExecutable</key>
  <string>DockPanelStudio</string>
  <key>CFBundleIdentifier</key>
  <string>com.dockpanel.studio</string>
  <key>CFBundleInfoDictionaryVersion</key>
  <string>6.0</string>
  <key>CFBundleName</key>
  <string>DockPanel Studio</string>
  <key>CFBundlePackageType</key>
  <string>APPL</string>
  <key>CFBundleShortVersionString</key>
  <string>0.8.0</string>
  <key>CFBundleVersion</key>
  <string>9</string>
  <key>LSMinimumSystemVersion</key>
  <string>15.0</string>
  <key>NSHighResolutionCapable</key>
  <true/>
  <key>NSAppTransportSecurity</key>
  <dict>
    <key>NSAllowsLocalNetworking</key>
    <true/>
  </dict>
</dict>
</plist>
EOF

SIGN_ID="${DOCKPANEL_SIGN_ID:-}"
if [ -z "$SIGN_ID" ]; then
  SIGN_ID="$(security find-identity -v -p codesigning 2>/dev/null | awk -F'"' '/Apple Development:/ {print $2; exit}')"
fi
if [ -n "$SIGN_ID" ]; then
  echo "Signing with stable identity: $SIGN_ID"
  codesign --force --deep --sign "$SIGN_ID" --identifier com.dockpanel.studio "$APP"
else
  codesign --force --deep --sign - --identifier com.dockpanel.studio "$APP"
fi
ls -lh "$APP/Contents/MacOS/DockPanelStudio" "$APP/Contents/Resources/dockpanel-core"
echo "Built: $APP"
