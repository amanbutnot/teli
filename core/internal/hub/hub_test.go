package hub

import (
	"bufio"
	"crypto/rand"
	"crypto/sha1"
	"encoding/base64"
	"encoding/binary"
	"encoding/json"
	"io"
	"net"
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"
	"time"

	"dockpanel/core/internal/protocol"
)

type testWSClient struct {
	conn net.Conn
	br   *bufio.Reader
}

func dialTestWS(t *testing.T, url string) *testWSClient {
	t.Helper()
	addr := strings.TrimPrefix(url, "http://")
	conn, err := net.DialTimeout("tcp", addr, 2*time.Second)
	if err != nil {
		t.Fatalf("dial failed: %v", err)
	}
	keyBytes := make([]byte, 16)
	_, _ = rand.Read(keyBytes)
	key := base64.StdEncoding.EncodeToString(keyBytes)

	req := "GET /ws HTTP/1.1\r\n" +
		"Host: " + addr + "\r\n" +
		"Upgrade: websocket\r\n" +
		"Connection: Upgrade\r\n" +
		"Sec-WebSocket-Key: " + key + "\r\n" +
		"Sec-WebSocket-Version: 13\r\n\r\n"
	if _, err := conn.Write([]byte(req)); err != nil {
		t.Fatalf("write upgrade: %v", err)
	}
	br := bufio.NewReader(conn)
	status, err := br.ReadString('\n')
	if err != nil || !strings.Contains(status, "101") {
		t.Fatalf("expected 101, got %q err=%v", status, err)
	}
	var gotAccept string
	for {
		line, err := br.ReadString('\n')
		if err != nil {
			t.Fatalf("read header: %v", err)
		}
		if line == "\r\n" {
			break
		}
		if strings.HasPrefix(strings.ToLower(line), "sec-websocket-accept:") {
			gotAccept = strings.TrimSpace(line[len("sec-websocket-accept:"):])
		}
	}
	h := sha1.New()
	h.Write([]byte(key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"))
	want := base64.StdEncoding.EncodeToString(h.Sum(nil))
	if gotAccept != want {
		t.Fatalf("bad accept key: got %q want %q", gotAccept, want)
	}
	return &testWSClient{conn: conn, br: br}
}

func (c *testWSClient) sendText(t *testing.T, data []byte) {
	t.Helper()
	var hdr [10]byte
	hdr[0] = 0x81
	hlen := 2
	n := len(data)
	switch {
	case n < 126:
		hdr[1] = 0x80 | byte(n)
	case n <= 65535:
		hdr[1] = 0x80 | 126
		binary.BigEndian.PutUint16(hdr[2:4], uint16(n))
		hlen = 4
	default:
		t.Fatalf("frame too large for test helper")
	}
	mask := [4]byte{0x12, 0x34, 0x56, 0x78}
	masked := make([]byte, n)
	for i := range data {
		masked[i] = data[i] ^ mask[i&3]
	}
	if _, err := c.conn.Write(hdr[:hlen]); err != nil {
		t.Fatalf("write hdr: %v", err)
	}
	if _, err := c.conn.Write(mask[:]); err != nil {
		t.Fatalf("write mask: %v", err)
	}
	if _, err := c.conn.Write(masked); err != nil {
		t.Fatalf("write payload: %v", err)
	}
}

func (c *testWSClient) readText(t *testing.T) protocol.Envelope {
	t.Helper()
	_ = c.conn.SetReadDeadline(time.Now().Add(3 * time.Second))
	var hdr [2]byte
	if _, err := io.ReadFull(c.br, hdr[:]); err != nil {
		t.Fatalf("read hdr: %v", err)
	}
	length := int(hdr[1] & 0x7F)
	if length == 126 {
		var ext [2]byte
		if _, err := io.ReadFull(c.br, ext[:]); err != nil {
			t.Fatalf("read ext: %v", err)
		}
		length = int(binary.BigEndian.Uint16(ext[:]))
	}
	payload := make([]byte, length)
	if _, err := io.ReadFull(c.br, payload); err != nil {
		t.Fatalf("read payload: %v", err)
	}
	var env protocol.Envelope
	if err := json.Unmarshal(payload, &env); err != nil {
		t.Fatalf("unmarshal %q: %v", string(payload), err)
	}
	return env
}

func TestHubHandshakePingActionAndDedup(t *testing.T) {
	h := New(8765, 8766, nil)
	mux := http.NewServeMux()
	mux.HandleFunc("/ws", h.ServeWS)
	srv := httptest.NewServer(mux)
	defer srv.Close()

	client := dialTestWS(t, srv.URL)
	defer client.conn.Close()

	hello, _ := protocol.Encode(protocol.TypeHello, "c-1", "", protocol.HelloPayload{
		Role:            "android",
		ProtocolVersion: protocol.Version,
		Model:           "vivo 1609",
		SDKInt:          23,
	})
	client.sendText(t, hello)

	ack := client.readText(t)
	if ack.Type != protocol.TypeHelloAck {
		t.Fatalf("expected hello_ack, got %s", ack.Type)
	}

	// Send ping
	ping, _ := protocol.Encode(protocol.TypePing, "p-1", "", protocol.PingPayload{
		Seq:               1,
		ClientMonotonicNs: time.Now().UnixNano(),
	})
	client.sendText(t, ping)

	var gotPong bool
	for range 5 {
		env := client.readText(t)
		if env.Type == protocol.TypePong {
			gotPong = true
			break
		}
	}
	if !gotPong {
		t.Fatalf("did not receive pong")
	}

	// Send action twice with identical ID to verify deduplication.
	act, _ := protocol.Encode(protocol.TypeAction, "act-dup-1", "", protocol.ActionPayload{
		ActionID: "dockpanel.test.echo",
		Params:   map[string]string{"text": "hi"},
	})
	client.sendText(t, act)
	client.sendText(t, act)

	var results []protocol.ActionResultPayload
	for len(results) < 2 {
		env := client.readText(t)
		if env.Type == protocol.TypeActionResult {
			res, err := protocol.DecodePayload[protocol.ActionResultPayload](env)
			if err != nil {
				t.Fatalf("decode action_result: %v", err)
			}
			results = append(results, res)
		}
	}
	if results[0].Deduped || !results[1].Deduped {
		t.Fatalf("expected first non-deduped and second deduped, got %+v", results)
	}

	// Send malformed message and expect non-fatal error.
	client.sendText(t, []byte("{bad-json"))
	var gotErr bool
	for range 5 {
		env := client.readText(t)
		if env.Type == protocol.TypeError {
			gotErr = true
			break
		}
	}
	if !gotErr {
		t.Fatalf("expected error response for malformed message")
	}
}

func TestHubRejectsVersionMismatch(t *testing.T) {
	h := New(8765, 8766, nil)
	mux := http.NewServeMux()
	mux.HandleFunc("/ws", h.ServeWS)
	srv := httptest.NewServer(mux)
	defer srv.Close()

	client := dialTestWS(t, srv.URL)
	defer client.conn.Close()

	hello, _ := protocol.Encode(protocol.TypeHello, "c-bad", "", protocol.HelloPayload{
		Role:            "android",
		ProtocolVersion: 99,
	})
	client.sendText(t, hello)

	env := client.readText(t)
	if env.Type != protocol.TypeHelloAck {
		t.Fatalf("expected hello_ack rejection, got %s", env.Type)
	}
	ack, _ := protocol.DecodePayload[protocol.HelloAckPayload](env)
	if ack.Accepted {
		t.Fatalf("expected rejected handshake for version 99")
	}
}
