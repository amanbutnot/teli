# DockPanel — Device Setup (Vivo 1609)

## Verified Hardware Profile
Captured via ADB on **2026-12-30** (`S8GYPJ6599999999`):

| Property | Measured Value |
|---|---|
| Manufacturer / Brand | `vivo` |
| Model / Device | `vivo 1609` (`1609`) |
| Android Version | `6.0` (API `23`, `MRA58K release-keys`) |
| Security Patch | `2018-08-05` |
| Funtouch OS | `3.0` (`Funtouch OS_3.0`) |
| SoC / Platform | MediaTek `MT6750` (`ro.board.platform=mt6750`, `ro.hardware=mt6755`) |
| CPU Cores | 8 × ARM Cortex-A53 (`AArch64`, part `0xd03`) |
| Supported ABIs | `arm64-v8a`, `armeabi-v7a`, `armeabi` |
| Physical Display | `720 × 1280` px @ `320 dpi` (xhdpi, `2.0 px/dp`), `61.02 Hz` |
| Logical Screen | `640 × 360 dp` (landscape) / `360 × 640 dp` (portrait) |
| Physical DPI | `268.941 × 268.694 dpi` (~5.5" diagonal) |
| RAM | `2,919,852 kB` (~2.78 GB total, ~1.74 GB available, 0 swap) |
| Dalvik Heap | `128m` growth limit / `256m` max |
| Storage (`/data`) | `24.7 GB` total, `3.1 GB` used, `21.5 GB` free |
| OpenGL ES Prop | `196608` (0x30000 = GLES 3.0 system-level; runtime GLES 2.0 renderer probed in app) |
| Battery (at probe) | USB powered, 100%, 4375 mV, 20.0 °C, Li-ion, Health: Good |

## USB Debugging Setup
1. On the Vivo 1609: **Settings → More settings → About phone → Software version** (tap 7 times).
2. **Settings → More settings → Developer options → Enable USB debugging**.
3. Connect to the Mac mini via USB data cable and authorize the Mac's RSA key permanently.
4. Confirm with:
   ```bash
   adb devices -l
   ```
   Expect: `S8GYPJ6599999999 device ... model:vivo_1609`.

## Funtouch OS 3.0 Reliability Notes (for 24/7 operation)
Funtouch OS aggressively kills background processes unless whitelisted (to be tested deeply in Session 10):
- **iManager → App Manager → Autostart manager** → Allow DockPanel.
- **Settings → Battery → High background power consumption** → Allow DockPanel.
- Lock DockPanel in the recent-apps switcher so Clear All does not kill it.
- Keep **Stay awake while charging** enabled during desk-stand operation if desired.

## Unrelated Device Coexistence
If other phones/emulators are connected to the same Mac, DockPanel Core matches strictly by `model:vivo_1609` or configured serial (`S8GYPJ6599999999`). It never kills/restarts the global ADB server automatically.
