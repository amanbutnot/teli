package utilities

import (
	"context"
	"encoding/json"
	"errors"
	"fmt"
	"io"
	"net/http"
	"os"
	"path/filepath"
	"strings"
	"sync"
	"time"
)

type FocusState struct {
	Mode          string `json:"mode"` // focus | short_break | long_break
	FocusSec      int    `json:"focusSec"`
	ShortBreakSec int    `json:"shortBreakSec"`
	LongBreakSec  int    `json:"longBreakSec"`
	Running       bool   `json:"running"`
	EndUnixMs     int64  `json:"endUnixMs"`
	RemainingSec  int    `json:"remainingSec"`
	SessionsToday int    `json:"sessionsToday"`
	LastDay       string `json:"lastDay"`
}

type Note struct {
	ID        string `json:"id"`
	Title     string `json:"title"`
	Body      string `json:"body"`
	Pinned    bool   `json:"pinned"`
	UpdatedMs int64  `json:"updatedMs"`
}

type Reminder struct {
	ID         string `json:"id"`
	Title      string `json:"title"`
	DueUnixMs  int64  `json:"dueUnixMs"`
	Done       bool   `json:"done"`
	Recurrence string `json:"recurrence"` // none | daily | weekly
}

type WeatherState struct {
	Available   bool    `json:"available"`
	City        string  `json:"city"`
	Lat         float64 `json:"lat"`
	Lon         float64 `json:"lon"`
	TempC       float64 `json:"tempC"`
	FeelsLikeC  float64 `json:"feelsLikeC"`
	HighC       float64 `json:"highC"`
	LowC        float64 `json:"lowC"`
	HumidityPct int     `json:"humidityPct"`
	WindKph     float64 `json:"windKph"`
	Condition   string  `json:"condition"`
	UpdatedMs   int64   `json:"updatedMs"`
	Error       string  `json:"error,omitempty"`
}

type Store struct {
	Focus     FocusState   `json:"focus"`
	Notes     []Note       `json:"notes"`
	Reminders []Reminder   `json:"reminders"`
	Weather   WeatherState `json:"weather"`
}

type Manager struct {
	mu    sync.RWMutex
	path  string
	store Store
	seq   int64
}

func DefaultPath() string {
	home, err := os.UserHomeDir()
	if err != nil {
		return "utilities.json"
	}
	return filepath.Join(home, "Library", "Application Support", "DockPanel", "utilities.json")
}

func NewManager(path string) *Manager {
	if path == "" {
		path = DefaultPath()
	}
	today := time.Now().Format("2006-01-02")
	m := &Manager{
		path: path,
		store: Store{
			Focus: FocusState{
				Mode:          "focus",
				FocusSec:      25 * 60,
				ShortBreakSec: 5 * 60,
				LongBreakSec:  15 * 60,
				RemainingSec:  25 * 60,
				LastDay:       today,
			},
			Notes:     []Note{},
			Reminders: []Reminder{},
			Weather: WeatherState{
				City: "Not configured",
			},
		},
	}
	if b, err := os.ReadFile(path); err == nil {
		var loaded Store
		if json.Unmarshal(b, &loaded) == nil {
			if loaded.Focus.FocusSec <= 0 {
				loaded.Focus.FocusSec = 25 * 60
			}
			if loaded.Notes == nil {
				loaded.Notes = []Note{}
			}
			if loaded.Reminders == nil {
				loaded.Reminders = []Reminder{}
			}
			m.store = loaded
		}
	}
	return m
}

func (m *Manager) saveLocked() error {
	b, err := json.MarshalIndent(m.store, "", "  ")
	if err != nil {
		return err
	}
	_ = os.MkdirAll(filepath.Dir(m.path), 0o755)
	tmp := m.path + ".tmp"
	if err := os.WriteFile(tmp, b, 0o600); err != nil {
		return err
	}
	return os.Rename(tmp, m.path)
}

func (m *Manager) nextID(prefix string) string {
	m.seq++
	return fmt.Sprintf("%s-%d-%d", prefix, time.Now().UnixMilli(), m.seq)
}

func (m *Manager) Snapshot() Store {
	m.mu.Lock()
	defer m.mu.Unlock()
	m.syncFocusLocked(time.Now())
	return m.store
}

func (m *Manager) syncFocusLocked(now time.Time) {
	today := now.Format("2006-01-02")
	if m.store.Focus.LastDay != today {
		m.store.Focus.LastDay = today
		m.store.Focus.SessionsToday = 0
	}
	if m.store.Focus.Running {
		rem := int((m.store.Focus.EndUnixMs - now.UnixMilli()) / 1000)
		if rem <= 0 {
			m.store.Focus.Running = false
			m.store.Focus.RemainingSec = 0
			if m.store.Focus.Mode == "focus" {
				m.store.Focus.SessionsToday++
			}
			_ = m.saveLocked()
		} else {
			m.store.Focus.RemainingSec = rem
		}
	}
}

func (m *Manager) FocusCommand(cmd string, focusSec int) FocusState {
	m.mu.Lock()
	defer m.mu.Unlock()
	now := time.Now()
	m.syncFocusLocked(now)
	f := &m.store.Focus
	if focusSec >= 60 && focusSec <= 7200 {
		f.FocusSec = focusSec
	}
	switch cmd {
	case "start", "resume":
		if f.RemainingSec <= 0 {
			f.RemainingSec = f.FocusSec
		}
		f.Running = true
		f.EndUnixMs = now.UnixMilli() + int64(f.RemainingSec)*1000
	case "pause":
		f.Running = false
	case "reset":
		f.Running = false
		switch f.Mode {
		case "short_break":
			f.RemainingSec = f.ShortBreakSec
		case "long_break":
			f.RemainingSec = f.LongBreakSec
		default:
			f.RemainingSec = f.FocusSec
		}
	case "skip":
		f.Running = false
		if f.Mode == "focus" {
			f.Mode = "short_break"
			f.RemainingSec = f.ShortBreakSec
		} else {
			f.Mode = "focus"
			f.RemainingSec = f.FocusSec
		}
	}
	_ = m.saveLocked()
	return *f
}

func (m *Manager) UpsertNote(n Note) Note {
	m.mu.Lock()
	defer m.mu.Unlock()
	n.Title = strings.TrimSpace(n.Title)
	if n.Title == "" {
		n.Title = "Untitled"
	}
	n.UpdatedMs = time.Now().UnixMilli()
	if n.ID == "" {
		n.ID = m.nextID("note")
		m.store.Notes = append([]Note{n}, m.store.Notes...)
	} else {
		found := false
		for i := range m.store.Notes {
			if m.store.Notes[i].ID == n.ID {
				m.store.Notes[i] = n
				found = true
				break
			}
		}
		if !found {
			m.store.Notes = append([]Note{n}, m.store.Notes...)
		}
	}
	if len(m.store.Notes) > 200 {
		m.store.Notes = m.store.Notes[:200]
	}
	_ = m.saveLocked()
	return n
}

func (m *Manager) DeleteNote(id string) bool {
	m.mu.Lock()
	defer m.mu.Unlock()
	for i := range m.store.Notes {
		if m.store.Notes[i].ID == id {
			m.store.Notes = append(m.store.Notes[:i], m.store.Notes[i+1:]...)
			_ = m.saveLocked()
			return true
		}
	}
	return false
}

func (m *Manager) UpsertReminder(r Reminder) Reminder {
	m.mu.Lock()
	defer m.mu.Unlock()
	r.Title = strings.TrimSpace(r.Title)
	if r.Recurrence == "" {
		r.Recurrence = "none"
	}
	if r.ID == "" {
		r.ID = m.nextID("rem")
		m.store.Reminders = append(m.store.Reminders, r)
	} else {
		found := false
		for i := range m.store.Reminders {
			if m.store.Reminders[i].ID == r.ID {
				m.store.Reminders[i] = r
				found = true
				break
			}
		}
		if !found {
			m.store.Reminders = append(m.store.Reminders, r)
		}
	}
	_ = m.saveLocked()
	return r
}

func (m *Manager) DeleteReminder(id string) bool {
	m.mu.Lock()
	defer m.mu.Unlock()
	for i := range m.store.Reminders {
		if m.store.Reminders[i].ID == id {
			m.store.Reminders = append(m.store.Reminders[:i], m.store.Reminders[i+1:]...)
			_ = m.saveLocked()
			return true
		}
	}
	return false
}

func (m *Manager) SetWeatherLocation(city string, lat, lon float64) error {
	if lat < -90 || lat > 90 || lon < -180 || lon > 180 {
		return errors.New("invalid coordinates")
	}
	m.mu.Lock()
	m.store.Weather.City = strings.TrimSpace(city)
	m.store.Weather.Lat = lat
	m.store.Weather.Lon = lon
	m.store.Weather.UpdatedMs = 0
	err := m.saveLocked()
	m.mu.Unlock()
	return err
}

func (m *Manager) RefreshWeather(ctx context.Context, force bool) WeatherState {
	m.mu.RLock()
	w := m.store.Weather
	m.mu.RUnlock()
	if w.City == "" || (w.Lat == 0 && w.Lon == 0) {
		w.Error = "Location not configured (set city & lat/lon in Studio)"
		return w
	}
	if !force && w.Available && time.Since(time.UnixMilli(w.UpdatedMs)) < 15*time.Minute {
		return w
	}
	url := fmt.Sprintf("https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current=temperature_2m,apparent_temperature,relative_humidity_2m,wind_speed_10m,weather_code&daily=temperature_2m_max,temperature_2m_min&forecast_days=1", w.Lat, w.Lon)
	req, err := http.NewRequestWithContext(ctx, http.MethodGet, url, nil)
	if err != nil {
		w.Error = err.Error()
		return w
	}
	client := &http.Client{Timeout: 5 * time.Second}
	resp, err := client.Do(req)
	if err != nil {
		w.Error = "Offline or weather provider unreachable"
		return w
	}
	defer resp.Body.Close()
	body, err := io.ReadAll(io.LimitReader(resp.Body, 64*1024))
	if err != nil || resp.StatusCode != 200 {
		w.Error = fmt.Sprintf("Weather HTTP %d", resp.StatusCode)
		return w
	}
	var parsed struct {
		Current struct {
			Temp       float64 `json:"temperature_2m"`
			Feels      float64 `json:"apparent_temperature"`
			Humidity   int     `json:"relative_humidity_2m"`
			Wind       float64 `json:"wind_speed_10m"`
			Code       int     `json:"weather_code"`
		} `json:"current"`
		Daily struct {
			Max []float64 `json:"temperature_2m_max"`
			Min []float64 `json:"temperature_2m_min"`
		} `json:"daily"`
	}
	if err := json.Unmarshal(body, &parsed); err != nil {
		w.Error = "Invalid weather response"
		return w
	}
	w.Available = true
	w.TempC = parsed.Current.Temp
	w.FeelsLikeC = parsed.Current.Feels
	w.HumidityPct = parsed.Current.Humidity
	w.WindKph = parsed.Current.Wind
	w.Condition = wmoCondition(parsed.Current.Code)
	if len(parsed.Daily.Max) > 0 {
		w.HighC = parsed.Daily.Max[0]
	}
	if len(parsed.Daily.Min) > 0 {
		w.LowC = parsed.Daily.Min[0]
	}
	w.UpdatedMs = time.Now().UnixMilli()
	w.Error = ""
	m.mu.Lock()
	m.store.Weather = w
	_ = m.saveLocked()
	m.mu.Unlock()
	return w
}

func wmoCondition(code int) string {
	switch {
	case code == 0:
		return "Clear"
	case code <= 3:
		return "Partly Cloudy"
	case code <= 48:
		return "Fog"
	case code <= 67:
		return "Rain"
	case code <= 77:
		return "Snow"
	case code <= 82:
		return "Showers"
	case code >= 95:
		return "Thunderstorm"
	default:
		return "Cloudy"
	}
}
