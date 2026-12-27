/*
 * SOVIA native audio processor ABI.
 *
 * A module may expose one or more real-time processors through a shared library.
 * The host reads the immutable descriptor table once and invokes each instance
 * from the playback pipeline. Processor callbacks must not block or allocate.
 */
#ifndef SOVIA_FX_H
#define SOVIA_FX_H

#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

#define SOVIA_FX_ABI 1

#define SOVIA_FX_LINEAR 0
#define SOVIA_FX_LOG 1
#define SOVIA_FX_INT 2
#define SOVIA_FX_CHOICE 3
#define SOVIA_FX_TOGGLE 4

#define SOVIA_FX_ALL_CHANNELS 1
#define SOVIA_FX_BITSTREAM 2
#define SOVIA_FX_STEREO_ONLY 4
#define SOVIA_FX_SHOWS_TAIL 8

typedef struct sovia_fx_param {
    const char* id;
    const char* name;
    const char* unit;
    float min;
    float max;
    float def;
    int scale;
    const char* choices;
} sovia_fx_param;

typedef struct sovia_fx_meter {
    const char* id;
    const char* name;
    const char* unit;
    float min;
    float max;
} sovia_fx_meter;

typedef struct sovia_fx_processor {
    int abi;
    const char* id;
    const char* name;
    const char* category;
    const char* description;
    int param_count;
    const sovia_fx_param* params;
    int meter_count;
    const sovia_fx_meter* meters;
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
} sovia_fx_processor;

typedef const sovia_fx_processor* const* (*sovia_fx_processors_fn)(int* count);
#define SOVIA_FX_ENTRY "sovia_fx_processors"

#ifdef __cplusplus
}
#endif

#endif
