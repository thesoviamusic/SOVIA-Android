# R21 — EQ filter implementation and validation checkpoint

Replaced BiquadFilter.kt with a tangent-prewarped bilinear-transform calculation and direct complex-frequency response evaluation. Public API, five filter types, ordinary coefficient behavior and existing UI curve contract are retained. Invalid/nonfinite parameters yield a unity filter and extreme gain is bounded at ±120 dB. Coefficient setup allocates a six-element temporary array; no per-sample allocation is introduced by this file. Performance on the actual Android device is not verified.

Standalone Kotlin/JVM test using minimal equivalent data-model stubs passed 540 coefficient parameter combinations, 2,700 frequency-response comparisons and three boundary checks. The equivalent JUnit test is included but has not yet run on Android CI.

Prior R20 CI run 50799269072 compiled and executed 401 tests, with four failures:
- CrossmixTest: everyday picks only, and blends stay short (line 438).
- ModuleSecurityTest: safeModuleRoutesBlocksSensitiveAndAllowsSafeRoutes (line 292).
- AppSecurityHardeningTest: apkVerifierUrlAllowlistAndSafeFilename (line 175).
- AgslTranspilerTest: boxBlurPixels preserves solid color, spreads impulse symmetrically, and handles edge sizes (line 171).

Crossmix's existing default alwaysMix fallback permits a 10-second nominal blend and the test asserts 8.5 seconds for unmatched transitions; additionally exit-local tempo and final match may differ from the preliminary overlap check. These are possible causes, not a verified diagnosis of the failing input. No assertion was weakened, no test skipped, and no transition behavior changed in R21. The security and blur failures remain open. The previous APK packaging stage was skipped because tests failed.

No app UI, navigation, user data, source providers or signing modifications. Original source was inspected, so this work is not a formal clean-room certification. Root GPL and third-party notices are unchanged. Other inherited playback and DSP implementations remain.
