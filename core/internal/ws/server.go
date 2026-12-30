package ws

import (
	"bufio"
	"crypto/sha1"
	"encoding/base64"
	"encoding/binary"
	"errors"
	"fmt"
	"io"
	"net"
	"net/http"
	"strings"
	"sync"
	"time"
)

const (
	wsGUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"

	OpContinuation = 0x0
	OpText         = 0x1
	OpBinary       = 0x2
	OpClose        = 0x8
	OpPing         = 0x9
	OpPong         = 0xA
)

var (
	ErrFrameTooLarge = errors.New("ws: frame payload exceeds limit")
	ErrClosed        = errors.New("ws: connection closed")
)

// Conn is a minimal, thread-safe RFC 6455 server-side WebSocket connection.
type Conn struct {
	netConn    net.Conn
	br         *bufio.Reader
	maxPayload int
	writeMu    sync.Mutex
	closedMu   sync.Mutex
	closed     bool
}

// Upgrade upgrades an HTTP request into an RFC 6455 WebSocket connection.
func Upgrade(w http.ResponseWriter, r *http.Request, maxPayload int) (*Conn, error) {
	if !strings.EqualFold(r.Header.Get("Upgrade"), "websocket") {
		return nil, errors.New("ws: missing Upgrade: websocket header")
	}
	if !headerContainsToken(r.Header.Get("Connection"), "upgrade") {
		return nil, errors.New("ws: missing Connection: Upgrade header")
	}
	if r.Header.Get("Sec-WebSocket-Version") != "13" {
		return nil, errors.New("ws: unsupported Sec-WebSocket-Version")
	}
	key := strings.TrimSpace(r.Header.Get("Sec-WebSocket-Key"))
	if key == "" {
		return nil, errors.New("ws: missing Sec-WebSocket-Key")
	}
	hj, ok := w.(http.Hijacker)
	if !ok {
		return nil, errors.New("ws: http.ResponseWriter does not support hijacking")
	}
	netConn, rw, err := hj.Hijack()
	if err != nil {
		return nil, fmt.Errorf("ws: hijack: %w", err)
	}

	accept := computeAcceptKey(key)
	resp := "HTTP/1.1 101 Switching Protocols\r\n" +
		"Upgrade: websocket\r\n" +
		"Connection: Upgrade\r\n" +
		"Sec-WebSocket-Accept: " + accept + "\r\n\r\n"
	if _, err := rw.WriteString(resp); err != nil {
		_ = netConn.Close()
		return nil, fmt.Errorf("ws: write handshake: %w", err)
	}
	if err := rw.Flush(); err != nil {
		_ = netConn.Close()
		return nil, fmt.Errorf("ws: flush handshake: %w", err)
	}
	if maxPayload <= 0 {
		maxPayload = 256 * 1024
	}
	return &Conn{
		netConn:    netConn,
		br:         rw.Reader,
		maxPayload: maxPayload,
	}, nil
}

// RemoteAddr returns the underlying network remote address.
func (c *Conn) RemoteAddr() string {
	return c.netConn.RemoteAddr().String()
}

// SetReadDeadline sets the read deadline on the underlying connection.
func (c *Conn) SetReadDeadline(t time.Time) error {
	return c.netConn.SetReadDeadline(t)
}

// ReadMessage reads the next complete Text or Binary message, handling control frames.
func (c *Conn) ReadMessage() (opcode byte, payload []byte, err error) {
	var msgOp byte
	var buf []byte

	for {
		fin, op, data, rerr := c.readFrame()
		if rerr != nil {
			return 0, nil, rerr
		}
		switch op {
		case OpPing:
			_ = c.WriteControl(OpPong, data, 2*time.Second)
			continue
		case OpPong:
			continue
		case OpClose:
			_ = c.WriteControl(OpClose, nil, 1*time.Second)
			_ = c.Close()
			return OpClose, data, io.EOF
		case OpText, OpBinary:
			if msgOp != 0 {
				return 0, nil, errors.New("ws: unexpected data frame during fragmentation")
			}
			msgOp = op
			buf = append(buf[:0], data...)
			if len(buf) > c.maxPayload {
				return 0, nil, ErrFrameTooLarge
			}
			if fin {
				return msgOp, buf, nil
			}
		case OpContinuation:
			if msgOp == 0 {
				return 0, nil, errors.New("ws: unexpected continuation frame")
			}
			if len(buf)+len(data) > c.maxPayload {
				return 0, nil, ErrFrameTooLarge
			}
			buf = append(buf, data...)
			if fin {
				return msgOp, buf, nil
			}
		default:
			return 0, nil, fmt.Errorf("ws: unsupported opcode %d", op)
		}
	}
}

func (c *Conn) readFrame() (fin bool, opcode byte, payload []byte, err error) {
	var hdr [2]byte
	if _, err := io.ReadFull(c.br, hdr[:]); err != nil {
		return false, 0, nil, err
	}
	fin = (hdr[0] & 0x80) != 0
	opcode = hdr[0] & 0x0F
	masked := (hdr[1] & 0x80) != 0
	if !masked {
		return false, 0, nil, errors.New("ws: client frame must be masked")
	}

	length := int64(hdr[1] & 0x7F)
	switch length {
	case 126:
		var ext [2]byte
		if _, err := io.ReadFull(c.br, ext[:]); err != nil {
			return false, 0, nil, err
		}
		length = int64(binary.BigEndian.Uint16(ext[:]))
	case 127:
		var ext [8]byte
		if _, err := io.ReadFull(c.br, ext[:]); err != nil {
			return false, 0, nil, err
		}
		length = int64(binary.BigEndian.Uint64(ext[:]))
	}
	if length < 0 || length > int64(c.maxPayload) {
		return false, 0, nil, ErrFrameTooLarge
	}

	var maskKey [4]byte
	if _, err := io.ReadFull(c.br, maskKey[:]); err != nil {
		return false, 0, nil, err
	}

	payload = make([]byte, length)
	if length > 0 {
		if _, err := io.ReadFull(c.br, payload); err != nil {
			return false, 0, nil, err
		}
		for i := range payload {
			payload[i] ^= maskKey[i&3]
		}
	}
	return fin, opcode, payload, nil
}

// WriteText sends an unmasked RFC 6455 text frame.
func (c *Conn) WriteText(data []byte, timeout time.Duration) error {
	return c.writeFrame(OpText, data, timeout)
}

// WriteBinary sends an unmasked RFC 6455 binary frame.
func (c *Conn) WriteBinary(data []byte, timeout time.Duration) error {
	return c.writeFrame(OpBinary, data, timeout)
}

// WriteControl sends a control frame (Ping, Pong, Close; payload <= 125 bytes).
func (c *Conn) WriteControl(opcode byte, data []byte, timeout time.Duration) error {
	if len(data) > 125 {
		data = data[:125]
	}
	return c.writeFrame(opcode, data, timeout)
}

func (c *Conn) writeFrame(opcode byte, data []byte, timeout time.Duration) error {
	c.writeMu.Lock()
	defer c.writeMu.Unlock()

	c.closedMu.Lock()
	if c.closed {
		c.closedMu.Unlock()
		return ErrClosed
	}
	c.closedMu.Unlock()

	if timeout > 0 {
		_ = c.netConn.SetWriteDeadline(time.Now().Add(timeout))
	} else {
		_ = c.netConn.SetWriteDeadline(time.Time{})
	}

	var hdr [10]byte
	hdr[0] = 0x80 | (opcode & 0x0F)
	n := len(data)
	hlen := 2
	switch {
	case n < 126:
		hdr[1] = byte(n)
	case n <= 65535:
		hdr[1] = 126
		binary.BigEndian.PutUint16(hdr[2:4], uint16(n))
		hlen = 4
	default:
		hdr[1] = 127
		binary.BigEndian.PutUint64(hdr[2:10], uint64(n))
		hlen = 10
	}
	if _, err := c.netConn.Write(hdr[:hlen]); err != nil {
		return err
	}
	if n > 0 {
		if _, err := c.netConn.Write(data); err != nil {
			return err
		}
	}
	return nil
}

// Close closes the underlying TCP socket idempotently.
func (c *Conn) Close() error {
	c.closedMu.Lock()
	if c.closed {
		c.closedMu.Unlock()
		return nil
	}
	c.closed = true
	c.closedMu.Unlock()
	return c.netConn.Close()
}

func computeAcceptKey(key string) string {
	h := sha1.New()
	h.Write([]byte(key + wsGUID))
	return base64.StdEncoding.EncodeToString(h.Sum(nil))
}

func headerContainsToken(header, token string) bool {
	for _, part := range strings.Split(header, ",") {
		if strings.EqualFold(strings.TrimSpace(part), token) {
			return true
		}
	}
	return false
}
