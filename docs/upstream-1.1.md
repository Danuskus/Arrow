# Arrow roadmap

## 0.8.0 — Custom controls and monitor switching

The first half of 0.8 adds gamepad and cover bindings, a shared keyboard shortcut editor, an Apollo display cycle per PC, and a compact editor layout. Keep My controls usable immediately. Test the signed development build with the Fold7 and an existing Apollo pairing. Record any differences between games that support mixed inputs and games that switch input modes.

## 0.8.1 — Settings, visuals and release testing

The PC list now opens nine shallow settings groups, with cross-group search and a split view when space permits. The four in-stream tabs remain in place. One plum palette uses #3A1B37 for tiles, #120D12 for backgrounds, #251421 for surfaces, #65305A for selection, #F29ABB for accents, #CBA6D9 for secondary accents, #F5EDF3 for text and #FF858F for destructive actions. Game space stays black. Saved profile symbols retain their existing indices.

Include an updated in-app checklist and portable form in each tester build. Reuse the same numbered checks and expected results on both surfaces. Use reports to prioritize repairs. Keep every check optional and every report local until the tester chooses to share it.

## 0.8.2 — Dialog visibility

Keep the existing palette and Yes / No choices. Give dialog actions readable text and visible rounded outlines in the stream, on an external display, in settings and in editors. Check the rendered labels, focus states and disabled actions in each release. The PC list gear now identifies itself as Arrow settings.

## 0.8.3 — Finish the settings fixes

The settings panel fills its host on narrow and wide windows. Measure the full screen in layout tests so the parent controls the panel width. Cover opening Settings while folded, visiting a short group, returning from search, and resizing across the split-view boundary. Keep the 0.8.2 dialog checks.

## 0.9.0 — First-use tutorial and recovery

The first normal launch on a fresh installation offers five skippable pages. Replay lives under Settings → About and appears in search. The tour covers Apollo pairing, toolbar practice, control and stream profiles, display switching and safe session exits. Practice has no live input sink and stores no toolbar preferences. The cover tip follows the rear presentation capability.

On every release, check first use, updates, navigation with large text, resizing, focus loss, held buttons and interruption recovery. Include the release version and a separate optional observations field in both tester reports.

## 0.9.1 — Icon help and tester feedback

Show a readable label after a hold on each PC list icon, including Help in portrait. Keep the four-check retest focused on the controls. The results screen takes optional observations and explains how to copy the report. Include the checklist only in development builds. Verify the public APK keeps normal diagnostics and contains no tester screen, questions or search entry.

Use real play sessions to prioritize usability issues and input reliability. Try a second foldable and a conventional Android phone when available. Preserve the single plum palette, default controls, nine settings groups and four stream tabs.

## 0.9.2 — Selected upstream repairs and controller shortcuts

The upstream review identified four reproducible problems. Guard window and keyboard callbacks after a failed stream launch. Send Shift for Android's dedicated plus key. Keep the floating profile buttons above Android navigation without duplicating space in Settings. Give the menu and mouse shortcuts separate Start switches, independent of Android Back. Keep the current streaming engine and existing profiles.

## 0.9.3 — Hardware compatibility and interruptions

Move light updates off the input path. Clean up light sessions and mouse clicks on disconnect. Keep touch and cover controls active during controller mouse input. Map physical F13–F24, Print and Print Screen events consistently. Test failed lighting requests, controller removal, gamepad changes and held triggers. Keep the existing interface. Review the source and build process locally.

## 0.9.3.1 — Native streaming maintenance

Rebuild OpenSSL 3.5.10 LTS for all four Android architectures. Compare the encrypted messages with 0.9.3. Verify that existing pairings, controller input, audio and video survive a real stream and reconnection on the Fold before changing the interface.

The Fold tester reported all six 0.9.3.1 checks passed on an existing pairing.

## 0.9.4 — Usability review

Link the local tutorial from Help, clarify manual pairing and guide recovery when all apps are hidden. Preserve unsaved profile and layout edits on Back or Cancel. Keep live session actions readable on narrow screens and use explicit Cancel and Quit session buttons. Recheck on the Fold with the six-step form.

The Galaxy Z Fold7 tester passed all six checks with an existing Apollo pairing.

## 0.9.5 — Release preparation

Review the remaining publication checklist after the Fold checks. Prioritize source and dependency provenance, build instructions, private signing material and a clean installation separate from the existing tester. Keep the current controller and stream protocol behavior.

## 0.9.6 — Private release candidate preparation

Test device-wide local mode, PC discovery, user-directed diagnostics and the updated TV banner. Keep the existing streaming engine, layout and controller behavior. Check upgrades separately from new-device pairing.

## 1.0.0 — First public release

All six release candidate checks passed, including an in-place update, fresh pairing, a game and reconnecting after an interruption. The public build keeps the same controls and streaming code. Use [GitHub Issues](https://github.com/Danuskus/Arrow/issues) for reproducible bugs and feature requests.

## 1.1.0 — Controls and interface overhaul (release candidate preparation)

Build on Arrow 1.0.0 (build 23). Keep the streaming engine, protocol, local mode and existing pairings intact. A1 through A6 are complete. [RC1, Build 30](docs/RC1.md) verifies the minified app and the upgrade path. Keep the remaining desktop clarity question separate from picture placement.

### 1. Virtual desktop resolution — high priority

**A1 — Desktop clarity.** Text and fine details looked low-resolution on the phone when streaming the physical monitor. The virtual desktop looked better but still a little soft. No specific app, DPI issue or incorrect window size has been established.

Start with a stationary Windows text sample at the same zoom on both displays. Record the current settings before any changes. Compare a fresh launch on each display with switching during a session. If supported, repeat at 720p and 1080p with the same aspect ratio, frame rate, bitrate and phone layout. Record any automatic changes. Distinguish small but sharp text from blurred edges. Repeat in LM Studio as a cross-check.

**Implementation brief for A1**

1. Trace the saved stream profile through `PreferenceConfiguration`, `Game`, `NvConnection` and `NvHTTP`. Both preference defaults specify 1280 × 720. Verify the active value before attributing the symptom to that fallback. Check resume separately from launch.
2. Reuse existing diagnostics where possible. In the tester build, expose the requested mode, negotiated mode, actual decoded size, drawn size, scale factor and active bitrate setting in one local readout. Mark unavailable values explicitly. Record Windows values manually if the host does not report them.
3. Fix a demonstrated mismatch with a focused regression test. If the modes agree, use the comparison to assess resampling and compression before changing defaults. If hardware evidence is still needed, ship the diagnostic tester first. Preserve existing profile choices and keep the editor out of A1.
4. Return a short Fold7 test form and report what was verified in code versus what needs a live Apollo session.

**Verification** Compare the following at launch, after folding or rotating, after switching displays and after reconnecting.

- Record the usable phone area and the resolution Arrow requests.
- Check the selected Apollo display, its actual Windows resolution and Windows scaling.
- Compare the received video dimensions with the picture bounds Arrow draws. Use the default picture layout first.

Find the first mismatch before choosing a fix. If the dimensions agree, check text scaling and readability separately. Evaluate an opt-in match-to-screen setting with a predictable fallback for unsupported modes. Verify readable text, correct proportions and accurate clicks at all four corners. Check that the physical monitor and saved gaming settings stay unchanged.

### 2. Editor and local picture placement

[A4, Build 27](docs/A4.md) passed all 12 Fold7 checks after independent review and a duplicate placement fix. See [control styles](docs/control-styles.md). [A3](docs/A3.md) passed all 13 device checks including keyboard movement and copy after editing. See [results and risks](VALIDATION.md) and [how placement works](docs/picture-placement.md).

First reproduce the preview height discrepancy with the gamepad hidden. Compare the editor and live session with system bars visible and hidden. Use the same usable bounds for preview, rendering and input mapping.

- Edit offline. Move and resize the picture directly, preserve aspect ratio by default, snap to guides, place controls over the picture and reset placement. Local edits must leave the requested stream and Windows display mode unchanged.
- Bring control selection, movement, resizing, style, opacity and layout management together. Support undo, redo, safe cancellation and a Try mode that sends no input to the PC.
- Save folded and unfolded layouts by orientation. Make the scope of edits clear when changing one layout or the whole profile. Check touch, mouse and pen coordinates after moving the picture. Taps in empty margins must never click the desktop.

### 3. Profiles and visual consistency

[A5, Build 28](docs/A5.md) passed all 13 Fold7 checks, including large text and TalkBack. The tester found the interface more cohesive. Retain the [visual style](docs/visual-style.md).

[A6, Build 29](docs/A6.md) adds Fullscreen, Handheld, Desktop and Custom choices when creating a control profile. It passed all 14 Fold7 checks after independent review and a Classic reset fix. See [starting layouts](docs/starting-layouts.md). Preserve both saved front layouts, cover controls and startup selection. Verify in-place upgrades and imports before considering any change to defaults. Keep stream resolution independent.

Make Arrow and Quiver feel related through spacing, rounded controls, selection feedback, editor gestures and familiar action placement. Keep Arrow's plum, pink and lavender palette, modern readable type and black stream background. Leave pixel fonts, terminal styling and orange accents to Quiver. Add no new emoji.

Apply the same conventions to the PC list, settings, toolbar, stream menu, dialogs, editor and practice screens. Adapt navigation to the available width. Check large text, focus and reachability on both Fold7 screens and a conventional phone.

### 4. Reuse, repairs and release checks

Quiver 0.0.5 A3 passed 20 device checks, including picture resizing, snapping, controls over the picture and agreement between editor and play. Reuse those scenarios in Arrow. Arrow's 1.0.0 [device results](VALIDATION.md) provide the upgrade, pairing, input and reconnect baseline.

For each candidate such as snapping math or undo history, compare adaptation and maintenance effort with a small Arrow implementation. Reuse code only when it saves work and preserves quality. Check dependencies, licensing, test coverage and input responsiveness. Keep emulator dependencies out of Arrow. Let Arrow own stream geometry, remote input and session recovery.

- Pair each confirmed bug with a regression check. Remove redundant code in reviewable changes after checking callers and behavior.
- Test held inputs through focus loss, editor entry, folding, controller disconnect and reconnect. Verify simultaneous touch, cover and controller input, keyboard shortcuts and monitor switching.
- Run focused tests per change. Compare preview and live screenshots and verify actual remote clicks on hardware. Record passes, issues and skips for each build. Use failures to prioritize the next pass. Repeat the 1.0.0 baseline before release.

### Follow-up candidates

Evaluate a text-focused desktop mode, shortcuts to bring a window to the active display or move it left and right, and improvements to custom key combinations. Explore opt-in per-app profiles with a manual override, such as a productivity layout for LM Studio. Keep these independent of resolution fixes.

## After 1.0 — Upstream review

See the [1.1 upstream review](docs/upstream-1.1.md) for A1 display checks, the poster provider follow-up, editor reference code and native maintenance. Refresh the comparison before each release candidate.

Bundle any Xbox USB compatibility changes with the next upstream review after the initial public release. Compare updated Artemis and Moonlight drivers, retain Arrow's existing controller IDs and validate wired and Bluetooth behavior separately on real hardware.

## RC1 refresh · December 31, 2026

Compared the default branch heads with the December 29 snapshots above. Artemis, Moonlight Android, Apollo, ClassicOldSong common C and ENet each showed zero commits ahead and zero behind. The [OpenSSL source table](https://openssl-library.org/source/) lists the pinned 3.5.10 on the supported 3.5 LTS line. Keep current pins for RC1.

- Common C still has five commits beyond Arrow's pin, including IPv6 fallback, a CGN mask correction and an empty payload API. ENet has seven, largely platform-specific changes plus local address handling. No new commits or demonstrated connection regression in this cycle justify changing the pair. This is a revision and change summary review, not a native audit.
- Moonlight uses SERIES_S_INIT for Microsoft 0b05, 0b12 and 0b13. Arrow uses ONE_S_INIT for 0b12. A6 check 13 cannot establish wired compatibility. Keep this as a separate hardware follow-up.
- Retain the Build 24 poster fix. Review the network hardening candidates already listed in VALIDATION.md for release impact. Document any concrete blocker before changing scope. No backports taken in this refresh.
