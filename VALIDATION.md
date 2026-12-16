# Arrow verification

## 1.0.0

The ARM64 release uses version code 23 and the signing identity from the test builds. The app source, native library inputs and dependencies are unchanged from 1.0.0-rc1 (code 22). The version fields and the debug-only test form were updated. The release build has no in-app test form.

### Release candidate results

The tester reported **6 passes, 0 issues and 0 skips** on the signed, minified candidate.

| Check | Result |
| --- | --- |
| Update over the previous build and retain the pairing and controls | Pass |
| Check Diagnostics and replay the tutorial | Pass |
| Connect to the PC over home Wi-Fi | Pass |
| Play with simultaneous inputs and release them | Pass |
| Interrupt a held input, disconnect and reconnect | Pass |
| Install separately, pair from scratch and stream the desktop | Pass |

The candidate passed 235 debug and 233 release test executions. The suites overlap. Android lint reported 393 warnings and no errors. These results describe the candidate. They do not establish compatibility with every phone, cover screen, host or controller. See the [build guide](BUILDING.md) to repeat the automated checks.

## 0.9.6 device results

The owner reported six passes, no issues and no skipped steps on a Galaxy Z Fold7. The update kept the existing pairing, local mode stayed enabled, a public address was rejected, game controls worked over Wi-Fi, Diagnostics passed, and the original connection preference could be restored. These results cover 0.9.6 only.

## 0.9.6 private tester

Install over the 0.9.5 ARM64 tester. Open **Settings → Diagnostics → Release checklist** or use the standalone six-step form. Check a real game, existing pairing, simultaneous cover input and reconnect. For a separate network review, compare local discovery and failure diagnostics with local mode on and off. No live traffic capture or device restore was performed in the automated checks.

- Version code 21. The signing certificate, Android permissions and native ARM64 library match 0.9.5. APK and ELF alignment checks passed. The unsigned release build passed the tester-content check.
- Seven debug and four release tests passed. These focused on local addresses, changing the switch, settings, profile isolation and tester diagnostics. The full previous regression suite was not repeated. Lint found zero errors and 393 warnings.
- The portable checklist passed four viewport sizes. Backup rules exclude the pairing files and databases for legacy backup, cloud backup and transfer.
- ARM64 tester SHA-256 `016548312ff4ca14edf4d56e9c27dcfcb4cac0a7b407a42f221c312a99f760e9`.

## 0.9.5 repository preparation

The 0.9.5 candidate uses version code 20. Its packaging changes isolate owner signing, remove debug-only paths from the four Opus archives and bundle notices. The gamepad, stream protocol and pairing code are unchanged from 0.9.4.

The [build guide](BUILDING.md) covers local checks. On a signed tester, open **Settings → Diagnostics → Release checklist**. Check the update in place, saved controls, audio, simultaneous inputs, reconnection and report persistence. Keep private keys, host details and PINs out of reports. Hardware validation for 0.9.5 is pending.

## 0.9.4 review

The ARM64 development APK uses version code 19. The package name, signing certificate and requested Android permissions match 0.9.3.1. Install it over the existing app to keep your pairings and profiles. The source archive excludes the development signing key. Keep the original owner backup private for future builds.

APK SHA-256 is `77d7d7309c6e0057529ae7ce3fe8a986148a43e460b19a947f494db8c6f8528b`.

### What changed

| What the review found | Change in 0.9.4 |
| --- | --- |
| Help opened a website immediately. The PIN prompt mentioned only Sunshine. | **? → Replay tutorial** opens the local tour. The two web options are labeled. Discovery and PIN guidance cover both Apollo and Sunshine. |
| Manual setup gave little guidance when discovery failed. | **+** explains the PC address, shows examples and flags a blank entry beside the field. Back returns to the PC list. |
| Hidden apps could accumulate in the internal list during refresh. All-hidden and empty lists looked alike. | Refresh reconciles visible and hidden entries. **View All Apps** reveals hidden items for this visit. To keep one visible, hold it and uncheck **Hide App**. An empty host list has separate guidance. |
| Back could drop edits to a stream profile. The two profile types were easy to confuse. | The stream profile page explains where layouts live. Back first handles search or section navigation. When leaving a changed draft, choose **Keep editing** or **Discard**. The check mark saves. The editor puts a renamed draft’s name first so it stays visible on a narrow screen. |
| Cancel could silently discard gamepad or cover edits. | Both editors use the same confirmation on Cancel and Back. A clean editor closes immediately. |
| A narrow stream menu hid the actions behind icons, and the live quit prompt used Yes and No. | The footer retains the three action names. **Cancel** returns to the stream. Confirming **Quit session** closes the PC app. **Disconnect** leaves it running. |

The ARM64 tester is 16,212,046 bytes (+9,476 compared with 0.9.3.1). The native streaming library is byte-for-byte identical. Arrow retains OpenSSL 3.5.10 LTS, the current Xbox driver behavior and the existing settings schema. Xbox compatibility work stays on the post-1.0 roadmap.

### Verification

Before the fixes, tests reproduced a silent exit from a changed stream profile, loss of a layout on Cancel and missing menu labels in a narrow window. The 0.9.4 source ZIP includes comparison images under `Arrow/verification/before-094` and the updated screens under `Arrow/verification`. These images were rendered by Android tests.

| Check | Result |
| --- | --- |
| Tester unit and simulated Android tests | 232 passed, none skipped |
| Release variant unit and simulated Android tests | 230 passed, none skipped. The two variants share most of their tests. |
| Android lint on the tester | No errors, 411 warnings. The previous build had 424. |
| Draft safety | Checked search and section navigation, clean exit, changed settings across activity recreation, keeping a renamed draft at 320 dp and discarding changes. |
| App list | Replayed repeated host responses, removal of a hidden app, an empty list and a temporary reveal in a simulated Android activity. |
| Narrow menu | Confirmed visible session action names without ellipses at 320 dp and at 300 dp with 145% text. |
| Package | Verified signature and 16 KB alignment of APK and ARM64 load segments. Version code increased from 18 to 19. No additional permissions. |
| Settings and native code | The preference definitions match 0.9.3.1. Native stream checks passed under emulation for ARM64, ARMv7, x86 and x86-64. This tester supports ARM64. |
| Test form | Verified the packaged checklist and its exclusion from the release variant. The portable form passed at four viewport sizes with offline use, save, reload, copy or export and reset. |

### Fold results

The tester subsequently reported all six 0.9.4 checks passed on the Galaxy Z Fold7 with an existing Apollo pairing. This covers Help, manual address entry, draft recovery, layout edits, canceling Quit and reconnecting. A fresh pairing and actually ending a session were outside the checklist.
