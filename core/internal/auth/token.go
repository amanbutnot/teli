package auth

import (
	"crypto/rand"
	"crypto/subtle"
	"encoding/hex"
	"errors"
	"os"
	"path/filepath"
	"strings"
)

const TokenBytes = 32

func DefaultTokenPath() string {
	home, err := os.UserHomeDir()
	if err != nil {
		return ".studio-token"
	}
	return filepath.Join(home, "Library", "Application Support", "DockPanel", ".studio-token")
}

// LoadOrCreate reads an existing CSPRNG bearer token or generates a new one
// with strict 0600 permissions so only the local macOS user can access it.
func LoadOrCreate(path string) (string, error) {
	if path == "" {
		path = DefaultTokenPath()
	}
	if data, err := os.ReadFile(path); err == nil {
		tok := strings.TrimSpace(string(data))
		if len(tok) >= TokenBytes*2 {
			_ = os.Chmod(path, 0o600)
			return tok, nil
		}
	}
	b := make([]byte, TokenBytes)
	if _, err := rand.Read(b); err != nil {
		return "", err
	}
	tok := hex.EncodeToString(b)
	if err := os.MkdirAll(filepath.Dir(path), 0o700); err != nil {
		return "", err
	}
	tmp := path + ".tmp"
	if err := os.WriteFile(tmp, []byte(tok+"\n"), 0o600); err != nil {
		return "", err
	}
	if err := os.Rename(tmp, path); err != nil {
		return "", err
	}
	_ = os.Chmod(path, 0o600)
	return tok, nil
}

// Verify compares a presented token against the expected token in constant time.
func Verify(expected, presented string) error {
	expected = strings.TrimSpace(expected)
	presented = strings.TrimSpace(presented)
	if expected == "" || presented == "" {
		return errors.New("missing authentication token")
	}
	if len(expected) != len(presented) {
		return errors.New("invalid authentication token")
	}
	if subtle.ConstantTimeCompare([]byte(expected), []byte(presented)) != 1 {
		return errors.New("invalid authentication token")
	}
	return nil
}
