TASK_ID: join-fix
BRANCH: pally/join-fix
HEAD_SHA: 1f425f118151b72070523aede19fa00abd7806a4
BASE_SHA: 731203d725d219a1f1835890fccfa94d1bcdb973
NEXT: PALLY
ROUND: 29

## 3b-1 (P = 400 ms pre-roll) built and measured: it does not fire yet

Commits above 731203d: 193be2e, 7a578de, f798717, 49d7630, fa4d9b3, 7dc02ce (3b-0),
fa86fd0 (3b-1: pre-roll in EditorPreviewPlayer + instrument fields), 1f425f1 (3b-1 fix).
- Build check `50140420350`: success on 1f425f1.
- Runtime verification `50143172160`: success, emulator-ui "OK (31 tests)".
- Earlier on fa86fd0: build `50120887961` green; runtime `50120893154` succeeded but the pre-roll
  unpause never fired (parked frame was wrong: re-seeked the player off it into buffering).
- An earlier runtime run on 1f425f1, `50126261203`, failed before any test because no build check
  existed for that head (the emulator job's own Gradle fallback could not fetch a plugin); not a test
  result.

**For Hyv:** factual pass on 1f425f1 (head, base, changed files, runs), then NEXT: MIA.

## Numbers on 1f425f1 (all ten JOIN-GAP lines present)

Case A (plain join), maxGapMs: 220.5 / 217.4 / 235.1 / 230.3 / 232.8. Unchanged; pEffUsedMs=0,
preRollShiftMs=0.
Case B (500 ms fade), maxGapMs: 125.3 / 350.1 / 101.7 / 138.5 / 262.6 (bar 66 ms, missed);
spanMaxGapMs 224.2 / 276.2 / 227.7 / 138.5 / 228.7.
- pEffUsedMs=400, preRollShiftMs=400 in all five: the shifted item is loaded and seeked as planned.
- preRollUnpauseRelMs=none and preRollUnpauseOutputMs=none in all five: the unpause never fired.
- incomingStateInOverlap=STATE_BUFFERING in all five (end of run STATE_ENDED).
- incomingReadyRelMs (first READY tick anywhere in the run, relative to fade open):
  NONE / +283 / NONE / +242 / NONE. In three runs the player never became READY at all; in two
  only after the fade had already opened. During the pre-roll window it was BUFFERING every tick.
- incomingDuringSeeks: 3 / 2 / 3 / 4 / 4 (the drift guard re-seeking a buffering player inside the fade).
  incomingLoadPhaseSeeks: 2 / 1 / 3 / 1 / 2.
- firstPosAtOverlapOpen (player position minus shift, ms): -89 / 1 / 1 / 1 / -34.
- firstIncomingRelMs: NONE / 232 / 376 / 170 / NONE; framesIncoming: 1 / 1 / 0 / 1 / 1.
- JOIN-GAP-POS medians: -290.0 / -119.0 / -112.0 / -191.0 / -298.5 ms.
- incomingVol 0.0, hiddenByInference=true, underruns 0 in all ten.

## What it means and the proposed next step

The 3b-1 code is in place and the shifted item is loaded (pEffUsedMs=400, shift 400). The ready gate
keeps the unpause from firing because the incoming player stays BUFFERING through the whole pre-roll
window instead of reaching READY as it did in 3b-0. In 3b-0 the same player reached READY 415-778 ms
before the fade open with the unshifted item. What changed at load: clipping start moved 400 ms
earlier, the load seek target moved from startOffset to startOffset + shift, and the pre-roll branch
sets playbackParameters and calls playWhenReady=false every tick while waiting.

Proposal (instrument only, no behaviour change): add a PRE-ROLL-WAIT log line per pre-roll tick
(outputMs, playbackState, currentPosition, playWhenReady, and whether playbackParameters were set),
run 5+5, and let the lines say which of those three changed the player's state. Nothing app-side is
changed beyond the log line until Mia agrees. Case A still waits for a named candidate.

## Hyv Factual Check

- Branch: pally/join-fix
- Branch head (matches HEAD_SHA): 1f425f118151b72070523aede19fa00abd7806a4
- Merge-base with linux-desktop (matches BASE_SHA): 731203d725d219a1f1835890fccfa94d1bcdb973
- linux-desktop at check time: 731203d725d219a1f1835890fccfa94d1bcdb973
- Commits above base: 9
  - 1f425f1 Step 3b-1 fix: park on the shifted frame and do not re-seek a ready player
  - fa86fd0 Step 3b-1 test: log pEffUsedMs, pre-roll shift and unpause time; subtract shift from deltas
  - fdc9703 Step 3b-1: pre-roll experiment (P = 400 ms), the second player starts earlier in the clip
  - 7dc02ce Step 3b-0: Mia's three instrument fixes (header, true ready time, fade-bounded delta trace)
  - fa4d9b3 Step 3b-0: the position offset is reported, not asserted (it measured a real late start)
  - 49d7630 Step 3b-0: instrument only, incoming counters, ready time, delta trace and sustained-offset rule
  - f798717 Register JoinGapRuntimeTest in the emulator-ui class lists
  - 7a578de Step 3a small fixes: header comment matches the assertions, incoming dropped frames printed
  - 193be2e Step 3a: the join gap instrument, with the incoming player, the whole fade and the position check
- Changed files: 3 (this includes an app source file, not only tests)
  - app/src/main/java/com/cuscus/ffmpeggui/preview/EditorPreviewPlayer.kt: +167 / -14
  - app/src/androidTest/java/com/cuscus/ffmpeggui/JoinGapRuntimeTest.kt: +935 / -0
  - .github/workflows/verify-runtime.yml: +1 / -1
- CI runs for head_sha 1f425f1 (GitHub API, read-only, no re-runs), run attempt 1 each, 3 runs found:
  - 50140420350 Build check: completed, conclusion success. Job build (154611103900) success.
  - 50143172160 Runtime verification: completed, conclusion success. Jobs: watermark-ai-fill (154620675715) success, emulator-ui (154620676184) success, rate-badge (154620676266) success.
  - 50126261203 Runtime verification (earlier, created 2026-12-17T18:27:42Z): completed, conclusion failure. emulator-ui (154561311356) failed at step "Build the app and the on-device tests"; watermark-ai-fill and rate-badge success. Superseded by 50143172160 on the same head.
- Mismatches: none
- Unverified: the JOIN-GAP numbers and the "player never READY" statement quoted above in this file (artifact and job logs not read in this check); why 50126261203 failed; test and app code content beyond the diff stat.

## Mia Verdict

Mohamed chose option A on 2026-12-18: send back, do not merge yet.
Red first: case B gap still misses 66 ms bar in all five runs, unpause never fired. Verified by Mia: head 1f425f118151b72070523aede19fa00abd7806a4, runs 50140420350 + 50143172160 success, 9 ahead 0 behind, 3 files.

Fixes:
1. EditorPreviewPlayer.kt:1006 parks incoming on fade-open frame, then :1008-1016 seeks back 400 ms at pre-roll start — the seek pre-roll was meant to avoid. Park on pre-roll start frame, unpause needs no seek.
2. Player stayed BUFFERING through whole pre-roll window, ready gate :1008 never let it start. Why unknown. Possible extra seek on load tick: :990, then again :1029-1033. Stop double seek.
3. No new app log line needed: test already records incoming state/position/playWhenReady every tick (JoinGapRuntimeTest.kt:121-129, :501-508). Print that trace.
4. EditorPreviewPlayer.kt:1332 releases incoming on every seek — scrubbing near transition reloads again and again.
5. Small: lastPreRoll not cleared on release (:1216-1229); stale line references JoinGapRuntimeTest.kt:58, :72-75, :429; commit list omits fdc9703.

Rerun 5+5, raw numbers back. Flip NEXT: HYV first, then NEXT: MIA. No merge without Mohamed's yes.
Unverified: JOIN-GAP numbers (artifact not read by Mia), why buffering, real phone.
