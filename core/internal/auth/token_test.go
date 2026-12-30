package auth

import (
	"os"
	"path/filepath"
	"testing"
)

func TestTokenLoadCreateAndVerify(t *testing.T) {
	p := filepath.Join(t.TempDir(), ".studio-token")
	tok1, err := LoadOrCreate(p)
	if err != nil {
		t.Fatalf("LoadOrCreate: %v", err)
	}
	if len(tok1) != 64 {
		t.Fatalf("expected 64 hex chars, got %d", len(tok1))
	}
	fi, err := os.Stat(p)
	if err != nil {
		t.Fatalf("stat: %v", err)
	}
	if fi.Mode().Perm() != 0o600 {
		t.Fatalf("expected mode 0600, got %o", fi.Mode().Perm())
	}
	tok2, err := LoadOrCreate(p)
	if err != nil || tok1 != tok2 {
		t.Fatalf("expected persisted token match: %v", err)
	}
	if err := Verify(tok1, tok2); err != nil {
		t.Fatalf("Verify should succeed: %v", err)
	}
	if err := Verify(tok1, ""); err == nil {
		t.Fatal("Verify should reject empty token")
	}
	if err := Verify(tok1, tok1[:63]+"0"); err == nil && tok1[63] != '0' {
		t.Fatal("Verify should reject tampered token")
	}
}
