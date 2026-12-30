# DockPanel — Permissions Guide

| Permission | Required For | Optional? | Behavior When Denied |
|---|---|---|---|
| **Android `INTERNET`** | Loopback WebSocket over USB (`adb reverse`) | Required | Cannot connect to Mac |
| **macOS Accessibility** | Keyboard shortcuts, media keys, Touchpad pointer & scrolling | Optional | Returns `permission_required`; monitoring, volume, mute, and app launch keep working! Open via **Studio → Actions & Permissions → Open Accessibility Settings**. |
| **macOS Screen Recording** | `screencapture` region capture (S4) & future mirroring (S11) | Optional | Never requested silently on startup |
| **macOS Automation** | Future Apple Music / Spotify metadata (S8) | Optional | Basic NX media keys use Accessibility instead |

No administrator (`sudo`) privileges, SIP changes, or kernel extensions are required.
