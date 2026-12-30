package protocol

import (
	"encoding/json"
	"errors"
	"fmt"
	"time"
)

const (
	Version          = 1
	MaxJSONFrameSize = 256 * 1024
	MaxBinaryFrame   = 1024 * 1024

	TypeHello        = "hello"
	TypeHelloAck     = "hello_ack"
	TypePing         = "ping"
	TypePong         = "pong"
	TypeHostStatus   = "host_status"
	TypeDeviceStatus = "device_status"
	TypeAction       = "action"
	TypeActionResult = "action_result"
	TypeAck          = "ack"
	TypeError        = "error"
	TypeConfigSync       = "config_sync"
	TypeConfigAck        = "config_ack"
	TypeThemeUpdate      = "theme_update"
	TypeNavigate         = "navigate"
	TypeMetricsSubscribe = "metrics_subscribe"
	TypeMetricsFrame     = "metrics_frame"
	TypeControlState     = "control_state"
	TypeTouchpadEvent    = "touchpad_event"
	TypeScreensaverCmd   = "screensaver_cmd"
	TypeScreensaverState = "screensaver_state"
	TypeScreensaverCfg   = "screensaver_config"
)

// Envelope is the flat v1 message envelope.
type Envelope struct {
	V       int             `json:"v"`
	Type    string          `json:"type"`
	ID      string          `json:"id"`
	TS      int64           `json:"ts"`
	ReplyTo string          `json:"replyTo,omitempty"`
	Payload json.RawMessage `json:"payload,omitempty"`
}

type HelloPayload struct {
	Role               string   `json:"role"`
	ProtocolVersion    int      `json:"protocolVersion"`
	MinProtocolVersion int      `json:"minProtocolVersion"`
	DeviceID           string   `json:"deviceId"`
	Model              string   `json:"model"`
	Manufacturer       string   `json:"manufacturer"`
	AndroidVersion     string   `json:"androidVersion"`
	SDKInt             int      `json:"sdkInt"`
	AppVersion         string   `json:"appVersion"`
	ABI                string   `json:"abi"`
	ScreenWidth        int      `json:"screenWidth"`
	ScreenHeight       int      `json:"screenHeight"`
	DensityDpi         int      `json:"densityDpi"`
	GLESVersion        string   `json:"glesVersion"`
	GLESRenderer       string   `json:"glesRenderer"`
	Capabilities       []string `json:"capabilities"`
}

type HelloAckPayload struct {
	Accepted            bool     `json:"accepted"`
	ProtocolVersion     int      `json:"protocolVersion"`
	ServerVersion       string   `json:"serverVersion"`
	HostName            string   `json:"hostName"`
	HostModel           string   `json:"hostModel"`
	HostOS              string   `json:"hostOS"`
	HeartbeatIntervalMs int      `json:"heartbeatIntervalMs"`
	HeartbeatTimeoutMs  int      `json:"heartbeatTimeoutMs"`
	Capabilities        []string `json:"capabilities"`
	SessionID           string   `json:"sessionId,omitempty"`
	Reason              string   `json:"reason,omitempty"`
}

type PingPayload struct {
	Seq               int64 `json:"seq"`
	ClientMonotonicNs int64 `json:"clientMonotonicNs"`
}

type PongPayload struct {
	Seq               int64 `json:"seq"`
	ClientMonotonicNs int64 `json:"clientMonotonicNs"`
	ServerTS          int64 `json:"serverTs"`
}

type HostStatusPayload struct {
	HostName         string  `json:"hostName"`
	HostModel        string  `json:"hostModel"`
	HostOS           string  `json:"hostOS"`
	CPUCount         int     `json:"cpuCount"`
	PerfCores        int     `json:"perfCores"`
	EffCores         int     `json:"effCores"`
	MemTotalBytes    uint64  `json:"memTotalBytes"`
	UptimeSec        int64   `json:"uptimeSec"`
	CoreVersion      string  `json:"coreVersion"`
	ConnectedClients int     `json:"connectedClients"`
	ADBSerial        string  `json:"adbSerial"`
	ADBState         string  `json:"adbState"`
	LastRttMs        float64 `json:"lastRttMs"`
	Note             string  `json:"note,omitempty"`
	Seq              int64   `json:"seq"`
}

type DeviceStatusPayload struct {
	BatteryPct       int     `json:"batteryPct"`
	Charging         bool    `json:"charging"`
	BatteryTempC     float64 `json:"batteryTempC"`
	BatteryVoltageMv int     `json:"batteryVoltageMv"`
	UptimeSec        int64   `json:"uptimeSec"`
	AppMemMb         float64 `json:"appMemMb"`
	Orientation      string  `json:"orientation"`
	RenderFPS        float64 `json:"renderFps"`
	ScreenOn         bool    `json:"screenOn"`
	LastRttMs        float64 `json:"lastRttMs"`
}

type ActionPayload struct {
	ActionID string            `json:"actionId"`
	Params   map[string]string `json:"params,omitempty"`
}

type ActionResultPayload struct {
	ActionID   string `json:"actionId"`
	OK         bool   `json:"ok"`
	Status     string `json:"status,omitempty"`
	Message    string `json:"message"`
	Deduped    bool   `json:"deduped"`
	DurationMs int64  `json:"durationMs"`
}

type AckPayload struct {
	OK      bool   `json:"ok"`
	Message string `json:"message,omitempty"`
}

type ErrorPayload struct {
	Code    string `json:"code"`
	Message string `json:"message"`
	Fatal   bool   `json:"fatal"`
}

type ConfigAckPayload struct {
	Revision int    `json:"revision"`
	OK       bool   `json:"ok"`
	Error    string `json:"error,omitempty"`
	Applied  bool   `json:"applied"`
	RollBack bool   `json:"rolledBack"`
	ApplyMs  int64  `json:"applyMs"`
}

type ThemeUpdatePayload struct {
	ThemeID string `json:"themeId"`
}

type NavigatePayload struct {
	PageID string `json:"pageId"`
}

type MetricsSubscribePayload struct {
	Topics    []string `json:"topics"`
	MaxPoints int      `json:"maxPoints"`
}

type TouchpadEventPayload struct {
	Kind   string  `json:"kind"` // move, scroll, btn_down, btn_up, click, cancel
	DX     float64 `json:"dx"`
	DY     float64 `json:"dy"`
	Button int     `json:"button"` // 0=left, 1=right
	Count  int     `json:"count"`
	Seq    int64   `json:"seq"`
}

// Encode constructs and marshals a protocol v1 envelope.
func Encode(msgType, id, replyTo string, payload any) ([]byte, error) {
	if msgType == "" || id == "" {
		return nil, errors.New("protocol: type and id are required")
	}
	var raw json.RawMessage
	if payload != nil {
		b, err := json.Marshal(payload)
		if err != nil {
			return nil, fmt.Errorf("protocol: marshal payload: %w", err)
		}
		raw = b
	}
	env := Envelope{
		V:       Version,
		Type:    msgType,
		ID:      id,
		TS:      time.Now().UnixMilli(),
		ReplyTo: replyTo,
		Payload: raw,
	}
	out, err := json.Marshal(env)
	if err != nil {
		return nil, fmt.Errorf("protocol: marshal envelope: %w", err)
	}
	if len(out) > MaxJSONFrameSize {
		return nil, fmt.Errorf("protocol: encoded frame exceeds max size (%d > %d)", len(out), MaxJSONFrameSize)
	}
	return out, nil
}

// Decode parses and validates a protocol v1 envelope.
func Decode(data []byte) (Envelope, error) {
	var env Envelope
	if len(data) == 0 {
		return env, errors.New("protocol: empty message")
	}
	if len(data) > MaxJSONFrameSize {
		return env, fmt.Errorf("protocol: frame exceeds max size (%d > %d)", len(data), MaxJSONFrameSize)
	}
	if err := json.Unmarshal(data, &env); err != nil {
		return env, fmt.Errorf("protocol: invalid json: %w", err)
	}
	if env.Type == "" {
		return env, errors.New("protocol: missing type")
	}
	if env.ID == "" {
		return env, errors.New("protocol: missing id")
	}
	if len(env.ID) > 128 {
		return env, errors.New("protocol: id exceeds 128 bytes")
	}
	if env.V != Version {
		return env, fmt.Errorf("protocol: unsupported version %d (expected %d)", env.V, Version)
	}
	return env, nil
}

// DecodePayload unmarshals an envelope's raw payload into target.
func DecodePayload[T any](env Envelope) (T, error) {
	var v T
	if len(env.Payload) == 0 {
		return v, nil
	}
	if err := json.Unmarshal(env.Payload, &v); err != nil {
		return v, fmt.Errorf("protocol: invalid payload for %s: %w", env.Type, err)
	}
	return v, nil
}
