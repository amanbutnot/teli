package dashboard

import "testing"

func TestDefaultConfigIsValid(t *testing.T) {
	cfg := Default()
	if err := Validate(cfg); err != nil {
		t.Fatalf("default config must be valid: %v", err)
	}
}

func TestValidateRejectsOverlapAndBadSchema(t *testing.T) {
	cfg := Default()
	cfg.SchemaVersion = 99
	if err := Validate(cfg); err == nil {
		t.Fatalf("expected error for unsupported schemaVersion")
	}

	cfg = Default()
	cfg.Pages[0].Landscape.Widgets[1].Col = 0
	cfg.Pages[0].Landscape.Widgets[1].Row = 0
	if err := Validate(cfg); err == nil {
		t.Fatalf("expected error for colliding widgets")
	}
}
