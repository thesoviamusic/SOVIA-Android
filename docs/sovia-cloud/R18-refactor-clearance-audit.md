# R18 — Refactor verification and licensing gate

**Disposition: NOT CLEARED for proprietary redistribution.**

Audited snapshot: `d3a3d03e4c0194ecc2f23750c8937de93719d5d9` on `sovia-refactor`.
Reference snapshot: `6b261d50162383735a58166815cd21690d248c3a` (after namespace refactoring, before R09).

## Exact Git-tree comparison

Both recursive trees were returned without truncation. Source here means tracked .kt, .java, .cpp, .c, .h and .hpp files, including tests and vendored code.

| Metric | Count |
| --- | ---: |
| All tracked files at audited snapshot | 2,864 |
| Source files at audited snapshot | 1,694 |
| Same path and blob SHA at reference snapshot | 1,633 |
| Same path, changed blob SHA | 31 |
| Source paths absent from reference snapshot | 30 |
| Legacy com/mochyy/mochymusic path entries | 48 |
| Native C/C++ source/header entries | 160 |

These counts measure file identity, not originality, percentage of copyright clearance, or functional completeness. The reference snapshot is already a modified project, not a verified upstream clean-room baseline.

## Retained legal and engineering blockers

- Root LICENSE remains GPL-3.0, unchanged.
- Native notice records JamesDSP/EEL2 code, mixed GPL and other terms, and unresolved permission questions. Optional libusb is identified as LGPL-2.1-or-later. Preserve all notices.
- Catalog and build declarations retain InnerTubeX v0.11.6, NewPipeExtractor v0.25.2, and Jellyfin Media3 FFmpeg 1.6.1+2. NewPipe declaration alone does not establish resolved linkage; inspect actual dependency graphs and artifacts, source licences, build options and notices.
- Main Crossmix renderer, portions of native DSP, provider implementations, database and UI source remain inherited or have unverified provenance. A new namespace, changed algorithm, or passing build does not change copyright ownership.
- Music distribution rights and provider terms are separate from software licensing.
- No licence or notice is removed by this gate. No release or OTA is authorized by this report.

## Validation

The refactor branch is enabled for the existing private Android CI workflow. The added branch-specific checks resolve the Universal GMS Fast runtime dependency report and run the corresponding JVM unit tests before building the existing test APK. Existing signing-certificate and Firebase-config checks remain unchanged. Reports are retained as CI artifacts. No deployment, release or OTA steps were added.

Build and test outcomes are not known at the time this report was written. Physical-device playback, USB DAC, Crossmix, offline downloads, existing-user update and data retention still require real device validation.

## Clearance criteria

A proprietary release requires verified rights to the entire distributed work, including an appropriate independently developed implementation or written permission from the relevant copyright holders, compatible resolved dependencies, complete third-party notices, and appropriate legal review. Prior GPL distributions retain their obligations.

Until that evidence exists, retain GPL terms and provide corresponding source as required for any distribution of the GPL-covered modified application.

Reference: https://www.gnu.org/licenses/gpl-faq.html
