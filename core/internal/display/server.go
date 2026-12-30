package display

import (
	"encoding/binary"
	"errors"
	"io"
	"log"
	"net"
	"sync"
	"sync/atomic"
	"time"
)

const (
	StreamVersion = 1
	FlagKeyframe  = 1 << 0
	FlagConfig    = 1 << 1
	FlagReset     = 1 << 2
	HeaderBytes   = 16
	MaxPayload    = 4 * 1024 * 1024 // 4 MiB safety cap per H.264 frame
)

// Frame is a single binary H.264 packet routed over the dedicated display port (8767).
type Frame struct {
	Seq     uint32
	PTSMs   uint32
	Flags   uint8
	Payload []byte
}

func EncodeFrame(f Frame) ([]byte, error) {
	if len(f.Payload) > MaxPayload {
		return nil, errors.New("frame payload exceeds max size")
	}
	buf := make([]byte, HeaderBytes+len(f.Payload))
	buf[0] = 'D'
	buf[1] = 'P'
	buf[2] = StreamVersion
	buf[3] = f.Flags
	binary.BigEndian.PutUint32(buf[4:8], f.Seq)
	binary.BigEndian.PutUint32(buf[8:12], f.PTSMs)
	binary.BigEndian.PutUint32(buf[12:16], uint32(len(f.Payload)))
	copy(buf[HeaderBytes:], f.Payload)
	return buf, nil
}

func DecodeHeader(hdr [HeaderBytes]byte) (flags uint8, seq, ptsMs, length uint32, err error) {
	if hdr[0] != 'D' || hdr[1] != 'P' || hdr[2] != StreamVersion {
		return 0, 0, 0, 0, errors.New("invalid display stream magic/version")
	}
	flags = hdr[3]
	seq = binary.BigEndian.Uint32(hdr[4:8])
	ptsMs = binary.BigEndian.Uint32(hdr[8:12])
	length = binary.BigEndian.Uint32(hdr[12:16])
	if length > MaxPayload {
		return 0, 0, 0, 0, errors.New("display payload exceeds limit")
	}
	return flags, seq, ptsMs, length, nil
}

type Stats struct {
	Listening      bool   `json:"listening"`
	Port           int    `json:"port"`
	Clients        int    `json:"clients"`
	Mode           string `json:"mode"`   // idle | mirror | window | extended_blocked
	Source         string `json:"source"` // display/window label
	Quality        string `json:"quality"`
	FramesSent     int64  `json:"framesSent"`
	FramesDropped  int64  `json:"framesDropped"`
	BytesSent      int64  `json:"bytesSent"`
	VirtualBlocked bool   `json:"virtualDisplayBlocked"`
	Note           string `json:"note"`
}

// Server hosts a loopback-only TCP binary stream (127.0.0.1:8767) forwarded via serial-scoped `adb reverse`.
// Keeps high-bandwidth video strictly isolated from the JSON control WebSocket (:8765).
type Server struct {
	mu      sync.RWMutex
	port    int
	ln      net.Listener
	clients map[net.Conn]chan []byte
	seq     atomic.Uint32
	sent    atomic.Int64
	dropped atomic.Int64
	bytes   atomic.Int64
	mode    string
	source  string
	quality string
	stopCh  chan struct{}
}

func NewServer(port int) *Server {
	return &Server{
		port:    port,
		clients: make(map[net.Conn]chan []byte),
		mode:    "idle",
		quality: "balanced",
		stopCh:  make(chan struct{}),
	}
}

func (s *Server) Start() error {
	ln, err := net.Listen("tcp", "127.0.0.1:"+itoa(s.port))
	if err != nil {
		return err
	}
	s.mu.Lock()
	s.ln = ln
	s.mu.Unlock()
	go s.acceptLoop(ln)
	return nil
}

func (s *Server) acceptLoop(ln net.Listener) {
	for {
		conn, err := ln.Accept()
		if err != nil {
			select {
			case <-s.stopCh:
				return
			default:
				log.Printf("display stream accept err: %v", err)
				return
			}
		}
		if tc, ok := conn.(*net.TCPConn); ok {
			_ = tc.SetNoDelay(true)
		}
		ch := make(chan []byte, 4) // Tight bounded queue — drops obsolete frames to prevent latency buildup!
		s.mu.Lock()
		s.clients[conn] = ch
		s.mu.Unlock()
		go s.writeLoop(conn, ch)
	}
}

func (s *Server) writeLoop(conn net.Conn, ch chan []byte) {
	defer func() {
		s.mu.Lock()
		delete(s.clients, conn)
		s.mu.Unlock()
		_ = conn.Close()
	}()
	// Drain any unexpected client bytes without blocking writes
	go func() {
		_, _ = io.Copy(io.Discard, conn)
	}()
	for raw := range ch {
		_ = conn.SetWriteDeadline(time.Now().Add(2 * time.Second))
		if _, err := conn.Write(raw); err != nil {
			return
		}
		s.sent.Add(1)
		s.bytes.Add(int64(len(raw)))
	}
}

func (s *Server) Broadcast(flags uint8, ptsMs uint32, payload []byte) error {
	seq := s.seq.Add(1)
	raw, err := EncodeFrame(Frame{Seq: seq, PTSMs: ptsMs, Flags: flags, Payload: payload})
	if err != nil {
		return err
	}
	s.mu.RLock()
	for _, ch := range s.clients {
		select {
		case ch <- raw:
		default:
			// Drop oldest frame for non-blocking low-latency playback
			s.dropped.Add(1)
		}
	}
	s.mu.RUnlock()
	return nil
}

func (s *Server) SetState(mode, source, quality string) {
	s.mu.Lock()
	if mode != "" {
		s.mode = mode
	}
	if source != "" {
		s.source = source
	}
	if quality != "" {
		s.quality = quality
	}
	s.mu.Unlock()
}

func (s *Server) Stats() Stats {
	s.mu.RLock()
	defer s.mu.RUnlock()
	return Stats{
		Listening:      s.ln != nil,
		Port:           s.port,
		Clients:        len(s.clients),
		Mode:           s.mode,
		Source:         s.source,
		Quality:        s.quality,
		FramesSent:     s.sent.Load(),
		FramesDropped:  s.dropped.Load(),
		BytesSent:      s.bytes.Load(),
		VirtualBlocked: true,
		Note:           "CGVirtualDisplay returns isOnline=0/isActive=0 on unsigned macOS 26.5.2 CLI; ScreenCaptureKit Mirror & Window modes supported after Screen Recording grant.",
	}
}

func (s *Server) Close() {
	select {
	case <-s.stopCh:
	default:
		close(s.stopCh)
	}
	s.mu.Lock()
	if s.ln != nil {
		_ = s.ln.Close()
		s.ln = nil
	}
	for c, ch := range s.clients {
		close(ch)
		_ = c.Close()
	}
	s.clients = make(map[net.Conn]chan []byte)
	s.mu.Unlock()
}

func itoa(n int) string {
	if n == 0 {
		return "0"
	}
	var buf [12]byte
	i := len(buf)
	for n > 0 {
		i--
		buf[i] = byte('0' + n%10)
		n /= 10
	}
	return string(buf[i:])
}
