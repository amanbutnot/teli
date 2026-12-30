package ambient

import "testing"

func TestCatalogAndValidation(t *testing.T) {
	if len(Catalog) != 16 {
		t.Fatalf("expected 16 screensavers, got %d", len(Catalog))
	}
	cfg := DefaultConfig()
	if err := Validate(cfg); err != nil {
		t.Fatalf("default config should be valid: %v", err)
	}
	bad := cfg
	bad.ActiveID = "not_real"
	if err := Validate(bad); err == nil {
		t.Fatal("expected error for unknown screensaver ID")
	}
	bad2 := cfg
	bad2.IdleTimeoutSec = 1
	if err := Validate(bad2); err == nil {
		t.Fatal("expected error for too-short idle timeout")
	}
	m := NewManager(t.TempDir() + "/ambient.json")
	cfg.ActiveID = "liquid_metal"
	cfg.ActiveVariant = "gold"
	if err := m.UpdateConfig(cfg); err != nil {
		t.Fatalf("UpdateConfig failed: %v", err)
	}
	m2 := NewManager(m.path)
	if m2.GetConfig().ActiveID != "liquid_metal" || m2.GetConfig().ActiveVariant != "gold" {
		t.Fatalf("persisted config mismatch: %+v", m2.GetConfig())
	}
}
