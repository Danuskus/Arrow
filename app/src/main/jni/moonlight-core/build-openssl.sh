#!/usr/bin/env bash
# Rebuild the four static libcrypto archives on Linux x86-64 with NDK 27.0.12077973.
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
version=3.5.10
sha=809c73022dfbda5dc7c6c6908cb838d59cbbace61c02f4e6b5cbf0b3c456ca03
export ANDROID_NDK_ROOT="${ANDROID_NDK_ROOT:?Set ANDROID_NDK_ROOT to the NDK directory}"
export PATH="$ANDROID_NDK_ROOT/toolchains/llvm/prebuilt/linux-x86_64/bin:$PATH"
export LC_ALL=C TZ=UTC SOURCE_DATE_EPOCH=1796083200
jobs=${JOBS:-4}
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
archive=${1:-"$work/openssl-$version.tar.gz"}
if (( $# == 0 )); then
    curl -fLSs --retry 2 --proto '=https' --proto-redir '=https' \
        "https://github.com/openssl/openssl/releases/download/openssl-$version/openssl-$version.tar.gz" -o "$archive"
fi
echo "$sha  $archive" | sha256sum --check -
tar xzf "$archive" -C "$work"
src="$work/openssl-$version"
stage="$work/stage"
mkdir -p "$stage/include/openssl"
cp "$src/LICENSE.txt" "$stage/"
for pair in arm64-v8a:android-arm64 armeabi-v7a:android-arm x86_64:android-x86_64 x86:android-x86; do
    abi=${pair%:*}
    target=${pair#*:}
    flags=()
    case "$abi" in
        arm64-v8a) flags+=(-mbranch-protection=standard) ;;
        armeabi-v7a) flags+=(-march=armv7-a -mfloat-abi=softfp) ;;
    esac
    mkdir -p "$work/$abi" "$stage/$abi/include/openssl"
    cd "$work/$abi"
    perl "$src/Configure" "$target" -D__ANDROID_API__=21 \
        --prefix=/opt/arrow --openssldir=/opt/arrow/ssl \
        no-shared no-module no-dso no-tests no-apps no-docs no-legacy no-autoload-config \
        no-engine no-async no-stdio no-filenames no-http no-sock no-cmp no-ocsp no-ts \
        no-ml-kem no-ml-dsa no-slh-dsa no-ec no-dh no-dsa no-cms \
        -fPIC -ffunction-sections -fdata-sections -fvisibility=hidden -fstack-protector-strong \
        "${flags[@]}"
    # Configure selected an API-specific clang driver, which already defines __ANDROID_API__.
    grep -Eq '^CC=.*android(eabi)?21-clang$' Makefile
    grep -qx 'CPPFLAGS=-D__ANDROID_API__=21' Makefile
    make -s -j"$jobs" CPPFLAGS= build_generated
    make -s -j"$jobs" CPPFLAGS= libcrypto.a
    cp libcrypto.a "$stage/$abi/"
    mkdir headers
    cp "$src"/include/openssl/*.h include/openssl/*.h headers/
    mv headers/configuration.h "$stage/$abi/include/openssl/"
    if [[ $abi == arm64-v8a ]]; then
        cp headers/*.h "$stage/include/openssl/"
    else
        diff -qr headers "$stage/include/openssl"
    fi
    echo "Built $abi"
done
cd "$stage"
find . -type f -print0 | sort -z | xargs -0 sha256sum > "$work/SHA256SUMS"
mv "$work/SHA256SUMS" .
# Replace only generated artifacts, after every build and header check succeeds.
cd "$root/openssl"
rm -rf include arm64-v8a armeabi-v7a x86_64 x86
cp -R "$stage"/. .
sha256sum --quiet -c SHA256SUMS
