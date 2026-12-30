package dashboard

import (
	"encoding/json"
	"errors"
	"fmt"
	"os"
	"path/filepath"
)

const SchemaVersion = 1

type NavConfig struct {
	ShowLabels     bool `json:"showLabels"`
	ShowIndicators bool `json:"showIndicators"`
	Compact        bool `json:"compact"`
}

type PerfConfig struct {
	Profile          string `json:"profile"`
	TargetAnimFPS    int    `json:"targetAnimFps"`
	ShowDebugOverlay bool   `json:"showDebugOverlay"`
}

type WidgetConfig struct {
	ID             string            `json:"id"`
	Type           string            `json:"type"`
	Title          string            `json:"title,omitempty"`
	Col            int               `json:"col"`
	Row            int               `json:"row"`
	ColSpan        int               `json:"colSpan"`
	RowSpan        int               `json:"rowSpan"`
	Settings       map[string]any    `json:"settings,omitempty"`
	ThemeOverrides map[string]any    `json:"themeOverrides,omitempty"`
}

type GridLayout struct {
	Cols    int            `json:"cols"`
	Rows    int            `json:"rows"`
	Widgets []WidgetConfig `json:"widgets"`
}

type PageConfig struct {
	ID             string         `json:"id"`
	Title          string         `json:"title"`
	Icon           string         `json:"icon"`
	Primary        bool           `json:"primary"`
	ThemeOverrides map[string]any `json:"themeOverrides,omitempty"`
	Landscape      GridLayout     `json:"landscape"`
	Portrait       GridLayout     `json:"portrait"`
}

type Config struct {
	SchemaVersion     int          `json:"schemaVersion"`
	Revision          int          `json:"revision"`
	ProfileName       string       `json:"profileName"`
	ActiveThemeID     string       `json:"activeThemeId"`
	ActivePageID      string       `json:"activePageId"`
	OrientationMode   string       `json:"orientationMode"`
	ReducedMotion     bool         `json:"reducedMotion"`
	HapticsEnabled    bool         `json:"hapticsEnabled"`
	SoundEnabled      bool         `json:"soundEnabled"`
	PreviewSampleData bool         `json:"previewSampleData"`
	Nav               NavConfig    `json:"nav"`
	Perf              PerfConfig   `json:"perf"`
	Pages             []PageConfig `json:"pages"`
}

func DefaultPath() string {
	home, err := os.UserHomeDir()
	if err != nil {
		return "dashboard-config.json"
	}
	return filepath.Join(home, "Library", "Application Support", "DockPanel", "dashboard.json")
}

func Load(path string) (Config, error) {
	data, err := os.ReadFile(path)
	if err != nil {
		if os.IsNotExist(err) {
			return Default(), nil
		}
		return Default(), err
	}
	var cfg Config
	if err := json.Unmarshal(data, &cfg); err != nil {
		return Default(), fmt.Errorf("dashboard config parse: %w", err)
	}
	if err := Validate(cfg); err != nil {
		return Default(), fmt.Errorf("dashboard config invalid: %w", err)
	}
	return cfg, nil
}

func SaveAtomic(path string, cfg Config) error {
	if err := Validate(cfg); err != nil {
		return err
	}
	if err := os.MkdirAll(filepath.Dir(path), 0o755); err != nil {
		return err
	}
	data, err := json.MarshalIndent(cfg, "", "  ")
	if err != nil {
		return err
	}
	tmp := path + ".tmp"
	if err := os.WriteFile(tmp, data, 0o600); err != nil {
		return err
	}
	return os.Rename(tmp, path)
}

func Validate(cfg Config) error {
	if cfg.SchemaVersion != SchemaVersion {
		return fmt.Errorf("unsupported schemaVersion %d (expected %d)", cfg.SchemaVersion, SchemaVersion)
	}
	if cfg.Revision < 1 {
		return errors.New("revision must be >= 1")
	}
	if cfg.ProfileName == "" {
		return errors.New("profileName required")
	}
	if cfg.ActiveThemeID == "" {
		return errors.New("activeThemeId required")
	}
	if len(cfg.Pages) == 0 {
		return errors.New("at least one page is required")
	}
	switch cfg.OrientationMode {
	case "", "auto", "landscape", "portrait":
	default:
		return fmt.Errorf("invalid orientationMode %q", cfg.OrientationMode)
	}

	pageIDs := make(map[string]struct{}, len(cfg.Pages))
	for _, p := range cfg.Pages {
		if p.ID == "" || p.Title == "" {
			return errors.New("page id and title required")
		}
		if _, dup := pageIDs[p.ID]; dup {
			return fmt.Errorf("duplicate page id %q", p.ID)
		}
		pageIDs[p.ID] = struct{}{}
		if err := validateGrid(p.ID, "landscape", p.Landscape); err != nil {
			return err
		}
		if err := validateGrid(p.ID, "portrait", p.Portrait); err != nil {
			return err
		}
	}
	if _, ok := pageIDs[cfg.ActivePageID]; !ok {
		return fmt.Errorf("activePageId %q does not exist in pages", cfg.ActivePageID)
	}
	return nil
}

func validateGrid(pageID, orient string, g GridLayout) error {
	if g.Cols < 1 || g.Cols > 24 || g.Rows < 1 || g.Rows > 24 {
		return fmt.Errorf("page %s/%s: invalid grid size %dx%d", pageID, orient, g.Cols, g.Rows)
	}
	occupied := make([]string, g.Cols*g.Rows)
	seenIDs := make(map[string]struct{}, len(g.Widgets))
	for _, w := range g.Widgets {
		if w.ID == "" || w.Type == "" {
			return fmt.Errorf("page %s/%s: widget missing id or type", pageID, orient)
		}
		if _, dup := seenIDs[w.ID]; dup {
			return fmt.Errorf("page %s/%s: duplicate widget id %q", pageID, orient, w.ID)
		}
		seenIDs[w.ID] = struct{}{}
		if w.Col < 0 || w.Row < 0 || w.ColSpan < 1 || w.RowSpan < 1 ||
			w.Col+w.ColSpan > g.Cols || w.Row+w.RowSpan > g.Rows {
			return fmt.Errorf("page %s/%s: widget %q out of bounds (%d,%d %dx%d in %dx%d)",
				pageID, orient, w.ID, w.Col, w.Row, w.ColSpan, w.RowSpan, g.Cols, g.Rows)
		}
		for r := w.Row; r < w.Row+w.RowSpan; r++ {
			for c := w.Col; c < w.Col+w.ColSpan; c++ {
				idx := r*g.Cols + c
				if occupied[idx] != "" {
					return fmt.Errorf("page %s/%s: widget %q collides with %q at (%d,%d)",
						pageID, orient, w.ID, occupied[idx], c, r)
				}
				occupied[idx] = w.ID
			}
		}
	}
	return nil
}

// Default builds the polished Session 2 default profile with separate
// landscape (12x6) and portrait (6x10) layouts.
func Default() Config {
	return Config{
		SchemaVersion:     SchemaVersion,
		Revision:          1,
		ProfileName:       "Default Desk",
		ActiveThemeID:     "expressive_dark",
		ActivePageID:      "system",
		OrientationMode:   "auto",
		ReducedMotion:     false,
		HapticsEnabled:    true,
		SoundEnabled:      false,
		PreviewSampleData: false,
		Nav: NavConfig{
			ShowLabels:     true,
			ShowIndicators: true,
			Compact:        false,
		},
		Perf: PerfConfig{
			Profile:          "balanced",
			TargetAnimFPS:    30,
			ShowDebugOverlay: false,
		},
		Pages: []PageConfig{
			{
				ID:      "system",
				Title:   "System",
				Icon:    "grid",
				Primary: true,
				Landscape: GridLayout{
					Cols: 12,
					Rows: 6,
					Widgets: []WidgetConfig{
						{ID: "sys_clock", Type: "system_clock", Title: "TIME", Col: 0, Row: 0, ColSpan: 5, RowSpan: 3},
						{ID: "sys_mac", Type: "mac_status", Title: "MAC HOST", Col: 0, Row: 3, ColSpan: 5, RowSpan: 3},
						{ID: "sys_cpu", Type: "metric_gauge", Title: "CPU", Col: 5, Row: 0, ColSpan: 4, RowSpan: 3, Settings: map[string]any{"metric": "cpu", "unit": "%", "sampleValue": 24, "tone": "accent"}},
						{ID: "sys_mem", Type: "metric_gauge", Title: "MEMORY", Col: 9, Row: 0, ColSpan: 3, RowSpan: 3, Settings: map[string]any{"metric": "memory", "unit": "%", "sampleValue": 58, "tone": "secondary"}},
						{ID: "sys_gpu", Type: "metric_gauge", Title: "GPU", Col: 5, Row: 3, ColSpan: 2, RowSpan: 3, Settings: map[string]any{"metric": "gpu", "unit": "%", "sampleValue": 12, "tone": "success"}},
						{ID: "sys_net", Type: "metric_sparkline", Title: "NET", Col: 7, Row: 3, ColSpan: 3, RowSpan: 3, Settings: map[string]any{"metric": "network", "unit": "MB/s"}},
						{ID: "sys_therm", Type: "metric_gauge", Title: "TEMP", Col: 10, Row: 3, ColSpan: 2, RowSpan: 3, Settings: map[string]any{"metric": "thermal", "unit": "°C", "sampleValue": 41, "tone": "warning"}},
					},
				},
				Portrait: GridLayout{
					Cols: 6,
					Rows: 10,
					Widgets: []WidgetConfig{
						{ID: "p_sys_clock", Type: "system_clock", Title: "TIME", Col: 0, Row: 0, ColSpan: 6, RowSpan: 2},
						{ID: "p_sys_mac", Type: "mac_status", Title: "MAC HOST", Col: 0, Row: 2, ColSpan: 6, RowSpan: 2},
						{ID: "p_sys_cpu", Type: "metric_gauge", Title: "CPU", Col: 0, Row: 4, ColSpan: 3, RowSpan: 2, Settings: map[string]any{"metric": "cpu", "unit": "%", "sampleValue": 24, "tone": "accent"}},
						{ID: "p_sys_mem", Type: "metric_gauge", Title: "MEMORY", Col: 3, Row: 4, ColSpan: 3, RowSpan: 2, Settings: map[string]any{"metric": "memory", "unit": "%", "sampleValue": 58, "tone": "secondary"}},
						{ID: "p_sys_gpu", Type: "metric_gauge", Title: "GPU", Col: 0, Row: 6, ColSpan: 3, RowSpan: 2, Settings: map[string]any{"metric": "gpu", "unit": "%", "sampleValue": 12, "tone": "success"}},
						{ID: "p_sys_therm", Type: "metric_gauge", Title: "TEMP", Col: 3, Row: 6, ColSpan: 3, RowSpan: 2, Settings: map[string]any{"metric": "thermal", "unit": "°C", "sampleValue": 41, "tone": "warning"}},
						{ID: "p_sys_net", Type: "metric_sparkline", Title: "NETWORK", Col: 0, Row: 8, ColSpan: 6, RowSpan: 2, Settings: map[string]any{"metric": "network", "unit": "MB/s"}},
					},
				},
			},
			{
				ID:      "controls",
				Title:   "Controls",
				Icon:    "sliders",
				Primary: true,
				Landscape: GridLayout{
					Cols: 12,
					Rows: 6,
					Widgets: []WidgetConfig{
						{ID: "ctl_ping", Type: "action_button", Title: "Ping Mac", Col: 0, Row: 0, ColSpan: 3, RowSpan: 2, Settings: map[string]any{"actionId": "dockpanel.test.ping_mac", "subtitle": "LIVE USB", "icon": "bolt", "tone": "success"}},
						{ID: "ctl_theme", Type: "action_button", Title: "Theme", Col: 3, Row: 0, ColSpan: 3, RowSpan: 2, Settings: map[string]any{"actionId": "local.toggle_theme", "subtitle": "LOCAL", "icon": "palette", "tone": "accent"}},
						{ID: "ctl_diag", Type: "action_button", Title: "Diagnostics", Col: 6, Row: 0, ColSpan: 3, RowSpan: 2, Settings: map[string]any{"actionId": "local.open_diagnostics", "subtitle": "PAGE", "icon": "pulse", "tone": "secondary"}},
						{ID: "ctl_lock", Type: "action_button", Title: "Lock Mac", Col: 9, Row: 0, ColSpan: 3, RowSpan: 2, Settings: map[string]any{"actionId": "future.lock_mac", "subtitle": "S4", "icon": "lock", "available": false}},
						{ID: "ctl_slider", Type: "slider_control", Title: "LOCAL LEVEL", Col: 0, Row: 2, ColSpan: 5, RowSpan: 2, Settings: map[string]any{"min": 0, "max": 100, "value": 64, "unit": "%", "note": "Local gesture test"}},
						{ID: "ctl_knob", Type: "knob_control", Title: "DIAL TEST", Col: 5, Row: 2, ColSpan: 3, RowSpan: 4, Settings: map[string]any{"min": 0, "max": 100, "value": 45, "unit": "%"}},
						{ID: "ctl_shot", Type: "action_button", Title: "Screenshot", Col: 8, Row: 2, ColSpan: 4, RowSpan: 2, Settings: map[string]any{"actionId": "future.screenshot", "subtitle": "S4", "icon": "camera", "available": false}},
						{ID: "ctl_haptics", Type: "toggle_control", Title: "Haptics", Col: 0, Row: 4, ColSpan: 3, RowSpan: 2, Settings: map[string]any{"key": "hapticsEnabled", "subtitle": "LOCAL"}},
						{ID: "ctl_motion", Type: "toggle_control", Title: "Calm Motion", Col: 3, Row: 4, ColSpan: 2, RowSpan: 2, Settings: map[string]any{"key": "reducedMotion", "subtitle": "LOCAL"}},
						{ID: "ctl_preview", Type: "toggle_control", Title: "Preview Data", Col: 8, Row: 4, ColSpan: 4, RowSpan: 2, Settings: map[string]any{"key": "previewSampleData", "subtitle": "DEV ONLY"}},
					},
				},
				Portrait: GridLayout{
					Cols: 6,
					Rows: 10,
					Widgets: []WidgetConfig{
						{ID: "p_ctl_ping", Type: "action_button", Title: "Ping Mac", Col: 0, Row: 0, ColSpan: 3, RowSpan: 2, Settings: map[string]any{"actionId": "dockpanel.test.ping_mac", "subtitle": "LIVE USB", "icon": "bolt", "tone": "success"}},
						{ID: "p_ctl_theme", Type: "action_button", Title: "Theme", Col: 3, Row: 0, ColSpan: 3, RowSpan: 2, Settings: map[string]any{"actionId": "local.toggle_theme", "subtitle": "LOCAL", "icon": "palette", "tone": "accent"}},
						{ID: "p_ctl_diag", Type: "action_button", Title: "Diagnostics", Col: 0, Row: 2, ColSpan: 3, RowSpan: 2, Settings: map[string]any{"actionId": "local.open_diagnostics", "subtitle": "PAGE", "icon": "pulse", "tone": "secondary"}},
						{ID: "p_ctl_lock", Type: "action_button", Title: "Lock Mac", Col: 3, Row: 2, ColSpan: 3, RowSpan: 2, Settings: map[string]any{"actionId": "future.lock_mac", "subtitle": "S4", "icon": "lock", "available": false}},
						{ID: "p_ctl_slider", Type: "slider_control", Title: "LOCAL LEVEL", Col: 0, Row: 4, ColSpan: 6, RowSpan: 2, Settings: map[string]any{"min": 0, "max": 100, "value": 64, "unit": "%", "note": "Local gesture test"}},
						{ID: "p_ctl_knob", Type: "knob_control", Title: "DIAL TEST", Col: 0, Row: 6, ColSpan: 3, RowSpan: 4, Settings: map[string]any{"min": 0, "max": 100, "value": 45, "unit": "%"}},
						{ID: "p_ctl_haptics", Type: "toggle_control", Title: "Haptics", Col: 3, Row: 6, ColSpan: 3, RowSpan: 2, Settings: map[string]any{"key": "hapticsEnabled", "subtitle": "LOCAL"}},
						{ID: "p_ctl_motion", Type: "toggle_control", Title: "Calm Motion", Col: 3, Row: 8, ColSpan: 3, RowSpan: 2, Settings: map[string]any{"key": "reducedMotion", "subtitle": "LOCAL"}},
					},
				},
			},
			{
				ID:      "media",
				Title:   "Media",
				Icon:    "music",
				Primary: true,
				Landscape: GridLayout{
					Cols: 12,
					Rows: 6,
					Widgets: []WidgetConfig{
						{ID: "med_deck", Type: "media_deck", Title: "NOW PLAYING", Col: 0, Row: 0, ColSpan: 12, RowSpan: 6},
					},
				},
				Portrait: GridLayout{
					Cols: 6,
					Rows: 10,
					Widgets: []WidgetConfig{
						{ID: "p_med_deck", Type: "media_deck", Title: "NOW PLAYING", Col: 0, Row: 0, ColSpan: 6, RowSpan: 10},
					},
				},
			},
			{
				ID:      "focus",
				Title:   "Focus",
				Icon:    "clock",
				Primary: true,
				Landscape: GridLayout{
					Cols: 12,
					Rows: 6,
					Widgets: []WidgetConfig{
						{ID: "foc_clock", Type: "system_clock", Title: "LOCAL CLOCK", Col: 0, Row: 0, ColSpan: 6, RowSpan: 3},
						{ID: "foc_pomo", Type: "placeholder_card", Title: "POMODORO", Col: 6, Row: 0, ColSpan: 6, RowSpan: 3, Settings: map[string]any{"subtitle": "Timer engine arrives in Session 8", "badge": "S8"}},
						{ID: "foc_notes", Type: "placeholder_card", Title: "QUICK NOTES", Col: 0, Row: 3, ColSpan: 4, RowSpan: 3, Settings: map[string]any{"subtitle": "Synced notes", "badge": "S8"}},
						{ID: "foc_rem", Type: "placeholder_card", Title: "REMINDERS", Col: 4, Row: 3, ColSpan: 4, RowSpan: 3, Settings: map[string]any{"subtitle": "Upcoming items", "badge": "S8"}},
						{ID: "foc_weather", Type: "placeholder_card", Title: "WEATHER", Col: 8, Row: 3, ColSpan: 4, RowSpan: 3, Settings: map[string]any{"subtitle": "Mac-fetched forecast", "badge": "S8"}},
					},
				},
				Portrait: GridLayout{
					Cols: 6,
					Rows: 10,
					Widgets: []WidgetConfig{
						{ID: "p_foc_clock", Type: "system_clock", Title: "LOCAL CLOCK", Col: 0, Row: 0, ColSpan: 6, RowSpan: 3},
						{ID: "p_foc_pomo", Type: "placeholder_card", Title: "POMODORO", Col: 0, Row: 3, ColSpan: 6, RowSpan: 2, Settings: map[string]any{"subtitle": "Timer engine arrives in Session 8", "badge": "S8"}},
						{ID: "p_foc_notes", Type: "placeholder_card", Title: "QUICK NOTES", Col: 0, Row: 5, ColSpan: 6, RowSpan: 2, Settings: map[string]any{"subtitle": "Synced notes", "badge": "S8"}},
						{ID: "p_foc_weather", Type: "placeholder_card", Title: "WEATHER & REMINDERS", Col: 0, Row: 7, ColSpan: 6, RowSpan: 3, Settings: map[string]any{"subtitle": "Arrives in Session 8", "badge": "S8"}},
					},
				},
			},
			{
				ID:      "touchpad",
				Title:   "Touchpad",
				Icon:    "touch",
				Primary: true,
				Landscape: GridLayout{
					Cols: 12,
					Rows: 6,
					Widgets: []WidgetConfig{
						{ID: "tp_area", Type: "placeholder_card", Title: "MAC TOUCHPAD", Col: 0, Row: 0, ColSpan: 12, RowSpan: 6, Settings: map[string]any{"subtitle": "Low-latency CGEvent pointer & gesture control arrives in Session 4", "badge": "SESSION 4", "large": true}},
					},
				},
				Portrait: GridLayout{
					Cols: 6,
					Rows: 10,
					Widgets: []WidgetConfig{
						{ID: "p_tp_area", Type: "placeholder_card", Title: "MAC TOUCHPAD", Col: 0, Row: 0, ColSpan: 6, RowSpan: 10, Settings: map[string]any{"subtitle": "Low-latency CGEvent pointer & gesture control arrives in Session 4", "badge": "SESSION 4", "large": true}},
					},
				},
			},
			{
				ID:      "diagnostics",
				Title:   "Diagnostics",
				Icon:    "pulse",
				Primary: false,
				Landscape: GridLayout{
					Cols: 12,
					Rows: 6,
					Widgets: []WidgetConfig{
						{ID: "diag_panel", Type: "diagnostics_panel", Title: "DIAGNOSTICS", Col: 0, Row: 0, ColSpan: 12, RowSpan: 6},
					},
				},
				Portrait: GridLayout{
					Cols: 6,
					Rows: 10,
					Widgets: []WidgetConfig{
						{ID: "p_diag_panel", Type: "diagnostics_panel", Title: "DIAGNOSTICS", Col: 0, Row: 0, ColSpan: 6, RowSpan: 10},
					},
				},
			},
			{
				ID:      "cpu_detail",
				Title:   "CPU Detail",
				Icon:    "pulse",
				Primary: false,
				Landscape: GridLayout{Cols: 12, Rows: 6, Widgets: []WidgetConfig{{ID: "det_cpu", Type: "cpu_detail", Title: "CPU & PER-CORE (M4)", Col: 0, Row: 0, ColSpan: 12, RowSpan: 6}}},
				Portrait:  GridLayout{Cols: 6, Rows: 10, Widgets: []WidgetConfig{{ID: "p_det_cpu", Type: "cpu_detail", Title: "CPU & PER-CORE (M4)", Col: 0, Row: 0, ColSpan: 6, RowSpan: 10}}},
			},
			{
				ID:      "mem_detail",
				Title:   "Memory Detail",
				Icon:    "pulse",
				Primary: false,
				Landscape: GridLayout{Cols: 12, Rows: 6, Widgets: []WidgetConfig{{ID: "det_mem", Type: "mem_detail", Title: "UNIFIED MEMORY", Col: 0, Row: 0, ColSpan: 12, RowSpan: 6}}},
				Portrait:  GridLayout{Cols: 6, Rows: 10, Widgets: []WidgetConfig{{ID: "p_det_mem", Type: "mem_detail", Title: "UNIFIED MEMORY", Col: 0, Row: 0, ColSpan: 6, RowSpan: 10}}},
			},
			{
				ID:      "net_detail",
				Title:   "Network Detail",
				Icon:    "pulse",
				Primary: false,
				Landscape: GridLayout{Cols: 12, Rows: 6, Widgets: []WidgetConfig{{ID: "det_net", Type: "net_detail", Title: "NETWORK THROUGHPUT", Col: 0, Row: 0, ColSpan: 12, RowSpan: 6}}},
				Portrait:  GridLayout{Cols: 6, Rows: 10, Widgets: []WidgetConfig{{ID: "p_det_net", Type: "net_detail", Title: "NETWORK THROUGHPUT", Col: 0, Row: 0, ColSpan: 6, RowSpan: 10}}},
			},
			{
				ID:      "storage_detail",
				Title:   "Storage Detail",
				Icon:    "pulse",
				Primary: false,
				Landscape: GridLayout{Cols: 12, Rows: 6, Widgets: []WidgetConfig{{ID: "det_sto", Type: "storage_detail", Title: "SSD STORAGE (APFS)", Col: 0, Row: 0, ColSpan: 12, RowSpan: 6}}},
				Portrait:  GridLayout{Cols: 6, Rows: 10, Widgets: []WidgetConfig{{ID: "p_det_sto", Type: "storage_detail", Title: "SSD STORAGE (APFS)", Col: 0, Row: 0, ColSpan: 6, RowSpan: 10}}},
			},
			{
				ID:      "gpu_detail",
				Title:   "GPU & Thermal",
				Icon:    "pulse",
				Primary: false,
				Landscape: GridLayout{Cols: 12, Rows: 6, Widgets: []WidgetConfig{{ID: "det_gpu", Type: "gpu_detail", Title: "GPU & THERMALS", Col: 0, Row: 0, ColSpan: 12, RowSpan: 6}}},
				Portrait:  GridLayout{Cols: 6, Rows: 10, Widgets: []WidgetConfig{{ID: "p_det_gpu", Type: "gpu_detail", Title: "GPU & THERMALS", Col: 0, Row: 0, ColSpan: 6, RowSpan: 10}}},
			},
		},
	}
}
