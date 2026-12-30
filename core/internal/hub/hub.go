package hub

import (
	"crypto/rand"
	"encoding/base64"
	"encoding/hex"
	"encoding/json"
	"fmt"
	"io"
	"log"
	"net/http"
	"sort"
	"sync"
	"sync/atomic"
	"time"

	"dockpanel/core/internal/actions"
	"dockpanel/core/internal/adb"
	"dockpanel/core/internal/ambient"
	"dockpanel/core/internal/assets"
	"dockpanel/core/internal/control"
	"dockpanel/core/internal/dashboard"
	"dockpanel/core/internal/display"
	"dockpanel/core/internal/media"
	"dockpanel/core/internal/metrics"
	"dockpanel/core/internal/profiles"
	"dockpanel/core/internal/protocol"
	"dockpanel/core/internal/utilities"
	"dockpanel/core/internal/ws"
)

const (
	CoreVersion         = "0.8.0"
	HeartbeatInterval   = 2 * time.Second
	HeartbeatTimeout    = 7 * time.Second
	PriorityQueueSize   = 64
	TelemetryQueueSize  = 16
	DedupWindowSize     = 512
	MaxEventLogEntries  = 120
	MaxRTTSamples       = 100
)

type EventEntry struct {
	TS      int64  `json:"ts"`
	Dir     string `json:"dir"`
	Type    string `json:"type"`
	Summary string `json:"summary"`
}

type RTTStats struct {
	Samples int     `json:"samples"`
	LastMs  float64 `json:"lastMs"`
	MinMs   float64 `json:"minMs"`
	P50Ms   float64 `json:"p50Ms"`
	P95Ms   float64 `json:"p95Ms"`
	P99Ms   float64 `json:"p99Ms"`
	AvgMs   float64 `json:"avgMs"`
	MaxMs   float64 `json:"maxMs"`
}

type TouchpadStats struct {
	EventsReceived int64   `json:"eventsReceived"`
	LastProcUs     int64   `json:"lastProcUs"`
	PermErrors     int64   `json:"permErrors"`
}

type ClientSnapshot struct {
	SessionID    string                       `json:"sessionId"`
	RemoteAddr   string                       `json:"remoteAddr"`
	ConnectedAt  int64                        `json:"connectedAt"`
	LastSeenTS   int64                        `json:"lastSeenTs"`
	Hello        protocol.HelloPayload        `json:"hello"`
	DeviceStatus protocol.DeviceStatusPayload `json:"deviceStatus"`
}

type Snapshot struct {
	CoreVersion      string                     `json:"coreVersion"`
	ProtocolVersion  int                        `json:"protocolVersion"`
	WSPort           int                        `json:"wsPort"`
	APIPort          int                        `json:"apiPort"`
	StartedAt        int64                      `json:"startedAt"`
	UptimeSec        int64                      `json:"uptimeSec"`
	Host             metrics.HostInfo           `json:"host"`
	ADB              adb.Status                 `json:"adb"`
	Connected        bool                       `json:"connected"`
	ConnectedClients int                        `json:"connectedClients"`
	Client           *ClientSnapshot            `json:"client,omitempty"`
	RTT              RTTStats                   `json:"rtt"`
	Touchpad         TouchpadStats              `json:"touchpad"`
	DroppedTelemetry int64                      `json:"droppedTelemetry"`
	DedupedActions   int64                      `json:"dedupedActions"`
	Dashboard        dashboard.Config           `json:"dashboard"`
	LastConfigAck    *protocol.ConfigAckPayload `json:"lastConfigAck,omitempty"`
	ControlState     actions.ControlState       `json:"controlState"`
	Events           []EventEntry               `json:"events"`
}

type clientConn struct {
	sessionID    string
	conn         *ws.Conn
	priorityCh   chan []byte
	telemetryCh  chan []byte
	done         chan struct{}
	closeOnce    sync.Once
	connectedAt  time.Time
	lastSeenUnix atomic.Int64

	mu           sync.Mutex
	hello        protocol.HelloPayload
	deviceStatus protocol.DeviceStatusPayload
	dedupOrder   []string
	dedupSet     map[string]struct{}
	droppedTel   atomic.Int64
	dedupedAct   atomic.Int64
	subTopics    []string
	subMaxPts    int
}

func newClientConn(conn *ws.Conn, sessionID string) *clientConn {
	c := &clientConn{
		sessionID:   sessionID,
		conn:        conn,
		priorityCh:  make(chan []byte, PriorityQueueSize),
		telemetryCh: make(chan []byte, TelemetryQueueSize),
		done:        make(chan struct{}),
		connectedAt: time.Now(),
		dedupSet:    make(map[string]struct{}, DedupWindowSize),
	}
	c.lastSeenUnix.Store(time.Now().UnixMilli())
	return c
}

func (c *clientConn) close() {
	c.closeOnce.Do(func() {
		close(c.done)
		_ = c.conn.Close()
	})
}

func (c *clientConn) enqueuePriority(msg []byte) bool {
	select {
	case c.priorityCh <- msg:
		return true
	case <-c.done:
		return false
	default:
		return false
	}
}

func (c *clientConn) enqueueTelemetry(msg []byte) bool {
	select {
	case c.telemetryCh <- msg:
		return true
	case <-c.done:
		return false
	default:
		// Drop oldest telemetry frame instead of blocking or accumulating.
		select {
		case <-c.telemetryCh:
			c.droppedTel.Add(1)
		default:
		}
		select {
		case c.telemetryCh <- msg:
			return true
		default:
			c.droppedTel.Add(1)
			return false
		}
	}
}

func (c *clientConn) checkAndRecordActionID(id string) bool {
	c.mu.Lock()
	defer c.mu.Unlock()
	if _, exists := c.dedupSet[id]; exists {
		c.dedupedAct.Add(1)
		return true
	}
	c.dedupSet[id] = struct{}{}
	c.dedupOrder = append(c.dedupOrder, id)
	if len(c.dedupOrder) > DedupWindowSize {
		old := c.dedupOrder[0]
		c.dedupOrder = c.dedupOrder[1:]
		delete(c.dedupSet, old)
	}
	return false
}

// Hub coordinates WebSocket clients, protocol negotiation, heartbeats, RTT probes,
// bounded queues, action dispatch, and Studio control API queries.
type Hub struct {
	wsPort    int
	apiPort   int
	startedAt time.Time
	host      metrics.HostInfo
	adbMgr    *adb.Manager

	mu            sync.RWMutex
	active        *clientConn
	events        []EventEntry
	rttSamples    []float64
	lastRttMs     float64
	droppedTotal  int64
	dedupedTotal  int64
	dashCfg       dashboard.Config
	dashCfgPath   string
	lastConfigAck *protocol.ConfigAckPayload
	metricsEng    *metrics.Engine
	actionsEng    *actions.Engine
	profilesStore *profiles.Store
	assetsMgr     *assets.Manager
	ambientMgr    *ambient.Manager
	utilitiesMgr  *utilities.Manager
	displaySrv    *display.Server
	tpEvents      atomic.Int64
	tpLastProcUs  atomic.Int64
	tpPermErrors  atomic.Int64
	seq           atomic.Int64
	reqSeq        atomic.Int64
	onShutdownReq func()
}

func New(wsPort, apiPort int, adbMgr *adb.Manager) *Hub {
	cfgPath := dashboard.DefaultPath()
	cfg, err := dashboard.Load(cfgPath)
	if err != nil {
		log.Printf("dashboard config load warning: %v", err)
	}
	host := metrics.CollectStatic()
	h := &Hub{
		wsPort:        wsPort,
		apiPort:       apiPort,
		startedAt:     time.Now(),
		host:          host,
		adbMgr:        adbMgr,
		dashCfg:       cfg,
		dashCfgPath:   cfgPath,
		profilesStore: profiles.NewStore(profiles.DefaultPath()),
		assetsMgr:     assets.NewManager(assets.DefaultDir()),
		ambientMgr:    ambient.NewManager(ambient.DefaultPath()),
		utilitiesMgr:  utilities.NewManager(utilities.DefaultPath()),
		displaySrv:    display.NewServer(8767),
		events:        make([]EventEntry, 0, MaxEventLogEntries),
	}
	if err := h.displaySrv.Start(); err != nil {
		log.Printf("display stream server (:8767) warning: %v", err)
	} else {
		log.Printf("DockPanel Display binary stream listening on tcp://127.0.0.1:8767")
	}
	h.actionsEng = actions.NewEngine(
		func(pageID string) {
			h.mu.RLock()
			c := h.active
			h.mu.RUnlock()
			if c != nil {
				if raw, err := protocol.Encode(protocol.TypeNavigate, h.nextReqID("nav"), "", protocol.NavigatePayload{PageID: pageID}); err == nil {
					c.enqueuePriority(raw)
				}
			}
		},
		func() { h.pushControlState() },
	)
	h.metricsEng = metrics.NewEngine(metrics.StaticHostRef{
		PerfCores:    host.PerfCores,
		EffCores:     host.EffCores,
		BootTimeUnix: host.BootTimeUnix,
	}, func(_ metrics.Snapshot) {
		h.pushMetricsToActive()
		h.pushControlState()
	})
	h.metricsEng.Start()
	return h
}

func (h *Hub) pushControlState() {
	h.mu.RLock()
	c := h.active
	h.mu.RUnlock()
	if c == nil || h.actionsEng == nil {
		return
	}
	st := h.actionsEng.GetControlState()
	if raw, err := protocol.Encode(protocol.TypeControlState, h.nextReqID("ctl"), "", st); err == nil {
		c.enqueueTelemetry(raw)
	}
}

func (h *Hub) StopMetrics() {
	if h.metricsEng != nil {
		h.metricsEng.Stop()
	}
}

func (h *Hub) pushMetricsToActive() {
	h.mu.RLock()
	c := h.active
	h.mu.RUnlock()
	if c == nil || h.metricsEng == nil {
		return
	}
	c.mu.Lock()
	topics := append([]string(nil), c.subTopics...)
	maxPts := c.subMaxPts
	c.mu.Unlock()
	if len(topics) == 1 && topics[0] == "none" {
		return
	}
	if maxPts <= 0 {
		maxPts = 36
	}
	snap := h.metricsEng.Snapshot(topics, maxPts)
	if raw, err := protocol.Encode(protocol.TypeMetricsFrame, h.nextReqID("met"), "", snap); err == nil {
		c.enqueueTelemetry(raw)
	}
}

func (h *Hub) SetShutdownCallback(fn func()) {
	h.mu.Lock()
	h.onShutdownReq = fn
	h.mu.Unlock()
}

func (h *Hub) nextReqID(prefix string) string {
	return fmt.Sprintf("%s-%d", prefix, h.reqSeq.Add(1))
}

func (h *Hub) logEvent(dir, typ, summary string) {
	entry := EventEntry{
		TS:      time.Now().UnixMilli(),
		Dir:     dir,
		Type:    typ,
		Summary: summary,
	}
	h.mu.Lock()
	if len(h.events) >= MaxEventLogEntries {
		copy(h.events, h.events[1:])
		h.events[len(h.events)-1] = entry
	} else {
		h.events = append(h.events, entry)
	}
	h.mu.Unlock()
}

func (h *Hub) recordRTT(ms float64) {
	if ms < 0 {
		return
	}
	h.mu.Lock()
	h.lastRttMs = ms
	if len(h.rttSamples) >= MaxRTTSamples {
		copy(h.rttSamples, h.rttSamples[1:])
		h.rttSamples[len(h.rttSamples)-1] = ms
	} else {
		h.rttSamples = append(h.rttSamples, ms)
	}
	h.mu.Unlock()
}

func (h *Hub) computeRTTStatsLocked() RTTStats {
	n := len(h.rttSamples)
	if n == 0 {
		return RTTStats{}
	}
	sorted := make([]float64, n)
	copy(sorted, h.rttSamples)
	sort.Float64s(sorted)
	sum := 0.0
	for _, v := range sorted {
		sum += v
	}
	pct := func(p float64) float64 {
		idx := int(p * float64(n-1))
		if idx < 0 {
			idx = 0
		}
		if idx >= n {
			idx = n - 1
		}
		return sorted[idx]
	}
	return RTTStats{
		Samples: n,
		LastMs:  h.lastRttMs,
		MinMs:   sorted[0],
		P50Ms:   pct(0.50),
		P95Ms:   pct(0.95),
		P99Ms:   pct(0.99),
		AvgMs:   sum / float64(n),
		MaxMs:   sorted[n-1],
	}
}

// ServeWS handles incoming WebSocket connections on /ws.
func (h *Hub) ServeWS(w http.ResponseWriter, r *http.Request) {
	// Reject unexpected browser cross-origin requests on loopback WebSocket.
	if orig := r.Header.Get("Origin"); orig != "" {
		http.Error(w, "Cross-origin WebSocket rejected", http.StatusForbidden)
		return
	}
	conn, err := ws.Upgrade(w, r, protocol.MaxJSONFrameSize)
	if err != nil {
		http.Error(w, err.Error(), http.StatusBadRequest)
		return
	}
	sid := randomSessionID()
	client := newClientConn(conn, sid)
	h.logEvent("sys", "ws_connect", fmt.Sprintf("Incoming connection %s (%s)", sid[:8], conn.RemoteAddr()))

	// Require hello within 5 seconds.
	_ = conn.SetReadDeadline(time.Now().Add(5 * time.Second))
	_, data, err := conn.ReadMessage()
	if err != nil {
		h.logEvent("sys", "ws_handshake_err", err.Error())
		client.close()
		return
	}
	env, err := protocol.Decode(data)
	if err != nil {
		h.sendImmediateError(conn, "", "INVALID_HELLO", err.Error(), true)
		h.logEvent("in", "error", err.Error())
		client.close()
		return
	}
	if env.Type != protocol.TypeHello {
		h.sendImmediateError(conn, env.ID, "EXPECTED_HELLO", "First message must be hello", true)
		client.close()
		return
	}
	hello, err := protocol.DecodePayload[protocol.HelloPayload](env)
	if err != nil {
		h.sendImmediateError(conn, env.ID, "INVALID_HELLO_PAYLOAD", err.Error(), true)
		client.close()
		return
	}
	if hello.ProtocolVersion != protocol.Version {
		ackPayload := protocol.HelloAckPayload{
			Accepted:        false,
			ProtocolVersion: protocol.Version,
			ServerVersion:   CoreVersion,
			Reason:          fmt.Sprintf("Unsupported client protocol version %d", hello.ProtocolVersion),
		}
		if raw, e := protocol.Encode(protocol.TypeHelloAck, h.nextReqID("srv"), env.ID, ackPayload); e == nil {
			_ = conn.WriteText(raw, 2*time.Second)
		}
		client.close()
		return
	}

	client.mu.Lock()
	client.hello = hello
	client.mu.Unlock()

	h.mu.Lock()
	old := h.active
	h.active = client
	h.mu.Unlock()
	if old != nil {
		h.logEvent("sys", "ws_replaced", "Replacing previous client session "+old.sessionID[:8])
		old.close()
	}

	ackPayload := protocol.HelloAckPayload{
		Accepted:            true,
		ProtocolVersion:     protocol.Version,
		ServerVersion:       CoreVersion,
		HostName:            h.host.HostName,
		HostModel:           h.host.HostModel,
		HostOS:              h.host.HostOS,
		HeartbeatIntervalMs: int(HeartbeatInterval.Milliseconds()),
		HeartbeatTimeoutMs:  int(HeartbeatTimeout.Milliseconds()),
		Capabilities:        []string{"status", "ping", "echo", "action_stub"},
		SessionID:           sid,
	}
	ackBytes, _ := protocol.Encode(protocol.TypeHelloAck, h.nextReqID("srv"), env.ID, ackPayload)
	if err := conn.WriteText(ackBytes, 2*time.Second); err != nil {
		client.close()
		return
	}
	h.logEvent("in", "hello", fmt.Sprintf("%s (%s, API %d, %dx%d@%ddpi, %s)", hello.Model, hello.ABI, hello.SDKInt, hello.ScreenWidth, hello.ScreenHeight, hello.DensityDpi, hello.GLESRenderer))
	h.logEvent("out", "hello_ack", fmt.Sprintf("Accepted session %s", sid[:8]))

	go h.writeLoop(client)
	go h.heartbeatLoop(client)
	h.sendHostStatus(client, "Connected to "+h.host.HostName)
	h.sendCurrentConfig(client)
	h.pushMetricsToActive()
	h.pushControlState()
	h.readLoop(client)

	// Cleanup: guarantee held mouse buttons are released on disconnect!
	_ = control.MouseButton(0, false)
	_ = control.MouseButton(1, false)
	client.close()
	h.mu.Lock()
	h.droppedTotal += client.droppedTel.Load()
	h.dedupedTotal += client.dedupedAct.Load()
	if h.active == client {
		h.active = nil
	}
	h.mu.Unlock()
	h.logEvent("sys", "ws_disconnect", fmt.Sprintf("Session %s closed", sid[:8]))
}

func (h *Hub) writeLoop(c *clientConn) {
	for {
		// Strictly prioritize control/action messages over telemetry frames.
		select {
		case <-c.done:
			return
		case msg := <-c.priorityCh:
			if err := c.conn.WriteText(msg, 3*time.Second); err != nil {
				c.close()
				return
			}
			continue
		default:
		}
		select {
		case <-c.done:
			return
		case msg := <-c.priorityCh:
			if err := c.conn.WriteText(msg, 3*time.Second); err != nil {
				c.close()
				return
			}
		case msg := <-c.telemetryCh:
			if err := c.conn.WriteText(msg, 3*time.Second); err != nil {
				c.close()
				return
			}
		}
	}
}

func (h *Hub) heartbeatLoop(c *clientConn) {
	ticker := time.NewTicker(HeartbeatInterval)
	defer ticker.Stop()
	for {
		select {
		case <-c.done:
			return
		case <-ticker.C:
			lastSeen := time.UnixMilli(c.lastSeenUnix.Load())
			if time.Since(lastSeen) > HeartbeatTimeout {
				h.logEvent("sys", "heartbeat_timeout", fmt.Sprintf("Session %s timed out", c.sessionID[:8]))
				c.close()
				return
			}
			h.sendPing(c)
			h.sendHostStatus(c, "")
		}
	}
}

func (h *Hub) readLoop(c *clientConn) {
	for {
		_ = c.conn.SetReadDeadline(time.Now().Add(HeartbeatTimeout))
		op, data, err := c.conn.ReadMessage()
		if err != nil {
			return
		}
		c.lastSeenUnix.Store(time.Now().UnixMilli())
		if op != ws.OpText {
			continue
		}
		env, err := protocol.Decode(data)
		if err != nil {
			h.sendError(c, "", "BAD_MESSAGE", err.Error(), false)
			h.logEvent("in", "bad_message", err.Error())
			continue
		}
		h.handleEnvelope(c, env)
	}
}

func (h *Hub) handleEnvelope(c *clientConn, env protocol.Envelope) {
	switch env.Type {
	case protocol.TypePing:
		p, err := protocol.DecodePayload[protocol.PingPayload](env)
		if err != nil {
			return
		}
		pong := protocol.PongPayload{
			Seq:               p.Seq,
			ClientMonotonicNs: p.ClientMonotonicNs,
			ServerTS:          time.Now().UnixMilli(),
		}
		if raw, e := protocol.Encode(protocol.TypePong, h.nextReqID("srv"), env.ID, pong); e == nil {
			c.enqueuePriority(raw)
		}

	case protocol.TypePong:
		p, err := protocol.DecodePayload[protocol.PongPayload](env)
		if err != nil || p.ClientMonotonicNs <= 0 {
			return
		}
		rttMs := float64(time.Now().UnixNano()-p.ClientMonotonicNs) / 1e6
		h.recordRTT(rttMs)

	case protocol.TypeDeviceStatus:
		st, err := protocol.DecodePayload[protocol.DeviceStatusPayload](env)
		if err != nil {
			return
		}
		c.mu.Lock()
		c.deviceStatus = st
		c.mu.Unlock()
		if st.LastRttMs > 0 {
			h.recordRTT(st.LastRttMs)
		}

	case protocol.TypeTouchpadEvent:
		t0 := time.Now()
		tp, err := protocol.DecodePayload[protocol.TouchpadEventPayload](env)
		if err != nil {
			return
		}
		var opErr error
		switch tp.Kind {
		case "move":
			opErr = control.MouseMoveRel(tp.DX, tp.DY)
		case "scroll":
			opErr = control.MouseScroll(tp.DX, tp.DY)
		case "btn_down":
			opErr = control.MouseButton(tp.Button, true)
		case "btn_up":
			opErr = control.MouseButton(tp.Button, false)
		case "click":
			opErr = control.MouseClick(tp.Button, tp.Count)
		case "cancel":
			_ = control.MouseButton(0, false)
			_ = control.MouseButton(1, false)
		}
		h.tpEvents.Add(1)
		h.tpLastProcUs.Store(time.Since(t0).Microseconds())
		if opErr == control.ErrPermissionRequired {
			h.tpPermErrors.Add(1)
			h.sendError(c, env.ID, "PERMISSION_REQUIRED", "Enable Accessibility for DockPanel in System Settings", false)
		}

	case protocol.TypeAction:
		start := time.Now()
		act, err := protocol.DecodePayload[protocol.ActionPayload](env)
		if err != nil {
			h.sendError(c, env.ID, "INVALID_ACTION", err.Error(), false)
			return
		}
		if c.checkAndRecordActionID(env.ID) {
			res := protocol.ActionResultPayload{
				ActionID:   act.ActionID,
				OK:         true,
				Status:     "completed",
				Message:    "Duplicate action ignored",
				Deduped:    true,
				DurationMs: time.Since(start).Milliseconds(),
			}
			if raw, e := protocol.Encode(protocol.TypeActionResult, h.nextReqID("srv"), env.ID, res); e == nil {
				c.enqueuePriority(raw)
			}
			h.logEvent("in", "action_dedup", act.ActionID+" ("+env.ID+")")
			return
		}
		ar := h.actionsEng.Execute(env.ID, act.ActionID, act.Params)
		res := protocol.ActionResultPayload{
			ActionID:   ar.ActionID,
			OK:         ar.OK,
			Status:     ar.Status,
			Message:    ar.Message,
			Deduped:    false,
			DurationMs: ar.DurationMs,
		}
		if raw, e := protocol.Encode(protocol.TypeActionResult, h.nextReqID("srv"), env.ID, res); e == nil {
			c.enqueuePriority(raw)
		}
		h.logEvent("in", "action", fmt.Sprintf("%s -> %s (%s)", act.ActionID, ar.Status, ar.Message))

	case protocol.TypeConfigAck:
		ack, err := protocol.DecodePayload[protocol.ConfigAckPayload](env)
		if err != nil {
			return
		}
		h.mu.Lock()
		cp := ack
		h.lastConfigAck = &cp
		h.mu.Unlock()
		h.logEvent("in", "config_ack", fmt.Sprintf("rev=%d ok=%v rolledBack=%v apply=%dms %s", ack.Revision, ack.OK, ack.RollBack, ack.ApplyMs, ack.Error))

	case protocol.TypeMetricsSubscribe:
		sub, err := protocol.DecodePayload[protocol.MetricsSubscribePayload](env)
		if err != nil {
			return
		}
		c.mu.Lock()
		c.subTopics = sub.Topics
		c.subMaxPts = sub.MaxPoints
		c.mu.Unlock()
		h.logEvent("in", "metrics_subscribe", fmt.Sprintf("topics=%v maxPts=%d", sub.Topics, sub.MaxPoints))
		h.pushMetricsToActive()

	case protocol.TypeScreensaverState:
		var st ambient.State
		if err := json.Unmarshal(env.Payload, &st); err == nil {
			st.MacIdleSec = control.MacIdleSeconds()
			h.ambientMgr.UpdateState(st)
		}

	case protocol.TypeAck:
		// Recorded quietly.

	default:
		h.sendError(c, env.ID, "UNKNOWN_TYPE", "Unsupported message type: "+env.Type, false)
		h.logEvent("in", "unknown", env.Type)
	}
}

func (h *Hub) dispatchTestAction(c *clientConn, act protocol.ActionPayload) (bool, string) {
	switch act.ActionID {
	case "dockpanel.test.ping_mac":
		h.sendHostStatus(c, "Ack from Mac mini M4")
		return true, fmt.Sprintf("Mac mini (%s) received ping", h.host.HostModel)
	case "dockpanel.test.echo":
		msg := act.Params["text"]
		if msg == "" {
			msg = "hello"
		}
		return true, "Echo: " + msg
	default:
		return false, "Action not registered in Session 1: " + act.ActionID
	}
}

func (h *Hub) sendPing(c *clientConn) {
	p := protocol.PingPayload{
		Seq:               h.seq.Add(1),
		ClientMonotonicNs: time.Now().UnixNano(),
	}
	if raw, err := protocol.Encode(protocol.TypePing, h.nextReqID("ping"), "", p); err == nil {
		c.enqueuePriority(raw)
	}
}

func (h *Hub) sendHostStatus(c *clientConn, note string) {
	adbSt := adb.Status{State: "disabled"}
	if h.adbMgr != nil {
		adbSt = h.adbMgr.GetStatus()
	}
	h.mu.RLock()
	lastRtt := h.lastRttMs
	h.mu.RUnlock()

	st := protocol.HostStatusPayload{
		HostName:         h.host.HostName,
		HostModel:        h.host.HostModel,
		HostOS:           h.host.HostOS,
		CPUCount:         h.host.CPUCount,
		PerfCores:        h.host.PerfCores,
		EffCores:         h.host.EffCores,
		MemTotalBytes:    h.host.MemTotalBytes,
		UptimeSec:        h.host.UptimeSec(),
		CoreVersion:      CoreVersion,
		ConnectedClients: 1,
		ADBSerial:        adbSt.TargetSerial,
		ADBState:         adbSt.State,
		LastRttMs:        lastRtt,
		Note:             note,
		Seq:              h.seq.Add(1),
	}
	if raw, err := protocol.Encode(protocol.TypeHostStatus, h.nextReqID("stat"), "", st); err == nil {
		c.enqueueTelemetry(raw)
	}
}

func (h *Hub) sendError(c *clientConn, replyTo, code, message string, fatal bool) {
	ep := protocol.ErrorPayload{Code: code, Message: message, Fatal: fatal}
	if raw, err := protocol.Encode(protocol.TypeError, h.nextReqID("err"), replyTo, ep); err == nil {
		c.enqueuePriority(raw)
	}
}

func (h *Hub) sendImmediateError(conn *ws.Conn, replyTo, code, message string, fatal bool) {
	ep := protocol.ErrorPayload{Code: code, Message: message, Fatal: fatal}
	if raw, err := protocol.Encode(protocol.TypeError, h.nextReqID("err"), replyTo, ep); err == nil {
		_ = conn.WriteText(raw, 2*time.Second)
	}
}

// GetSnapshot returns a JSON-friendly snapshot for DockPanel Studio and tests.
func (h *Hub) GetSnapshot() Snapshot {
	adbSt := adb.Status{State: "disabled"}
	if h.adbMgr != nil {
		adbSt = h.adbMgr.GetStatus()
	}

	h.mu.RLock()
	active := h.active
	events := make([]EventEntry, len(h.events))
	copy(events, h.events)
	rtt := h.computeRTTStatsLocked()
	dropped := h.droppedTotal
	deduped := h.dedupedTotal
	h.mu.RUnlock()

	snap := Snapshot{
		CoreVersion:      CoreVersion,
		ProtocolVersion:  protocol.Version,
		WSPort:           h.wsPort,
		APIPort:          h.apiPort,
		StartedAt:        h.startedAt.UnixMilli(),
		UptimeSec:        int64(time.Since(h.startedAt).Seconds()),
		Host:             h.host,
		ADB:              adbSt,
		Connected:        active != nil,
		RTT:              rtt,
		Touchpad: TouchpadStats{
			EventsReceived: h.tpEvents.Load(),
			LastProcUs:     h.tpLastProcUs.Load(),
			PermErrors:     h.tpPermErrors.Load(),
		},
		DroppedTelemetry: dropped,
		DedupedActions:   deduped,
		Dashboard:        h.getDashConfig(),
		LastConfigAck:    h.getLastConfigAck(),
		ControlState:     h.actionsEng.GetControlState(),
		Events:           events,
	}

	if active != nil {
		active.mu.Lock()
		hello := active.hello
		devSt := active.deviceStatus
		active.mu.Unlock()
		snap.ConnectedClients = 1
		snap.DroppedTelemetry += active.droppedTel.Load()
		snap.DedupedActions += active.dedupedAct.Load()
		snap.Client = &ClientSnapshot{
			SessionID:    active.sessionID,
			RemoteAddr:   active.conn.RemoteAddr(),
			ConnectedAt:  active.connectedAt.UnixMilli(),
			LastSeenTS:   active.lastSeenUnix.Load(),
			Hello:        hello,
			DeviceStatus: devSt,
		}
	}
	return snap
}

// RegisterAPI mounts localhost HTTP control endpoints for DockPanel Studio.
func (h *Hub) RegisterAPI(mux *http.ServeMux) {
	mux.HandleFunc("/api/status", func(w http.ResponseWriter, r *http.Request) {
		writeJSON(w, http.StatusOK, h.GetSnapshot())
	})

	mux.HandleFunc("/api/ping", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodPost {
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "POST required"})
			return
		}
		h.mu.RLock()
		c := h.active
		h.mu.RUnlock()
		if c == nil {
			writeJSON(w, http.StatusConflict, map[string]any{"ok": false, "error": "No Android device connected"})
			return
		}
		h.sendPing(c)
		h.logEvent("out", "ping", "Manual ping triggered from Studio")
		writeJSON(w, http.StatusOK, map[string]any{"ok": true})
	})

	mux.HandleFunc("/api/message", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodPost {
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "POST required"})
			return
		}
		var body struct {
			Note string `json:"note"`
		}
		if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&body); err != nil {
			writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
			return
		}
		h.mu.RLock()
		c := h.active
		h.mu.RUnlock()
		if c == nil {
			writeJSON(w, http.StatusConflict, map[string]any{"ok": false, "error": "No Android device connected"})
			return
		}
		note := body.Note
		if note == "" {
			note = "Hello from DockPanel Studio"
		}
		h.sendHostStatus(c, note)
		h.logEvent("out", "host_status", note)
		writeJSON(w, http.StatusOK, map[string]any{"ok": true, "note": note})
	})

	mux.HandleFunc("/api/adb/setup", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodPost {
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "POST required"})
			return
		}
		if h.adbMgr == nil {
			writeJSON(w, http.StatusConflict, map[string]any{"ok": false, "error": "ADB manager disabled"})
			return
		}
		st := h.adbMgr.Refresh(true)
		h.logEvent("sys", "adb_setup", fmt.Sprintf("state=%s serial=%s reverse=%v", st.State, st.TargetSerial, st.ReverseActive))
		writeJSON(w, http.StatusOK, map[string]any{"ok": st.ReverseActive, "adb": st})
	})

	mux.HandleFunc("/api/adb/launch", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodPost {
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "POST required"})
			return
		}
		if h.adbMgr == nil {
			writeJSON(w, http.StatusConflict, map[string]any{"ok": false, "error": "ADB manager disabled"})
			return
		}
		if err := h.adbMgr.LaunchApp(); err != nil {
			writeJSON(w, http.StatusInternalServerError, map[string]any{"ok": false, "error": err.Error()})
			return
		}
		h.logEvent("sys", "adb_launch", "Launched "+adb.DefaultActivity)
		writeJSON(w, http.StatusOK, map[string]any{"ok": true})
	})

	mux.HandleFunc("/api/config", func(w http.ResponseWriter, r *http.Request) {
		switch r.Method {
		case http.MethodGet:
			writeJSON(w, http.StatusOK, h.getDashConfig())
		case http.MethodPost:
			var cfg dashboard.Config
			if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, protocol.MaxJSONFrameSize)).Decode(&cfg); err != nil {
				writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
				return
			}
			if err := h.applyAndSyncConfig(cfg); err != nil {
				writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
				return
			}
			writeJSON(w, http.StatusOK, map[string]any{"ok": true, "dashboard": h.getDashConfig()})
		default:
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "GET or POST required"})
		}
	})

	mux.HandleFunc("/api/config/reset", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodPost {
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "POST required"})
			return
		}
		cfg := dashboard.Default()
		cfg.Revision = h.getDashConfig().Revision + 1
		if err := h.applyAndSyncConfig(cfg); err != nil {
			writeJSON(w, http.StatusInternalServerError, map[string]any{"ok": false, "error": err.Error()})
			return
		}
		writeJSON(w, http.StatusOK, map[string]any{"ok": true, "dashboard": h.getDashConfig()})
	})

	mux.HandleFunc("/api/config/send-invalid", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodPost {
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "POST required"})
			return
		}
		h.mu.RLock()
		c := h.active
		h.mu.RUnlock()
		if c == nil {
			writeJSON(w, http.StatusConflict, map[string]any{"ok": false, "error": "No Android device connected"})
			return
		}
		bad := map[string]any{
			"schemaVersion": 99,
			"revision":      99999,
			"profileName":   "Broken Test",
			"activeThemeId": "missing",
			"activePageId":  "missing",
			"pages":         []any{},
		}
		if raw, err := protocol.Encode(protocol.TypeConfigSync, h.nextReqID("badcfg"), "", bad); err == nil {
			c.enqueuePriority(raw)
			h.logEvent("out", "config_sync_invalid", "Sent intentionally invalid config to test rollback")
		}
		writeJSON(w, http.StatusOK, map[string]any{"ok": true})
	})

	mux.HandleFunc("/api/theme", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodPost {
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "POST required"})
			return
		}
		var body struct {
			ThemeID string `json:"themeId"`
		}
		if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&body); err != nil || body.ThemeID == "" {
			writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": "themeId required"})
			return
		}
		cfg := h.getDashConfig()
		cfg.ActiveThemeID = body.ThemeID
		cfg.Revision++
		if err := h.applyAndSyncConfig(cfg); err != nil {
			writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
			return
		}
		writeJSON(w, http.StatusOK, map[string]any{"ok": true, "themeId": cfg.ActiveThemeID, "revision": cfg.Revision})
	})

	mux.HandleFunc("/api/page", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodPost {
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "POST required"})
			return
		}
		var body struct {
			PageID string `json:"pageId"`
		}
		if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&body); err != nil || body.PageID == "" {
			writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": "pageId required"})
			return
		}
		cfg := h.getDashConfig()
		cfg.ActivePageID = body.PageID
		cfg.Revision++
		if err := h.applyAndSyncConfig(cfg); err != nil {
			writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
			return
		}
		h.mu.RLock()
		c := h.active
		h.mu.RUnlock()
		if c != nil {
			if raw, err := protocol.Encode(protocol.TypeNavigate, h.nextReqID("nav"), "", protocol.NavigatePayload{PageID: body.PageID}); err == nil {
				c.enqueuePriority(raw)
			}
		}
		writeJSON(w, http.StatusOK, map[string]any{"ok": true, "pageId": cfg.ActivePageID})
	})

	mux.HandleFunc("/api/orientation", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodPost {
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "POST required"})
			return
		}
		var body struct {
			Mode string `json:"mode"`
		}
		if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&body); err != nil {
			writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
			return
		}
		cfg := h.getDashConfig()
		cfg.OrientationMode = body.Mode
		cfg.Revision++
		if err := h.applyAndSyncConfig(cfg); err != nil {
			writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
			return
		}
		writeJSON(w, http.StatusOK, map[string]any{"ok": true, "orientationMode": cfg.OrientationMode})
	})

	mux.HandleFunc("/api/options", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodPost {
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "POST required"})
			return
		}
		var body struct {
			ReducedMotion     *bool `json:"reducedMotion"`
			HapticsEnabled    *bool `json:"hapticsEnabled"`
			PreviewSampleData *bool `json:"previewSampleData"`
			CompactNav        *bool `json:"compactNav"`
			ShowDebugOverlay  *bool `json:"showDebugOverlay"`
		}
		if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&body); err != nil {
			writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
			return
		}
		cfg := h.getDashConfig()
		if body.ReducedMotion != nil {
			cfg.ReducedMotion = *body.ReducedMotion
		}
		if body.HapticsEnabled != nil {
			cfg.HapticsEnabled = *body.HapticsEnabled
		}
		if body.PreviewSampleData != nil {
			cfg.PreviewSampleData = *body.PreviewSampleData
		}
		if body.CompactNav != nil {
			cfg.Nav.Compact = *body.CompactNav
		}
		if body.ShowDebugOverlay != nil {
			cfg.Perf.ShowDebugOverlay = *body.ShowDebugOverlay
		}
		cfg.Revision++
		if err := h.applyAndSyncConfig(cfg); err != nil {
			writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
			return
		}
		writeJSON(w, http.StatusOK, map[string]any{"ok": true, "dashboard": h.getDashConfig()})
	})

	mux.HandleFunc("/api/metrics", func(w http.ResponseWriter, r *http.Request) {
		if h.metricsEng == nil {
			writeJSON(w, http.StatusServiceUnavailable, map[string]any{"ok": false, "error": "metrics engine disabled"})
			return
		}
		writeJSON(w, http.StatusOK, h.metricsEng.Snapshot(nil, 48))
	})

	mux.HandleFunc("/api/metrics/settings", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodPost {
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "POST required"})
			return
		}
		var s metrics.CollectorSettings
		if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&s); err != nil {
			writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
			return
		}
		h.metricsEng.UpdateSettings(s)
		h.pushMetricsToActive()
		writeJSON(w, http.StatusOK, map[string]any{"ok": true, "settings": h.metricsEng.GetSettings()})
	})

	mux.HandleFunc("/api/actions", func(w http.ResponseWriter, r *http.Request) {
		switch r.Method {
		case http.MethodGet:
			writeJSON(w, http.StatusOK, map[string]any{
				"actions": h.actionsEng.ListActions(),
				"macros":  h.actionsEng.ListMacros(),
				"history": h.actionsEng.History(),
				"state":   h.actionsEng.GetControlState(),
			})
		case http.MethodPost:
			var def actions.ActionDef
			if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 16384)).Decode(&def); err != nil {
				writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
				return
			}
			if err := h.actionsEng.UpsertAction(def); err != nil {
				writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
				return
			}
			writeJSON(w, http.StatusOK, map[string]any{"ok": true})
		default:
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "GET/POST required"})
		}
	})

	mux.HandleFunc("/api/actions/run", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodPost {
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "POST required"})
			return
		}
		var body struct {
			ActionID string            `json:"actionId"`
			Params   map[string]string `json:"params"`
		}
		if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 8192)).Decode(&body); err != nil || body.ActionID == "" {
			writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": "actionId required"})
			return
		}
		res := h.actionsEng.Execute(h.nextReqID("studio"), body.ActionID, body.Params)
		writeJSON(w, http.StatusOK, res)
	})

	mux.HandleFunc("/api/permissions/open-accessibility", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodPost {
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "POST required"})
			return
		}
		control.OpenAccessibilitySettings()
		writeJSON(w, http.StatusOK, map[string]any{"ok": true, "accessibilityOk": control.IsAccessibilityTrusted()})
	})

	mux.HandleFunc("/api/actions/delete", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodPost {
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "POST required"})
			return
		}
		var body struct {
			ID string `json:"id"`
		}
		if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&body); err != nil || body.ID == "" {
			writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": "id required"})
			return
		}
		if err := h.actionsEng.DeleteAction(body.ID); err != nil {
			writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
			return
		}
		writeJSON(w, http.StatusOK, map[string]any{"ok": true})
	})

	mux.HandleFunc("/api/macros", func(w http.ResponseWriter, r *http.Request) {
		switch r.Method {
		case http.MethodGet:
			writeJSON(w, http.StatusOK, map[string]any{"macros": h.actionsEng.ListMacros()})
		case http.MethodPost:
			var def actions.MacroDef
			if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 16384)).Decode(&def); err != nil {
				writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
				return
			}
			if err := h.actionsEng.UpsertMacro(def); err != nil {
				writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
				return
			}
			writeJSON(w, http.StatusOK, map[string]any{"ok": true, "macros": h.actionsEng.ListMacros()})
		default:
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "GET/POST required"})
		}
	})

	mux.HandleFunc("/api/macros/delete", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodPost {
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "POST required"})
			return
		}
		var body struct {
			ID string `json:"id"`
		}
		if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&body); err != nil || body.ID == "" {
			writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": "id required"})
			return
		}
		if err := h.actionsEng.DeleteMacro(body.ID); err != nil {
			writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
			return
		}
		writeJSON(w, http.StatusOK, map[string]any{"ok": true})
	})

	mux.HandleFunc("/api/profiles", func(w http.ResponseWriter, r *http.Request) {
		switch r.Method {
		case http.MethodGet:
			activeID, list := h.profilesStore.List()
			writeJSON(w, http.StatusOK, map[string]any{"activeId": activeID, "profiles": list})
		case http.MethodPost:
			var p profiles.Profile
			if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, protocol.MaxJSONFrameSize)).Decode(&p); err != nil {
				writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
				return
			}
			saved, err := h.profilesStore.Upsert(p)
			if err != nil {
				writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
				return
			}
			activeID, list := h.profilesStore.List()
			writeJSON(w, http.StatusOK, map[string]any{"ok": true, "profile": saved, "activeId": activeID, "profiles": list})
		default:
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "GET/POST required"})
		}
	})

	mux.HandleFunc("/api/profiles/activate", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodPost {
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "POST required"})
			return
		}
		var body struct {
			ID string `json:"id"`
		}
		if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&body); err != nil || body.ID == "" {
			writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": "id required"})
			return
		}
		p, err := h.profilesStore.SetActive(body.ID)
		if err != nil {
			writeJSON(w, http.StatusNotFound, map[string]any{"ok": false, "error": err.Error()})
			return
		}
		cfg := p.Config
		cfg.Revision = h.getDashConfig().Revision + 1
		if err := h.applyAndSyncConfig(cfg); err != nil {
			writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
			return
		}
		writeJSON(w, http.StatusOK, map[string]any{"ok": true, "activeId": p.ID, "dashboard": h.getDashConfig()})
	})

	mux.HandleFunc("/api/profiles/delete", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodPost {
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "POST required"})
			return
		}
		var body struct {
			ID string `json:"id"`
		}
		if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&body); err != nil || body.ID == "" {
			writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": "id required"})
			return
		}
		if err := h.profilesStore.Delete(body.ID); err != nil {
			writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
			return
		}
		activeID, list := h.profilesStore.List()
		writeJSON(w, http.StatusOK, map[string]any{"ok": true, "activeId": activeID, "profiles": list})
	})

	mux.HandleFunc("/api/profiles/export", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodPost {
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "POST required"})
			return
		}
		var body struct {
			ID string `json:"id"`
		}
		if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&body); err != nil || body.ID == "" {
			writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": "id required"})
			return
		}
		pkg, err := h.profilesStore.Export(body.ID)
		if err != nil {
			writeJSON(w, http.StatusNotFound, map[string]any{"ok": false, "error": err.Error()})
			return
		}
		writeJSON(w, http.StatusOK, pkg)
	})

	mux.HandleFunc("/api/profiles/import", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodPost {
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "POST required"})
			return
		}
		var pkg profiles.ExportPackage
		if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, protocol.MaxJSONFrameSize)).Decode(&pkg); err != nil {
			writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
			return
		}
		p, err := h.profilesStore.Import(pkg)
		if err != nil {
			writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
			return
		}
		activeID, list := h.profilesStore.List()
		writeJSON(w, http.StatusOK, map[string]any{"ok": true, "profile": p, "activeId": activeID, "profiles": list})
	})

	mux.HandleFunc("/api/assets", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodGet {
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "GET required"})
			return
		}
		writeJSON(w, http.StatusOK, map[string]any{"assets": h.assetsMgr.List()})
	})

	mux.HandleFunc("/api/assets/import", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodPost {
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "POST required"})
			return
		}
		var name string
		var rawBytes []byte
		ct := r.Header.Get("Content-Type")
		if len(ct) >= 16 && ct[:16] == "application/json" {
			var body struct {
				Name       string `json:"name"`
				DataBase64 string `json:"dataBase64"`
			}
			// Allow base64 overhead (~33%) above MaxAssetBytes.
			if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, int64(assets.MaxAssetBytes)*2)).Decode(&body); err != nil {
				writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
				return
			}
			b, err := base64.StdEncoding.DecodeString(body.DataBase64)
			if err != nil {
				writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": "invalid base64 payload"})
				return
			}
			name = body.Name
			rawBytes = b
		} else {
			name = r.Header.Get("X-Asset-Name")
			if name == "" {
				name = "asset.bin"
			}
			b, err := io.ReadAll(http.MaxBytesReader(w, r.Body, assets.MaxAssetBytes+1))
			if err != nil {
				writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
				return
			}
			rawBytes = b
		}
		asset, deduped, err := h.assetsMgr.Import(name, rawBytes)
		if err != nil {
			writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
			return
		}
		writeJSON(w, http.StatusOK, map[string]any{"ok": true, "asset": asset, "deduped": deduped})
	})

	mux.HandleFunc("/api/device/screenshot", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodGet {
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "GET required"})
			return
		}
		if h.adbMgr == nil {
			writeJSON(w, http.StatusConflict, map[string]any{"ok": false, "error": "ADB manager disabled"})
			return
		}
		png, err := h.adbMgr.CaptureScreenshot()
		if err != nil {
			writeJSON(w, http.StatusServiceUnavailable, map[string]any{"ok": false, "error": err.Error()})
			return
		}
		h.logEvent("sys", "adb_screenshot", fmt.Sprintf("On-demand screenshot captured (%d KB)", len(png)/1024))
		w.Header().Set("Content-Type", "image/png")
		w.Header().Set("Cache-Control", "no-store")
		w.WriteHeader(http.StatusOK)
		_, _ = w.Write(png)
	})

	mux.HandleFunc("/api/adb/restart-app", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodPost {
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "POST required"})
			return
		}
		if h.adbMgr == nil {
			writeJSON(w, http.StatusConflict, map[string]any{"ok": false, "error": "ADB manager disabled"})
			return
		}
		if err := h.adbMgr.RestartApp(); err != nil {
			writeJSON(w, http.StatusInternalServerError, map[string]any{"ok": false, "error": err.Error()})
			return
		}
		h.logEvent("sys", "adb_restart", "Restarted "+adb.DefaultPackage)
		writeJSON(w, http.StatusOK, map[string]any{"ok": true})
	})

	mux.HandleFunc("/api/screensavers", func(w http.ResponseWriter, r *http.Request) {
		st := h.ambientMgr.GetState()
		st.MacIdleSec = control.MacIdleSeconds()
		writeJSON(w, http.StatusOK, map[string]any{
			"catalog": ambient.Catalog,
			"config":  h.ambientMgr.GetConfig(),
			"state":   st,
		})
	})

	mux.HandleFunc("/api/screensavers/start", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodPost {
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "POST required"})
			return
		}
		var body struct {
			ID      string `json:"id"`
			Variant string `json:"variant"`
			Overlay string `json:"overlay"`
		}
		if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 8192)).Decode(&body); err != nil {
			writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
			return
		}
		cfg := h.ambientMgr.GetConfig()
		if body.ID != "" {
			if !ambient.IsValidID(body.ID) {
				writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": "unknown screensaver id"})
				return
			}
			cfg.ActiveID = body.ID
		}
		if body.Variant != "" {
			cfg.ActiveVariant = body.Variant
		} else if body.ID != "" {
			cfg.ActiveVariant = ambient.DefaultVariantFor(cfg.ActiveID)
		}
		if body.Overlay != "" {
			cfg.OverlayMode = body.Overlay
		}
		_ = h.ambientMgr.UpdateConfig(cfg)
		h.sendScreensaverCmd(map[string]any{
			"cmd":     "start",
			"id":      cfg.ActiveID,
			"variant": cfg.ActiveVariant,
			"overlay": cfg.OverlayMode,
			"quality": cfg.QualityProfile,
			"greeting": cfg.CustomGreeting,
			"seed":    cfg.GenArtSeed,
		})
		writeJSON(w, http.StatusOK, map[string]any{"ok": true, "id": cfg.ActiveID, "variant": cfg.ActiveVariant})
	})

	mux.HandleFunc("/api/screensavers/stop", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodPost {
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "POST required"})
			return
		}
		h.sendScreensaverCmd(map[string]any{"cmd": "stop"})
		writeJSON(w, http.StatusOK, map[string]any{"ok": true})
	})

	mux.HandleFunc("/api/screensavers/step", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodPost {
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "POST required"})
			return
		}
		var body struct {
			Dir string `json:"dir"`
		}
		_ = json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&body)
		if body.Dir != "prev" {
			body.Dir = "next"
		}
		h.sendScreensaverCmd(map[string]any{"cmd": body.Dir})
		writeJSON(w, http.StatusOK, map[string]any{"ok": true, "dir": body.Dir})
	})

	mux.HandleFunc("/api/screensavers/config", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodPost {
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "POST required"})
			return
		}
		var cfg ambient.Config
		if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 16384)).Decode(&cfg); err != nil {
			writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
			return
		}
		if err := h.ambientMgr.UpdateConfig(cfg); err != nil {
			writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
			return
		}
		h.mu.RLock()
		c := h.active
		h.mu.RUnlock()
		if c != nil {
			if raw, err := protocol.Encode(protocol.TypeScreensaverCfg, h.nextReqID("amb"), "", cfg); err == nil {
				c.enqueuePriority(raw)
			}
		}
		writeJSON(w, http.StatusOK, map[string]any{"ok": true, "config": cfg})
	})

	mux.HandleFunc("/api/utilities", func(w http.ResponseWriter, r *http.Request) {
		writeJSON(w, http.StatusOK, h.utilitiesMgr.Snapshot())
	})

	mux.HandleFunc("/api/utilities/focus", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodPost {
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "POST required"})
			return
		}
		var body struct {
			Cmd      string `json:"cmd"`
			FocusSec int    `json:"focusSec"`
		}
		if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&body); err != nil {
			writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
			return
		}
		writeJSON(w, http.StatusOK, map[string]any{"ok": true, "focus": h.utilitiesMgr.FocusCommand(body.Cmd, body.FocusSec)})
	})

	mux.HandleFunc("/api/utilities/notes", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodPost {
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "POST required"})
			return
		}
		var n utilities.Note
		if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 32768)).Decode(&n); err != nil {
			writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
			return
		}
		writeJSON(w, http.StatusOK, map[string]any{"ok": true, "note": h.utilitiesMgr.UpsertNote(n)})
	})

	mux.HandleFunc("/api/utilities/notes/delete", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodPost {
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "POST required"})
			return
		}
		var body struct {
			ID string `json:"id"`
		}
		_ = json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&body)
		writeJSON(w, http.StatusOK, map[string]any{"ok": h.utilitiesMgr.DeleteNote(body.ID)})
	})

	mux.HandleFunc("/api/utilities/reminders", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodPost {
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "POST required"})
			return
		}
		var rem utilities.Reminder
		if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 8192)).Decode(&rem); err != nil {
			writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
			return
		}
		writeJSON(w, http.StatusOK, map[string]any{"ok": true, "reminder": h.utilitiesMgr.UpsertReminder(rem)})
	})

	mux.HandleFunc("/api/utilities/reminders/delete", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodPost {
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "POST required"})
			return
		}
		var body struct {
			ID string `json:"id"`
		}
		_ = json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&body)
		writeJSON(w, http.StatusOK, map[string]any{"ok": h.utilitiesMgr.DeleteReminder(body.ID)})
	})

	mux.HandleFunc("/api/utilities/weather", func(w http.ResponseWriter, r *http.Request) {
		if r.Method == http.MethodPost {
			var body struct {
				City string  `json:"city"`
				Lat  float64 `json:"lat"`
				Lon  float64 `json:"lon"`
			}
			if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&body); err != nil {
				writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
				return
			}
			if err := h.utilitiesMgr.SetWeatherLocation(body.City, body.Lat, body.Lon); err != nil {
				writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
				return
			}
			writeJSON(w, http.StatusOK, map[string]any{"ok": true, "weather": h.utilitiesMgr.RefreshWeather(r.Context(), true)})
			return
		}
		writeJSON(w, http.StatusOK, h.utilitiesMgr.RefreshWeather(r.Context(), r.URL.Query().Get("force") == "1"))
	})

	mux.HandleFunc("/api/media", func(w http.ResponseWriter, r *http.Request) {
		writeJSON(w, http.StatusOK, media.QueryActive())
	})

	mux.HandleFunc("/api/media/cmd", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodPost {
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "POST required"})
			return
		}
		var body struct {
			Provider string `json:"provider"`
			Cmd      string `json:"cmd"`
		}
		if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&body); err != nil {
			writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
			return
		}
		if err := media.Command(body.Provider, body.Cmd); err != nil {
			writeJSON(w, http.StatusOK, map[string]any{"ok": false, "error": err.Error()})
			return
		}
		writeJSON(w, http.StatusOK, map[string]any{"ok": true, "state": media.QueryActive()})
	})

	mux.HandleFunc("/api/display", func(w http.ResponseWriter, r *http.Request) {
		writeJSON(w, http.StatusOK, h.displaySrv.Stats())
	})

	mux.HandleFunc("/api/display/state", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodPost {
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "POST required"})
			return
		}
		var body struct {
			Mode    string `json:"mode"`
			Source  string `json:"source"`
			Quality string `json:"quality"`
		}
		if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&body); err != nil {
			writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
			return
		}
		h.displaySrv.SetState(body.Mode, body.Source, body.Quality)
		writeJSON(w, http.StatusOK, map[string]any{"ok": true, "stats": h.displaySrv.Stats()})
	})

	mux.HandleFunc("/api/display/open", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodPost {
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "POST required"})
			return
		}
		var body struct {
			Action string `json:"action"` // open | close
			Width  int    `json:"width"`
			Height int    `json:"height"`
		}
		_ = json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&body)
		if body.Action == "" {
			body.Action = "open"
		}
		if body.Width <= 0 {
			body.Width = 1280
		}
		if body.Height <= 0 {
			body.Height = 720
		}
		h.mu.RLock()
		c := h.active
		h.mu.RUnlock()
		if c != nil {
			if raw, err := protocol.Encode("display_cmd", h.nextReqID("dsp"), "", body); err == nil {
				c.enqueuePriority(raw)
			}
		}
		writeJSON(w, http.StatusOK, map[string]any{"ok": true, "action": body.Action})
	})

	mux.HandleFunc("/api/permissions", func(w http.ResponseWriter, r *http.Request) {
		writeJSON(w, http.StatusOK, map[string]any{
			"accessibilityOk": control.IsAccessibilityTrusted(),
			"macIdleSec":      control.MacIdleSeconds(),
			"screenRecording": "Check in Studio (CGPreflightScreenCaptureAccess)",
		})
	})

	mux.HandleFunc("/api/shutdown", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodPost {
			writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "POST required"})
			return
		}
		writeJSON(w, http.StatusOK, map[string]any{"ok": true})
		h.mu.RLock()
		fn := h.onShutdownReq
		h.mu.RUnlock()
		if fn != nil {
			go func() {
				time.Sleep(100 * time.Millisecond)
				fn()
			}()
		}
	})
}

func (h *Hub) StartADBMonitor(stop <-chan struct{}) {
	if h.adbMgr == nil {
		return
	}
	go func() {
		lastReverse := false
		lastSerial := ""
		for {
			st := h.adbMgr.Refresh(true)
			if st.TargetSerial != lastSerial || st.ReverseActive != lastReverse {
				h.logEvent("sys", "adb_state", fmt.Sprintf("serial=%s state=%s reverse=%v", st.TargetSerial, st.State, st.ReverseActive))
				lastSerial = st.TargetSerial
				lastReverse = st.ReverseActive
			}
			select {
			case <-stop:
				return
			case <-time.After(3 * time.Second):
			}
		}
	}()
}

func (h *Hub) getDashConfig() dashboard.Config {
	h.mu.RLock()
	defer h.mu.RUnlock()
	return h.dashCfg
}

func (h *Hub) getLastConfigAck() *protocol.ConfigAckPayload {
	h.mu.RLock()
	defer h.mu.RUnlock()
	if h.lastConfigAck == nil {
		return nil
	}
	cp := *h.lastConfigAck
	return &cp
}

func (h *Hub) applyAndSyncConfig(cfg dashboard.Config) error {
	if err := dashboard.Validate(cfg); err != nil {
		return err
	}
	if err := dashboard.SaveAtomic(h.dashCfgPath, cfg); err != nil {
		log.Printf("warning: failed to persist dashboard config: %v", err)
	}
	h.mu.Lock()
	h.dashCfg = cfg
	c := h.active
	h.mu.Unlock()
	if c != nil {
		h.sendCurrentConfig(c)
	}
	h.logEvent("out", "config_sync", fmt.Sprintf("rev=%d theme=%s page=%s orient=%s", cfg.Revision, cfg.ActiveThemeID, cfg.ActivePageID, cfg.OrientationMode))
	return nil
}

func (h *Hub) sendScreensaverCmd(payload map[string]any) {
	h.mu.RLock()
	c := h.active
	h.mu.RUnlock()
	if c == nil {
		return
	}
	if raw, err := protocol.Encode(protocol.TypeScreensaverCmd, h.nextReqID("sav"), "", payload); err == nil {
		c.enqueuePriority(raw)
	}
}

func (h *Hub) sendCurrentConfig(c *clientConn) {
	cfg := h.getDashConfig()
	if raw, err := protocol.Encode(protocol.TypeConfigSync, h.nextReqID("cfg"), "", cfg); err == nil {
		c.enqueuePriority(raw)
	}
}

func writeJSON(w http.ResponseWriter, status int, v any) {
	w.Header().Set("Content-Type", "application/json; charset=utf-8")
	w.WriteHeader(status)
	if err := json.NewEncoder(w).Encode(v); err != nil {
		log.Printf("api write json: %v", err)
	}
}

func randomSessionID() string {
	var b [16]byte
	_, _ = rand.Read(b[:])
	return hex.EncodeToString(b[:])
}
