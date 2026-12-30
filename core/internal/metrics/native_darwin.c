#include "native_darwin.h"

#include <CoreFoundation/CoreFoundation.h>
#include <IOKit/IOKitLib.h>
#include <dlfcn.h>
#include <ifaddrs.h>
#include <libproc.h>
#include <mach/mach.h>
#include <mach/mach_host.h>
#include <mach/mach_time.h>
#include <mach/processor_info.h>
#include <net/if.h>
#include <net/if_dl.h>
#include <stdlib.h>
#include <string.h>
#include <sys/mount.h>
#include <sys/param.h>
#include <sys/socket.h>
#include <sys/sysctl.h>

int dp_read_cpu_ticks(DPCPUTicks* out_cores, int max_cores) {
    natural_t cpu_count = 0;
    processor_info_array_t info = NULL;
    mach_msg_type_number_t info_count = 0;

    kern_return_t kr = host_processor_info(
        mach_host_self(),
        PROCESSOR_CPU_LOAD_INFO,
        &cpu_count,
        &info,
        &info_count
    );
    if (kr != KERN_SUCCESS || !info) {
        return -1;
    }

    int count = (int)cpu_count;
    if (count > max_cores) count = max_cores;
    for (int i = 0; i < count; i++) {
        out_cores[i].user   = (uint64_t)info[i * CPU_STATE_MAX + CPU_STATE_USER];
        out_cores[i].system = (uint64_t)info[i * CPU_STATE_MAX + CPU_STATE_SYSTEM];
        out_cores[i].idle   = (uint64_t)info[i * CPU_STATE_MAX + CPU_STATE_IDLE];
        out_cores[i].nice   = (uint64_t)info[i * CPU_STATE_MAX + CPU_STATE_NICE];
    }

    vm_deallocate(mach_task_self(), (vm_address_t)info, info_count * sizeof(integer_t));
    return count;
}

int dp_read_loadavg(double out_load[3]) {
    int n = getloadavg(out_load, 3);
    return n == 3 ? 0 : -1;
}

int dp_read_mem_stats(DPMemStats* out) {
    memset(out, 0, sizeof(*out));
    uint64_t memsize = 0;
    size_t sz = sizeof(memsize);
    if (sysctlbyname("hw.memsize", &memsize, &sz, NULL, 0) != 0) {
        return -1;
    }
    out->total_bytes = memsize;

    vm_size_t page_size = 0;
    host_page_size(mach_host_self(), &page_size);
    if (page_size == 0) page_size = 16384;

    vm_statistics64_data_t vm;
    mach_msg_type_number_t count = HOST_VM_INFO64_COUNT;
    if (host_statistics64(mach_host_self(), HOST_VM_INFO64, (host_info64_t)&vm, &count) != KERN_SUCCESS) {
        return -1;
    }

    out->free_bytes       = (uint64_t)vm.free_count * (uint64_t)page_size;
    out->active_bytes     = (uint64_t)vm.active_count * (uint64_t)page_size;
    out->inactive_bytes   = (uint64_t)vm.inactive_count * (uint64_t)page_size;
    out->wired_bytes      = (uint64_t)vm.wire_count * (uint64_t)page_size;
    out->compressed_bytes = (uint64_t)vm.compressor_page_count * (uint64_t)page_size;
    out->purgeable_bytes  = (uint64_t)vm.purgeable_count * (uint64_t)page_size;
    out->external_bytes   = (uint64_t)vm.external_page_count * (uint64_t)page_size;

    struct xsw_usage xsw;
    sz = sizeof(xsw);
    if (sysctlbyname("vm.swapusage", &xsw, &sz, NULL, 0) == 0) {
        out->swap_total_bytes = xsw.xsu_total;
        out->swap_used_bytes  = xsw.xsu_used;
        out->swap_free_bytes  = xsw.xsu_avail;
    }

    int32_t pressure = 0;
    sz = sizeof(pressure);
    if (sysctlbyname("kern.memorystatus_vm_pressure_level", &pressure, &sz, NULL, 0) == 0) {
        out->pressure_level = pressure;
    }

    out->ok = 1;
    return 0;
}

static int cf_dict_get_int(CFDictionaryRef dict, CFStringRef key, int64_t* out_val) {
    if (!dict) return 0;
    CFTypeRef ref = CFDictionaryGetValue(dict, key);
    if (!ref || CFGetTypeID(ref) != CFNumberGetTypeID()) return 0;
    return CFNumberGetValue((CFNumberRef)ref, kCFNumberSInt64Type, out_val) ? 1 : 0;
}

int dp_read_gpu_stats(DPGPUStats* out) {
    memset(out, 0, sizeof(*out));
    out->device_util_pct = -1;
    out->renderer_util_pct = -1;
    out->tiler_util_pct = -1;

    CFMutableDictionaryRef matching = IOServiceMatching("IOAccelerator");
    if (!matching) return -1;

    io_iterator_t iter = 0;
    if (IOServiceGetMatchingServices(kIOMainPortDefault, matching, &iter) != KERN_SUCCESS) {
        return -1;
    }

    io_object_t service;
    int found = 0;
    while ((service = IOIteratorNext(iter)) != 0) {
        CFMutableDictionaryRef props = NULL;
        if (IORegistryEntryCreateCFProperties(service, &props, kCFAllocatorDefault, kNilOptions) == KERN_SUCCESS && props) {
            CFDictionaryRef perf = (CFDictionaryRef)CFDictionaryGetValue(props, CFSTR("PerformanceStatistics"));
            if (perf && CFGetTypeID(perf) == CFDictionaryGetTypeID()) {
                int64_t v = 0;
                if (cf_dict_get_int(perf, CFSTR("Device Utilization %"), &v)) out->device_util_pct = (int32_t)v;
                if (cf_dict_get_int(perf, CFSTR("Renderer Utilization %"), &v)) out->renderer_util_pct = (int32_t)v;
                if (cf_dict_get_int(perf, CFSTR("Tiler Utilization %"), &v)) out->tiler_util_pct = (int32_t)v;
                if (cf_dict_get_int(perf, CFSTR("In use system memory"), &v) && v >= 0) out->in_use_mem_bytes = (uint64_t)v;
                if (cf_dict_get_int(perf, CFSTR("Alloc system memory"), &v) && v >= 0) out->alloc_mem_bytes = (uint64_t)v;

                CFTypeRef model = CFDictionaryGetValue(props, CFSTR("model"));
                if (model && CFGetTypeID(model) == CFStringGetTypeID()) {
                    CFStringGetCString((CFStringRef)model, out->model, sizeof(out->model), kCFStringEncodingUTF8);
                }
                found = 1;
            }
            CFRelease(props);
        }
        IOObjectRelease(service);
        if (found) break;
    }
    IOObjectRelease(iter);
    if (!found) return -1;
    out->ok = 1;
    return 0;
}

int dp_read_storage_stats(DPStorageStats* out) {
    memset(out, 0, sizeof(*out));
    struct statfs fs;
    if (statfs("/System/Volumes/Data", &fs) == 0 || statfs("/", &fs) == 0) {
        uint64_t total = (uint64_t)fs.f_blocks * (uint64_t)fs.f_bsize;
        uint64_t avail = (uint64_t)fs.f_bavail * (uint64_t)fs.f_bsize;
        out->total_bytes = total;
        out->avail_bytes = avail;
        out->used_bytes  = total > avail ? total - avail : 0;
        out->cap_ok = 1;
    }

    CFMutableDictionaryRef matching = IOServiceMatching("IOBlockStorageDriver");
    if (matching) {
        io_iterator_t iter = 0;
        if (IOServiceGetMatchingServices(kIOMainPortDefault, matching, &iter) == KERN_SUCCESS) {
            io_object_t service;
            uint64_t total_r = 0, total_w = 0;
            int found_any = 0;
            while ((service = IOIteratorNext(iter)) != 0) {
                CFMutableDictionaryRef props = NULL;
                if (IORegistryEntryCreateCFProperties(service, &props, kCFAllocatorDefault, kNilOptions) == KERN_SUCCESS && props) {
                    CFDictionaryRef stats = (CFDictionaryRef)CFDictionaryGetValue(props, CFSTR("Statistics"));
                    if (stats && CFGetTypeID(stats) == CFDictionaryGetTypeID()) {
                        int64_t r = 0, w = 0;
                        if (cf_dict_get_int(stats, CFSTR("Bytes (Read)"), &r) && r > 0) {
                            total_r += (uint64_t)r;
                            found_any = 1;
                        }
                        if (cf_dict_get_int(stats, CFSTR("Bytes (Write)"), &w) && w > 0) {
                            total_w += (uint64_t)w;
                            found_any = 1;
                        }
                    }
                    CFRelease(props);
                }
                IOObjectRelease(service);
            }
            IOObjectRelease(iter);
            if (found_any) {
                out->bytes_read = total_r;
                out->bytes_written = total_w;
                out->io_ok = 1;
            }
        }
    }
    return (out->cap_ok || out->io_ok) ? 0 : -1;
}

int dp_read_net_ifaces(DPNetIfStats* out, int max_ifaces) {
    struct ifaddrs* addrs = NULL;
    if (getifaddrs(&addrs) != 0 || !addrs) {
        return -1;
    }
    int count = 0;
    for (struct ifaddrs* p = addrs; p != NULL && count < max_ifaces; p = p->ifa_next) {
        if (!p->ifa_addr || p->ifa_addr->sa_family != AF_LINK || !p->ifa_data) {
            continue;
        }
        struct if_data* d = (struct if_data*)p->ifa_data;
        DPNetIfStats* e = &out[count++];
        memset(e, 0, sizeof(*e));
        strncpy(e->name, p->ifa_name, sizeof(e->name) - 1);
        e->rx_bytes = d->ifi_ibytes;
        e->tx_bytes = d->ifi_obytes;
        e->up = (p->ifa_flags & IFF_UP) && (p->ifa_flags & IFF_RUNNING) ? 1 : 0;
        e->is_loopback = (p->ifa_flags & IFF_LOOPBACK) ? 1 : 0;
    }
    freeifaddrs(addrs);
    return count;
}

int dp_read_processes(DPProcEntry* out, int max_procs) {
    static mach_timebase_info_data_t tb = {0, 0};
    if (tb.denom == 0) {
        mach_timebase_info(&tb);
        if (tb.denom == 0) { tb.numer = 1; tb.denom = 1; }
    }
    int estimated = proc_listallpids(NULL, 0);
    if (estimated <= 0) return -1;
    int cap = estimated + 64;
    pid_t* pids = (pid_t*)calloc((size_t)cap, sizeof(pid_t));
    if (!pids) return -1;

    int num_pids = proc_listallpids(pids, cap * (int)sizeof(pid_t));
    int count = 0;
    for (int i = 0; i < num_pids && count < max_procs; i++) {
        pid_t pid = pids[i];
        if (pid <= 0) continue;
        struct proc_taskinfo ti;
        int ret = proc_pidinfo(pid, PROC_PIDTASKINFO, 0, &ti, sizeof(ti));
        if (ret != (int)sizeof(ti)) continue;

        DPProcEntry* e = &out[count++];
        memset(e, 0, sizeof(*e));
        e->pid = (int32_t)pid;
        uint64_t ticks = ti.pti_total_user + ti.pti_total_system;
        e->cpu_time_ns = (ticks * (uint64_t)tb.numer) / (uint64_t)tb.denom;
        e->resident_bytes = ti.pti_resident_size;
        if (proc_name(pid, e->name, sizeof(e->name)) <= 0) {
            snprintf(e->name, sizeof(e->name), "pid-%d", pid);
        }
    }
    free(pids);
    return count;
}

typedef void* (*DPCreateClientFn)(CFAllocatorRef);
typedef int (*DPSetMatchFn)(void*, CFDictionaryRef);
typedef CFArrayRef (*DPCopyServicesFn)(void*);
typedef CFTypeRef (*DPCopyPropFn)(void*, CFStringRef);
typedef void* (*DPCopyEventFn)(void*, int64_t, int32_t, int64_t);
typedef double (*DPGetFloatFn)(void*, int32_t);

int dp_read_temp_sensors(DPTempSensor* out, int max_sensors) {
    static int init_done = 0;
    static DPCreateClientFn fn_create = NULL;
    static DPSetMatchFn fn_match = NULL;
    static DPCopyServicesFn fn_services = NULL;
    static DPCopyPropFn fn_prop = NULL;
    static DPCopyEventFn fn_event = NULL;
    static DPGetFloatFn fn_float = NULL;
    static void* client = NULL;

    if (!init_done) {
        init_done = 1;
        void* h = dlopen("/System/Library/Frameworks/IOKit.framework/IOKit", RTLD_LAZY);
        if (h) {
            fn_create   = (DPCreateClientFn)dlsym(h, "IOHIDEventSystemClientCreate");
            fn_match    = (DPSetMatchFn)dlsym(h, "IOHIDEventSystemClientSetMatching");
            fn_services = (DPCopyServicesFn)dlsym(h, "IOHIDEventSystemClientCopyServices");
            fn_prop     = (DPCopyPropFn)dlsym(h, "IOHIDServiceClientCopyProperty");
            fn_event    = (DPCopyEventFn)dlsym(h, "IOHIDServiceClientCopyEvent");
            fn_float    = (DPGetFloatFn)dlsym(h, "IOHIDEventGetFloatValue");
            if (fn_create && fn_match && fn_services && fn_prop && fn_event && fn_float) {
                client = fn_create(kCFAllocatorDefault);
                if (client) {
                    int p = 0xff00, u = 5;
                    CFNumberRef page = CFNumberCreate(kCFAllocatorDefault, kCFNumberIntType, &p);
                    CFNumberRef usage = CFNumberCreate(kCFAllocatorDefault, kCFNumberIntType, &u);
                    const void* keys[] = { CFSTR("PrimaryUsagePage"), CFSTR("PrimaryUsage") };
                    const void* vals[] = { page, usage };
                    CFDictionaryRef match = CFDictionaryCreate(
                        kCFAllocatorDefault, keys, vals, 2,
                        &kCFTypeDictionaryKeyCallBacks, &kCFTypeDictionaryValueCallBacks
                    );
                    fn_match(client, match);
                    CFRelease(match);
                    CFRelease(page);
                    CFRelease(usage);
                }
            }
        }
    }
    if (!client) return -1;

    CFArrayRef svcs = fn_services(client);
    if (!svcs) return -1;
    CFIndex n = CFArrayGetCount(svcs);
    int count = 0;
    for (CFIndex i = 0; i < n && count < max_sensors; i++) {
        void* svc = (void*)CFArrayGetValueAtIndex(svcs, i);
        void* ev = fn_event(svc, 15, 0, 0);
        if (!ev) continue;
        double temp = fn_float(ev, 15 << 16);
        CFRelease(ev);
        if (temp <= -20.0 || temp >= 130.0) continue; // Plausibility filter

        char name[64] = "sensor";
        CFStringRef prop = (CFStringRef)fn_prop(svc, CFSTR("Product"));
        if (prop) {
            if (CFGetTypeID(prop) == CFStringGetTypeID()) {
                CFStringGetCString(prop, name, sizeof(name), kCFStringEncodingUTF8);
            }
            CFRelease(prop);
        }
        strncpy(out[count].name, name, sizeof(out[count].name) - 1);
        out[count].name[sizeof(out[count].name) - 1] = '\0';
        out[count].celsius = temp;
        count++;
    }
    CFRelease(svcs);
    return count;
}

int dp_read_default_net_iface(char* buf, int buf_len) {
    // Simple non-spawning fallback handled in Go via route/preferred en1/en0 heuristic;
    // return 0 here so we never fork a process on every sample.
    if (buf && buf_len > 0) buf[0] = '\0';
    return 0;
}
