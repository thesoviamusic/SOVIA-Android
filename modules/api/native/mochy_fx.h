/*
 * Compatibility declarations for native modules built against the legacy ABI.
 * New SOVIA modules should include sovia_fx.h and export SOVIA_FX_ENTRY.
 */
#ifndef MOCHY_FX_H
#define MOCHY_FX_H

#include "sovia_fx.h"

#define MOCHY_FX_ABI SOVIA_FX_ABI
#define MOCHY_FX_LINEAR SOVIA_FX_LINEAR
#define MOCHY_FX_LOG SOVIA_FX_LOG
#define MOCHY_FX_INT SOVIA_FX_INT
#define MOCHY_FX_CHOICE SOVIA_FX_CHOICE
#define MOCHY_FX_TOGGLE SOVIA_FX_TOGGLE
#define MOCHY_FX_ALL_CHANNELS SOVIA_FX_ALL_CHANNELS
#define MOCHY_FX_BITSTREAM SOVIA_FX_BITSTREAM
#define MOCHY_FX_STEREO_ONLY SOVIA_FX_STEREO_ONLY
#define MOCHY_FX_SHOWS_TAIL SOVIA_FX_SHOWS_TAIL

typedef sovia_fx_param mochy_fx_param;
typedef sovia_fx_meter mochy_fx_meter;
typedef sovia_fx_processor mochy_fx_processor;
typedef sovia_fx_processors_fn mochy_fx_processors_fn;

#define MOCHY_FX_ENTRY "mochy_fx_processors"

#endif
