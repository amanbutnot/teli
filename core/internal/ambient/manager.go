package ambient

import (
	"encoding/json"
	"errors"
	"fmt"
	"os"
	"path/filepath"
	"sync"
)

type ScreensaverSpec struct {
	ID          string   `json:"id"`
	Name        string   `json:"name"`
	Category    string   `json:"category"` // Lightweight | Moderate | GPU
	Renderer    string   `json:"renderer"` // canvas | gles2
	Description string   `json:"description"`
	Variants    []string `json:"variants"`
	Interactive bool     `json:"interactive"`
}

type Config struct {
	ActiveID           string   `json:"activeId"`
	ActiveVariant      string   `json:"activeVariant"`
	QualityProfile     string   `json:"qualityProfile"` // eco | balanced | high | auto
	IdleEnabled        bool     `json:"idleEnabled"`
	IdleTimeoutSec     int      `json:"idleTimeoutSec"`
	ActivationMode     string   `json:"activationMode"` // phone_idle | mac_idle | both | either | manual
	OverlayMode        string   `json:"overlayMode"`    // none | clock | clock_cpu | clock_temp
	PlaylistMode       string   `json:"playlistMode"`   // single | sequential | shuffle
	PlaylistIDs        []string `json:"playlistIds"`
	PlaylistIntervalS  int      `json:"playlistIntervalSec"`
	NightDimEnabled    bool     `json:"nightDimEnabled"`
	NightBrightness    float64  `json:"nightBrightness"`
	CustomGreeting     string   `json:"customGreeting"`
	GenArtSeed         int      `json:"genArtSeed"`
	ExitOnTap          bool     `json:"exitOnTap"`
	ThermalWarnC       float64  `json:"thermalWarnC"`
	ThermalLimitC      float64  `json:"thermalLimitC"`
	Favorites          []string `json:"favorites"`
}

type State struct {
	Active         bool    `json:"active"`
	State          string  `json:"state"`
	CurrentID      string  `json:"currentId"`
	CurrentVariant string  `json:"currentVariant"`
	MeasuredFPS    float64 `json:"measuredFps"`
	FrameTimeMs    float64 `json:"frameTimeMs"`
	MacIdleSec     float64 `json:"macIdleSec"`
	BatteryTempC   float64 `json:"batteryTempC"`
	ThermalGuard   bool    `json:"thermalGuard"`
}

var Catalog = []ScreensaverSpec{
	{ID: "hello", Name: "Hello", Category: "Lightweight", Renderer: "canvas", Description: "Cursive stroke-by-stroke vector handwriting across greetings", Variants: []string{"classic", "rainbow", "pastel", "monochrome"}, Interactive: false},
	{ID: "flip_clock", Name: "Flip Clock", Category: "Lightweight", Renderer: "canvas", Description: "Split-flap mechanical clock with hinge occlusion & shading", Variants: []string{"black", "ivory", "industrial", "airport", "white"}, Interactive: false},
	{ID: "liquid_metal", Name: "Liquid Metal", Category: "GPU", Renderer: "gles2", Description: "Sculpted reflective metallic SDF form with Fresnel lighting", Variants: []string{"chrome", "mercury", "gold", "obsidian", "iridescent"}, Interactive: false},
	{ID: "aurora", Name: "Aurora", Category: "GPU", Renderer: "gles2", Description: "Layered northern lights curtains with calm starfield", Variants: []string{"arctic_green", "violet_night", "ocean_blue", "solar_sunset", "mono_mist"}, Interactive: false},
	{ID: "digital_rain", Name: "Digital Rain", Category: "Lightweight", Renderer: "canvas", Description: "Falling phosphor glyph columns with bright heads & trail decay", Variants: []string{"green", "amber", "ice", "mono"}, Interactive: false},
	{ID: "zen_garden", Name: "Zen Garden", Category: "Moderate", Renderer: "canvas", Description: "Meditative raked sand & concentric stone ripples (interactive)", Variants: []string{"warm_sand", "white_stone", "volcanic", "ink"}, Interactive: true},
	{ID: "earth", Name: "Earth", Category: "GPU", Renderer: "gles2", Description: "Analytic 3D sphere Earth with day-night terminator & city lights (procedural)", Variants: []string{"cinematic", "polar", "mono"}, Interactive: false},
	{ID: "fluid_dynamics", Name: "Fluid Dynamics", Category: "GPU", Renderer: "gles2", Description: "Interactive curl-noise flowing ink & vortex shader (procedural approx.)", Variants: []string{"neon_ink", "ocean", "ink_paper", "warm_pigment", "mono_smoke"}, Interactive: true},
	{ID: "dvd_bounce", Name: "DVD Bounce", Category: "Lightweight", Renderer: "canvas", Description: "Nostalgic DockPanel emblem with edge & corner hit counters", Variants: []string{"classic", "neon", "mono"}, Interactive: false},
	{ID: "constellations", Name: "Constellations", Category: "Moderate", Renderer: "canvas", Description: "Spatial particle network with touch attraction & parallax", Variants: []string{"deep_space", "gold", "ice", "minimal", "red"}, Interactive: true},
	{ID: "pixel_world", Name: "Pixel World", Category: "Moderate", Renderer: "canvas", Description: "Original pixel-art rainy night city, sunset & cozy cabin dioramas", Variants: []string{"rainy_city", "mountain_sunset", "cozy_cabin"}, Interactive: false},
	{ID: "kinetic_sculpture", Name: "Kinetic Sculpture", Category: "Moderate", Renderer: "canvas", Description: "3D-projected interlocking orbital rings & pendulum wave gallery", Variants: []string{"ceramic", "brushed_metal", "pastel", "mono"}, Interactive: false},
	{ID: "music_visualizer", Name: "Music Visualizer", Category: "Moderate", Renderer: "canvas", Description: "Circular spectrum & oscilloscope (explicit Demo Wave when no mic/audio tap)", Variants: []string{"circular", "bars", "oscilloscope"}, Interactive: false},
	{ID: "rain_on_glass", Name: "Rain on Glass", Category: "GPU", Renderer: "gles2", Description: "Refractive teardrop water droplets over blurred warm city bokeh", Variants: []string{"city_bokeh", "forest", "dusk"}, Interactive: false},
	{ID: "dot_matrix_clock", Name: "Dot Matrix Clock", Category: "Lightweight", Renderer: "canvas", Description: "Industrial 5×7 dot-matrix LED clock with optional telemetry footer", Variants: []string{"mono", "red_led", "amber_led", "green_crt", "white_led"}, Interactive: false},
	{ID: "generative_art", Name: "Generative Art", Category: "Moderate", Renderer: "canvas", Description: "Deterministic seeded harmonographs, Lissajous & spirograph art", Variants: []string{"editorial", "blueprint", "gold_ink", "mono"}, Interactive: false},
}

func IsValidID(id string) bool {
	for _, s := range Catalog {
		if s.ID == id {
			return true
		}
	}
	return false
}

func DefaultConfig() Config {
	return Config{
		ActiveID:          "flip_clock",
		ActiveVariant:     "black",
		QualityProfile:    "balanced",
		IdleEnabled:       true,
		IdleTimeoutSec:    300,
		ActivationMode:    "phone_idle",
		OverlayMode:       "none",
		PlaylistMode:      "single",
		PlaylistIDs:       []string{"liquid_metal", "aurora", "earth", "flip_clock", "hello", "rain_on_glass"},
		PlaylistIntervalS: 90,
		NightDimEnabled:   false,
		NightBrightness:   0.25,
		CustomGreeting:    "hello",
		GenArtSeed:        42,
		ExitOnTap:         true,
		ThermalWarnC:      42.0,
		ThermalLimitC:     46.0,
		Favorites:         []string{"liquid_metal", "aurora", "flip_clock", "hello"},
	}
}

func Validate(c Config) error {
	if !IsValidID(c.ActiveID) {
		return fmt.Errorf("unknown screensaver id %q", c.ActiveID)
	}
	if c.IdleTimeoutSec < 5 || c.IdleTimeoutSec > 86400 {
		return errors.New("idleTimeoutSec must be between 5 and 86400")
	}
	if c.PlaylistIntervalS < 10 || c.PlaylistIntervalS > 3600 {
		return errors.New("playlistIntervalSec must be between 10 and 3600")
	}
	if c.NightBrightness < 0.05 || c.NightBrightness > 1.0 {
		return errors.New("nightBrightness must be between 0.05 and 1.0")
	}
	for _, id := range c.PlaylistIDs {
		if !IsValidID(id) {
			return fmt.Errorf("invalid playlist screensaver id %q", id)
		}
	}
	return nil
}

type Manager struct {
	mu     sync.RWMutex
	path   string
	config Config
	state  State
}

func DefaultPath() string {
	home, err := os.UserHomeDir()
	if err != nil {
		return "ambient.json"
	}
	return filepath.Join(home, "Library", "Application Support", "DockPanel", "ambient.json")
}

func NewManager(path string) *Manager {
	if path == "" {
		path = DefaultPath()
	}
	m := &Manager{
		path:   path,
		config: DefaultConfig(),
		state:  State{State: "DASHBOARD_ACTIVE", CurrentID: "flip_clock", CurrentVariant: "black"},
	}
	if data, err := os.ReadFile(path); err == nil {
		var loaded Config
		if json.Unmarshal(data, &loaded) == nil && Validate(loaded) == nil {
			m.config = loaded
			m.state.CurrentID = loaded.ActiveID
			m.state.CurrentVariant = loaded.ActiveVariant
		}
	}
	return m
}

func (m *Manager) GetConfig() Config {
	m.mu.RLock()
	defer m.mu.RUnlock()
	return m.config
}

func (m *Manager) UpdateConfig(c Config) error {
	if err := Validate(c); err != nil {
		return err
	}
	m.mu.Lock()
	m.config = c
	data, err := json.MarshalIndent(c, "", "  ")
	m.mu.Unlock()
	if err != nil {
		return err
	}
	_ = os.MkdirAll(filepath.Dir(m.path), 0o755)
	tmp := m.path + ".tmp"
	if err := os.WriteFile(tmp, data, 0o600); err != nil {
		return err
	}
	return os.Rename(tmp, m.path)
}

func (m *Manager) GetState() State {
	m.mu.RLock()
	defer m.mu.RUnlock()
	return m.state
}

func (m *Manager) UpdateState(s State) {
	m.mu.Lock()
	m.state = s
	m.mu.Unlock()
}
