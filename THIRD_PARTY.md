# Source and notices

Arrow’s Android client is distributed with the [GNU GPL v3 text](LICENSE.txt). Preserve the original source headers and notices. Components have their own terms. Before distributing an APK, match it to its source revision, submodules, native inputs and the notices embedded in the package.

## Upstream source

| Component | Revision and notices |
| --- | --- |
| Artemis Android, ClassicOldSong | [20.2.6, 4de0227](https://github.com/ClassicOldSong/moonlight-android/tree/4de0227fb6ae5c9ad9f7cc486aed7c3571f5f62f), based on [Moonlight Android](https://github.com/moonlight-stream/moonlight-android). See [credits](README.md#credits-and-license) and [selected changes](ARROW.md). |
| Moonlight common C | [ad329b2](https://github.com/ClassicOldSong/moonlight-common-c/tree/ad329b240f18826f320ce6a99226b36354b86b59), [GPL](app/src/main/jni/moonlight-core/moonlight-common-c/LICENSE.txt) and [Reed-Solomon notice](app/src/main/assets/third-party/Reed-Solomon.txt) |
| ENet | [115a10b](https://github.com/cgutman/enet/tree/115a10baa1d7f291ff5b870765610fd3b4a6e43c), [Lee Salzman’s license](app/src/main/assets/third-party/ENet.txt) |
| Opus | [1.5.2 source, archive preparation and hashes](app/src/main/jni/moonlight-core/libopus/README.md), [license](app/src/main/assets/third-party/Opus.txt) |
| OpenSSL | [3.5.10 source and build instructions](app/src/main/jni/moonlight-core/openssl/README.md), [license](app/src/main/assets/third-party/OpenSSL.txt) |
| ShieldControllerExtensions | [1.0.1, 48356a2](https://github.com/cgutman/ShieldControllerExtensions/tree/48356a2263839949fdfdf0795b3d8cc38edeef9b), [MIT license](app/src/main/assets/third-party/ShieldControllerExtensions.txt) |

## Android libraries

The [release runtime inventory](app/src/main/assets/third-party/Runtime.txt) records resolved coordinates, declared license names and SHA-256 hashes before shrinking. It includes transitive dependencies. Refer to [the bundled notices](app/src/main/assets/third-party/) for Apache 2.0, Bouncy Castle, JCodec, SLF4J, OkHttp’s Public Suffix List and other credits. Maven Central and Google Maven supply the Android libraries, with ShieldControllerExtensions from JitPack. Check the resolved versions again when dependencies change.

The WindowManager extension stub is test-only. See [its source and checksum](app/src/test/libs/window-extensions-1.4.0.origin.json) and [license](app/src/test/libs/window-extensions-LICENSE.txt). The Gradle wrapper JAR and distribution checksums are recorded in [the build guide](BUILDING.md).

## Visual material

Arrow uses the toolbar symbols and launcher vector under `app/src/main/res/drawable`, the Arrow palette, and Android test renders under `docs/images`. The screenshots use synthetic profiles and simulated menus. Other inherited resources retain their upstream source context in the Artemis revision above. The 0.9.6 Android TV banner uses a new Arrow vector and custom wordmark. The TV channel uses the Arrow launcher vector. Retired Artemis launcher and banner resources were removed. Keep the original project credits for inherited controls. This source tree omits the previous app’s store listings and deployment configuration.
