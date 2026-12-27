/*
 * Source-compatibility declarations for native modules built against the legacy ABI.
 * Existing binaries continue to load through the legacy entry-point fallback.
 * New SOVIA modules should include sovia_fx.h and export SOVIA_FX_ENTRY.
 */
#ifndef MOCHY_FX_H
#define MOCHY_FX_H

#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

#define MOCHY_FX_ABI 1
#define MOCHY_FX_LINEAR 0
#define MOCHY_FX_LOG 1
#define MOCHY_FX_INT 2
#define MOCHY_FX_CHOICE 3
#define MOCHY_FX_TOGGLE 4
#define MOCHY_FX_ALL_CHANNELS 1
#define MOCHY_FX_BITSTREAM 2
#define MOCHY_FX_STEREO_ONLY 4
#define MOCHY_FX_SHOWS_TAIL 8

typedef struct mochy_fx_param {
    const char* id;
    const char* name;
    const char* unit;
    float min;
    float max;
    float def;
    int scale;
    const char* choices;
} mochy_fx_param;

typedef struct mochy_fx_meter {
    const char* id;
    const char* name;
    const char* unit;
    float min;
    float max;
} mochy_fx_meter;

typedef struct mochy_fx_processor {
    int abi;
    const char* id;
    const char* name;
    const char* category;
    const char* description;
    int param_count;
    const mochy_fx_param* params;
    int meter_count;
    const mochy_fx_meter* meters;
    int flags;
    void* (*create)(double rate, int max_block, int channels);
    void (*destroy)(void* self);
    void (*reset)(void* self);
    void (*set_params)(void* self, const float* values);
    void (*process)(void* self, float* left, float* right, int frames);
    void (*process_all)(void* self, float** channels, int count, int frames);
    void (*bitstream)(void* self, const uint8_t* data, int size, int64_t time_us);
    int (*latency)(void* self);
    void (*read_meters)(void* self, float* out);
} mochy_fx_processor;

typedef const mochy_fx_processor* const* (*mochy_fx_processors_fn)(int* count);
#define MOCHY_FX_ENTRY "mochy_fx_processors"

#ifdef __cplusplus
}
#endif

#endif
