package protocol

import (
	"strings"
	"testing"
)

func TestEncodeDecodeRoundTrip(t *testing.T) {
	raw, err := Encode(TypePing, "req-1", "", PingPayload{Seq: 7, ClientMonotonicNs: 9999})
	if err != nil {
		t.Fatalf("encode failed: %v", err)
	}
	env, err := Decode(raw)
	if err != nil {
		t.Fatalf("decode failed: %v", err)
	}
	if env.V != Version || env.Type != TypePing || env.ID != "req-1" {
		t.Fatalf("unexpected envelope: %+v", env)
	}
	p, err := DecodePayload[PingPayload](env)
	if err != nil {
		t.Fatalf("payload decode failed: %v", err)
	}
	if p.Seq != 7 || p.ClientMonotonicNs != 9999 {
		t.Fatalf("unexpected payload: %+v", p)
	}
}

func TestDecodeRejectsMalformedAndBadVersion(t *testing.T) {
	cases := []struct {
		name string
		data string
	}{
		{"empty", ""},
		{"invalid_json", "{nope"},
		{"bad_version", `{"v":2,"type":"ping","id":"1","ts":1}`},
		{"missing_type", `{"v":1,"type":"","id":"1","ts":1}`},
		{"missing_id", `{"v":1,"type":"ping","id":"","ts":1}`},
		{"huge_id", `{"v":1,"type":"ping","id":"` + strings.Repeat("a", 130) + `","ts":1}`},
	}
	for _, tc := range cases {
		t.Run(tc.name, func(t *testing.T) {
			if _, err := Decode([]byte(tc.data)); err == nil {
				t.Fatalf("expected error for %s", tc.name)
			}
		})
	}
}
