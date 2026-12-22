# R31B — Home card component replacement

Replaced the complete HomeCards.kt implementation as one component family, not a patch to R31A. All public functions, overloads, parameter names and presentation constants have been retained. The implementation shares an artwork renderer, text renderer, options control and loading-cover component across the cover, video, track, hop-in and skeleton presentations. The existing typography adapters, image loaders, indicator, highlight, shared-transition helpers and resources remain dependencies. No R31A files have been edited.

Behavior targeted: circular and square artwork, optional custom artwork, active playback indicators, two-line card metadata, accessibility label for more actions, ranking, song marks, long press, optional badges, video thumbnail fallback, compact-grid size preferences, font-scaled track heights and loading placeholders. Existing sizes and colors have been used to preserve the screen appearance. The new shared components may introduce composition or measurement differences; actual visual parity is not established.

This is a full replacement of one source file's implementation, not of the entire Home module. HomeScreen orchestration, HomeViewModel, recommendations and other inherited helpers remain. The new code was authored after examining the inherited code and is not a formal clean-room implementation. Existing licence and third-party obligations remain. No APK or OTA has been manually published, and no manual build or device testing was requested at this stage. Automatic CI remains enabled.

Static validation: matched the public declaration names and overload counts in the original and replacement. Android compilation and device tests remain unverified.
