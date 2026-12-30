package actions

import (
	"bytes"
	"context"
	"encoding/json"
	"errors"
	"fmt"
	"os"
	"os/exec"
	"path/filepath"
	"strconv"
	"strings"
	"sync"
	"time"

	"dockpanel/core/internal/control"
)

const (
	TypeAppLaunch = "app_launch"
	TypeOpenURL   = "open_url"
	TypeShortcut  = "shortcut"
	TypeCommand   = "command"
	TypeVolume    = "volume"
	TypeMute      = "mute"
	TypeMedia     = "media"
	TypeSystem    = "system"
	TypeTest      = "test"

	StatusCompleted          = "completed"
	StatusFailed             = "failed"
	StatusPermissionRequired = "permission_required"
	StatusTimedOut           = "timed_out"
	StatusDisabled           = "disabled"
)

const MaxHistory = 60

type ActionDef struct {
	ID            string            `json:"id"`
	Name          string            `json:"name"`
	Category      string            `json:"category"`
	Type          string            `json:"type"`
	Icon          string            `json:"icon"`
	Target        string            `json:"target,omitempty"`
	Args          []string          `json:"args,omitempty"`
	KeyCode       uint16            `json:"keyCode,omitempty"`
	Modifiers     uint32            `json:"modifiers,omitempty"`
	TimeoutMs     int               `json:"timeoutMs"`
	Confirm       bool              `json:"confirm"`
	Enabled       bool              `json:"enabled"`
	Installed     bool              `json:"installed"`
	PermissionReq string            `json:"permissionReq,omitempty"`
	Params        map[string]string `json:"params,omitempty"`
}

type MacroStep struct {
	Type     string `json:"type"` // action, delay, navigate
	Target   string `json:"target,omitempty"`
	DelayMs  int    `json:"delayMs,omitempty"`
	StopFail bool   `json:"stopOnError,omitempty"`
}

type MacroDef struct {
	ID      string      `json:"id"`
	Name    string      `json:"name"`
	Icon    string      `json:"icon"`
	Enabled bool        `json:"enabled"`
	Steps   []MacroStep `json:"steps"`
}

type Result struct {
	RequestID  string `json:"requestId"`
	ActionID   string `json:"actionId"`
	OK         bool   `json:"ok"`
	Status     string `json:"status"`
	Message    string `json:"message"`
	DurationMs int64  `json:"durationMs"`
	Deduped    bool   `json:"deduped"`
	TS         int64  `json:"ts"`
}

type AppStatus struct {
	Name      string `json:"name"`
	Path      string `json:"path,omitempty"`
	Installed bool   `json:"installed"`
	Running   bool   `json:"running"`
}

type ControlState struct {
	Audio              control.AudioState `json:"audio"`
	AccessibilityOK    bool               `json:"accessibilityOk"`
	Apps               []AppStatus        `json:"apps"`
	ActiveMacro        string             `json:"activeMacro,omitempty"`
	ActiveMacroStep    int                `json:"activeMacroStep,omitempty"`
	ActiveMacroTotal   int                `json:"activeMacroTotal,omitempty"`
	TS                 int64              `json:"ts"`
}

type StoreFile struct {
	Actions []ActionDef `json:"actions"`
	Macros  []MacroDef  `json:"macros"`
}

type Engine struct {
	mu      sync.RWMutex
	path    string
	actions []ActionDef
	macros  []MacroDef
	history []Result
	onNav   func(pageID string)
	onState func()
}

var trackedApps = []string{
	"Finder", "Safari", "Google Chrome", "Terminal", "Antigravity",
	"Blender", "Godot", "Spotify", "Music", "Visual Studio Code", "Codex",
}

func DefaultPath() string {
	home, err := os.UserHomeDir()
	if err != nil {
		return "actions.json"
	}
	return filepath.Join(home, "Library", "Application Support", "DockPanel", "actions.json")
}

func NewEngine(onNav func(string), onState func()) *Engine {
	e := &Engine{
		path:    DefaultPath(),
		onNav:   onNav,
		onState: onState,
	}
	if err := e.load(); err != nil {
		e.actions = defaultActions()
		e.macros = defaultMacros()
		_ = e.saveLocked()
	}
	e.RefreshInstalled()
	return e
}

func defaultActions() []ActionDef {
	return []ActionDef{
		{ID: "dockpanel.test.ping_mac", Name: "Ping Mac", Category: "system", Type: TypeTest, Icon: "bolt", TimeoutMs: 2000, Enabled: true, Installed: true},
		{ID: "dockpanel.test.echo", Name: "Echo Test", Category: "system", Type: TypeTest, Icon: "bolt", TimeoutMs: 2000, Enabled: true, Installed: true},
		{ID: "audio.set_volume", Name: "Set Volume", Category: "audio", Type: TypeVolume, Icon: "sliders", TimeoutMs: 1500, Enabled: true, Installed: true},
		{ID: "audio.toggle_mute", Name: "Toggle Mute", Category: "audio", Type: TypeMute, Icon: "music", TimeoutMs: 1500, Enabled: true, Installed: true},
		{ID: "media.play_pause", Name: "Play / Pause", Category: "media", Type: TypeMedia, Icon: "play", Target: "play_pause", TimeoutMs: 2000, Enabled: true, Installed: true, PermissionReq: "Accessibility or Automation"},
		{ID: "media.next", Name: "Next Track", Category: "media", Type: TypeMedia, Icon: "next", Target: "next", TimeoutMs: 2000, Enabled: true, Installed: true, PermissionReq: "Accessibility or Automation"},
		{ID: "media.prev", Name: "Prev Track", Category: "media", Type: TypeMedia, Icon: "prev", Target: "prev", TimeoutMs: 2000, Enabled: true, Installed: true, PermissionReq: "Accessibility or Automation"},
		{ID: "desktop.prev_space", Name: "Prev Space", Category: "desktop", Type: TypeShortcut, Icon: "grid", KeyCode: 123, Modifiers: 2, TimeoutMs: 1500, Enabled: true, Installed: true, PermissionReq: "Accessibility"},
		{ID: "desktop.next_space", Name: "Next Space", Category: "desktop", Type: TypeShortcut, Icon: "grid", KeyCode: 124, Modifiers: 2, TimeoutMs: 1500, Enabled: true, Installed: true, PermissionReq: "Accessibility"},
		{ID: "desktop.mission_control", Name: "Mission Ctrl", Category: "desktop", Type: TypeShortcut, Icon: "grid", KeyCode: 126, Modifiers: 2, TimeoutMs: 1500, Enabled: true, Installed: true, PermissionReq: "Accessibility"},
		{ID: "system.screenshot_region", Name: "Screenshot", Category: "system", Type: TypeCommand, Icon: "camera", Target: "/usr/sbin/screencapture", Args: []string{"-i", "-c"}, TimeoutMs: 15000, Enabled: true, Installed: true, PermissionReq: "Screen Recording"},
		{ID: "system.lock_mac", Name: "Lock Mac", Category: "system", Type: TypeShortcut, Icon: "lock", KeyCode: 12, Modifiers: 3, Confirm: true, TimeoutMs: 2000, Enabled: true, Installed: true, PermissionReq: "Accessibility"},
		{ID: "system.sleep_mac", Name: "Sleep Mac", Category: "system", Type: TypeSystem, Icon: "lock", Target: "sleep", Confirm: true, TimeoutMs: 3000, Enabled: true, Installed: true},
		{ID: "app.finder", Name: "Finder", Category: "apps", Type: TypeAppLaunch, Icon: "grid", Target: "Finder", TimeoutMs: 4000, Enabled: true},
		{ID: "app.safari", Name: "Safari", Category: "apps", Type: TypeAppLaunch, Icon: "grid", Target: "Safari", TimeoutMs: 4000, Enabled: true},
		{ID: "app.chrome", Name: "Chrome", Category: "apps", Type: TypeAppLaunch, Icon: "grid", Target: "Google Chrome", TimeoutMs: 4000, Enabled: true},
		{ID: "app.terminal", Name: "Terminal", Category: "apps", Type: TypeAppLaunch, Icon: "bolt", Target: "Terminal", TimeoutMs: 4000, Enabled: true},
		{ID: "app.antigravity", Name: "Antigravity", Category: "apps", Type: TypeAppLaunch, Icon: "bolt", Target: "Antigravity", TimeoutMs: 4000, Enabled: true},
		{ID: "app.blender", Name: "Blender", Category: "apps", Type: TypeAppLaunch, Icon: "palette", Target: "Blender", TimeoutMs: 4000, Enabled: true},
		{ID: "app.godot", Name: "Godot", Category: "apps", Type: TypeAppLaunch, Icon: "play", Target: "Godot", TimeoutMs: 4000, Enabled: true},
		{ID: "app.spotify", Name: "Spotify", Category: "apps", Type: TypeAppLaunch, Icon: "music", Target: "Spotify", TimeoutMs: 4000, Enabled: true},
		{ID: "app.music", Name: "Music", Category: "apps", Type: TypeAppLaunch, Icon: "music", Target: "Music", TimeoutMs: 4000, Enabled: true},
		{ID: "app.vscode", Name: "VS Code", Category: "apps", Type: TypeAppLaunch, Icon: "bolt", Target: "Visual Studio Code", TimeoutMs: 4000, Enabled: true},
		{ID: "app.codex", Name: "Codex", Category: "apps", Type: TypeAppLaunch, Icon: "bolt", Target: "Codex", TimeoutMs: 4000, Enabled: true},
	}
}

func defaultMacros() []MacroDef {
	return []MacroDef{
		{
			ID: "macro.dev_workspace", Name: "Dev Workspace", Icon: "bolt", Enabled: true,
			Steps: []MacroStep{
				{Type: "action", Target: "app.terminal"},
				{Type: "delay", DelayMs: 300},
				{Type: "action", Target: "app.antigravity"},
			},
		},
		{
			ID: "macro.gamedev_workspace", Name: "Game Dev", Icon: "play", Enabled: true,
			Steps: []MacroStep{
				{Type: "action", Target: "app.godot"},
				{Type: "delay", DelayMs: 300},
				{Type: "action", Target: "app.blender"},
			},
		},
		{
			ID: "macro.focus_mode", Name: "Focus Mode", Icon: "clock", Enabled: true,
			Steps: []MacroStep{
				{Type: "action", Target: "audio.toggle_mute"},
				{Type: "navigate", Target: "focus"},
			},
		},
	}
}

func (e *Engine) RefreshInstalled() {
	e.mu.Lock()
	defer e.mu.Unlock()
	for i := range e.actions {
		if e.actions[i].Type == TypeAppLaunch {
			_, ok := control.AppIsInstalled(e.actions[i].Target)
			e.actions[i].Installed = ok
		} else {
			e.actions[i].Installed = true
		}
	}
}

func (e *Engine) ListActions() []ActionDef {
	e.mu.RLock()
	defer e.mu.RUnlock()
	out := make([]ActionDef, len(e.actions))
	copy(out, e.actions)
	return out
}

func (e *Engine) ListMacros() []MacroDef {
	e.mu.RLock()
	defer e.mu.RUnlock()
	out := make([]MacroDef, len(e.macros))
	copy(out, e.macros)
	return out
}

func (e *Engine) History() []Result {
	e.mu.RLock()
	defer e.mu.RUnlock()
	out := make([]Result, len(e.history))
	copy(out, e.history)
	return out
}

func (e *Engine) GetControlState() ControlState {
	apps := make([]AppStatus, 0, len(trackedApps))
	for _, name := range trackedApps {
		path, installed := control.AppIsInstalled(name)
		running := false
		if installed {
			running = control.AppIsRunning(name)
		}
		apps = append(apps, AppStatus{Name: name, Path: path, Installed: installed, Running: running})
	}
	return ControlState{
		Audio:           control.GetAudioState(),
		AccessibilityOK: control.IsAccessibilityTrusted(),
		Apps:            apps,
		TS:              time.Now().UnixMilli(),
	}
}

func (e *Engine) UpsertAction(def ActionDef) error {
	if def.ID == "" || def.Name == "" || def.Type == "" {
		return errors.New("action id, name, and type are required")
	}
	if def.TimeoutMs <= 0 || def.TimeoutMs > 30000 {
		def.TimeoutMs = 5000
	}
	e.mu.Lock()
	defer e.mu.Unlock()
	found := false
	for i := range e.actions {
		if e.actions[i].ID == def.ID {
			e.actions[i] = def
			found = true
			break
		}
	}
	if !found {
		e.actions = append(e.actions, def)
	}
	return e.saveLocked()
}

func (e *Engine) DeleteAction(id string) error {
	e.mu.Lock()
	defer e.mu.Unlock()
	out := e.actions[:0]
	for _, a := range e.actions {
		if a.ID != id {
			out = append(out, a)
		}
	}
	e.actions = out
	return e.saveLocked()
}

func (e *Engine) UpsertMacro(def MacroDef) error {
	if def.ID == "" || def.Name == "" {
		return errors.New("macro id and name are required")
	}
	if !strings.HasPrefix(def.ID, "macro.") {
		def.ID = "macro." + def.ID
	}
	e.mu.Lock()
	defer e.mu.Unlock()
	found := false
	for i := range e.macros {
		if e.macros[i].ID == def.ID {
			e.macros[i] = def
			found = true
			break
		}
	}
	if !found {
		e.macros = append(e.macros, def)
	}
	return e.saveLocked()
}

func (e *Engine) DeleteMacro(id string) error {
	e.mu.Lock()
	defer e.mu.Unlock()
	out := e.macros[:0]
	for _, m := range e.macros {
		if m.ID != id {
			out = append(out, m)
		}
	}
	e.macros = out
	return e.saveLocked()
}

func (e *Engine) Execute(reqID, actionID string, params map[string]string) Result {
	start := time.Now()
	if strings.HasPrefix(actionID, "macro.") {
		res := e.executeMacro(reqID, actionID, 0)
		e.recordHistory(res)
		return res
	}

	e.mu.RLock()
	var def *ActionDef
	for i := range e.actions {
		if e.actions[i].ID == actionID {
			cp := e.actions[i]
			def = &cp
			break
		}
	}
	e.mu.RUnlock()

	if def == nil {
		res := Result{RequestID: reqID, ActionID: actionID, OK: false, Status: StatusFailed, Message: "Unknown action ID: " + actionID, TS: time.Now().UnixMilli()}
		e.recordHistory(res)
		return res
	}
	if !def.Enabled {
		res := Result{RequestID: reqID, ActionID: actionID, OK: false, Status: StatusDisabled, Message: "Action is disabled: " + def.Name, TS: time.Now().UnixMilli()}
		e.recordHistory(res)
		return res
	}

	var err error
	var msg string
	switch def.Type {
	case TypeTest:
		if actionID == "dockpanel.test.echo" {
			txt := params["text"]
			if txt == "" {
				txt = "hello"
			}
			msg = "Echo: " + txt
		} else {
			msg = "Mac mini received ping"
		}

	case TypeVolume:
		valStr := params["value"]
		pct, convErr := strconv.Atoi(valStr)
		if convErr != nil {
			err = errors.New("invalid volume value")
		} else {
			err = control.SetVolume(pct)
			msg = fmt.Sprintf("Volume %d%%", pct)
		}

	case TypeMute:
		st := control.GetAudioState()
		if !st.Available {
			err = control.ErrUnavailable
		} else {
			err = control.SetMute(!st.Muted)
			if !st.Muted {
				msg = "Muted"
			} else {
				msg = "Unmuted"
			}
		}

	case TypeAppLaunch:
		path, ok := control.AppIsInstalled(def.Target)
		if !ok {
			err = fmt.Errorf("%s not installed", def.Target)
		} else {
			err = control.AppLaunch(path)
			msg = "Launched " + def.Target
		}

	case TypeOpenURL:
		err = control.OpenURL(def.Target)
		msg = "Opened URL"

	case TypeShortcut:
		err = control.SendShortcut(def.KeyCode, def.Modifiers)
		msg = "Sent " + def.Name

	case TypeMedia:
		switch def.Target {
		case "play_pause":
			err = control.SendMediaKey(16)
			msg = "Play / Pause"
		case "next":
			err = control.SendMediaKey(17)
			msg = "Next Track"
		case "prev":
			err = control.SendMediaKey(18)
			msg = "Prev Track"
		default:
			err = errors.New("unknown media command")
		}

	case TypeCommand:
		if def.Target == "" {
			err = errors.New("missing executable path")
		} else {
			timeout := time.Duration(def.TimeoutMs) * time.Millisecond
			if timeout <= 0 {
				timeout = 10 * time.Second
			}
			ctx, cancel := context.WithTimeout(context.Background(), timeout)
			defer cancel()
			cmd := exec.CommandContext(ctx, def.Target, def.Args...)
			var buf bytes.Buffer
			cmd.Stdout = &limitedWriter{buf: &buf, max: 4096}
			cmd.Stderr = &limitedWriter{buf: &buf, max: 4096}
			runErr := cmd.Run()
			if ctx.Err() == context.DeadlineExceeded {
				err = context.DeadlineExceeded
			} else if runErr != nil {
				err = fmt.Errorf("%v: %s", runErr, strings.TrimSpace(buf.String()))
			} else {
				msg = "Completed " + def.Name
			}
		}

	case TypeSystem:
		if def.Target == "sleep" {
			err = exec.Command("/usr/bin/pmset", "sleepnow").Run()
			msg = "Sleep initiated"
		} else {
			err = errors.New("unsupported system action")
		}

	default:
		err = fmt.Errorf("unsupported action type %q", def.Type)
	}

	res := Result{
		RequestID:  reqID,
		ActionID:   actionID,
		DurationMs: time.Since(start).Milliseconds(),
		TS:         time.Now().UnixMilli(),
	}
	switch {
	case err == nil:
		res.OK = true
		res.Status = StatusCompleted
		res.Message = msg
	case errors.Is(err, control.ErrPermissionRequired):
		res.OK = false
		res.Status = StatusPermissionRequired
		res.Message = "Accessibility permission required on Mac"
	case errors.Is(err, context.DeadlineExceeded):
		res.OK = false
		res.Status = StatusTimedOut
		res.Message = "Action timed out"
	default:
		res.OK = false
		res.Status = StatusFailed
		res.Message = err.Error()
	}
	e.recordHistory(res)
	if e.onState != nil && (def.Type == TypeVolume || def.Type == TypeMute || def.Type == TypeAppLaunch) {
		e.onState()
	}
	return res
}

func (e *Engine) executeMacro(reqID, macroID string, depth int) Result {
	start := time.Now()
	if depth > 0 {
		return Result{RequestID: reqID, ActionID: macroID, OK: false, Status: StatusFailed, Message: "Recursive macro blocked", TS: time.Now().UnixMilli()}
	}
	e.mu.RLock()
	var m *MacroDef
	for i := range e.macros {
		if e.macros[i].ID == macroID {
			cp := e.macros[i]
			m = &cp
			break
		}
	}
	e.mu.RUnlock()
	if m == nil {
		return Result{RequestID: reqID, ActionID: macroID, OK: false, Status: StatusFailed, Message: "Unknown macro: " + macroID, TS: time.Now().UnixMilli()}
	}
	if !m.Enabled {
		return Result{RequestID: reqID, ActionID: macroID, OK: false, Status: StatusDisabled, Message: "Macro disabled", TS: time.Now().UnixMilli()}
	}

	ran := 0
	for _, step := range m.Steps {
		switch step.Type {
		case "delay":
			d := step.DelayMs
			if d > 10000 {
				d = 10000
			}
			if d > 0 {
				time.Sleep(time.Duration(d) * time.Millisecond)
			}
		case "navigate":
			if e.onNav != nil {
				e.onNav(step.Target)
			}
			ran++
		case "action":
			subRes := e.Execute(fmt.Sprintf("%s-s%d", reqID, ran), step.Target, nil)
			ran++
			if !subRes.OK && step.StopFail {
				return Result{RequestID: reqID, ActionID: macroID, OK: false, Status: subRes.Status, Message: subRes.Message, DurationMs: time.Since(start).Milliseconds(), TS: time.Now().UnixMilli()}
			}
		}
	}
	return Result{RequestID: reqID, ActionID: macroID, OK: true, Status: StatusCompleted, Message: fmt.Sprintf("Macro %s (%d steps)", m.Name, ran), DurationMs: time.Since(start).Milliseconds(), TS: time.Now().UnixMilli()}
}

func (e *Engine) recordHistory(res Result) {
	e.mu.Lock()
	if len(e.history) >= MaxHistory {
		copy(e.history, e.history[1:])
		e.history[len(e.history)-1] = res
	} else {
		e.history = append(e.history, res)
	}
	e.mu.Unlock()
}

func (e *Engine) load() error {
	data, err := os.ReadFile(e.path)
	if err != nil {
		return err
	}
	var sf StoreFile
	if err := json.Unmarshal(data, &sf); err != nil {
		return err
	}
	if len(sf.Actions) == 0 {
		return errors.New("empty actions store")
	}
	e.actions = sf.Actions
	e.macros = sf.Macros
	if len(e.macros) == 0 {
		e.macros = defaultMacros()
	}
	return nil
}

func (e *Engine) saveLocked() error {
	if err := os.MkdirAll(filepath.Dir(e.path), 0o755); err != nil {
		return err
	}
	data, err := json.MarshalIndent(StoreFile{Actions: e.actions, Macros: e.macros}, "", "  ")
	if err != nil {
		return err
	}
	tmp := e.path + ".tmp"
	if err := os.WriteFile(tmp, data, 0o600); err != nil {
		return err
	}
	return os.Rename(tmp, e.path)
}

type limitedWriter struct {
	buf *bytes.Buffer
	max int
}

func (w *limitedWriter) Write(p []byte) (int, error) {
	rem := w.max - w.buf.Len()
	if rem <= 0 {
		return len(p), nil
	}
	if len(p) > rem {
		w.buf.Write(p[:rem])
		return len(p), nil
	}
	return w.buf.Write(p)
}
