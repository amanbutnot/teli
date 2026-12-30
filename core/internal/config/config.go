package config

import (
	"encoding/json"
	"fmt"
	"os"
	"path/filepath"
)

const CurrentSchemaVersion = 1

type Config struct {
	SchemaVersion int    `json:"schemaVersion"`
	WSPort        int    `json:"wsPort"`
	APIPort       int    `json:"apiPort"`
	ADBSerial     string `json:"adbSerial"`
	AutoADB       bool   `json:"autoAdb"`
}

func Default() Config {
	return Config{
		SchemaVersion: CurrentSchemaVersion,
		WSPort:        8765,
		APIPort:       8766,
		ADBSerial:     "",
		AutoADB:       true,
	}
}

func DefaultPath() string {
	home, err := os.UserHomeDir()
	if err != nil {
		return "dockpanel-config.json"
	}
	return filepath.Join(home, "Library", "Application Support", "DockPanel", "config.json")
}

func Load(path string) (Config, error) {
	cfg := Default()
	data, err := os.ReadFile(path)
	if err != nil {
		if os.IsNotExist(err) {
			return cfg, nil
		}
		return cfg, err
	}
	if err := json.Unmarshal(data, &cfg); err != nil {
		return Default(), fmt.Errorf("config: parse %s: %w", path, err)
	}
	if cfg.WSPort <= 0 || cfg.WSPort > 65535 {
		cfg.WSPort = 8765
	}
	if cfg.APIPort <= 0 || cfg.APIPort > 65535 {
		cfg.APIPort = 8766
	}
	return cfg, nil
}

// SaveAtomic writes configuration via a sibling temp file + atomic rename.
func SaveAtomic(path string, cfg Config) error {
	if err := os.MkdirAll(filepath.Dir(path), 0o755); err != nil {
		return err
	}
	cfg.SchemaVersion = CurrentSchemaVersion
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
