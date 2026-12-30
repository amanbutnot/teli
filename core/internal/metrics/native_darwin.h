#ifndef DOCKPANEL_NATIVE_DARWIN_H
#define DOCKPANEL_NATIVE_DARWIN_H

#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

typedef struct {
    uint64_t user;
    uint64_t system;
    uint64_t idle;
    uint64_t nice;
} DPCPUTicks;

typedef struct {
    uint64_t total_bytes;
    uint64_t free_bytes;
    uint64_t active_bytes;
    uint64_t inactive_bytes;
    uint64_t wired_bytes;
    uint64_t compressed_bytes;
    uint64_t purgeable_bytes;
    uint64_t external_bytes;
    uint64_t swap_total_bytes;
    uint64_t swap_used_bytes;
    uint64_t swap_free_bytes;
    int32_t pressure_level; // 1=normal, 2=warn, 4=critical
    int32_t ok;
} DPMemStats;

typedef struct {
    int32_t device_util_pct;
    int32_t renderer_util_pct;
    int32_t tiler_util_pct;
    uint64_t in_use_mem_bytes;
    uint64_t alloc_mem_bytes;
    char model[64];
    int32_t ok;
} DPGPUStats;

typedef struct {
    uint64_t total_bytes;
    uint64_t avail_bytes;
    uint64_t used_bytes;
    uint64_t bytes_read;
    uint64_t bytes_written;
    int32_t cap_ok;
    int32_t io_ok;
} DPStorageStats;

typedef struct {
    char name[32];
    uint64_t rx_bytes;
    uint64_t tx_bytes;
    int32_t up;
    int32_t is_loopback;
} DPNetIfStats;

typedef struct {
    int32_t pid;
    char name[64];
    uint64_t cpu_time_ns; // user + system
    uint64_t resident_bytes;
} DPProcEntry;

typedef struct {
    char name[64];
    double celsius;
} DPTempSensor;

int dp_read_cpu_ticks(DPCPUTicks* out_cores, int max_cores);
int dp_read_loadavg(double out_load[3]);
int dp_read_mem_stats(DPMemStats* out);
int dp_read_gpu_stats(DPGPUStats* out);
int dp_read_storage_stats(DPStorageStats* out);
int dp_read_net_ifaces(DPNetIfStats* out, int max_ifaces);
int dp_read_processes(DPProcEntry* out, int max_procs);
int dp_read_thermal_state(void); // 0=Nominal,1=Fair,2=Serious,3=Critical,-1=err
int dp_read_temp_sensors(DPTempSensor* out, int max_sensors);
int dp_read_default_net_iface(char* buf, int buf_len);

#ifdef __cplusplus
}
#endif

#endif
