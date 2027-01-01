# Arrow verification

## 1.1.0 stable · Build 31

The signed ARM64 build uses the same release source, resources and dependencies as the tested RC1. The merged manifest changed only in version name and code. The native library differs only in the 20-byte build ID. The compiled app includes its new version string.

- Verified the update certificate, package ID, permissions, ARM64 ABI, non-debuggable release configuration, APK and ELF 16 KB alignment and exclusion of tester features.
- Lint reported 0 errors and 385 warnings. All three debug checklist tests and the Chromium form checks passed. The full suite and device results below belong to RC1. Build 31 has not had a separate device run.
- Signed APK SHA-256 `56fc673e1fdd9e6f5b5df35645242519ab83cf06ef102653fe2db6ab2cd5e7b4`.

## 1.1.0-rc1 release candidate

Build 30 · **16 passed, 0 issues, 1 skipped, 0 pending** on the signed, minified Fold7 candidate. [Assignment](docs/RC1.md) · [Release notes](docs/release-1.1.0.md) · [RC1 checklist](https://github.com/Danuskus/Arrow/blob/1c477934b7dd150aa7567661187b9604ee315d5c/app/src/debug/assets/arrow-tests.json). Implementation base `c5be193b39d7efaa1932d813fe57a364df69a227`.

### Device results

| # | Check | Screen | Result |
| --- | --- | --- | --- |
| 01 | Is the text sharp? | Unfolded | Skip |
| 02 | Update in place | Both | Pass |
| 03 | The normal app | Both | Pass |
| 04 | Local network only | Unfolded | Pass |
| 05 | Move the picture and click | Unfolded | Pass |
| 06 | Fold with your picture | Both | Pass |
| 07 | Keyboard and back | Both | Pass |
| 08 | Small window | Unfolded | Pass |
| 09 | Everything at once | Unfolded | Pass |
| 10 | Your own button and color | Both | Pass |
| 11 | Interrupted while holding | Unfolded | Pass |
| 12 | Disconnect, reconnect, monitors | Unfolded | Pass |
| 13 | Restore your setup | N/A | Pass |
| 14 | Copy, change, copy again | N/A | Pass |
| 15 | Pair from scratch | N/A | Pass |
| 16 | Controller with a cable | Unfolded | Pass |
| 17 | Controller over Bluetooth | Unfolded | Pass |

All 13 core checks passed. The tester confirmed check 06 after the initial report. Clicks landed correctly and the placed picture returned on unfolding. Fresh pairing and both controller connection types passed. The controller model was not recorded.

### Blocker found and repaired

With picture in picture on, a placed picture wider than 2.39:1 or taller than 1:2.39 decided the shape of the small window. Android refuses such a shape by throwing in the app, which ends Arrow when the stream connects or the layout changes. Stretching came with A3, so 1.0.0 could only reach this with an unusual stream or window shape. Picture in picture is off by default.

- **Reproducer** `ArrowPictureInputTest.aStretchedPictureStaysWithinAndroidsLimitsForTheSmallWindow` compares the shape Arrow asks for with the limits in Android's own resources. Before the repair it got 5.33:1.
- **Repair** Arrow asks for the nearest allowed shape. Other shapes are unchanged. Moonlight's [bb18b2a](https://github.com/moonlight-stream/moonlight-android/commit/bb18b2a) ignores the same exception and was not copied.
- The exception itself comes from Android's system process, which the tests don't have. Check 08 covers it on the phone.

No other blocker was demonstrated.

### Review of 1.0.0 to A6

| Area | Evidence |
| --- | --- |
| Pairing and local networking | PairingManager, AndroidCryptoProvider, ComputerDatabaseManager, LocalNetwork, NvHTTP and PreferenceConfiguration match the 1.0.0 sources |
| PC list and settings | PcView, StreamSettings, ArrowSettingsView and ProfilesAdapter changed. The A5 Fold7 results cover navigation, connection state, settings and profile selection |
| Control profiles, both front layouts, cover, toolbar, shortcuts | 1.0.0 itself saved three profiles with moved controls, custom buttons, edited covers, a damaged entry and one from before panels were saved. A second set came from before profiles existed. Both versions opened them on both screens, in landscape and upright. Every front control has the same place, size and visibility. The cover layouts read back the same |
| Picture after the update | The same place, except one pixel row or column from A1's rounding fix |
| Saved values after opening and switching | None changed |
| Exported profiles | 1.0.0's exports import with identical contents |
| Startup profile, held inputs, monitor cycle, disconnect and quit | Reviewed in source. Existing tests pass |
| Permissions, exported screens | Same 13 permissions as the published 1.0.0. The one new screen is not exported |
| Native code | Pins and inputs unchanged. The library matches the published 1.0.0 except for its 20-byte build ID |
| Notices | All 80 resolved libraries match the packaged inventory by name and SHA-256 |
| Private data | No match in the changes for local paths, keys, passwords or signing files. The images carry no metadata |

The comparison with 1.0.0 was a one-time run outside the repository.

### Outstanding network changes

Compared Moonlight's December changes with Arrow's source. All of these behave as they do in 1.0.0, and none was demonstrated as a blocker. No backports taken.

| Change | In Arrow |
| --- | --- |
| `65abc3b` no redirects | Local network only already refuses them. Otherwise a device posing as the PC could send Arrow's request elsewhere, with its client ID |
| `fe34100` numeric addresses only | Local network only already filters what a PC reports. Otherwise a reported name is looked up |
| `2566159`, `fc6140a`, `0b098b3` size and time limits | Missing. A faulty PC could send an endless reply |
| `4a0a76b`, `6f5349a` malformed replies | By reading, a port that isn't a number is not caught while checking a PC, so a faulty or hostile device on the network could end Arrow |
| `fe32803` subnet check | Only affects a hint after adding a PC fails |
| `bc86213`, `3323ab8` decoder buffers and HDR data | No report or reproducer |

Recommended as one tested change right after 1.1.0, the first four rows first.

### Independent RC1 verification

Reviewed `f7fc78e837a6ff528636513c7618051b06e71a3a`. The only change under app/src/main since the reviewed A6 source is the picture-in-picture aspect ratio guard. The checklist now reminds testers to note and restore Picture-in-Picture, include both optional readings and verify the stretched picture before pressing Home.

- 357/357 debug and 347/347 release checks passed with the committed Android 13 and 15 configurations. No skips. Both suites include the stretched-picture regression and controller-light check.
- Verified the wrapper and distribution checksums, both pinned native source trees and the OpenSSL and Opus input checksums. The 82 inventory lines represent 80 distinct dependencies. Two identical entries repeat for AndroidX Core and Lifecycle ViewModel. All 80 coordinates and hashes match the resolved release graph.
- The keyboard bridge and portable form passed, including one-tap copy, edit and recopy in Chromium.
- Lint returned 0 errors and 385 warnings. The signed minified ARM64 APK matches the published 1.0.0 certificate, permissions and bundled notices. It is non-debuggable, passes APK and ELF 16 KB alignment and excludes the tester checklist and readout. The native library differs only in its 20-byte build ID.
- Signed RC1 SHA-256 `d0259fc067aa36a5c50025e35c9a233be7b4bca4319130fb8a1d2a43a65d277b`. Installation, first launch and live picture-in-picture passed on the device.

### Original implementation checks

SDK 36, Build Tools 35.0.0, NDK 27.0.12077973. The implementation run substituted Android 13 for Android 15 in a separate copy with a fresh worker every 22 classes.

| Check | Result |
| --- | --- |
| Debug suite, Android 13 | 349 of 350 passed |
| Release suite, Android 13 | 339 of 340 passed |
| Lint | 0 errors, 385 warnings, same as Build 29 |
| Release package | `com.danielwaite.arrow`, 1.1.0-rc1, code 30, ARM64 only, not debuggable, 16 KB alignment |
| Shrinking | Every screen and view that is opened by name is still there. No tester menu, checklist or readout |
| Keyboard bridge and stream encryption | Passed, encryption on emulated processors |
| Offline form in Chromium, including copy, edit and recopy | Passed |

The one failure in both is again `ControllerLightTest.burstKeepsOnlyLatestColorAndCloseCancelsPendingWork`, which passes on Android 15 in the independent runs. The shrunk app itself was inspected, not run.

### Remaining limits

- Optional check 01 was skipped. The visual difference between physical and virtual displays remains unmeasured. Keep the existing resolution defaults.
- Wired and Bluetooth checks passed for the tested setup. Compatibility with individual product IDs in the [upstream review](docs/upstream-1.1.md) remains unconfirmed.
- Older Classic layouts may overlap until they are edited or reset. New words are in English only.

## 1.1.0-a6 starting layouts

Build 29 · **14 passed, 0 issues, 0 skipped, 0 pending** on the Fold7. All three optional checks passed.

| # | Device check | Screen | Result |
| --- | --- | --- | --- |
| 01 | Keep your current setup | N/A | Pass |
| 02 | Look, then cancel | Both | Pass |
| 03 | Fold while naming | Both | Pass |
| 04 | Custom and the editor | Unfolded | Pass |
| 05 | Fullscreen | Both | Pass |
| 06 | Handheld | Both | Pass |
| 07 | Desktop | Unfolded | Pass |
| 08 | Back to your own profile | Both | Pass |
| 09 | The star decides the next stream | Unfolded | Pass |
| 10 | Restore and remove | N/A | Pass |
| 11 | Copy, change, copy again | N/A | Pass |
| 12 | Large text and TalkBack | Folded | Pass |
| 13 | Controller or keyboard | Unfolded | Pass |
| 14 | Export and import | N/A | Pass |

The combined controller or keyboard check does not identify the device or connection type. Desktop passed as a control layout. Display sharpness is a separate question.

[Build 29 checklist](https://github.com/Danuskus/Arrow/blob/5897030e6dd9ef86c873961701ae5949d6f3bb86/app/src/debug/assets/arrow-tests.json) · [Starting layouts](docs/starting-layouts.md). Implementation base `aa54678b075341a4989a8f75f9b1873f2954676b`.

### Found on the way

| In Build 28 | Now |
| --- | --- |
| Classic's built-in places overlap on the unfolded Fold7. View covers 92% of Menu, and the trackpad button lies entirely over the right stick. Upright, most controls leave the screen | New profiles get places of their own that fit every tested screen. Existing profiles are unchanged, so they keep the overlap |
| A fold in settings closed the New profile window and lost what was typed | The window, the choice and the text stay |
| A new profile was saved in several steps | Its files first, then the list, the one in use and the star in one write |

### Saved values compared

A fixture imitates two profiles saved by Build 28. Each has different Classic and Handheld buttons, a cover, a grid, a toolbar, a shortcut, pictures and an icon. One has a position without panel numbers, as older versions saved them, and a damaged entry. One profile is in use and the other has the star.

| Action | Saved values that changed |
| --- | --- |
| Open the list and New profile, try all four choices, type a name and cancel | None |
| Five names that aren't allowed | None |
| Fold or leave the settings screen with the window open | None |
| Create each of the four | The new profile's own files, the list and the one in use. The star only when asked |
| Switch between the two old profiles | Only which one is in use |

### Preview and play

![New profile in Build 28 and Build 29, folded and with large text](docs/images/a6-new-profile.png)

![Preview and play, unfolded and folded](docs/images/a6-preview-play.png)

On six screens, for all four choices and both bases of Custom, the preview's controls have exactly the places play gives them, and the video differs by at most a pixel. In Fullscreen, Handheld and Desktop's gamepad, each control is on the screen and touches no other. The pictures come from Android's own drawing code without a phone. The gray area stands for the video.

### Independent review

Reviewed `e1baed2f08f97aca59a1a77353cfe8a1698f6a75`. Both Classic reset paths still restored the overlapping legacy positions. Confirming a reset in settings now uses the new Fullscreen positions. Editor Reset uses the same reference panel, remains a draft and supports Undo. Opening or upgrading a profile leaves its layout alone. The regression test compares both resets against a new profile and checks the folded layout after saving unfolded.

- The corrected arm64 build passed 356/356 debug and 346/346 release tests using the committed Android 13 and 15 configurations, including controller lights. Nothing skipped. Test workers restarted every 22 classes.
- Lint found 0 errors and 385 warnings, down from 388. The keyboard bridge, tester and release package separation, update certificate and 16 KB APK alignment passed.
- The updated checklist includes Reset and Undo on Test Custom. Offline Chromium checks passed, including copy, edit and recopy.
- Signed private tester SHA-256 `5e09d780b08e12fd78f8db0ae41f0c572852149f8018bad6263842f53a6b5dc9`. Fold7 results are recorded above.

### Original implementation checks

The original suites ran in a separate copy with Android 13 substituted for Android 15, using SDK 36, Build Tools 35.0.0 and NDK 27.0.12077973.

| Check | Result |
| --- | --- |
| Debug suite, Android 13 | 347 of 348 passed |
| Release suite, Android 13 | 337 of 338 passed, with a fresh worker every 22 classes |
| Lint | 0 errors, 385 warnings, 388 in Build 28 |
| Package comparison, keyboard bridge, 16 KB alignment | Passed |
| Offline form in Chromium, including copy, edit and recopy | Passed |

The one failure in both suites is again `ControllerLightTest.burstKeepsOnlyLatestColorAndCloseCancelsPendingWork`, which passes on Android 15 in the independent runs. The first final release run lost a worker to lack of memory and is not counted.

The stream's own screen code was run without a PC: creating a profile while a stick and a key are held lets go of both once, a stream that starts with a starred Desktop profile can show its gamepad, and Custom opens the editor. The existing picture margin, click, keyboard, folding and shared release tests passed unchanged.

Twelve behaviors were broken on purpose, among them the order of name check and saving, the star, the base of Custom and the fold. All twelve were caught.

### Limits and risks

- Streaming, reconnect, folding and TalkBack passed. Separate wired and Bluetooth results were not reported.
- Fullscreen's buttons keep their shape on every screen, but the gaps between them stretch, most of all upright.
- Existing Classic layouts may still overlap. Test Reset on a disposable copy before changing a customized layout.
- The settings pictures ignore the space a camera takes. During play they use the real window.
- The new words are in English only.

## 1.1.0-a5 visual consistency and navigation

Build 28 · **13 passed, 0 issues, 0 skipped, 0 pending** on the Fold7. All three optional checks passed.

The tester found the app more cohesive and reported no crowded or hard-to-read screens on either display. Keep this visual direction for the next pass.

| # | Device check | Screen | Result |
| --- | --- | --- | --- |
| 01 | Keep your current setup | N/A | Pass |
| 02 | Read the PC list | Both | Pass |
| 03 | Find Local network only | Folded | Pass |
| 04 | Fold while reading settings | Both | Pass |
| 05 | Profiles and the editor | Both | Pass |
| 06 | Menu and toolbar | Both | Pass |
| 07 | Disconnect or Quit session | Unfolded | Pass |
| 08 | Controls, picture and keyboard still work | Both | Pass |
| 09 | Crowded or hard to read? | Both | Pass |
| 10 | Copy, change, copy again | N/A | Pass |
| 11 | Large text | Folded | Pass |
| 12 | Keyboard or controller | Unfolded | Pass |
| 13 | TalkBack | Both | Pass |

[Build 28 checklist](https://github.com/Danuskus/Arrow/blob/7c00bdc4ad10ca95cb352c762884a464d59d1bbd/app/src/debug/assets/arrow-tests.json) · [Visual style](docs/visual-style.md). Base `a3a9359f6c47ccdf06b6037107dc18cf2d409c91`.

### What was hard to use in Build 27

| Finding | Now |
| --- | --- |
| A PC's state was an unlabeled symbol, with its name faded when offline. Nothing said what a tap does | Words and a named button on each card |
| Screen readers got the PC's name and no state | Name, state and action |
| Folding sent settings to the top of the page, or back to the list of groups when Video was open | The same page and place |
| Large text removed the names of the stream menu's tabs | Names stay while they fit, which they do at 1.5× on the folded Fold7 |
| The open tab, settings group and active toolbar button differed by color only | A small bar as well |
| A blocked row faded its own explanation to about half | The explanation stays readable |
| Quitting from the PC and app lists asked Yes or No | Quit session or Cancel, as in the stream |
| The opacity slider's position would be read as a second, different percentage. Found in the code, not heard on a phone | The real opacity, on Android 11 and later |
| Toolbar options used square buttons in capitals, and profile dialogs had a black block inside | The shared parts |

### Compared at the same sizes

![PC list: unfolded, folded and large text](docs/images/a5-pcs.png)

![Settings: unfolded, folded and large text](docs/images/a5-settings.png)

![PC list and settings in narrow landscape](docs/images/a5-landscape.png)

![Stream menu, large text, keyboard focus, toolbar options and control profiles](docs/images/a5-stream.png)

`ArrowScreensTest` draws these in every build, also the editor, Try, stream profiles and the app list. The pictures come from Android's own drawing code without a phone. They can't show animations, so the spinner on a PC that is being checked is missing. Real insets, the hinge, blur and brightness aren't in them. Dialogs are drawn at a chosen width.

### Independent review

Reviewed `4aaefc67ad09aba7bdc5c0d3a1d1e8e2222052a9`. With two PC columns and 1.5× text, a long name beside a short one caused the next row to overlap the taller card by 18 dp. GridView used the final card's height. The new regression test reproduced the overlap on the original code. The adapter now measures the other cards in the same row with one reusable view and resets the minimum height when a card is recycled.

The corrected Build 28 passed 339/339 debug and 329/329 release checks with the committed Android 13 and 15 configurations, including the controller-light and PC row tests. No skips. The first workers exited with code 137. The complete rerun used a fresh Gradle test process every 22 test classes in a local init script.

- Lint found 0 errors and 388 warnings, down from 406.
- Verified ARM64, package ID, update certificate, APK alignment, tester and release package separation and the keyboard bridge.
- Chromium passed the offline form checks including copy, edit and recopy.
- Signed private tester SHA-256 `899a22443076d571b42b0e43dfae3427348349afd1236befcf8fa30d09b2d3f1`.
- Fold7 results are recorded above. This was a private tester.

### Original implementation checks

The implementation environment lacked the Android 15 runtime, so the original suites ran on Android 13 in a separate copy.

| Check | Result |
| --- | --- |
| Debug suite, Android 13 | 330 of 331 passed |
| Release suite, Android 13 | 320 of 321 passed |
| Lint | 0 errors, 388 warnings, 406 in Build 27 |
| Package comparison, keyboard bridge, 16 KB alignment | Passed |
| Offline form in Chromium, including copy, edit and recopy | Passed 5 times in a row |

The one failure in both suites is again `ControllerLightTest.burstKeepsOnlyLatestColorAndCloseCancelsPendingWork`, which passed on Android 15 in the independent runs. All A3 picture and keyboard tests and A4 style, copy and shared input tests passed.

The A4 lint review found four new warnings and one that had gone. All four are repaired and none is suppressed: the sample no longer allocates while drawing and has a constructor for tools, the slider watches touches without replacing their handling, and one message no longer needs a plural.

Eleven behaviors were broken on purpose, among them the place after a fold, the focus outline, tab names in large text and one undo per slider step. All eleven were caught.

At seven window and text sizes down to 320 dp, a test walks the PC list, the four menu tabs and the profile list. Everything pressable there has a name, is at least 44 dp high and stays inside the window. Words keep their full height. Long names can still end in an ellipsis.

### Limits and risks

- TalkBack passed on both screens. Check 12 did not distinguish keyboard from controller. The report did not isolate toolbar contrast over a bright game.
- Buttons are 44 dp high instead of 40, so the editor's preview is about 4% smaller. Saved positions are the same.
- The names, the state words and the new button labels are in English only. Other languages show them in English.
- The PC options menu itself is Android's and looks the same as before.
- A very narrow window with large text can still hide the menu's tab names. Their icons keep spoken names.

## 1.1.0-a4 advanced controls

Build 27 · **12 passed, 0 issues, 0 skipped, 0 pending** on the Fold7. All three optional checks passed.

| # | Device check | Screen | Result |
| --- | --- | --- | --- |
| 01 | Keep your current setup | N/A | Pass |
| 02 | Style one button, then several | Both | Pass |
| 03 | Undo, Try and Discard | Unfolded | Pass |
| 04 | Copy a custom button | Both | Pass |
| 05 | Style a whole profile | Unfolded | Pass |
| 06 | Looks and copies in play | Both | Pass |
| 07 | Which profile am I editing? | Unfolded | Pass |
| 08 | Picture and keyboard still work | Both | Pass |
| 09 | Copy, change, copy again | N/A | Pass |
| 10 | Cover pads | Unfolded | Pass |
| 11 | Fold while styling | Both | Pass |
| 12 | Controller or mouse | Unfolded | Pass |

Check 12 does not distinguish controller from mouse. The report did not separately assess TalkBack or contrast over a bright game.

[Build 27 checklist](https://github.com/Danuskus/Arrow/blob/4234d25f8be083368ed1398f7949fd30feafed10/app/src/debug/assets/arrow-tests.json). Decisions are in [control styles](docs/control-styles.md). Base `e7aabd9cb8a316f1d7d9c660e87de340a258f1e2`.

### Faults found in Build 26

| Fault | Effect | Now |
| --- | --- | --- |
| A finger in the empty corner of a round button was handed to a control that was already held | That control stayed pressed until the second finger lifted | Each control says which part of it is real. Reproduced on Build 26 first |
| Saving the cover worked out every pad's position again | Pads nobody moved drifted by about 0.00000006 | Untouched pads keep their exact numbers |

Two buttons with the same input were tested on Build 26 too. They already released separately, with one press and one release for a shared key.

### Editor, Try and play compared

Try and saved play had 0 differing pixels for all seven colors at three opacities, in Classic, Xbox handheld and on the cover. The editor draws simplified shapes with the same colors. The two samples in the Style row use play's own drawing.

![Style and Try, unfolded](docs/images/a4-unfolded.png)

![Folded, a narrow phone and large text](docs/images/a4-folded-narrow-large.png)

![Play with mixed colors and opacity: handheld, Classic and cover](docs/images/a4-play.png)

### Independent review

The original Build 27 placement search sampled every 12 dp. In a 54 dp gap from x=151 to 205, it placed a 52 dp copy at x=156 to 208. The new regression test reproduced that 3 dp overlap. Add and Duplicate now check the edges of visible controls, the editor gear and the screen. They prefer the nearest clear position and fall back to minimizing overlap when there is no clear position.

A separate geometry check compared the new search with an exhaustive 1 dp search in 3,000 generated layouts. In all 2,699 with room, it found a clear position at least as close as the best sampled position.

Reviewed from `f90f6ce36a6198d4d3040bf49a5c4e5d92d067f1`. The corrected arm64 build passed 319/319 debug and 309/309 release tests on the committed Android 13 and 15 configurations, including the controller-light test. No tests were skipped.

- Lint found 0 errors and 406 warnings. The three additional warnings cover a draw allocation and constructor in ArrowStyleSample and the touch override on the opacity slider. Check slider accessibility on a phone.
- Verified the keyboard bridge, tester and release package separation, 16 KB APK alignment and update certificate against Build 26.
- Offline Chromium form checks passed, including copy, edit and recopy.
- Signed private tester SHA-256 `9d808393ed3e5181179155b355efdb93ccdd87e9bda97e75c985e63bd2e41f57`.
- Physical checks passed as recorded above. This was a private tester.

### Original implementation checks

The original run used Android 13 in place of Android 15 in a separate copy.

| Check | Result |
| --- | --- |
| Debug suite, Android 13 | 310 of 311 passed |
| Release suite, Android 13 | 300 of 301 passed |
| Lint | 0 errors, 406 warnings, 403 in Build 26 |
| Package comparison, keyboard bridge, 16 KB alignment | Passed |
| Offline form in Chromium, including copy, edit and recopy | Passed 5 times in a row |

The one failure in both suites is `ControllerLightTest.burstKeepsOnlyLatestColorAndCloseCancelsPendingWork`, as in A1 to A3 on Android 13. It passed on Android 15 in the independent runs. The A3 margin, keyboard, mouse cancellation and placement tests all passed.

Seven behaviors were broken on purpose. Six were caught at once. The seventh, a mixed opacity being overwritten in another layout, needed a stricter test and is now caught.

### Limits and risks

- Colors are checked for contrast by calculation. How they look over a bright game needs the phone.
- Controls faded on purpose now brighten to 55% while held. Someone who hid a control with 0% opacity will see it when touched.
- The floating stick option stays invisible until touched, so its color only shows then.
- The Style slider stops at 10%. **Properties** still takes any number down to 0.
- Two Tap copies of one controller button within 55 ms count as one press.
- Automated tests stop at what Arrow hands to the connection. See the device results above for streaming, cover and folding checks.

## 1.1.0-a3 picture placement

Build 26 · **13 passed, 0 issues, 0 skipped, 0 pending** on the Fold7.

- 01 update passed. 02 move and resize and 04 separate screen placements passed on both screens. 03 Undo, Automatic and Discard passed unfolded.
- 05 direct clicks and empty margins, 07 typing near the bottom and 08 live editing, hiding and folding passed on both screens. 06 overlapping buttons passed unfolded.
- 09 one-tap copy, edit and recopy passed. This closes the outstanding A2 workflow check on Build 26.
- 10–13 zoom, mouse or pen, split screen and controller with cover all passed unfolded. The combined pointer check does not identify which device was used.

Use the [device checklist](app/src/debug/assets/arrow-tests.json). Design and provenance are in [picture placement](docs/picture-placement.md). Base `2d274711c7ec54a81e7a738f78633285ba3235a1`.

### Input faults found in Build 25

Each was reproduced on unmodified A2 code by sending touches through the stream screen's own views.

| Fault | Effect | Now |
| --- | --- | --- |
| The touch area starts beside a camera, but positions were read as if it started at the screen's corner | Handheld clicks missed by the camera's width | Exact at nine points with a camera on the left, right, top or absent |
| Android gives new fingers to the panel that already holds one | With a button held, a tap on the desktop never arrived | Each finger keeps the owner it landed on |
| Positions beside the picture were moved to its edge | Black bars clicked the desktop | Nothing is sent |
| Mouse drags ignored zoom | Drags landed elsewhere on a zoomed picture | One conversion for touch, pen and mouse |

Also repaired: the pen's double-click tolerance compared two different coordinate systems on a moved picture. After hiding the handheld gamepad, a pinch could jump to an older zoom. Saving one control also wrote every control that had never been edited.

### Editor and play compared

The same edit was made by touch in the Picture tool, tried, saved and drawn by play's own layout. Try and play had 0 differing pixels in all four cases. Each row shows edit, Try and play. These are Android test renders with a gray stand-in for the video, and the editor's gear is left out of play.

![Unfolded: handheld with a side camera, then Classic](docs/images/a3-unfolded.png)

![Folded with a top camera, and a narrow phone](docs/images/a3-folded-narrow.png)

### Independent Build 26 review

Reviewed [62d1ec2](https://github.com/Danuskus/Arrow/commit/62d1ec291946151e92fbabcc0aaadb920d0c9ced). On the original branch a cancelled mouse drag with the primary button bit still set sent a press without a release. The regression test failed with one missing release. Arrow now ends the drag at the last real position, releasing only buttons forwarded to the host. The test also covers the next click and a cancelled press that began outside the video.

- Repaired source, original Robolectric SDK configurations including Android 15. Debug 297/297 and release 287/287, no skips. Suites overlap. The new mouse test and controller lighting test passed in both.
- Lint reported 0 errors and 403 warnings. The keyboard bridge, tester and release package separation, signature and 16 KB alignment checks passed. The ARM64 tester retains the Build 25 certificate and application ID.
- The standalone HTML passed Chromium tests including one-tap copy and recopy. The signed APK contains the matching checklist. Device results are recorded above.

Tester SHA-256 `3efe1356e1d5c39c5f4f7bb5b0f1efd85035ed9b9e9caf8bd2d7dbc359294639`.

### Original implementation checks

The Android 15 test runtime is still unavailable here because Maven Central refuses the download. **These ran in a copy with Android 15 tests set to Android 13. The independent run above covers the committed configurations.**

| Check | Result |
| --- | --- |
| Debug suite, Android 13 | 288 of 289 passed |
| Release suite, Android 13 | 278 of 279 passed |
| Lint | 0 errors, 403 warnings, 395 in Build 25 |
| Package comparison, keyboard bridge, 16 KB alignment | Passed |
| Offline form in Chromium, including blocked access and edits during a delayed copy | Passed 5 times in a row |

The one failure in both suites is `ControllerLightTest.burstKeepsOnlyLatestColorAndCloseCancelsPendingWork`, as in A1 and A2 on Android 13. It passed on Android 15 in the independent A2 run.

Nine behaviors were broken on purpose. Seven were caught at once. One needed a new test for pressing a button during a drag, which now catches it. The last changed nothing, because a second rule also returns a zoomed picture to its place.

### Limits and risks

- **Keyboard movement passed on both screens.** Arrow leaves the screen movement to Android and didn't change it. Tests cover a lifted window and a shrunken one. Android only lifts the screen when the picture fits above the keyboard, so a tall picture can stay put, as before.
- **Automated tests stop at the connection.** The separate live checks covered desktop clicks, video during a save and reconnecting.
- A placed picture is resampled to its new size. Small ones have softer text.
- In the gaming trackpad mode, speed follows the picture's size, so a small picture moves the cursor faster.
- Unfolded and folded are told apart by screen shape. A nearly square tablet counts as unfolded.
- A split window shares its place with the full screen of the same orientation.
- Older Arrow versions import new profile files and ignore the pictures.

## 1.1.0-a2 editor foundation

Build 25 · **10 passed, 0 issues, 0 skipped, 1 pending** in the [device checklist](app/src/debug/assets/arrow-tests.json).

- 01 update passed. 02–05 offline editing, discard, Try and folding passed on both screens.
- 06 preview versus play and 08 interrupting a hold passed on both screens. 07 Try isolation, 09 split screen and 10 cover buttons passed unfolded, including both optional checks.
- 11 one-tap copy remains pending. Receiving the report does not verify the second paste after an edit. Repeat in A3.
- The tester liked how the screen moved when the keyboard opened. Preserve that behavior and verify placement and touch alignment with the keyboard open and after dismissal in A3. This was an observation outside the checklist.

### The preview gap, reproduced first

On unmodified A1 code at 50% video, the hidden-gamepad preview ignored system bars and the camera. Play subtracted them.

| Window and insets | A1 preview | A1 play | A2, both |
| --- | --- | --- | --- |
| 2184 × 1968, no insets | 2184 × 984 | 2184 × 984 | 2184 × 984 |
| 2184 × 1968, bars 90 + 48 | 2184 × 984 | 2184 × 915 | 2184 × 984 full screen, 2184 × 915 in split screen |
| 2184 × 1968, side camera 95 | 2184 × 984 | 2089 × 984 | 2089 × 984 |
| 1080 × 2520, bars 90 + 48 | 1080 × 1260 | 1080 × 1191 | 1080 × 1260 full screen, 1080 × 1191 in split screen |

The other Fold orientations and a 720 × 1280 screen behaved the same way.

### Repaired

- `ArrowPlayLayout` now has the only calculation for picture, touch area and controls. Play and both ways into the editor use it. A full-screen stream hides the bars, so they no longer take space from it for a moment at the start. Split screen still counts them, including when they change without a resize.
- Beside a camera the picture sat up to 47 px off the center of its touch area, partly under the camera. It is centered in its area now.
- Editing one control on one screen rewrote all of them for that screen, which shrank the others on the next one. Untouched controls now keep the exact values they were saved with.
- Opening the editor deleted a damaged button entry from the profile. Now only play and Save repair it.
- Save with no changes wrote the profile. Now it only closes the editor. An edit that ends where it began no longer counts.

### Added

- **Edit without a PC** from Control profiles. The window takes its orientation and camera rules from the same code as the stream (`StreamShape`, moved out of `Game` unchanged).
- **Try** builds the real controls from the draft. They have no controller handler and their keys go to an empty sink. A controller connected to a stream refuses to show a draft. Focus loss, pause, folding and leaving let go of everything, toggles included.
- **Folding while editing** moves the draft, undo and redo by play's own scaling rules, and restores the first screen exactly on return.

### Editor and play compared

Try and play were drawn at full size after saving the same edit. They matched pixel for pixel unfolded with a side camera, folded with a top camera and on a narrow phone. The editor's gear is left out of both. Each row shows edit, Try and play. These are Android test renders with a gray stand-in for the video.

![Unfolded: edit, Try and play](docs/images/a2-unfolded.png)

![Folded and narrow: edit, Try and play](docs/images/a2-folded-narrow.png)

### Test form

The app and the offline form share one checklist and write the same report, checked against [one example](tools/release-form.example.json). Copying was tested in Chromium with touch, from a local file, by pasting into another page: with the Clipboard API, without it, with it denied and with it never answering. When everything is refused the report is selected and a text file is offered. The form never reads the clipboard.

Chromium returned empty storage after about 1 reload in 13. The first version of this form then saved a blank report over the answers. The form now keeps a second copy in the tab's history and never writes on opening. The full check passed 15 times in a row.

![App checklist, app results and offline form](docs/images/a2-test-form.png)

### Independent review of Build 25

Reviewed [64fe1a3](https://github.com/Danuskus/Arrow/commit/64fe1a3f595e014157eecb9e2e75b26333fa66fe) on the A2 branch. The signed APK uses this Android source. The standalone form includes two review repairs.

- Ran the original Robolectric configurations including Android 15. Debug passed 265/265 and release passed 255/255, with no failures or skips. These suites overlap. ControllerLightTest passed in both.
- Compared Try and play renders for unfolded, folded and narrow windows. Shared bounds, profile persistence, draft isolation and interruption tests passed. The separate hardware results are above.
- Reproduced a browser denying access to the clipboard object before the normal fallback could run. One tap now uses the fallback in that case. Reproduced copying a stale snapshot when an edit arrived during a stalled clipboard request. The fallback now stops before writing and the form asks for a new tap.
- Added both cases to the offline browser test. The full test passed with touch emulation in Chromium, six screen and text configurations, clipboard paste comparisons, blocked access, reload, reset and app report parity. On-device file viewers may differ.
- Keyboard bridge and package separation checks passed. Lint reported 0 errors and 395 warnings. Verified ARM64, application ID, version code 25, signing certificate matching Build 24, and 16 KB alignment.

Tester SHA-256 `3e3b4e13600a7acdc780a674606a1f413a5448e4c8a0929e1ffcf0110eaeab44`.

### Original implementation checks

The Android 15 test runtime was still unavailable from Maven Central, so these ran in a copy with Android 15 tests set to Android 13. **The independent run above covers the committed configurations.**

| Check | Result |
| --- | --- |
| Debug suite, Android 13 | 257 of 258 passed |
| Release suite, Android 13 | 247 of 248 passed |
| Lint | 0 errors, 395 warnings, 394 in Build 24 |
| Package comparison, keyboard bridge, 16 KB alignment | Passed |

The one failure in both suites is `ControllerLightTest.burstKeepsOnlyLatestColorAndCloseCancelsPendingWork`. It fails the same way on 1.0.0 with Android 13 and passed on Android 15 for Build 24. Tests for the space calculation, picture centering, focus loss and folding each failed when their repair was removed.

### From Quiver

[Quiver](https://github.com/Danuskus/Quiver) is the same owner's GPL-3.0 project. The form's copy sequence, Clipboard API first and `execCommand` within the same tap second, is adapted from its `tools/deliver/form.html`, as are the Screen choice and one saved report per build. Its Try rules were a reference: a local sink, no history or disk writes, release on interruption, Back leaves Try first. No editor code was copied. Quiver's layouts and drafts depend on its own control model, and Arrow already had a draft and undo.

### Scope of the original implementation checks

- Real system bars, camera insets, One UI split screen and fold timing. In full screen, a phone that keeps its bars visible would now draw under them.
- One-tap copy from the phone's own file viewer. Android Chrome and Samsung Internet were not available here.
- An unsaved offline draft survives folding, rotation and switching apps. It is lost if Android ends the app.
- Only the gamepad can be edited without a PC. The cover editor still opens during a stream.
- A USB controller that Arrow drives directly keeps reaching the PC while the editor is open, as before.
- `Game`'s own path into the editor is covered by shared code and compilation. No test runs a full stream.

## 1.1.0-a1 desktop clarity tester

Build 24 · **6 passed, 0 issues, 0 skipped, 0 pending** in the [device checklist](app/src/debug/assets/arrow-tests.json).

The update, physical monitor baseline, virtual display switch, fresh virtual launch, 720p/1080p comparison and fold/rotate/reconnect checks all passed. The report contained no resolution readings or comparative sharpness notes. The cause of the original softness remains open. Keep the readout available in testers and leave defaults unchanged.

### Four sizes to keep apart

| Size | Who decides it | Where to see it |
| --- | --- | --- |
| PC render size | Physical monitor: Windows. Virtual display: Arrow's request times a scale, set when the session launches | Windows display settings. The host does not report it to Arrow. |
| Requested stream | The active stream profile or Settings, swapped for portrait when Auto Orientation applies | Readout, Requested and Sent to PC |
| Decoded video | The decoder's own output format after crop and rotation | Readout, Decoded |
| Picture on the phone | Arrow's layout and zoom | Readout, Drawn and Scale |

### Host behavior, read from Apollo's master source on 29 December 2026

- Capture is resized to the stream with bilinear filtering and black bars. Unless Apollo is configured to change the monitor's mode, a physical monitor keeps its own size.
- In `process.cpp`, an app scale other than 100% replaces the scale Arrow sends. The two are not multiplied. An app scale of 100% leaves Arrow's in effect. The result changes the render size only. The encoded stream keeps Arrow's requested size.
- The virtual display size and scale are applied when a session launches. Resume does not apply them again. Quit the session before comparing resolutions.
- A display mode set for a paired client in Apollo replaces Arrow's mode for the virtual display. A host bitrate limit can also lower Arrow's bitrate. Arrow is told about neither.

### Confirmed and repaired

Each regression test failed with its repair removed.

- Picture size was truncated. A 2184 x 1968 stream was drawn at 2184 x 1967, so Android resampled all of it.
- Portrait streams gave the decoder a width and height swapped twice. Moonlight is correct. Artemis still has this.
- With Auto Orientation and the on-screen gamepad on an upright, nearly square screen, Arrow asked for portrait video and then locked itself to landscape.

### Known limits, unchanged

- A stream profile stores a copy of every setting. Later changes in Settings do not reach an active profile. The readout names the profile.
- Entering a custom resolution adds it to the list. It still has to be selected under Resolution.
- A metered network uses a quarter of the bitrate unless a metered value is set.
- Video uses 4:2:0 color, which softens colored text edges at any size.

### Independent Build 24 verification

The private ARM64 tester uses the [A1 implementation](https://github.com/Danuskus/Arrow/commit/b3e9be20e23490447ef220c068b6841206608b96) plus a local adaptation of [Moonlight's poster provider fix](https://github.com/moonlight-stream/moonlight-android/commit/ac389578b6f2bfca107f21e6756355f48f56d81b) and its regression test.

Running the committed Robolectric configurations including Android 15 produced 247 debug and 240 release passes with zero failures or skips. These suites overlap. The controller lighting test passed in both. The keyboard bridge and package checks passed. The release APK excludes the tester features. Lint reported 0 errors and 394 warnings, one more warning than the initial run. The signed tester matches the public 1.0.0 package ID and signing certificate, increases the version code from 23 to 24 and passed 16 KB ZIP alignment verification.

Tester SHA-256 `11c5fefd8cb7a078f1dd980345db90d54f9a7f9f33ec1c6bba51d4cd2e07632a`.

### Original implementation checks

Maven Central was refusing the Android 15 test runtime, so these used temporary copies with Android 15 tests set to Android 13. The committed tests still target Android 15 and must be run there. `ControllerLightTest.burstKeepsOnlyLatestColorAndCloseCancelsPendingWork` failed on both 1.0.0 and A1 in this setup.

| Suite on Android 13 | 1.0.0 | A1 |
| --- | --- | --- |
| Debug | 227 of 228 passed | 238 of 239 passed |
| Release | 225 of 226 passed | 231 of 232 passed |

Lint reported 393 warnings and no errors, the same count recorded for 1.0.0. The keyboard bridge check passed.

### Upstream changes for separate review

None of these are merged, and none is a demonstrated fix for the blur.

- Moonlight `68adf9e` stops rewriting H.264 levels and constraints on Android 8 and later.
- Moonlight `3323ab8` guards HDR metadata shared between threads.
- Moonlight `6d4c64a` turns off surface throttling for lower latency on a newer Android API. Arrow would need a newer compile SDK.
- Moonlight `ce4ab37` and `ade79b8` modernize display lookup and picture-in-picture callbacks. Both overlap Arrow's changes in `Game`.
- Moonlight's December network hardening, including `65abc3b` and `fe34100`, deserves its own security review.
- Artemis has no clarity fix after Arrow's base. Its new full-screen option and 3D renderer are not needed here.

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
