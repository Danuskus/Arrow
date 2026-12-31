# Arrow 1.1 upstream review

Reviewed December 29, 2026 against Arrow 1.0.0 (`77487d0`). These are source comparisons against the default branch snapshots available for review. They do not identify the installed host version. Build 24 includes the poster provider adaptation below.

## A1 desktop clarity

- [Apollo launch settings](https://github.com/ClassicOldSong/Apollo/blob/adc5c5a0bd80831ce495434bb16aee2cd4175fb8/src/process.cpp#L196-L216) give a non-100% application scale precedence over the client request. Apollo uses the resulting dimensions for the [virtual display](https://github.com/ClassicOldSong/Apollo/blob/adc5c5a0bd80831ce495434bb16aee2cd4175fb8/src/process.cpp#L285-L319). This is separate from Windows text scaling and the encoded video dimensions.
- In checks 02–04 record the host version, Arrow resolution scale and Apollo app override if available. Label the client value **requested**. Record actual Windows display pixels and DPI scaling separately. Never infer the active monitor from the shortcut sent. Distinguish a new session from a resume.
- Example for interpreting the readout — a 1280 × 720 request with a 150% host override can produce a 1920 × 1080 virtual desktop while the stream remains 1280 × 720. Verify all values before drawing conclusions. Keep saved settings unchanged during baseline measurement.
- [Artemis changes](https://github.com/ClassicOldSong/moonlight-android/compare/4de0227fb6ae5c9ad9f7cc486aed7c3571f5f62f...c5cf27f4dc822db0e863c4691e7a70c74bea977a) include a stream container shared by layout and input, alongside stereo rendering work. The performance text still references initial dimensions. Keep A1 diagnostics independent. No verified drop-in clarity fix emerged from this pass.

## Separate follow-ups

1. **Completed in Build 24** — adapted [Moonlight's poster provider fix](https://github.com/moonlight-stream/moonlight-android/commit/ac389578b6f2bfca107f21e6756355f48f56d81b) for Arrow’s exported provider. The regression test checks valid posters, malformed IDs, missing files, incorrect paths and write requests.
2. **A2–A3** — compare Artemis container bounds, zoom and touch mapping against Arrow's hidden-gamepad preview and Fold layouts. Reuse only if it improves preview accuracy without introducing stereo rendering dependencies.
3. **Controller pass** — compare [Moonlight Xbox initialization](https://github.com/moonlight-stream/moonlight-android/blob/ac389578b6f2bfca107f21e6756355f48f56d81b/app/src/main/java/com/limelight/binding/input/driver/XboxOneController.java) with Arrow for Microsoft product IDs 0b05, 0b12 and 0b13. Arrow already handles 0b12 with a different packet. Verify wired startup and reconnect separately from Bluetooth.
4. **Native maintenance** — [common C](https://github.com/ClassicOldSong/moonlight-common-c/compare/ad329b240f18826f320ce6a99226b36354b86b59...c999436858471dfefa7617af3b7dc03ec1644ce4) and [ENet](https://github.com/cgutman/enet/compare/115a10baa1d7f291ff5b870765610fd3b4a6e43c...dc2b340ad5014bdda041b331a118410569475e04) are five and seven commits ahead of the respective pins. File lists reviewed only. Check Android applicability and compatibility before changing either pin.

Repeat the review before RC, including native dependency maintenance and notices in [THIRD_PARTY.md](../THIRD_PARTY.md). Track already adapted changes in [ARROW.md](../ARROW.md). For each backport record the upstream revision, local adaptation and test result.

## RC1 refresh · December 31, 2026

Compared the default branch heads with the December 29 snapshots above. Artemis, Moonlight Android, Apollo, ClassicOldSong common C and ENet each showed zero commits ahead and zero behind. The [OpenSSL source table](https://openssl-library.org/source/) lists the pinned 3.5.10 on the supported 3.5 LTS line. Keep current pins for RC1.

- Common C still has five commits beyond Arrow's pin, including IPv6 fallback, a CGN mask correction and an empty payload API. ENet has seven, largely platform-specific changes plus local address handling. No new commits or demonstrated connection regression in this cycle justify changing the pair. This is a revision and change summary review, not a native audit.
- Moonlight uses SERIES_S_INIT for Microsoft 0b05, 0b12 and 0b13. Arrow uses ONE_S_INIT for 0b12. A6 check 13 cannot establish wired compatibility. Keep this as a separate hardware follow-up.
- Retain the Build 24 poster fix. Review the network hardening candidates already listed in VALIDATION.md for release impact. Document any concrete blocker before changing scope. No backports taken in this refresh.
- Follow-up in the RC1 review read the December network commits and the source changes beyond both native pins. [Findings](../VALIDATION.md#outstanding-network-changes). The native changes concern iOS, Windows, consoles, FreeBSD and address handling. No fault was shown on Android, so the pins stay.
