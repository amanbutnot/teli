package adb

import "testing"

func TestParseDevicesAndSelectOnlyVivoUSB(t *testing.T) {
	sample := `List of devices attached
S8GYPJ6599999999       device usb:2-1.1 product:1609 model:vivo_1609 device:1609 transport_id:345
adb-RZCYA073PSZ-4pFLFC._adb-tls-connect._tcp device product:pa2qxins model:SM_S936B device:pa2q transport_id:103
`
	devices := parseDevices(sample)
	if len(devices) != 2 {
		t.Fatalf("expected 2 devices, got %d", len(devices))
	}
	m := NewManager("", 8765)
	target := m.selectTarget(devices)
	if target == nil || target.Serial != "S8GYPJ6599999999" {
		t.Fatalf("expected Vivo USB target, got %+v", target)
	}

	// Ensure unrelated wireless device is NEVER auto-selected when Vivo is absent.
	onlyOther := parseDevices(`List of devices attached
adb-RZCYA073PSZ-4pFLFC._adb-tls-connect._tcp device product:pa2qxins model:SM_S936B device:pa2q transport_id:103
`)
	if got := m.selectTarget(onlyOther); got != nil {
		t.Fatalf("expected nil when only unrelated wireless device is present, got %+v", got)
	}
}
