#!/usr/bin/env bash
# Linux x86-64, Android NDK 27 and qemu-user. Optionally pass an older openssl/
# folder to check the same vectors against the prior build.
set -euo pipefail
root=$(cd "$(dirname "$0")/.." && pwd)
core="$root/app/src/main/jni/moonlight-core"
common="$core/moonlight-common-c"
crypto="$core/openssl"
bin="${ANDROID_NDK_ROOT:?Set ANDROID_NDK_ROOT}/toolchains/llvm/prebuilt/linux-x86_64/bin"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
# Digest of tag+ciphertext frames, independently computed with AESGCM and AES-CBC.
expected=45b3ae3db5adbc1f2226a50915f98159310a0e26ac34f86c4d0edea870a6f6a9
(cd "$crypto" && sha256sum --quiet --check SHA256SUMS)
for entry in arm64-v8a:aarch64-linux-android:aarch64 armeabi-v7a:armv7a-linux-androideabi:arm x86_64:x86_64-linux-android:x86_64 x86:i686-linux-android:i386; do
    IFS=: read -r abi triple machine <<< "$entry"
    echo "Checking $abi"
    for lib in "$crypto" "$@"; do
        compat=()
        # Old 32-bit 1.1.1q archives refer to Bionic's shared-only alias from unused UI code.
        if [[ $lib != "$crypto" && ($machine == arm || $machine == i386) ]]; then
            compat+=(-Wl,--defsym=bsd_signal=signal)
        fi
        "$bin/${triple}21-clang" -O2 -static -fno-emulated-tls -Wl,-u,test_tls -DLC_ANDROID -DHAS_SOCKLEN_T=1 -DHAVE_CLOCK_GETTIME=1 \
            -I"$lib/$abi/include" -I"$lib/include" -I"$common/src" -I"$common/enet/include" \
            -I"$common/reedsolomon" "$root/tools/stream_crypto_test.c" "$common/src/PlatformCrypto.c" \
            "$lib/$abi/libcrypto.a" "${compat[@]}" -ldl -latomic -lm -o "$work/test"
        "qemu-$machine" "$work/test" > "$work/result" 2>"$work/version" || { cat "$work/version" >&2; exit 1; }
        cat "$work/version"
        if [[ $lib == "$crypto" ]]; then grep -q '^OpenSSL 3\.5\.10 ' "$work/version"; fi
        echo "$expected  $work/result" | sha256sum --quiet --check -
    done
    echo "PASS $abi: GCM vector, 36 round trips, 24 invalid tags rejected, 12 legacy input frames, RNG smoke check, SHA-256 $expected"
done
