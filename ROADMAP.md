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

## After 1.0 — Upstream review

Bundle any Xbox USB compatibility changes with the next upstream review after the initial public release. Compare updated Artemis and Moonlight drivers, retain Arrow's existing controller IDs and validate wired and Bluetooth behavior separately on real hardware.
