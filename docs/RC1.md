# Arrow 1.1.0-rc1 · Build 30

Start at the tip of `claude/arrow-1.1.0-a6` containing this brief. Record the base SHA. Create `claude/arrow-1.1.0-rc1` and a draft PR against A6. Leave previous branches, main, tags, signing and releases alone.

A6 passed all 14 Fold7 checks. Feature work is frozen. Give a short plan and estimate, then complete the review and candidate preparation. Read RELEASE-CHECKLIST.md, BUILDING.md, VALIDATION.md, ROADMAP.md and docs/upstream-1.1.md.

## Candidate

- Prepare version 1.1.0-rc1, code 30. Keep the A6 behavior, storage, permissions, defaults and dependency pins. Limit changes to versioning, checklists, documentation and proven release blockers. Document a reproducer and regression check for each repair in its own commit. Flag any substantial change for review.
- Review the complete 1.0.0 to A6 change set. Verify saved settings, both front layouts and cover, startup selection, pairing storage, local network mode, held input release, monitor switching and disconnect versus quit. Check the existing upstream notes, outstanding network changes for defensive release impact, notices and native inputs. Separate hardware unknowns from blockers. Avoid speculative backports.
- Prepare concise release notes and update user instructions. Distinguish the Desktop control layout, local picture placement and stream resolution. A1 fixed sizing defects. The original text softness remains unconfirmed. Make no claim that it is resolved.
- Build both ARM64 variants. The hardware candidate will be the minified release variant signed privately by Astra. Verify shrinking, package identity, permissions, ABI, alignment and absence of tester diagnostics and checklist in release. Keep the source checklist and debug variant in sync. Run both suites, lint, keyboard bridge and package checks. Build 29 passed 356 debug and 346 release tests, lint 0 errors and 385 warnings. Use fresh workers every 22 classes if needed. State any substitutions and omissions.

## Device handoff

Produce one grouped portable HTML form with a short core pass and optional hardware. Use the 1.0.0 candidate baseline in VALIDATION.md. Aim for 15–20 minutes. Keep offline progress, notes, screen selectors, build identity and one-tap copy. Test copy, edit and recopy. The minified candidate has no in-app tester menu.

- Before updating, offer a short optional Build 29 clarity check. Capture Display → Resolution readout for the same stationary text on the physical monitor and a freshly launched virtual display. Paste the readings into separate notes, label which looks sharper and record Windows scaling if known. Quit only a disposable session with work saved. Skip if inconvenient. Keep saved stream settings intact.
- Install over A6 and retain pairing, profiles and the startup star. Never uninstall the primary copy. Verify tutorial, diagnostics and normal release UI. Exercise local network mode, a game and desktop session, folding, placed picture and clicks, keyboard recovery, custom buttons and styles, profile switching, simultaneous input, interruption, disconnect and reconnect. Restore the original setup.
- Keep clean pairing on a separate device or isolated installation optional. Separate USB from Bluetooth. Report skipped or unavailable checks honestly. Verify physical results only after the tester reports them.

Return the draft PR, base and head SHAs, change summary, evidence, blockers and outstanding physical checks. Stop for independent review. Do not sign, merge, tag or publish.
