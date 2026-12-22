# R28 — UI timing, crop geometry and signed APK evidence

Verified baseline: R27 commit 3d5cde63f25137ed85577bbd8c53958c1b1eb1e6; CI run 50806256419 succeeded (unit tests, universal APK build and original signing certificate verification). This is a tested development baseline, not legal clearance.

Stage 7 partial: replacement of player frame-clock implementation with a deterministic timing model; existing public constructors and animation timing constants retained. The clock resets when its source disappears and invalid rates are handled; ordinary playback smoothing and offset behavior are retained. Replaced video crop geometry with a scale constrained by viewport coverage and maximum allowed crop loss. Existing letterbox detector/stabilizer, layouts, assets, gestures and Compose screens remain. Small floating-point differences are possible. Five new JUnit tests cover the frame clock and video transform. No screenshot or physical-device parity has been established.

Stage 8 partial: direct build declarations retain Media3 FFmpeg (org.jellyfin.media3:media3-ffmpeg-decoder:1.6.1+2), InnerTubeX v0.11.6 and local provider modules. NewPipe v0.25.2 is declared in the version catalog; its resolved linkage must be checked. CMake statically links usb1 into mochypass and jamesdsp_eel2 into mochyfx. The native notice identifies libusb LGPL-2.1-or-later and mixed JamesDSP/EEL2 terms. The exact rights and compatible replacement path must be verified; do not remove notices or disable working features to make an inventory appear clean.

Stage 9 partial: added a post-signature CI evidence generator that inventories every packaged native library by ABI and SHA-256, records notice filenames and hashes the APK and resolved runtime dependency report. The script has a synthetic APK unit test and explicitly records NOT_ESTABLISHED as clearance. It is scoped to the refactor branch and does not publish or change signing. Native library inventory cannot establish statically linked components on its own.

Stage 10: pending. Remaining requirements include substantial inherited UI, playback, data/provider and native code replacement or valid commercial permissions; full dependency and asset provenance; real device/screenshot comparisons; final licence review and confirmation of rights to music content. The current GPL and third-party terms remain in effect. No licence or content rights are claimed by this commit.

Tests for R28 have been written but not yet executed. R27 is the last verified successful Android build.
