package assets

import (
	"bytes"
	"crypto/sha256"
	"encoding/hex"
	"encoding/json"
	"errors"
	"os"
	"path/filepath"
	"sync"
	"time"
)

const MaxAssetBytes = 4 * 1024 * 1024

type Asset struct {
	Hash      string `json:"hash"`
	Name      string `json:"name"`
	MimeType  string `json:"mimeType"`
	SizeBytes int64  `json:"sizeBytes"`
	AddedAt   int64  `json:"addedAt"`
}

type Manager struct {
	mu       sync.RWMutex
	dir      string
	manifest string
	items    []Asset
}

func DefaultDir() string {
	home, err := os.UserHomeDir()
	if err != nil {
		return "assets-store"
	}
	return filepath.Join(home, "Library", "Application Support", "DockPanel", "assets")
}

func NewManager(dir string) *Manager {
	if dir == "" {
		dir = DefaultDir()
	}
	m := &Manager{
		dir:      dir,
		manifest: filepath.Join(dir, "manifest.json"),
	}
	_ = m.load()
	return m
}

func (m *Manager) List() []Asset {
	m.mu.RLock()
	defer m.mu.RUnlock()
	out := make([]Asset, len(m.items))
	copy(out, m.items)
	return out
}

// Import validates magic bytes, enforces size cap, deduplicates by SHA-256 hash,
// and stores the asset safely without trusting user-supplied filenames/paths.
func (m *Manager) Import(origName string, data []byte) (Asset, bool, error) {
	if len(data) == 0 {
		return Asset{}, false, errors.New("empty asset")
	}
	if len(data) > MaxAssetBytes {
		return Asset{}, false, errors.New("asset exceeds 4 MB limit")
	}
	mime, ext, ok := detectImageType(data)
	if !ok {
		return Asset{}, false, errors.New("unsupported format (PNG, JPEG, or WebP required)")
	}
	sum := sha256.Sum256(data)
	hash := hex.EncodeToString(sum[:])

	m.mu.Lock()
	defer m.mu.Unlock()
	for _, it := range m.items {
		if it.Hash == hash {
			return it, true, nil // Deduplicated
		}
	}
	if err := os.MkdirAll(m.dir, 0o755); err != nil {
		return Asset{}, false, err
	}
	dst := filepath.Join(m.dir, hash+ext)
	if err := os.WriteFile(dst, data, 0o644); err != nil {
		return Asset{}, false, err
	}
	a := Asset{
		Hash:      hash,
		Name:      filepath.Base(origName),
		MimeType:  mime,
		SizeBytes: int64(len(data)),
		AddedAt:   time.Now().UnixMilli(),
	}
	m.items = append(m.items, a)
	_ = m.saveLocked()
	return a, false, nil
}

func detectImageType(data []byte) (mime, ext string, ok bool) {
	if len(data) >= 8 && bytes.Equal(data[:8], []byte{0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A}) {
		return "image/png", ".png", true
	}
	if len(data) >= 3 && data[0] == 0xFF && data[1] == 0xD8 && data[2] == 0xFF {
		return "image/jpeg", ".jpg", true
	}
	if len(data) >= 12 && bytes.Equal(data[:4], []byte("RIFF")) && bytes.Equal(data[8:12], []byte("WEBP")) {
		return "image/webp", ".webp", true
	}
	return "", "", false
}

func (m *Manager) load() error {
	data, err := os.ReadFile(m.manifest)
	if err != nil {
		return err
	}
	return json.Unmarshal(data, &m.items)
}

func (m *Manager) saveLocked() error {
	data, err := json.MarshalIndent(m.items, "", "  ")
	if err != nil {
		return err
	}
	tmp := m.manifest + ".tmp"
	if err := os.WriteFile(tmp, data, 0o600); err != nil {
		return err
	}
	return os.Rename(tmp, m.manifest)
}
