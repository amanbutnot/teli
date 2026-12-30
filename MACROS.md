# DockPanel — Macro Engine

Macros execute sequential steps (`action`, `delay`, `navigate`) with bounded delays (≤10s/step), `stopOnError` support, and a strict **recursion guard** (`depth > 0` rejected to prevent infinite loops).

## Default Registered Macros (Never Auto-Executed)
1. **Dev Workspace (`macro.dev_workspace`):** Launch `Terminal` → delay `300 ms` → launch `Antigravity`.
2. **Game Dev (`macro.gamedev_workspace`):** Launch `Godot` → delay `300 ms` → launch `Blender`.
3. **Focus Mode (`macro.focus_mode`):** Toggle mute → navigate to `focus`.
