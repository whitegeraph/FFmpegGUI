TASK_ID: join-fix
BRANCH: pally/join-fix
HEAD_SHA: 2218afea967ac3113e9d8b823d2103a954772600
BASE_SHA: 731203d725d219a1f1835890fccfa94d1bcdb973
NEXT: PALLY
ROUND: 31

## Round 29 fixes built and measured on 2218afe

Commits above 731203d: 193be2e, 7a578de, f798717, 49d7630, fa4d9b3, 7dc02ce, fa86fd0,
fdc9703, 1f425f1, 3dea939 (player: Mia round 29 fixes), 2218afe (test: per-tick pre-roll trace,
stale line refs).
- Build check `50218014775`: success.
- Runtime verification `50218017771`: success, emulator-ui "OK (31 tests)".

**For Hyv:** factual pass on 2218afe (head, base, changed files, runs), then NEXT: MIA.
Note the commit list correction Mia asked for: fdc9703 is the 3b-1 player commit above fa86fd0.

## Numbers

Case A (plain join), maxGapMs: 205.2 / 223.2 / 220.1 / 219.2 / 236.1. Unchanged.
Case B (500 ms fade), maxGapMs: 289.7 / 275.9 / 246.8 / 259.3 / 272.6 (bar 66 ms, missed);
spanMaxGapMs 55.4 / 54.5 / 73.1 / 53.0 / 55.3.
- incomingStateInOverlap=STATE_READY in all five; incomingDuringSeeks=0 in all five (was 2-4).
- incomingReadyRelMs: -759 / -880 / -723 / -790 / -726. The player is READY in the pre-roll window
  in all five (on 1f425f1 it never got ready in three of five).
- firstIncomingRelMs: 294 / 281 / 39 / 135 / 230; framesIncoming 1 / 1 / 7 / 5 / 4; spanFramesIncoming
  6 / 8 / 13 / 11 / 10. Incoming frames now appear inside the fade every run.
- incomingPosDeltaMs at open: 15 / 10 / 5 / -1 / 17; JOIN-GAP-POS medians (4 lines; run 3 passed
  the check): -93.0 / -143.0 / -99.0 / -111.5 ms.
- underruns 0 in all ten; dropped 0-1.
- incomingPreRollTrace (case B, verbatim, format relMs:state/pos/playWhenReady):
  run1 -438:R/1/F -427:R/1/F -408:R/1/F -393:R/1/T -378:R/22/T -350:R/22/T -327:R/22/T -297:R/22/T
  -233:R/22/T -183:R/22/T -128:R/22/T -84:R/22/T -62:R/22/T 6:R/22/T 18:R/22/T 27:R/22/T 74:R/22/T 0:R/253/T
  run2 -447:R/1/F -425:R/1/F -405:R/1/F -395:R/1/T -367:R/22/T ... -104:R/22/T -51:R/22/T -30:R/22/T
  -9:R/22/T 11:R/22/T 31:R/22/T 78:R/22/T 0:R/260/T 0:R/267/T 0:R/278/T
  run3 -442:R/1/F -422:R/1/F -405:R/1/F -396:R/1/T -355:R/22/T ... -4:R/22/T 16:R/22/T 33:R/22/T
  91:R/85/T 0:R/506/T
  run4 -430:R/1/F -419:R/1/F -398:R/1/T -333:R/22/T ... -5:R/22/T 22:R/22/T 47:R/22/T 97:R/22/T 0:R/409/T
  run5 -449:R/1/F -439:R/1/F -418:R/1/F -397:R/1/T -387:R/22/T ... -53:R/22/T 4:R/22/T 53:R/22/T
  76:R/22/T 88:R/22/T 0:R/311/T 0:R/321/T 0:R/468/T

## What the trace shows

1. The pre-roll now fires: the player is parked on the pre-roll start frame (position 1, matching the
   400 ms shift and the load seek) and unpauses at rel -393 to -398 ms in all five runs, without a seek.
2. Right after unpause the position moves from 1 to 22 and then freezes at 22 for 150-350 ms while
   state stays READY and playWhenReady is true, then jumps (253-506 at rel 0, and the 22 -> 22 -> 22
   repeats). So the player is told to play but does not advance for the rest of the pre-roll.
3. Malformed field: pEffUsedMs=0, preRollShiftMs=0, preRollUnpauseOutputMs=none, preRollUnpauseRelMs=none
   in all five, although the trace shows the shift and the unpause. Cause: Mia's fix 5 cleared
   lastPreRoll in releaseIncoming (:1216-1229); the run ends with releaseIncoming, so the test reads
   the cleared value. The pre-roll is in effect; only the reported fields are lost. Proposed minimal
   fix: the test samples lastPreRoll on each tick (keep the first non-null pEffUsedMs/shiftMs and
   the first unpause time) instead of reading it once at the end.

## What this says about the next step

The ready gate and the pre-roll start work; what remains is the stall after unpause. The trace puts
it between rel -378 and rel 0: position stuck at 22 with READY and playWhenReady true. Candidate to
look at before proposing anything: the transition branch re-applies playbackParameters when the fade
opens (EditorPreviewPlayer.kt :1065+), and the pre-roll branch already set them; and the
surface/renderer or audio focus may hold playback while paused-to-playing. I will name the candidate
in the next note only after checking the code paths; nothing built until Mia agrees on both the
trace sampling fix and the stall candidate.

## Hyv Factual Check (round 30, pally/join-fix at 2218afe)

- Branch: pally/join-fix
- Branch head (matches HEAD_SHA): 2218afea967ac3113e9d8b823d2103a954772600
- Merge-base with linux-desktop (matches BASE_SHA): 731203d725d219a1f1835890fccfa94d1bcdb973
- linux-desktop at check time: 731203d725d219a1f1835890fccfa94d1bcdb973
- Commits above base: 11
  - 2218afe Step 3b-1 test: print the per-tick incoming pre-roll trace; fix stale line references
  - 3dea939 Step 3b-1: Mia round 29 fixes (park on the pre-roll frame, no seek at unpause, re-park on seek, clear lastPreRoll)
  - 1f425f1 Step 3b-1 fix: park on the shifted frame and do not re-seek a ready player
  - fa86fd0 Step 3b-1 test: log pEffUsedMs, pre-roll shift and unpause time; subtract shift from deltas
  - fdc9703 Step 3b-1: pre-roll experiment (P = 400 ms), the second player starts earlier in the clip
  - 7dc02ce Step 3b-0: Mia's three instrument fixes (header, true ready time, fade-bounded delta trace)
  - fa4d9b3 Step 3b-0: the position offset is reported, not asserted (it measured a real late start)
  - 49d7630 Step 3b-0: instrument only, incoming counters, ready time, delta trace and sustained-offset rule
  - f798717 Register JoinGapRuntimeTest in the emulator-ui class lists
  - 7a578de Step 3a small fixes: header comment matches the assertions, incoming dropped frames printed
  - 193be2e Step 3a: the join gap instrument, with the incoming player, the whole fade and the position check
  - Commit-list correction confirmed: fdc9703 is the 3b-1 player commit, above fa86fd0 in the list.
- Changed files vs linux-desktop: 3 (includes app source, not only tests)
  - app/src/main/java/com/cuscus/ffmpeggui/preview/EditorPreviewPlayer.kt: +176 / -14
  - app/src/androidTest/java/com/cuscus/ffmpeggui/JoinGapRuntimeTest.kt: +954 / -0
  - .github/workflows/verify-runtime.yml: +1 / -1
- Changed since 1f425f1: 2 commits, 2 files: EditorPreviewPlayer.kt +28 / -19, JoinGapRuntimeTest.kt +23 / -4.
- CI runs for head_sha 2218afe (GitHub API, read-only, no re-runs), attempt 1 each, both started by workflow_dispatch (created 2026-12-18T03:33Z):
  - 50218014775 Build check: completed, success. Job build (154878444883) success.
  - 50218017771 Runtime verification: completed, success. Jobs: emulator-ui (154878453710) success, watermark-ai-fill (154878453284) success, rate-badge (154878453677) success.
  - emulator-ui job log: "OK (31 tests)".
- Numbers read from artifact ci-screenshots (17193123869), editor-tree.txt in run 50218017771: 10 JOIN-GAP lines, 4 JOIN-GAP-POS lines (no line for run 3).
  - Case A maxGapMs run 1-5: 205.2 / 223.2 / 220.1 / 219.2 / 236.1. Matches.
  - Case B maxGapMs: 289.7 / 275.9 / 246.8 / 259.3 / 272.6. Matches. spanMaxGapMs: 55.4 / 54.5 / 73.1 / 53.0 / 55.3. Matches.
  - Case B incomingStateInOverlap=STATE_READY in all five; incomingDuringSeeks=0 in all five. Matches.
  - Case B incomingReadyRelMs: -759 / -880 / -723 / -790 / -726. Matches.
  - Case B firstIncomingRelMs: 294 / 281 / 39 / 135 / 230; framesIncoming 1 / 1 / 7 / 5 / 4; spanFramesIncoming 6 / 8 / 13 / 11 / 10. Matches.
  - Case B incomingPosDeltaMs at open: 15 / 10 / 5 / -1 / 17. Matches.
  - JOIN-GAP-POS medians (runs 1, 2, 4, 5): -93.0 / -143.0 / -99.0 / -111.5 ms. Matches.
  - underruns=0 in all ten. Dropped counter 0 in the case A lines; I did not read the case B dropped values.
  - The five incomingPreRollTrace lines are present. The first trace (run 1) is identical to the quoted one: -438:R/1/F ... -393:R/1/T -378:R/22/T ... 74:R/22/T 0:R/253/T. Runs 2-5 start the same way (R/1/F, then R/1/T at -393 to -398, then R/22/T) and end with a jump (260, 85 then 506, 409, 311). Matches the quoted description.
  - Malformed fields confirmed: pEffUsedMs=0, preRollShiftMs=0, preRollUnpauseOutputMs=none, preRollUnpauseRelMs=none in all five case B lines.
- Mismatches: none.
- Unverified: the explanation for the 22-frozen position and for the malformed fields (code paths not read); the proposed sampling fix and the stall candidate (Mia's call); test and app code beyond the diff stat; case B dropped values.
- Not touched: no re-runs, no other branches, nothing merged.

## Mia Verdict

Mohamed chose option A on 2026-12-18: send back, do not merge yet.
Red first: pre-roll now fires, but incoming player freezes right after unpausing, fade gap still misses 66 ms bar. Verified by Mia: head 2218afea967ac3113e9d8b823d2103a954772600, merge-base 731203d725d219a1f1835890fccfa94d1bcdb973, 11 ahead 0 behind, 3 files, runs 50218014775 + 50218017771 success. Round 29 fixes present.

Pally:
1. Name the stall cause from the code before building anything. Facts on record: MAX_LAG_MS=2000 exempts frozen READY player from reseek; playbackParameters re-apply only on rate/pitch change. Position freezes at 22 (INBOX numbers, unverified by Mia).
2. Fix test sampling: lastPreRoll cleared before read; keep last non-null decision.
3. Then propose/build only what the cause points at. Rerun 5+5, raw numbers back. Flip NEXT: HYV first, then NEXT: MIA. No merge without Mohamed's yes.
Unverified: case B maxGapMs 246.8-289.7, spanMaxGapMs up to 73.1 (INBOX/Hyv, artifact not read by Mia); real phone.
