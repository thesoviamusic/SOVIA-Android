# R22–R23 — Linked-channel limiter, shared FFT and validation repairs

R21 CI run 50801305892 compiled and ran 403 tests; 399 passed, four failed (Crossmix, module route safety, OTA allowlist and fallback blur).

- Replaced the limiter with a fixed-size minimum segment tree, rolling envelope average, shared channel gain and circular raw PCM delay. Retains nominal 5 ms lookahead, 25 ms hold, 150 ms release and public API. Added PCM, clipping, chunk and mode-switch tests. Limiter CPU budget and actual audible parity are unverified.
- Audio Lab spectrum uses the existing R19 FFT rather than a duplicate transform; float rather than double FFT means small numerical differences are possible.
- Added missing youtube_login sensitive route, without expanding allowed module routes.
- Updated stale APK verifier assertions to require the actual signed SOVIA GitHub release URL and reject upstream URLs; the existing verifier policy, manifest validation and signing checks are untouched. Legacy nightly-link assertions remain as they were.
- Replaced fallback blur arithmetic with high-precision separable box passes and final 8-bit rounding, preserving three passes and edge extension. Fixes single-row/column processing and prevents repeated quantization from erasing dim impulses. Quantization can produce equal adjacent pixels, so the impulse assertion now tests non-increasing intensity, positive center and symmetry. No screen layout/style changes, but pixel-level output can differ slightly. JS numerical model passed 60 comparisons against direct convolution; Kotlin/Android implementation tests are pending.

Crossmix failure remains open: the test asserts shorter transitions than existing alwaysMix fallback can produce; actual failing plan needs to be inspected. No test skipped and no Crossmix policy changed. No licence clearance, OTA publication, or claim of formal clean-room provenance. Existing GPL/third-party notices retained.
