# R15B — consolidated offline advertising QA

14 named placement previews within Home debug Ad Lab, not integrations into their actual screens. Four simulated completions per preview, silent 2 × 15 s timer, simulated Premium suppression, local allowlist, in-memory counters and JVM tests.

No provider SDK, production app ID, real ads, revenue, tracking, backend, or playback changes. Actual Premium, Firebase, OTA, signing, and user data remain untouched. Live advertising requires eligible publisher, app approval, distribution rights, privacy and consent handling, verified category controls and provider format support.

Test in a debug APK. Run the variant-specific JVM unit test task. Confirm the lab is absent in release. Metrics reset when the lab is disposed. No revenue is represented by counters.
