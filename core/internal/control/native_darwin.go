package control

/*
#cgo darwin CFLAGS: -O2 -fobjc-arc
#cgo darwin LDFLAGS: -framework AppKit -framework ApplicationServices -framework CoreAudio -framework Foundation -framework IOKit
#include "native_darwin.h"
#include <stdlib.h>
*/
import "C"

import (
	"errors"
	"unsafe"
)

var (
	ErrPermissionRequired = errors.New("accessibility permission required")
	ErrUnavailable        = errors.New("control unavailable")
)

type AudioState struct {
	VolumePct  int    `json:"volumePct"`
	Muted      bool   `json:"muted"`
	CanSetVol  bool   `json:"canSetVol"`
	CanSetMute bool   `json:"canSetMute"`
	DeviceName string `json:"deviceName"`
	Available  bool   `json:"available"`
}

func IsAccessibilityTrusted() bool {
	return C.dp_ax_is_trusted() != 0
}

func OpenAccessibilitySettings() {
	C.dp_ax_open_settings()
}

func GetAudioState() AudioState {
	var st C.DPAudioState
	if C.dp_audio_get_state(&st) != 0 || st.ok == 0 {
		return AudioState{Available: false}
	}
	return AudioState{
		VolumePct:  int(st.volume_pct),
		Muted:      st.muted == 1,
		CanSetVol:  st.can_set_vol != 0,
		CanSetMute: st.can_set_mute != 0,
		DeviceName: C.GoString(&st.device_name[0]),
		Available:  st.volume_pct >= 0 || st.muted >= 0,
	}
}

func SetVolume(pct int) error {
	if C.dp_audio_set_volume(C.int32_t(pct)) != 0 {
		return ErrUnavailable
	}
	return nil
}

func SetMute(muted bool) error {
	v := C.int32_t(0)
	if muted {
		v = 1
	}
	if C.dp_audio_set_mute(v) != 0 {
		return ErrUnavailable
	}
	return nil
}

func MouseMoveRel(dx, dy float64) error {
	r := C.dp_mouse_move_rel(C.double(dx), C.double(dy))
	if r == -2 {
		return ErrPermissionRequired
	}
	if r != 0 {
		return ErrUnavailable
	}
	return nil
}

func MouseButton(button int, down bool) error {
	d := C.int32_t(0)
	if down {
		d = 1
	}
	r := C.dp_mouse_button(C.int32_t(button), d)
	if r == -2 {
		return ErrPermissionRequired
	}
	if r != 0 {
		return ErrUnavailable
	}
	return nil
}

func MouseClick(button, count int) error {
	r := C.dp_mouse_click(C.int32_t(button), C.int32_t(count))
	if r == -2 {
		return ErrPermissionRequired
	}
	if r != 0 {
		return ErrUnavailable
	}
	return nil
}

func MouseScroll(dx, dy float64) error {
	r := C.dp_mouse_scroll(C.double(dx), C.double(dy))
	if r == -2 {
		return ErrPermissionRequired
	}
	if r != 0 {
		return ErrUnavailable
	}
	return nil
}

func SendShortcut(keycode uint16, modifiers uint32) error {
	r := C.dp_key_shortcut(C.uint16_t(keycode), C.uint32_t(modifiers))
	if r == -2 {
		return ErrPermissionRequired
	}
	if r != 0 {
		return ErrUnavailable
	}
	return nil
}

func SendMediaKey(nxKeyType int) error {
	r := C.dp_media_key(C.int32_t(nxKeyType))
	if r == -2 {
		return ErrPermissionRequired
	}
	if r != 0 {
		return ErrUnavailable
	}
	return nil
}

func AppIsInstalled(name string) (string, bool) {
	cn := C.CString(name)
	defer C.free(unsafe.Pointer(cn))
	var buf [512]C.char
	if C.dp_app_is_installed(cn, &buf[0], 512) != 0 {
		return C.GoString(&buf[0]), true
	}
	return "", false
}

func AppIsRunning(name string) bool {
	cn := C.CString(name)
	defer C.free(unsafe.Pointer(cn))
	return C.dp_app_is_running(cn) != 0
}

func AppLaunch(pathOrName string) error {
	cn := C.CString(pathOrName)
	defer C.free(unsafe.Pointer(cn))
	if C.dp_app_launch(cn) != 0 {
		return ErrUnavailable
	}
	return nil
}

func OpenURL(url string) error {
	cu := C.CString(url)
	defer C.free(unsafe.Pointer(cu))
	if C.dp_open_url(cu) != 0 {
		return ErrUnavailable
	}
	return nil
}

func MacIdleSeconds() float64 {
	v := float64(C.dp_mac_idle_seconds())
	if v < 0 {
		return 0
	}
	return v
}
