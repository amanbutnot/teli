#ifndef DOCKPANEL_CONTROL_DARWIN_H
#define DOCKPANEL_CONTROL_DARWIN_H

#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

typedef struct {
    int32_t volume_pct;   // 0..100, -1 if unavailable
    int32_t muted;        // 0/1, -1 if unavailable
    int32_t can_set_vol;  // 0/1
    int32_t can_set_mute; // 0/1
    char device_name[128];
    int32_t ok;
} DPAudioState;

int dp_ax_is_trusted(void);
void dp_ax_open_settings(void);

int dp_audio_get_state(DPAudioState* out);
int dp_audio_set_volume(int32_t volume_pct);
int dp_audio_set_mute(int32_t muted);

// Returns 0 on success, -2 if Accessibility permission required, -1 on error.
int dp_mouse_move_rel(double dx, double dy);
int dp_mouse_button(int32_t button, int32_t is_down); // button: 0=left, 1=right
int dp_mouse_click(int32_t button, int32_t count);
int dp_mouse_scroll(double dx, double dy); // pixel delta

// modifiers bitmask: 1=cmd, 2=ctrl, 4=opt, 8=shift
int dp_key_shortcut(uint16_t keycode, uint32_t modifiers);
int dp_media_key(int32_t nx_key_type); // 16=play/pause, 17=next, 18=prev

int dp_app_is_installed(const char* app_name, char* out_path, int out_len);
int dp_app_is_running(const char* app_name);
int dp_app_launch(const char* path_or_name);
int dp_open_url(const char* url);

// Returns elapsed seconds since any keyboard/mouse/scroll HID event (public CoreGraphics API).
double dp_mac_idle_seconds(void);

#ifdef __cplusplus
}
#endif

#endif
