# Arrow release checklist

See [verification](VALIDATION.md) for the 1.0.0 candidate results. Use these checks when preparing a new release.

## Source and dependencies

- Review upstream changes, [third-party notices](THIRD_PARTY.md) and the [OpenSSL support table](https://openssl-library.org/source/). Keep Moonlight common code and ENet revisions paired.
- Verify a recursive checkout, the Gradle wrapper and native inputs against their recorded checksums. Run the [build and test commands](BUILDING.md) without owner signing material.
- Compare the runtime artifact inventory with the packaged notices. Inspect screenshots, history and archives for private data, credentials and signing files.

## Android builds

- Increase the version code. Update the version name and debug test form together.
- Run both unit suites, Android lint and the package comparison. Test the signed APK separately. Check the package ID, signing certificate, permissions, supported ABIs and 16 KB alignment.
- Test installing over the previous version and pairing from a fresh install. Keep the original installation intact. Test saved controls, desktop and game streaming, held inputs, disconnect and reconnect. Record hardware coverage separately from simulation.
- Check a narrow phone, large text and a supported foldable when available. Confirm cover controls release inputs on interruption.

## Distribution

- Keep an offline backup of the signing key outside the repository. Sign locally.
- Publish a tag for the exact source, the signed APK, its SHA-256 and complete source including pinned submodules. Compare the downloaded assets against local hashes.
- Verify the download, source and issue links while signed out.
