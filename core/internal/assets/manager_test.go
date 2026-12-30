package assets

import "testing"

func TestAssetImportValidationAndDedup(t *testing.T) {
	m := NewManager(t.TempDir())
	png := []byte{0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00}
	a1, dedup1, err := m.Import("../../evil.png", png)
	if err != nil || dedup1 {
		t.Fatalf("expected clean first import, got err=%v dedup=%v", err, dedup1)
	}
	if a1.Name != "evil.png" {
		t.Fatalf("expected sanitized basename, got %q", a1.Name)
	}
	_, dedup2, err := m.Import("copy.png", png)
	if err != nil || !dedup2 {
		t.Fatalf("expected dedup on second import")
	}
	if _, _, err := m.Import("bad.txt", []byte("not an image")); err == nil {
		t.Fatalf("expected rejection for invalid magic bytes")
	}
}
