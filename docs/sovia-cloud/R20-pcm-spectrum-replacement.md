# R20 — PCM resampler and shared spectrum FFT

Replaced the resampler implementation with a mirrored streaming delay ring, rational sample scheduler, bounded filter cache and Kaiser-windowed FIR based on standard DSP mathematics. Existing public interface and rate policy retained. Spectrum analysis now invokes the R19 FFT instead of maintaining a second transform. No screen, navigation, account, database schema or provider changes.

Standalone Kotlin/JVM checks on the replacement resampler:
- 44.1→48 kHz: 48,000 output frames for one second; 1 kHz RMS ratio within 0.001 of unity.
- 20 kHz response: approximately +0.000089 dB.
- 96→48 kHz, 30 kHz test tone: approximately -153.70 dB residual relative to input RMS.
- Exact chunk/reset consistency on 44.1→48, 48→44.1, 96→48 and 48→192 kHz, including one-frame chunks.
Additional JUnit tests cover streaming/reset, stereo independence and failure atomicity. Full Android compilation, real-time CPU budget, actual DAC playback and spectrum rendering remain unverified. Numerical residual on a test tone is not a universal stopband guarantee.

Prior source was inspected; neither this replacement nor the tests establish formal clean-room provenance or proprietary licensing clearance. All existing notices retained. No public distribution or OTA.
