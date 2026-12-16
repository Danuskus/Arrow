# Opus 1.5.2

Arrow inherited the four static libraries and headers from [Artemis 20.2.6](https://github.com/ClassicOldSong/moonlight-android/tree/4de0227fb6ae5c9ad9f7cc486aed7c3571f5f62f/app/src/main/jni/moonlight-core/libopus). Each archive reports libopus 1.5.2. The five headers match the official [1.5.2 source archive](https://downloads.xiph.org/releases/opus/opus-1.5.2.tar.gz), SHA-256 `65c1d2f78b9f2fb20082c38cbe47c951ad5839345876e46941612ee87f9a7ce1`. The upstream [v1.5.2 source commit](https://github.com/xiph/opus/tree/ddbe48383984d56acd9e1ab6a090c54ca6b735a6) matches the pinned submodule in Moonlight’s [Android dependency build](https://github.com/moonlight-stream/moonlight-mobile-deps/tree/fe475d3f055b4c69ee8f2bd0f31db2fe1a3437f2).

Arrow 0.9.5 removed debug sections containing build-machine paths with Android NDK 27.0.12077973, on Linux x86-64. No codec version or build options were changed. The original compiler version and build environment are unconfirmed. See [Opus copyright and license](../../../assets/third-party/Opus.txt).

## Reproduce the checked-in archives

From the root of an Arrow checkout, set `ANDROID_NDK_ROOT` to that NDK and `ARTEMIS` to an independent checkout containing the pinned Artemis commit. The following commands create temporary files only.

```sh
set -eu
base=4de0227fb6ae5c9ad9f7cc486aed7c3571f5f62f
path=app/src/main/jni/moonlight-core/libopus
temporary=$(mktemp -d)
for abi in arm64-v8a armeabi-v7a x86 x86_64; do
  git -C "$ARTEMIS" show "$base:$path/$abi/libopus.a" > "$temporary/$abi.a"
  "$ANDROID_NDK_ROOT/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-objcopy" --strip-debug "$temporary/$abi.a" "$temporary/$abi-stripped.a"
  cmp "$temporary/$abi-stripped.a" "$path/$abi/libopus.a"
done
(cd "$path" && sha256sum -c SHA256SUMS)
```

## Independent source build

For a source rebuild, initialize the opus submodule at the pinned moonlight-mobile-deps revision in a fresh clone. Follow its [opus-android.sh](https://github.com/moonlight-stream/moonlight-mobile-deps/blob/fe475d3f055b4c69ee8f2bd0f31db2fe1a3437f2/opus-android.sh) with `NDK` set to the NDK root. Use Android API 21. **For ARMv7, remove the script’s `--enable-fixed-point` option.** Use its floating-point configuration for all four architectures. When building the pinned release tarball, use the included configure script. Set CC and CXX to the NDK target compilers and AR, RANLIB and NM to their LLVM counterparts.

A separate NDK 27 comparison decoded 270 simulated packets per architecture across stereo, 5.1 and 7.1 channels, including lost frames, at 48 kHz. With floating point, all 403,200 output samples per target matched the corresponding inherited decoder. The stock fixed-point ARMv7 configuration gave different output. The archive hashes from independent compilation differ. This test measures decoded samples under emulation and does not assess physical playback. Keep the original libraries until a hardware-tested change.
