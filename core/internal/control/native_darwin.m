#import <AppKit/AppKit.h>
#import <ApplicationServices/ApplicationServices.h>
#import <CoreAudio/CoreAudio.h>
#import <Foundation/Foundation.h>
#import <IOKit/hidsystem/ev_keymap.h>
#include "native_darwin.h"
#include <string.h>

int dp_ax_is_trusted(void) {
    return AXIsProcessTrusted() ? 1 : 0;
}

void dp_ax_open_settings(void) {
    @autoreleasepool {
        NSURL* url = [NSURL URLWithString:@"x-apple.systempreferences:com.apple.preference.security?Privacy_Accessibility"];
        if (url) {
            [[NSWorkspace sharedWorkspace] openURL:url];
        }
    }
}

static AudioDeviceID get_default_output_device(void) {
    AudioDeviceID dev = kAudioObjectUnknown;
    UInt32 size = sizeof(dev);
    AudioObjectPropertyAddress addr = {
        kAudioHardwarePropertyDefaultOutputDevice,
        kAudioObjectPropertyScopeGlobal,
        kAudioObjectPropertyElementMain
    };
    if (AudioObjectGetPropertyData(kAudioObjectSystemObject, &addr, 0, NULL, &size, &dev) != noErr) {
        return kAudioObjectUnknown;
    }
    return dev;
}

static int32_t get_scalar_volume(AudioDeviceID dev, AudioObjectPropertyElement elem, Float32* out_val) {
    AudioObjectPropertyAddress addr = {
        kAudioDevicePropertyVolumeScalar,
        kAudioDevicePropertyScopeOutput,
        elem
    };
    if (!AudioObjectHasProperty(dev, &addr)) return 0;
    UInt32 size = sizeof(Float32);
    if (AudioObjectGetPropertyData(dev, &addr, 0, NULL, &size, out_val) == noErr) {
        return 1;
    }
    return 0;
}

static int32_t set_scalar_volume(AudioDeviceID dev, AudioObjectPropertyElement elem, Float32 val) {
    AudioObjectPropertyAddress addr = {
        kAudioDevicePropertyVolumeScalar,
        kAudioDevicePropertyScopeOutput,
        elem
    };
    if (!AudioObjectHasProperty(dev, &addr)) return 0;
    Boolean settable = false;
    AudioObjectIsPropertySettable(dev, &addr, &settable);
    if (!settable) return 0;
    UInt32 size = sizeof(Float32);
    return AudioObjectSetPropertyData(dev, &addr, 0, NULL, size, &val) == noErr ? 1 : 0;
}

int dp_audio_get_state(DPAudioState* out) {
    memset(out, 0, sizeof(*out));
    out->volume_pct = -1;
    out->muted = -1;

    AudioDeviceID dev = get_default_output_device();
    if (dev == kAudioObjectUnknown) return -1;

    CFStringRef nameRef = NULL;
    UInt32 size = sizeof(nameRef);
    AudioObjectPropertyAddress nameAddr = {
        kAudioObjectPropertyName,
        kAudioObjectPropertyScopeGlobal,
        kAudioObjectPropertyElementMain
    };
    if (AudioObjectGetPropertyData(dev, &nameAddr, 0, NULL, &size, &nameRef) == noErr && nameRef) {
        CFStringGetCString(nameRef, out->device_name, sizeof(out->device_name), kCFStringEncodingUTF8);
        CFRelease(nameRef);
    }

    Float32 vol = 0.0f;
    if (get_scalar_volume(dev, kAudioObjectPropertyElementMain, &vol) || get_scalar_volume(dev, 1, &vol)) {
        int pct = (int)(vol * 100.0f + 0.5f);
        if (pct < 0) pct = 0;
        if (pct > 100) pct = 100;
        out->volume_pct = pct;
        Boolean settable = false;
        AudioObjectPropertyAddress vAddr = { kAudioDevicePropertyVolumeScalar, kAudioDevicePropertyScopeOutput, kAudioObjectPropertyElementMain };
        if (!AudioObjectHasProperty(dev, &vAddr)) vAddr.mElement = 1;
        AudioObjectIsPropertySettable(dev, &vAddr, &settable);
        out->can_set_vol = settable ? 1 : 0;
    }

    UInt32 muted = 0;
    size = sizeof(muted);
    AudioObjectPropertyAddress mAddr = {
        kAudioDevicePropertyMute,
        kAudioDevicePropertyScopeOutput,
        kAudioObjectPropertyElementMain
    };
    if (AudioObjectHasProperty(dev, &mAddr) && AudioObjectGetPropertyData(dev, &mAddr, 0, NULL, &size, &muted) == noErr) {
        out->muted = muted ? 1 : 0;
        Boolean settable = false;
        AudioObjectIsPropertySettable(dev, &mAddr, &settable);
        out->can_set_mute = settable ? 1 : 0;
    }
    out->ok = 1;
    return 0;
}

int dp_audio_set_volume(int32_t volume_pct) {
    if (volume_pct < 0) volume_pct = 0;
    if (volume_pct > 100) volume_pct = 100;
    AudioDeviceID dev = get_default_output_device();
    if (dev == kAudioObjectUnknown) return -1;
    Float32 val = (Float32)volume_pct / 100.0f;
    if (set_scalar_volume(dev, kAudioObjectPropertyElementMain, val)) return 0;
    int32_t r1 = set_scalar_volume(dev, 1, val);
    int32_t r2 = set_scalar_volume(dev, 2, val);
    return (r1 || r2) ? 0 : -1;
}

int dp_audio_set_mute(int32_t muted) {
    AudioDeviceID dev = get_default_output_device();
    if (dev == kAudioObjectUnknown) return -1;
    AudioObjectPropertyAddress mAddr = {
        kAudioDevicePropertyMute,
        kAudioDevicePropertyScopeOutput,
        kAudioObjectPropertyElementMain
    };
    if (!AudioObjectHasProperty(dev, &mAddr)) return -1;
    UInt32 val = muted ? 1 : 0;
    return AudioObjectSetPropertyData(dev, &mAddr, 0, NULL, sizeof(val), &val) == noErr ? 0 : -1;
}

static CGPoint current_cursor_clamped(double dx, double dy) {
    CGEventRef ev = CGEventCreate(NULL);
    CGPoint pt = ev ? CGEventGetLocation(ev) : CGPointMake(100, 100);
    if (ev) CFRelease(ev);

    CGPoint next = CGPointMake(pt.x + dx, pt.y + dy);

    // Clamp to union of active displays
    CGDirectDisplayID displays[8];
    uint32_t count = 0;
    if (CGGetActiveDisplayList(8, displays, &count) == kCGErrorSuccess && count > 0) {
        CGRect bounds = CGDisplayBounds(displays[0]);
        for (uint32_t i = 1; i < count; i++) {
            bounds = CGRectUnion(bounds, CGDisplayBounds(displays[i]));
        }
        if (next.x < bounds.origin.x) next.x = bounds.origin.x;
        if (next.y < bounds.origin.y) next.y = bounds.origin.y;
        if (next.x > bounds.origin.x + bounds.size.width - 1) next.x = bounds.origin.x + bounds.size.width - 1;
        if (next.y > bounds.origin.y + bounds.size.height - 1) next.y = bounds.origin.y + bounds.size.height - 1;
    }
    return next;
}

static int g_left_down = 0;

int dp_mouse_move_rel(double dx, double dy) {
    if (!AXIsProcessTrusted()) return -2;
    CGPoint next = current_cursor_clamped(dx, dy);
    CGEventType type = g_left_down ? kCGEventLeftMouseDragged : kCGEventMouseMoved;
    CGEventRef move = CGEventCreateMouseEvent(NULL, type, next, kCGMouseButtonLeft);
    if (!move) return -1;
    CGEventSetDoubleValueField(move, kCGMouseEventDeltaX, dx);
    CGEventSetDoubleValueField(move, kCGMouseEventDeltaY, dy);
    CGEventPost(kCGHIDEventTap, move);
    CFRelease(move);
    return 0;
}

int dp_mouse_button(int32_t button, int32_t is_down) {
    if (!AXIsProcessTrusted()) return -2;
    CGPoint pt = current_cursor_clamped(0, 0);
    CGMouseButton btn = (button == 1) ? kCGMouseButtonRight : kCGMouseButtonLeft;
    CGEventType type;
    if (button == 1) {
        type = is_down ? kCGEventRightMouseDown : kCGEventRightMouseUp;
    } else {
        type = is_down ? kCGEventLeftMouseDown : kCGEventLeftMouseUp;
        g_left_down = is_down ? 1 : 0;
    }
    CGEventRef ev = CGEventCreateMouseEvent(NULL, type, pt, btn);
    if (!ev) return -1;
    CGEventPost(kCGHIDEventTap, ev);
    CFRelease(ev);
    return 0;
}

int dp_mouse_click(int32_t button, int32_t count) {
    if (!AXIsProcessTrusted()) return -2;
    if (count < 1) count = 1;
    if (count > 2) count = 2;
    CGPoint pt = current_cursor_clamped(0, 0);
    CGMouseButton btn = (button == 1) ? kCGMouseButtonRight : kCGMouseButtonLeft;
    CGEventType downType = (button == 1) ? kCGEventRightMouseDown : kCGEventLeftMouseDown;
    CGEventType upType   = (button == 1) ? kCGEventRightMouseUp : kCGEventLeftMouseUp;
    for (int32_t i = 1; i <= count; i++) {
        CGEventRef down = CGEventCreateMouseEvent(NULL, downType, pt, btn);
        CGEventRef up   = CGEventCreateMouseEvent(NULL, upType, pt, btn);
        if (down && up) {
            CGEventSetIntegerValueField(down, kCGMouseEventClickState, i);
            CGEventSetIntegerValueField(up, kCGMouseEventClickState, i);
            CGEventPost(kCGHIDEventTap, down);
            CGEventPost(kCGHIDEventTap, up);
        }
        if (down) CFRelease(down);
        if (up) CFRelease(up);
    }
    return 0;
}

int dp_mouse_scroll(double dx, double dy) {
    if (!AXIsProcessTrusted()) return -2;
    CGEventRef ev = CGEventCreateScrollWheelEvent2(NULL, kCGScrollEventUnitPixel, 2, (int32_t)dy, (int32_t)dx, 0);
    if (!ev) return -1;
    CGEventPost(kCGHIDEventTap, ev);
    CFRelease(ev);
    return 0;
}

int dp_key_shortcut(uint16_t keycode, uint32_t modifiers) {
    if (!AXIsProcessTrusted()) return -2;
    CGEventFlags flags = 0;
    if (modifiers & 1) flags |= kCGEventFlagMaskCommand;
    if (modifiers & 2) flags |= kCGEventFlagMaskControl;
    if (modifiers & 4) flags |= kCGEventFlagMaskAlternate;
    if (modifiers & 8) flags |= kCGEventFlagMaskShift;

    CGEventRef down = CGEventCreateKeyboardEvent(NULL, keycode, true);
    CGEventRef up   = CGEventCreateKeyboardEvent(NULL, keycode, false);
    if (!down || !up) {
        if (down) CFRelease(down);
        if (up) CFRelease(up);
        return -1;
    }
    CGEventSetFlags(down, flags);
    CGEventSetFlags(up, flags);
    CGEventPost(kCGHIDEventTap, down);
    usleep(12000);
    CGEventPost(kCGHIDEventTap, up);
    CFRelease(down);
    CFRelease(up);
    return 0;
}

int dp_media_key(int32_t nx_key_type) {
    if (!AXIsProcessTrusted()) return -2;
    @autoreleasepool {
        NSEvent* down = [NSEvent otherEventWithType:NSEventTypeSystemDefined
                                           location:NSZeroPoint
                                      modifierFlags:0xa00
                                          timestamp:0
                                       windowNumber:0
                                            context:nil
                                            subtype:8
                                              data1:(nx_key_type << 16) | (0xa << 8)
                                              data2:-1];
        NSEvent* up = [NSEvent otherEventWithType:NSEventTypeSystemDefined
                                         location:NSZeroPoint
                                    modifierFlags:0xb00
                                        timestamp:0
                                     windowNumber:0
                                          context:nil
                                          subtype:8
                                            data1:(nx_key_type << 16) | (0xb << 8)
                                            data2:-1];
        if (down && up) {
            CGEventPost(kCGHIDEventTap, down.CGEvent);
            usleep(10000);
            CGEventPost(kCGHIDEventTap, up.CGEvent);
            return 0;
        }
    }
    return -1;
}

static NSString* find_app_path(NSString* name) {
    NSFileManager* fm = [NSFileManager defaultManager];
    NSArray<NSString*>* dirs = @[
        @"/Applications",
        @"/System/Applications",
        @"/System/Applications/Utilities",
        @"/System/Library/CoreServices",
        [NSHomeDirectory() stringByAppendingPathComponent:@"Applications"]
    ];
    for (NSString* dir in dirs) {
        NSString* candidate = [dir stringByAppendingPathComponent:[NSString stringWithFormat:@"%@.app", name]];
        if ([fm fileExistsAtPath:candidate]) return candidate;
    }
    return nil;
}

int dp_app_is_installed(const char* app_name, char* out_path, int out_len) {
    @autoreleasepool {
        NSString* name = [NSString stringWithUTF8String:app_name];
        NSString* path = find_app_path(name);
        if (!path) return 0;
        if (out_path && out_len > 0) {
            strncpy(out_path, path.UTF8String, out_len - 1);
            out_path[out_len - 1] = '\0';
        }
        return 1;
    }
}

int dp_app_is_running(const char* app_name) {
    @autoreleasepool {
        NSString* target = [[NSString stringWithUTF8String:app_name] lowercaseString];
        for (NSRunningApplication* app in [[NSWorkspace sharedWorkspace] runningApplications]) {
            NSString* loc = app.localizedName.lowercaseString;
            if (loc && [loc isEqualToString:target]) {
                return 1;
            }
        }
        return 0;
    }
}

int dp_app_launch(const char* path_or_name) {
    @autoreleasepool {
        NSString* input = [NSString stringWithUTF8String:path_or_name];
        NSString* path = [input hasPrefix:@"/"] ? input : find_app_path(input);
        if (!path) return -1;
        NSURL* url = [NSURL fileURLWithPath:path];
        NSWorkspaceOpenConfiguration* cfg = [NSWorkspaceOpenConfiguration configuration];
        cfg.activates = YES;
        __block int done = 0;
        __block int ok = 0;
        dispatch_semaphore_t sem = dispatch_semaphore_create(0);
        [[NSWorkspace sharedWorkspace] openApplicationAtURL:url configuration:cfg completionHandler:^(NSRunningApplication* _Nullable app, NSError* _Nullable error) {
            ok = (app != nil && error == nil) ? 1 : 0;
            done = 1;
            dispatch_semaphore_signal(sem);
        }];
        dispatch_semaphore_wait(sem, dispatch_time(DISPATCH_TIME_NOW, 3 * NSEC_PER_SEC));
        return (done && ok) ? 0 : -1;
    }
}

int dp_open_url(const char* urlStr) {
    @autoreleasepool {
        NSURL* url = [NSURL URLWithString:[NSString stringWithUTF8String:urlStr]];
        if (!url) return -1;
        return [[NSWorkspace sharedWorkspace] openURL:url] ? 0 : -1;
    }
}

double dp_mac_idle_seconds(void) {
    return CGEventSourceSecondsSinceLastEventType(
        kCGEventSourceStateCombinedSessionState,
        kCGAnyInputEventType
    );
}
