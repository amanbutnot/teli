package profiles

import (
	"crypto/rand"
	"encoding/hex"
	"encoding/json"
	"errors"
	"fmt"
	"os"
	"path/filepath"
	"sync"
	"time"

	"dockpanel/core/internal/dashboard"
)

type Profile struct {
	ID          string           `json:"id"`
	Name        string           `json:"name"`
	Description string           `json:"description"`
	BuiltIn     bool             `json:"builtIn"`
	UpdatedAt   int64            `json:"updatedAt"`
	Config      dashboard.Config `json:"config"`
}

type ExportPackage struct {
	Format        string           `json:"format"` // "dockpanel.profile.v1"
	SchemaVersion int              `json:"schemaVersion"`
	ExportedAt    int64            `json:"exportedAt"`
	Name          string           `json:"name"`
	Description   string           `json:"description"`
	Config        dashboard.Config `json:"config"`
}

type Store struct {
	mu       sync.RWMutex
	path     string
	activeID string
	profiles []Profile
}

func DefaultPath() string {
	home, err := os.UserHomeDir()
	if err != nil {
		return "profiles.json"
	}
	return filepath.Join(home, "Library", "Application Support", "DockPanel", "profiles.json")
}

func NewStore(path string) *Store {
	if path == "" {
		path = DefaultPath()
	}
	s := &Store{path: path}
	if err := s.load(); err != nil {
		s.profiles = builtInProfiles()
		s.activeID = s.profiles[0].ID
		_ = s.saveLocked()
	}
	return s
}

func (s *Store) List() (string, []Profile) {
	s.mu.RLock()
	defer s.mu.RUnlock()
	out := make([]Profile, len(s.profiles))
	copy(out, s.profiles)
	return s.activeID, out
}

func (s *Store) Get(id string) (Profile, bool) {
	s.mu.RLock()
	defer s.mu.RUnlock()
	for _, p := range s.profiles {
		if p.ID == id {
			return p, true
		}
	}
	return Profile{}, false
}

func (s *Store) SetActive(id string) (Profile, error) {
	s.mu.Lock()
	defer s.mu.Unlock()
	for _, p := range s.profiles {
		if p.ID == id {
			s.activeID = id
			_ = s.saveLocked()
			return p, nil
		}
	}
	return Profile{}, fmt.Errorf("profile %q not found", id)
}

func (s *Store) Upsert(p Profile) (Profile, error) {
	if p.Name == "" {
		return Profile{}, errors.New("profile name required")
	}
	if err := dashboard.Validate(p.Config); err != nil {
		return Profile{}, fmt.Errorf("invalid profile config: %w", err)
	}
	if p.ID == "" {
		p.ID = newID()
	}
	p.UpdatedAt = time.Now().UnixMilli()
	p.Config.ProfileName = p.Name

	s.mu.Lock()
	defer s.mu.Unlock()
	found := false
	for i := range s.profiles {
		if s.profiles[i].ID == p.ID {
			s.profiles[i] = p
			found = true
			break
		}
	}
	if !found {
		s.profiles = append(s.profiles, p)
	}
	if err := s.saveLocked(); err != nil {
		return Profile{}, err
	}
	return p, nil
}

func (s *Store) Delete(id string) error {
	s.mu.Lock()
	defer s.mu.Unlock()
	if len(s.profiles) <= 1 {
		return errors.New("cannot delete last profile")
	}
	idx := -1
	for i, p := range s.profiles {
		if p.ID == id {
			idx = i
			break
		}
	}
	if idx < 0 {
		return errors.New("profile not found")
	}
	if s.profiles[idx].BuiltIn {
		return errors.New("cannot delete built-in profile")
	}
	s.profiles = append(s.profiles[:idx], s.profiles[idx+1:]...)
	if s.activeID == id {
		s.activeID = s.profiles[0].ID
	}
	return s.saveLocked()
}

func (s *Store) Export(id string) (ExportPackage, error) {
	p, ok := s.Get(id)
	if !ok {
		return ExportPackage{}, errors.New("profile not found")
	}
	return ExportPackage{
		Format:        "dockpanel.profile.v1",
		SchemaVersion: dashboard.SchemaVersion,
		ExportedAt:    time.Now().UnixMilli(),
		Name:          p.Name,
		Description:   p.Description,
		Config:        p.Config,
	}, nil
}

func (s *Store) Import(pkg ExportPackage) (Profile, error) {
	if pkg.Format != "dockpanel.profile.v1" {
		return Profile{}, fmt.Errorf("unsupported package format %q", pkg.Format)
	}
	if pkg.SchemaVersion != dashboard.SchemaVersion {
		return Profile{}, fmt.Errorf("unsupported schemaVersion %d", pkg.SchemaVersion)
	}
	if err := dashboard.Validate(pkg.Config); err != nil {
		return Profile{}, fmt.Errorf("invalid imported config: %w", err)
	}
	name := pkg.Name
	if name == "" {
		name = "Imported Profile"
	}
	return s.Upsert(Profile{
		ID:          newID(),
		Name:        name,
		Description: pkg.Description,
		BuiltIn:     false,
		Config:      pkg.Config,
	})
}

type diskState struct {
	ActiveID string    `json:"activeId"`
	Profiles []Profile `json:"profiles"`
}

func (s *Store) load() error {
	data, err := os.ReadFile(s.path)
	if err != nil {
		return err
	}
	var st diskState
	if err := json.Unmarshal(data, &st); err != nil {
		return err
	}
	if len(st.Profiles) == 0 {
		return errors.New("empty profile store")
	}
	s.profiles = st.Profiles
	s.activeID = st.ActiveID
	if s.activeID == "" {
		s.activeID = st.Profiles[0].ID
	}
	return nil
}

func (s *Store) saveLocked() error {
	if err := os.MkdirAll(filepath.Dir(s.path), 0o755); err != nil {
		return err
	}
	data, err := json.MarshalIndent(diskState{ActiveID: s.activeID, Profiles: s.profiles}, "", "  ")
	if err != nil {
		return err
	}
	tmp := s.path + ".tmp"
	if err := os.WriteFile(tmp, data, 0o600); err != nil {
		return err
	}
	return os.Rename(tmp, s.path)
}

func builtInProfiles() []Profile {
	now := time.Now().UnixMilli()

	sysCfg := dashboard.Default()
	sysCfg.ProfileName = "System Monitor"

	ctlCfg := dashboard.Default()
	ctlCfg.ProfileName = "Control Deck"
	ctlCfg.ActivePageID = "controls"

	devCfg := dashboard.Default()
	devCfg.ProfileName = "Developer Workspace"
	devCfg.ActiveThemeID = "monochrome"
	devCfg.ActivePageID = "system"

	minCfg := dashboard.Default()
	minCfg.ProfileName = "Minimal Desk Display"
	minCfg.ActivePageID = "system"
	minCfg.Pages[0].Landscape = dashboard.GridLayout{
		Cols: 12, Rows: 6,
		Widgets: []dashboard.WidgetConfig{
			{ID: "min_clock", Type: "system_clock", Title: "TIME", Col: 0, Row: 0, ColSpan: 7, RowSpan: 6},
			{ID: "min_cpu", Type: "cpu_hero", Title: "CPU", Col: 7, Row: 0, ColSpan: 5, RowSpan: 3},
			{ID: "min_mem", Type: "mem_hero", Title: "MEMORY", Col: 7, Row: 3, ColSpan: 5, RowSpan: 3},
		},
	}

	return []Profile{
		{ID: "builtin.system_monitor", Name: "System Monitor", Description: "Balanced CPU, memory, GPU, network & thermal overview", BuiltIn: true, UpdatedAt: now, Config: sysCfg},
		{ID: "builtin.control_deck", Name: "Control Deck", Description: "Starts on Controls with audio, apps & macros", BuiltIn: true, UpdatedAt: now, Config: ctlCfg},
		{ID: "builtin.developer", Name: "Developer Workspace", Description: "Monochrome instrumentation for focused coding", BuiltIn: true, UpdatedAt: now, Config: devCfg},
		{ID: "builtin.minimal_desk", Name: "Minimal Desk Display", Description: "Large clock with CPU & memory glance", BuiltIn: true, UpdatedAt: now, Config: minCfg},
	}
}

func newID() string {
	var b [6]byte
	_, _ = rand.Read(b[:])
	return "prof." + hex.EncodeToString(b[:])
}
