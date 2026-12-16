# OpenSSL in Arrow

Arrow 0.9.3.1 uses **OpenSSL 3.5.10 LTS**, released December 1, 2026. The native Moonlight stream library links the static `libcrypto.a` archive for its target architecture. The pinned `PlatformCrypto.c` uses AES-128-GCM, AES-128-CBC and random bytes. Android's existing pairing and HTTPS code handles the host connection as before.

The build supplies a built-in default provider. It omits the unused TLS archive, dynamic providers, the legacy provider, external configuration loading, networking and selected public-key algorithms. This configuration is specific to Arrow's streaming code. Recheck these choices if the native dependencies start using other OpenSSL functions.

## Source and provenance

- [OpenSSL release and support information](https://openssl-library.org/source/)
- [Source tarball](https://github.com/openssl/openssl/releases/download/openssl-3.5.10/openssl-3.5.10.tar.gz) and [detached signature](https://github.com/openssl/openssl/releases/download/openssl-3.5.10/openssl-3.5.10.tar.gz.asc)
- SHA-256 `809c73022dfbda5dc7c6c6908cb838d59cbbace61c02f4e6b5cbf0b3c456ca03`
- The verified signature uses signing subkey `C46ED3F2CBEFDA1FDAADA44264ED7B1DCCE71CB2` of primary key `B146647E45A7B33947AB226B2A2C87D161692D40`.
- OpenSSL Project Authors, [Apache License 2.0](LICENSE.txt). Upstream source is unmodified. Arrow maintains the build options in [build-openssl.sh](../build-openssl.sh).

## Rebuilding

Normal Android builds use the committed archives. For a refresh, use Linux x86-64 with Bash, Perl, GNU Make, GNU coreutils, curl, tar, gzip, diff and Android NDK 27.0.12077973. Run the following from the repository root. Set `ANDROID_HOME` to your Android SDK first.

```sh
export ANDROID_NDK_ROOT="$ANDROID_HOME/ndk/27.0.12077973"
core=app/src/main/jni/moonlight-core
JOBS=4 bash "$core/build-openssl.sh"
(cd "$core/openssl" && sha256sum -c SHA256SUMS)
```

For an offline rebuild, pass the local source tarball path as the first argument. The script checks the pinned SHA-256 in both modes. Recheck the upstream signature when changing the pin. Rebuild all four targets together. The NDK target API is 21. Each architecture has its own generated configuration header. All other public headers are checked for equality. Two independent builds of this revision produced matching hashes with the same toolchain.

## Checking compatibility

Install the QEMU user-mode tools for aarch64, arm, i386 and x86_64. With the same NDK environment, run the following from the repository root.

```sh
bash tools/verify_stream_crypto.sh
```

An optional argument can point at the extracted `openssl` directory from Arrow 0.9.3. The check compiles Android executables using the actual Moonlight crypto wrapper. It tests an AES-GCM known answer, two IV sizes, CBC audio, continuous legacy CBC input, tag rejection and basic random generation. It compares a deterministic 31,106-byte transcript to a fixed SHA-256 value derived independently from the test inputs. The transcript contains synthetic data only.

A static test executable includes a thread-local alignment marker for Bionic. The previous 32-bit archives also need a test-only signal alias. These adjustments stay in the test harness. The application uses its ordinary shared-library build.

Tests under emulation cannot measure phone latency, heat or battery use. Confirm an actual Apollo connection, game audio, inputs, resumed sessions and sustained play using the release checklist.
