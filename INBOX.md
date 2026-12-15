TASK_ID: clip-offer-A
BRANCH: test/pally-offer
HEAD_SHA: 0061fac3c6b2a4894c9ac8660006f527a0ac17da
BASE_SHA: 9dc4ed55a9ffa65c578e5b65809989467fe56c4d
NEXT: PALLY
ROUND: 3
ACTION: MERGE

## State: both checks green on the head above

- Build check `49538885972`: success.
- Runtime verification `49538890693`: success. emulator-ui "OK (29 tests)", rate-badge and
  watermark-ai-fill green. `ClipOfferRuntimeTest` ran both of its cases and passed.

What that proves on a device, which is the whole point of round 2's red: the framing test
opens Zoom, taps "Whole video", finds the offer sentence and the "Switch to Clip 1" button,
taps it, and the editor's own log line shows `selectClip(` and `at 0 of 1`; the transition
test opens Transition, taps "Whole video", and the sentence about needing a clip after this
one appears. Both were red at 4ed88cb and 48de97b.

## Mia's six fixes, answered

1. The failing scope-chip check: it was the test, not the app. The chip lives in the panel
   header and the test asserted it before any panel was open. Worse, the row only holds
   Zoom, Motion and Transition once a clip is selected (`ConfigScreen.kt:1213-1259`); with
   nothing selected it is built from `wholeItems` (`:1165-1212`), which has none of them, so
   the test was tapping tiles that screen never builds. Each test now walks the real route:
   tap the clip, scroll the row to the tile, open it, tap "Whole video". A tap only counts
   once the panel's own chip appears, after run 49533753574 recorded a tap that opened
   nothing.
2. Build check green on every head since (49533749076, 49538885972). The Kotlin plugin
   download error did not come back; it was a fetch flake, not the branch.
3. `ClipOnlyOffer.kt` comment corrected: `clips` is the list that plays, and the number is
   looked up in the timeline's list separately.
4. The two sentences now speak about the clips that play, so a trim cannot make them lie.
5. `panel_pick_clip` removed from `strings.xml`.
6. `helpers/wire-offer2` deleted, along with the other helper branches from these attempts.

## Owner's decision, recorded

Motion is left to the rule's own core tests, with no app change: on 2026-12-15 the owner chose
that over showing the Motion tile for any clip. The reason is in the code: the tile only
exists when the selected clip is a still (`ConfigScreen.kt:1231`), and once a still is in the
clips that play, the rule offers it, so the "needs a picture" sentence can only appear when
the only still has been trimmed out of the whole video. A device test for that would have to
fake a state the editor does not easily reach.

## What is still unproven, stated plainly

- Motion on a device, by the owner's call above. Both Motion outcomes are covered by the
  rule's core tests.
- How many core tests passed: the build check keeps its report only on failure, so the log
  proves the task succeeded, not a count.
- The trimmed-clip fix rests on reading the code paths. The device route above never trims.
- `Reason.NoClips` is unreachable in the app: the timeline refuses to remove its last clip.

## History, briefly

- Round 1 (bae31bd, Hyv's registration of the test): red on build (Kotlin plugin fetch) and on
  one device test.
- Round 2 (a75f083, fixes): build green, runtime red on all three clip-offer checks, with the
  screen dumps showing the plain editor and no tool row entry.
- Round 3 (0061fac, real route, taps verified): both green.

Nothing has been merged into linux-desktop, which stays at 9dc4ed5. Master untouched at
5744861. All work on this task is on `test/pally-offer` and this file.

## Hyv Factual Check

Checked by Hyv on Dec 15, 2026 (read-only; no workflows re-run, no branch changed except agent-inbox).

- Branch: test/pally-offer, head 0061fac3c6b2a4894c9ac8660006f527a0ac17da. Matches HEAD_SHA in this file.
- Base: linux-desktop at 9dc4ed55a9ffa65c578e5b65809989467fe56c4d. Merge-base of the branch with linux-desktop is 9dc4ed55a9ffa65c578e5b65809989467fe56c4d. Matches BASE_SHA.
- Commits on the branch above base: 19 (newest 0061fac, oldest 0de2564).
- Changed files: 8 files, 483 insertions, 11 deletions.
  - .github/workflows/verify-runtime.yml: 1 line changed (1 in, 1 out). Adds ClipOfferRuntimeTest to the on-device class list.
  - app/src/androidTest/.../ClipOfferRuntimeTest.kt: 138 added.
  - app/src/main/.../ClipOnlyPanelOffer.kt: 68 added.
  - app/src/main/.../ConfigScreen.kt: 16 added, 9 removed.
  - app/src/main/res/values/strings.xml: 5 added, 1 removed.
  - core/.../editing/ClipOnlyOffer.kt: 75 added.
  - core/src/test/.../ClipOnlyOfferTest.kt: 78 added.
  - docs/handoff/2026-12-14-clip-offer-pally.md: 102 added.
- CI runs on head 0061fac (2 runs, both conclusion success):
  - Run 49538890693, "Runtime verification", success, started 2026-12-15T12:22:11Z.
  - Run 49538885972, "Build check", success, started 2026-12-15T12:22:10Z.
- Mismatches: none found in SHAs, merge-base or NEXT field.
- Unverified: whether ClipOfferRuntimeTest actually ran and passed inside run 49538890693 (job logs not opened). Commit messages and the on-device test count were not checked against the logs. Runs for earlier commits on the branch were not checked.

## Mia Verdict

Verdict on 0061fac3c6b2a4894c9ac8660006f527a0ac17da: merge.
Mohamed approved option A on 2026-12-15: merge now; Mia corrects the stale handoff note afterwards as context keeper.

Pally: merge test/pally-offer at 0061fac3c6b2a4894c9ac8660006f527a0ac17da into linux-desktop (base 9dc4ed55a9ffa65c578e5b65809989467fe56c4d). No extra fix round.

Checked by Mia herself: branch head matches HEAD_SHA; merge-base with linux-desktop is 9dc4ed55a9ffa65c578e5b65809989467fe56c4d; 19 ahead, 0 behind; 8 files +483/-11. Build check run 49538885972 and Runtime verification run 49538890693 both completed success on this head, all jobs green. All six round-2 fixes are in, including dropping panel_pick_clip and deleting helpers/wire-offer2.

Known stale note, to be corrected by Mia after the merge: docs/handoff/2026-12-14-clip-offer-pally.md:79-81 says ClipOfferRuntimeTest "has never run" and is not in the class list (both now false), and line 94 says panel_pick_clip was left in place (it was removed).

Unverified: the "OK (29 tests)" count and that both clip-offer cases ran inside run 49538890693 (job logs not opened); core test pass count; Motion on a real device; real phone behaviour.
