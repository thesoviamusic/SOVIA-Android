# R40 — Small implementation batch

Baseline: R39B 627e7bef3daaa0e586a94014783c6eaa0d86034b; native host tests, Android unit tests, universal APK and signature verification all succeeded (run 50948123510).

This commit changes 50 previously untouched production Kotlin source paths, with a regression test file and this note. The batch includes queue continuation ownership, tuning persistence, stream format display, artist and genre caching, settings and player helpers, bitmap sizing, layout bounds, permission/network state, paired-device UI, playlist import and animation behavior. Existing identifiers, signing, database schema, provider configuration, OTA and third-party dependencies are unchanged.

Behavior changes include suppression of duplicate requests and actions, stricter invalid-value handling, bounded caches/image reads, lifecycle-aware flow observation, and disabled-state rendering. Pairing permission checks and wire metadata remain in place. The playlist import still has multiple database operations rather than a proven atomic import transaction. This work does not establish independent copyright provenance. Existing license notices remain. Physical-device parity and R40 compilation/tests are not yet verified. No public release or OTA.
