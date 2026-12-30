package display

import (
	"bytes"
	"testing"
)

func TestFrameRoundTrip(t *testing.T) {
	payload := []byte{0x00, 0x00, 0x00, 0x01, 0x67, 0x42, 0x00, 0x1E}
	raw, err := EncodeFrame(Frame{Seq: 42, PTSMs: 12345, Flags: FlagKeyframe | FlagConfig, Payload: payload})
	if err != nil {
		t.Fatalf("EncodeFrame: %v", err)
	}
	var hdr [HeaderBytes]byte
	copy(hdr[:], raw[:HeaderBytes])
	flags, seq, pts, length, err := DecodeHeader(hdr)
	if err != nil {
		t.Fatalf("DecodeHeader: %v", err)
	}
	if flags != (FlagKeyframe|FlagConfig) || seq != 42 || pts != 12345 || int(length) != len(payload) {
		t.Fatalf("header mismatch: flags=%d seq=%d pts=%d len=%d", flags, seq, pts, length)
	}
	if !bytes.Equal(raw[HeaderBytes:], payload) {
		t.Fatal("payload mismatch")
	}
}
