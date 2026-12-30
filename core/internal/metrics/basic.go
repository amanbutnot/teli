package metrics

import (
	"os"
	"os/exec"
	"runtime"
	"strconv"
	"strings"
	"time"
)

type HostInfo struct {
	HostName      string `json:"hostName"`
	HostModel     string `json:"hostModel"`
	HostOS        string `json:"hostOS"`
	Arch          string `json:"arch"`
	CPUCount      int    `json:"cpuCount"`
	PerfCores     int    `json:"perfCores"`
	EffCores      int    `json:"effCores"`
	MemTotalBytes uint64 `json:"memTotalBytes"`
	BootTimeUnix  int64  `json:"bootTimeUnix"`
}

// CollectStatic gathers real macOS host details once at startup.
// No repeated shell spawning happens during steady-state operation.
func CollectStatic() HostInfo {
	hostName := readFriendlyComputerName()
	if hostName == "" {
		hostName, _ = os.Hostname()
	}
	info := HostInfo{
		HostName: hostName,
		Arch:     runtime.GOARCH,
		CPUCount: runtime.NumCPU(),
	}
	if info.HostName == "" {
		info.HostName = "Mac"
	}
	if model := sysctlString("hw.model"); model != "" {
		info.HostModel = model
	} else {
		info.HostModel = runtime.GOOS + "/" + runtime.GOARCH
	}
	if v := sysctlUint64("hw.memsize"); v > 0 {
		info.MemTotalBytes = v
	}
	if p := sysctlUint64("hw.perflevel0.physicalcpu"); p > 0 {
		info.PerfCores = int(p)
	}
	if e := sysctlUint64("hw.perflevel1.physicalcpu"); e > 0 {
		info.EffCores = int(e)
	}
	if ver := readMacOSVersion(); ver != "" {
		info.HostOS = ver
	} else {
		info.HostOS = runtime.GOOS
	}
	info.BootTimeUnix = readBootTimeUnix()
	return info
}

func (h HostInfo) UptimeSec() int64 {
	if h.BootTimeUnix <= 0 {
		return 0
	}
	d := time.Now().Unix() - h.BootTimeUnix
	if d < 0 {
		return 0
	}
	return d
}

func sysctlString(key string) string {
	out, err := exec.Command("/usr/sbin/sysctl", "-n", key).Output()
	if err != nil {
		return ""
	}
	return strings.TrimSpace(string(out))
}

func sysctlUint64(key string) uint64 {
	s := sysctlString(key)
	if s == "" {
		return 0
	}
	v, err := strconv.ParseUint(s, 10, 64)
	if err != nil {
		return 0
	}
	return v
}

func readMacOSVersion() string {
	nameOut, err1 := exec.Command("/usr/bin/sw_vers", "-productName").Output()
	verOut, err2 := exec.Command("/usr/bin/sw_vers", "-productVersion").Output()
	if err1 != nil || err2 != nil {
		return ""
	}
	return strings.TrimSpace(string(nameOut)) + " " + strings.TrimSpace(string(verOut))
}

func readFriendlyComputerName() string {
	for _, key := range []string{"ComputerName", "LocalHostName"} {
		out, err := exec.Command("/usr/sbin/scutil", "--get", key).Output()
		if err == nil {
			if s := strings.TrimSpace(string(out)); s != "" {
				return s
			}
		}
	}
	return ""
}

func readBootTimeUnix() int64 {
	s := sysctlString("kern.boottime")
	// Format: { sec = 1798..., usec = ... } ...
	idx := strings.Index(s, "sec = ")
	if idx < 0 {
		return 0
	}
	rest := s[idx+len("sec = "):]
	end := strings.IndexAny(rest, ", }")
	if end < 0 {
		end = len(rest)
	}
	sec, err := strconv.ParseInt(strings.TrimSpace(rest[:end]), 10, 64)
	if err != nil {
		return 0
	}
	return sec
}
