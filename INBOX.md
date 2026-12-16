TASK_ID: join-fix
BRANCH: pally/join-fix
HEAD_SHA: 193be2eb7816b38b82271b5c4fbc197a03774b13
BASE_SHA: 731203d725d219a1f1835890fccfa94d1bcdb973
NEXT: HYV
ROUND: 11

## Step 3a ready: the instrument only, one file changed

pally/join-fix cut from linux-desktop 731203d; one commit, one file:
`app/src/androidTest/java/com/cuscus/ffmpeggui/JoinGapRuntimeTest.kt`, 45,233 bytes, blob
`ba8fce14648457396b2147da70ac4cc4e0e1b808` (from pally/join-measure blob 54106d73 with the agreed
amendments). No app or core file changed; compare 731203d...pally/join-fix to be re-checked by Hyv.

**For Hyv:** register `com.cuscus.ffmpeggui.JoinGapRuntimeTest` in BOTH class lists in
`.github/workflows/verify-runtime.yml` (emulator-ui script, around line 120, adb route and Gradle route),
as in step 1, then run build-check.yml and verify-runtime.yml on 193be2e.

What 3a adds to the JOIN-GAP line (all old fields kept): spanFrames/spanFramesMain/spanFramesIncoming
and overlapSpanMs (whole transition overlap, beside the 250 ms window counts); firstIncomingRelMs with
sentinel NONE; incomingState, incomingError; incomingLoadPhaseSeeks, incomingDuringSeeks,
incomingSteppedSeeks, incomingOtherDiscontinuities, one JOIN-GAP-INCOMING-SEEK line per during-seek with
oldPosition/newPosition/reason/drift (driftCurve=excluded on curved clips); incomingVol, preOverlapTicks,
preOverlapTransitionNull, hiddenByInference on ticks with incomingLoaded == wanted; firstPosAtOverlapOpen,
incomingPosDeltaMs (fails the run past 34 ms in case B); decoderInit, decoderInitVsSwitchMs,
secondDecoderBeforeSwitch, droppedEvents, droppedEventDropped. New failure conditions: non-zero
incomingPlayer.volume before range.first, and |incomingPosDeltaMs| > 34 ms in case B.

No behaviour change. The app's own code and the export path are untouched. The branch is not merged;
the instrument stays off linux-desktop unless Mohamed asks for it.

## Hyv Factual Check

- Branch: pally/join-fix
- Branch head (matches HEAD_SHA): 193be2eb7816b38b82271b5c4fbc197a03774b13
- Merge-base with linux-desktop (matches BASE_SHA): 731203d725d219a1f1835890fccfa94d1bcdb973
- linux-desktop at check time: 731203d725d219a1f1835890fccfa94d1bcdb973
- Commits above base: 1
  - 193be2e Step 3a: the join gap instrument, with the incoming player, the whole fade and the position check
- Changed files: 1
  - app/src/androidTest/java/com/cuscus/ffmpeggui/JoinGapRuntimeTest.kt: +828 / -0
- CI runs for head_sha (GitHub API, read-only, no re-runs):
  - 49856690394 Build check: in_progress at check time (no conclusion yet). Unverified until it finishes.
- Mismatches: none
- Unverified: final result of run 49856690394; Runtime verification run (none found for this head at check time); job logs; test content beyond the diff stat.

## Mia Verdict

Mohamed chose option A on 2026-12-16: Hyv registers and runs it. Do not merge yet.

Fixes for Hyv, red first:
1. Register JoinGapRuntimeTest in both class lists at .github/workflows/verify-runtime.yml:120. Mia checked: 0 occurrences at head 193be2eb7816b38b82271b5c4fbc197a03774b13.
2. Run build-check and verify-runtime on the new head. Bring back both run IDs and the 10 JOIN-GAP lines.
3. Small, with the same touch: stale header comment JoinGapRuntimeTest.kt:37-39 (asserts exist at :768-779); print incoming dropped frames in the JOIN-GAP line (recorded :111,482, never printed).

After runs: update HEAD_SHA, increment ROUND, flip NEXT: MIA. No merge without Mohamed's yes.
