# Building Arrow

Use JDK 17, Android SDK Platform 36, Build Tools 35.0.0 and NDK 27.0.12077973. Install the SDK components in Android Studio or with the Android SDK command line tools. Set `JAVA_HOME` and `ANDROID_HOME` for your machine. The Gradle wrapper requests Gradle 8.13. The first build downloads dependencies.

## Local build

From a Git clone, initialize the pinned native sources. In a complete source archive that already contains both nested source trees, skip the submodule command.

```sh
git submodule update --init --recursive
./gradlew :app:assembleNonRoot_gameDebug -ParrowAbi=arm64-v8a
```

On Windows use `gradlew.bat`. Omit the ABI property to target all four architectures. Find the tester in `app/build/outputs/apk/nonRoot_game/debug/`. The Android plugin signs it with your own debug key by default. Use a separate device or emulator if you already have the owner-signed tester. Uninstalling Arrow deletes local app data, including pairings.

## Checks

```sh
./gradlew :app:testNonRoot_gameDebugUnitTest :app:testNonRoot_gameReleaseUnitTest :app:lintNonRoot_gameDebug :app:assembleNonRoot_gameRelease -ParrowAbi=arm64-v8a
python3 tools/verify_build_variants.py app/build/outputs/apk/nonRoot_game/debug/app-nonRoot_game-debug.apk app/build/outputs/apk/nonRoot_game/release/app-nonRoot_game-release-unsigned.apk
python3 tools/verify_keyboard_bridge.py
```

The last check also needs Python 3, GCC and Linux. The package comparison checks the tester checklist and shared features after shrinking. Run it against the final signed artifact again before publishing. The tester’s portable form can be generated with `python3 tools/make_release_form.py build/forms` and tested with `python3 tools/check_release_form.py build/forms/Arrow-VERSION-test-form.html`, which needs Playwright for Python and Chromium.

## Signing

The default release output is unsigned. To opt in for one variant, pass `-ParrowTesterSigning=/private/path/tester.properties` or `-ParrowReleaseSigning=/private/path/release.properties` for that invocation. Use a private Java properties file containing `storeFile`, `storePassword`, `keyAlias` and `keyPassword`. Paths may be absolute or relative to the project root. Missing requested settings stop the build. Keep the files and keystore outside tracked source. Never attach them to an issue, release, source archive or pull request.

Updates must retain the application ID, use a compatible signing certificate and increase the version code. Verify the APK with the Android SDK’s apksigner and compare the certificate with the previous build. Keep an independent offline backup of any key used for distribution.

## Tool integrity

[Gradle 8.13 checksums](https://gradle.org/release-checksums/)

- Wrapper JAR SHA-256 `81a82aaea5abcc8ff68b3dfcb58b3c3c429378efd98e7433460610fecd7ae45f`
- Binary distribution SHA-256 `20f1b1176237254a6fc204d8434196fa11a4cfb387567519c61556e8710aed78`
