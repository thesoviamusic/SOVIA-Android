# R15D/E — provider boundary and private revenue report viewer

This is a non-live handoff, not a completed advertiser integration. No SDK, network access, advertiser account, activation, payout, credentials, tracking, or actual ads. The disconnected adapter exposes readiness blockers, and all 14 previously named placements map to required capabilities. The QA build displays these blockers. The existing playback and Firebase claim code is untouched. Unknown/expired Premium status remains fail-closed. Normal builds keep the QA panel hidden.

Open `tools/sovia-ads/revenue-report.html` locally in a browser. It accepts aggregate JSON reports, rejects invalid or duplicate rows, separates currencies and computes report totals, CTR and eCPM. It never fetches data or stores it outside the page; figures come solely from the imported report. No report means unavailable, not zero earnings. It is not an authenticated shared admin backend. No user-level data or credentials should be included.

Live integration remains blocked pending verified eligible publisher, approval of the app and distribution rights, privacy/consent review, age-appropriate advertising controls and compatible formats. Start.io's publisher terms block minors under 18; its documented Android formats do not list standalone audio ads. Do not substitute video or the 30-second silent QA timer for actual audio inventory. An eligible responsible adult must independently handle any restricted publisher service. No client-side eligibility switch is provided.

The Android project must still be built and device-tested. The previous R15C workflow fix must be present. Test unit code via an actually available Gradle test task; do not reintroduce the unavailable Fast unit test task.
