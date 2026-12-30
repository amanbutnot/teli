package adb

import (
	"bytes"
	"context"
	"fmt"
	"os"
	"os/exec"
	"path/filepath"
	"strings"
	"sync"
	"time"
)

const DefaultPackage = "com.dockpanel.android"
const DefaultActivity = "com.dockpanel.android/.MainActivity"

type Device struct {
	Serial    string `json:"serial"`
	State     string `json:"state"`
	Model     string `json:"model"`
	Product   string `json:"product"`
	Device    string `json:"device"`
	Transport string `json:"transport"`
	IsUSB     bool   `json:"isUsb"`
}

type Status struct {
	ADBPath        string   `json:"adbPath"`
	TargetSerial   string   `json:"targetSerial"`
	TargetModel    string   `json:"targetModel"`
	State          string   `json:"state"`
	ReverseActive  bool     `json:"reverseActive"`
	ReverseRule    string   `json:"reverseRule"`
	LastError      string   `json:"lastError,omitempty"`
	LastCheckTS    int64    `json:"lastCheckTs"`
	DevicesVisible []Device `json:"devicesVisible"`
}

// Manager supervises serial-scoped ADB discovery and reverse forwarding without
// restarting the global ADB daemon or interfering with unrelated devices.
type Manager struct {
	mu              sync.RWMutex
	adbPath         string
	preferredSerial string
	port            int
	status          Status
}

func NewManager(preferredSerial string, port int) *Manager {
	if preferredSerial == "" {
		preferredSerial = strings.TrimSpace(os.Getenv("DOCKPANEL_ADB_SERIAL"))
	}
	return &Manager{
		adbPath:         findADB(),
		preferredSerial: preferredSerial,
		port:            port,
		status: Status{
			State: "initializing",
		},
	}
}

func findADB() string {
	if p, err := exec.LookPath("adb"); err == nil {
		return p
	}
	home, _ := os.UserHomeDir()
	candidates := []string{
		filepath.Join(home, "Library/Android/sdk/platform-tools/adb"),
		"/opt/homebrew/bin/adb",
		"/usr/local/bin/adb",
	}
	for _, c := range candidates {
		if st, err := os.Stat(c); err == nil && !st.IsDir() {
			return c
		}
	}
	return "adb"
}

func (m *Manager) GetStatus() Status {
	m.mu.RLock()
	defer m.mu.RUnlock()
	cp := m.status
	cp.DevicesVisible = append([]Device(nil), m.status.DevicesVisible...)
	return cp
}

func (m *Manager) runADB(timeout time.Duration, args ...string) (string, error) {
	ctx, cancel := context.WithTimeout(context.Background(), timeout)
	defer cancel()
	cmd := exec.CommandContext(ctx, m.adbPath, args...)
	var out, stderr bytes.Buffer
	cmd.Stdout = &out
	cmd.Stderr = &stderr
	err := cmd.Run()
	if err != nil {
		msg := strings.TrimSpace(stderr.String())
		if msg == "" {
			msg = strings.TrimSpace(out.String())
		}
		if msg == "" {
			msg = err.Error()
		}
		return "", fmt.Errorf("adb %v: %s", args, msg)
	}
	return out.String(), nil
}

// Refresh checks visible devices, locates the target Vivo 1609 (or preferred serial),
// verifies authorization, and ensures reverse forwarding is active for the target port.
func (m *Manager) Refresh(ensureReverse bool) Status {
	now := time.Now().UnixMilli()
	out, err := m.runADB(4*time.Second, "devices", "-l")
	st := Status{
		ADBPath:     m.adbPath,
		LastCheckTS: now,
	}
	if err != nil {
		st.State = "adb_error"
		st.LastError = err.Error()
		m.setStatus(st)
		return st
	}

	devices := parseDevices(out)
	st.DevicesVisible = devices
	target := m.selectTarget(devices)
	if target == nil {
		st.State = "waiting_for_device"
		st.LastError = "No matching USB Vivo 1609 (or configured serial) found"
		m.setStatus(st)
		return st
	}

	st.TargetSerial = target.Serial
	st.TargetModel = target.Model
	st.State = target.State

	if target.State != "device" {
		st.LastError = fmt.Sprintf("Device %s is in state %q (authorize USB debugging if unauthorized)", target.Serial, target.State)
		m.setStatus(st)
		return st
	}

	rule := fmt.Sprintf("tcp:%d", m.port)
	st.ReverseRule = fmt.Sprintf("%s %s", rule, rule)

	revOut, revErr := m.runADB(4*time.Second, "-s", target.Serial, "reverse", "--list")
	if revErr == nil && strings.Contains(revOut, rule) {
		st.ReverseActive = true
	} else if ensureReverse {
		if _, err := m.runADB(4*time.Second, "-s", target.Serial, "reverse", rule, rule); err != nil {
			st.ReverseActive = false
			st.LastError = err.Error()
		} else {
			st.ReverseActive = true
		}
	}

	m.setStatus(st)
	return st
}

// LaunchApp launches DockPanel on the currently selected authorized device.
func (m *Manager) LaunchApp() error {
	st := m.GetStatus()
	if st.TargetSerial == "" || st.State != "device" {
		return fmt.Errorf("target device not ready (state=%s)", st.State)
	}
	_, err := m.runADB(6*time.Second, "-s", st.TargetSerial, "shell", "am", "start", "-n", DefaultActivity)
	return err
}

// RestartApp force-stops and relaunches DockPanel on the target device only.
func (m *Manager) RestartApp() error {
	st := m.GetStatus()
	if st.TargetSerial == "" || st.State != "device" {
		return fmt.Errorf("target device not ready (state=%s)", st.State)
	}
	if _, err := m.runADB(5*time.Second, "-s", st.TargetSerial, "shell", "am", "force-stop", DefaultPackage); err != nil {
		return err
	}
	time.Sleep(150 * time.Millisecond)
	_, err := m.runADB(6*time.Second, "-s", st.TargetSerial, "shell", "am", "start", "-n", DefaultActivity)
	return err
}

// CaptureScreenshot runs a serial-scoped on-demand PNG screencap on the target device.
// Callers must invoke this explicitly (never in a polling loop).
func (m *Manager) CaptureScreenshot() ([]byte, error) {
	st := m.GetStatus()
	if st.TargetSerial == "" || st.State != "device" {
		return nil, fmt.Errorf("target device not ready (state=%s)", st.State)
	}
	ctx, cancel := context.WithTimeout(context.Background(), 8*time.Second)
	defer cancel()
	cmd := exec.CommandContext(ctx, m.adbPath, "-s", st.TargetSerial, "exec-out", "screencap", "-p")
	var out, stderr bytes.Buffer
	cmd.Stdout = &out
	cmd.Stderr = &stderr
	if err := cmd.Run(); err != nil {
		msg := strings.TrimSpace(stderr.String())
		if msg == "" {
			msg = err.Error()
		}
		return nil, fmt.Errorf("adb screencap: %s", msg)
	}
	if out.Len() < 8 || !bytes.Equal(out.Bytes()[:8], []byte{0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A}) {
		return nil, fmt.Errorf("screencap did not return valid PNG data (%d bytes)", out.Len())
	}
	return out.Bytes(), nil
}

func (m *Manager) setStatus(st Status) {
	m.mu.Lock()
	m.status = st
	m.mu.Unlock()
}

func (m *Manager) selectTarget(devices []Device) *Device {
	if m.preferredSerial != "" {
		for i := range devices {
			if devices[i].Serial == m.preferredSerial {
				return &devices[i]
			}
		}
		return nil
	}
	// First priority: USB-connected Vivo 1609
	for i := range devices {
		model := strings.ToLower(devices[i].Model)
		if devices[i].IsUSB && (strings.Contains(model, "vivo_1609") || strings.Contains(model, "1609")) {
			return &devices[i]
		}
	}
	// Second priority: any USB-connected Vivo device
	for i := range devices {
		if devices[i].IsUSB && strings.Contains(strings.ToLower(devices[i].Model), "vivo") {
			return &devices[i]
		}
	}
	// Do NOT auto-hijack unrelated wireless/other Android development devices.
	return nil
}

func parseDevices(out string) []Device {
	var list []Device
	lines := strings.Split(out, "\n")
	for _, raw := range lines {
		line := strings.TrimSpace(raw)
		if line == "" || strings.HasPrefix(line, "List of devices") || strings.HasPrefix(line, "*") {
			continue
		}
		fields := strings.Fields(line)
		if len(fields) < 2 {
			continue
		}
		d := Device{
			Serial: fields[0],
			State:  fields[1],
		}
		for _, f := range fields[2:] {
			switch {
			case strings.HasPrefix(f, "model:"):
				d.Model = strings.TrimPrefix(f, "model:")
			case strings.HasPrefix(f, "product:"):
				d.Product = strings.TrimPrefix(f, "product:")
			case strings.HasPrefix(f, "device:"):
				d.Device = strings.TrimPrefix(f, "device:")
			case strings.HasPrefix(f, "usb:"):
				d.Transport = f
				d.IsUSB = true
			}
		}
		// Fallback USB heuristic for environments where adb omits usb: prefix
		if !d.IsUSB && !strings.Contains(d.Serial, "_adb-tls-connect") && !strings.Contains(d.Serial, ":") && !strings.HasPrefix(d.Serial, "emulator-") {
			d.IsUSB = true
		}
		list = append(list, d)
	}
	return list
}
