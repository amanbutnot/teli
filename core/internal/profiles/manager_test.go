package profiles

import (
	"testing"

	"dockpanel/core/internal/dashboard"
)

func TestProfileLifecycleAndImportExport(t *testing.T) {
	s := NewStore(t.TempDir() + "/profiles.json")
	_, list := s.List()
	if len(list) != 4 {
		t.Fatalf("expected 4 built-in profiles, got %d", len(list))
	}
	pkg, err := s.Export(list[0].ID)
	if err != nil {
		t.Fatalf("export failed: %v", err)
	}
	pkg.Name = "My Custom Desk"
	imp, err := s.Import(pkg)
	if err != nil {
		t.Fatalf("import failed: %v", err)
	}
	if imp.Name != "My Custom Desk" || imp.BuiltIn {
		t.Fatalf("unexpected imported profile: %+v", imp)
	}
	if _, err := s.SetActive(imp.ID); err != nil {
		t.Fatalf("set active failed: %v", err)
	}
	// Reject bad schema
	bad := pkg
	bad.SchemaVersion = 99
	if _, err := s.Import(bad); err == nil {
		t.Fatalf("expected error on bad schema version")
	}
	// Reject bad format
	bad2 := ExportPackage{Format: "evil.zip", SchemaVersion: dashboard.SchemaVersion}
	if _, err := s.Import(bad2); err == nil {
		t.Fatalf("expected error on bad format")
	}
	// Reject deleting built-in
	if err := s.Delete(list[0].ID); err == nil {
		t.Fatalf("expected error deleting built-in")
	}
	if err := s.Delete(imp.ID); err != nil {
		t.Fatalf("delete custom failed: %v", err)
	}
}
