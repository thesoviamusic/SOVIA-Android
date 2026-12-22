# R31A — Home presentation implementation

Remaining work is organized by bounded screen and engine batches:
1. R31 Home (artwork color, carousel, screen sections, data flow and animation behavior).
2. R32 Search (local/remote presentation, filters, pagination and navigation).
3. R33 Library (shelves, playlists, browsing, sorting, interactions and storage).
4. R34 Now Playing (controls, lyrics, cover, gestures and transitions).
5. R35+ remaining playback, database, provider and native implementations, with third-party dependencies temporarily retained.
6. Feature parity (screen comparisons, device and regression tests).
7. Final provenance and licensing review.

These are work groups, not a guarantee that each takes one commit. R31A implements the artwork tone and alpha policy, replacing its calculations in HomeTopGlow, and unique lazy-item key handling in HomeScreen rows/grids. Existing unique keys, section content and ordering, gradient dimensions, Compose layout, animation duration and preferences are intended to stay the same. Repeated keys now receive distinct saved-state-compatible string keys; empty grids return without constructing invalid row counts. Duplicate occurrence keys can shift when earlier duplicate occurrences are inserted or removed. Gradient rounding may differ by one alpha level; visual parity is not verified.

Four JUnit tests added, not yet executed. HomeScreen, HomeCards and HomeViewModel still contain substantial inherited implementation. No dependency, database, account, signing, OTA or licence changes. Third-party components retained per current scope. No clean-room or proprietary clearance claim. Latest R30 native host checks passed; Android validation was in progress.
