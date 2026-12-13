# R15C — actual local playback events and read-only account plan

Uses the existing Media3 PlaybackStats callback, counting ended sessions with at least 30 seconds of actual play time and no ad playback. The count caps at four and stays in memory. History-paused playback is excluded. Crossfade/short tracks and stats delivery timing may result in undercounting; this is not a production billing or ad scheduler.

Firebase ID token listener reads only a proposed server-owned boolean `soviaPremium` custom claim. Absent/malformed/expired claims or failed reads suppress eligibility; the client cannot grant Premium. Existing Firebase project and token issuance are untouched. No claim issuer was observed in the source reviewed. Account change resets the local count, but playback statistics are not attributed to a specific account; this diagnostic must not be used for advertiser reporting. No UID or playback metadata is logged or uploaded by this patch.

The Fast CI build is non-debug. Opt in using the manual workflow input `ad_qa` to expose the lab in a private test APK. Do not distribute the QA-enabled APK. Normal builds default off (debug builds retain the original lab). Unit tests are run before building if QA is selected.

No advertiser SDK, real ad insertion, revenue, targeting, payment, or account activation. Publisher eligibility, distribution rights, approved placements, consent and provider configuration must be verified before live activation.
