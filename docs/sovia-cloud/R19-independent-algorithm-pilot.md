# R19 — Independent algorithm replacement pilot

Scope: the existing SOVIA Android refactor branch, not a new app. UI and navigation remain untouched. The replacement FFT uses the standard mathematical decimation-in-frequency algorithm, with a final index permutation. Its existing constructor and in-place forward-transform interface are preserved. The original project has been inspected, so this is not evidence of a formal clean-room process or legal clearance.

A local standalone Kotlin/JVM check passed 33 complex-input comparisons against direct DFT at sizes 1 through 1024, with absolute tolerance 0.001, and rejected an invalid size and undersized buffer. JUnit coverage is included; the complete Android suite and on-device lyrics-sync/audio-fingerprint behavior are not yet verified.

Prior CI run 50708275282 failed because :app:testUniversalGmsFastUnitTest was unavailable. The CI invocation now opts out of AGP 9's tested-build-type-only unit-test restriction. This is a targeted configuration fix; the next run must confirm it. Existing build/signing and Firebase configuration are retained.

No copyright or licence clearance is asserted. Root licence and all third-party notices remain unchanged. The rest of the inherited implementation, provider rights and design/assets provenance still require review.
