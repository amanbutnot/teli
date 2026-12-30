# DockPanel — Build Guide

## Verified Toolchain (Mac mini M4, macOS 26.5.2)
- **Xcode:** 26.5 (Build 17F42)
- **Swift:** 6.3.2 (`arm64-apple-macosx26.0`)
- **Go:** 1.25.3 (`darwin/arm64`)
- **Java:** Corretto 24.0.2 (arm64) & Oracle JDK 21.0.8 (arm64)
- **Gradle Wrapper:** 9.6.0 (cached locally)
- **Android SDK:** `~/Library/Android/sdk` (platforms 35, 36, 36.1, 37.0, 37.1; build-tools 35.0.0, 36.0.0, 36.1.0; adb in `platform-tools/`)

## Build Scripts
Run from the repository root:

```bash
# 1. Build Go background service (DockPanel Core)
./scripts/build-core.sh

# 2. Build native macOS ARM64 app bundle (DockPanel-Studio.app)
./scripts/build-macos.sh

# 3. Build Android APK (minSdk 23, Views + Canvas)
./scripts/build-android.sh

# 4. Install APK on connected Vivo 1609 and launch
./scripts/install-android.sh

# 5. Setup USB ADB reverse forwarding strictly for Vivo 1609
./scripts/adb-setup.sh
```

## Notes on Multiple Connected Devices
Always pass `-s <serial>` when running manual `adb` commands. The default scripts automatically prefer the connected USB `vivo 1609` (`S8GYPJ6599999999`) or accept `DOCKPANEL_ADB_SERIAL=<serial>`.

## Signing
Debug builds use the standard Android debug keystore for development. Release signing (Session 12) will use an external keystore outside the repository with **v1 (JAR) signature scheme enabled** for Android 6.0 compatibility. Never commit `.jks` or `.keystore` files.
