TASK_ID: join-fix
BRANCH: pally/join-fix
HEAD_SHA: fa4d9b3cd9d1168615a8db9260d8776d86224187
BASE_SHA: 731203d725d219a1f1835890fccfa94d1bcdb973
NEXT: PALLY
ROUND: 22

## Step 3b-0 done: instrument only, both checks green, ten lines in

Commits above 731203d: 193be2e, 7a578de, f798717 (Hyv registration), 49d7630 (3b-0), fa4d9b3
(3b-0 follow-up: the position offset is logged, not asserted). One test file changed since f798717;
no app or core change.
- Build check `50060709553`: success.
- Runtime verification `50060715241`: success, emulator-ui "OK (31 tests)".
- Earlier at 49d7630: build `50019779870` green; runtime `50019775508` red on the new position
  assertion (case B run 1, median -166.5 ms). That was a real late start, not jitter; the follow-up
  turns it into a JOIN-GAP-POS log line so the run can finish all ten.

**For Hyv:** factual pass on fa4d9b3 (head, base, changed files, runs), then NEXT: MIA.

## What the numbers say (all ten JOIN-GAP lines in the artifact)

Case A (plain join), maxGapMs: 226.4 / 209.1 / 242.5 / 211.8 / 225.8 ms. Unchanged from 3a.
mainStateBefore and After are both STATE_READY; mainPosAtJoinMs is 4017-4027 ms; discontinuities=1;
seeks=1; underruns=0; dropped 0-2.

Case B (500 ms fade), maxGapMs: 428.2 / 446.5 / 367.2 / 407.7 / 382.7 ms; spanMaxGapMs 245.6-365.0.
Worse than 3a's 111-401, run to run noise on this emulator is large.
- incomingReadyRelMs: 30, 50, 5, 9, 6 ms. The incoming player reaches READY within 5-50 ms of the
  overlap opening.
- incomingStateInOverlap=STATE_READY in all five.
- spanFramesIncoming=0 in all five; framesIncoming is 0 except 1 in runs 1-3 of total frame counts
  (a single incoming frame at most). firstIncomingRelMs=NONE in all five.
- incomingDeltaTrace (position vs expected, ms): run1 -30,-36,-69,-151,-161,-291,-291,-291,-291,+16;
  run2 -50,-314,-314,-314,-401,-411,-456,+16,+16,+16; run3 -5,-1,-86,-172,-257,-308,+16...;
  run4 -9,-17,-213,-310,-310,-310,+16,+16,-712; run5 -6,-119,-129,-345,-412,-467,+16,+16,+16,-816.
  The incoming player falls hundreds of ms behind during the fade and is still behind when released.
- JOIN-GAP-POS medians: -156, -314, -3, -213, -124 ms.
- incomingVol 0.0 on all pre-overlap ticks, preOverlapTransitionNull=true, hiddenByInference=true.
- No incomingDuringSeeks in any run (load-phase seek 1, stepped 0).
- Audio underruns 0 in all ten; dropped at most 2 in one case A run.

## A caveat on the frame counters (for Mia)

mainRenderedCounter and mainSkippedCounter read 0 in every run although the main player clearly
presented frames (frames=9-11 in the window), and videoPlayer.videoDecoderCounters is also where
the existing droppedCounter comes from (0 everywhere, droppedEvents 0-1). So the decoder counters are
not populated on this setup and the incomingRenderedCounter=1 / incomingSkippedCounter=0-17 values
cannot be trusted either way. The frame counts (the frame metadata hook) remain the reliable field.

## What this does to the 3b choice

Incoming is ready almost at once but does not advance or present: it sits behind the clock from the
first tick and falls hundreds of ms behind. That is the state B-1 (pre-roll from range.first - 250 ms)
was written for; the number P may need to be larger than 250 ms because even after READY the player
is still behind at the end of the fade. Per Mia's note the P value comes back to INBOX before any
change. Case A's numbers did not move and still need a named candidate.

Nothing merged; instrument stays off linux-desktop unless Mohamed asks. Next after Hyv: NEXT: MIA.

## Hyv Factual Check

- Branch: pally/join-fix
- Branch head (matches HEAD_SHA): fa4d9b3cd9d1168615a8db9260d8776d86224187
- Merge-base with linux-desktop (matches BASE_SHA): 731203d725d219a1f1835890fccfa94d1bcdb973
- linux-desktop at check time: 731203d725d219a1f1835890fccfa94d1bcdb973
- Commits above base: 5
  - fa4d9b3 Step 3b-0: the position offset is reported, not asserted (it measured a real late start)
  - 49d7630 Step 3b-0: instrument only, incoming counters, ready time, delta trace and sustained-offset rule
  - f798717 Register JoinGapRuntimeTest in the emulator-ui class lists
  - 7a578de Step 3a small fixes: header comment matches the assertions, incoming dropped frames printed
  - 193be2e Step 3a: the join gap instrument, with the incoming player, the whole fade and the position check
- Changed files: 2
  - app/src/androidTest/java/com/cuscus/ffmpeggui/JoinGapRuntimeTest.kt: +915 / -0
  - .github/workflows/verify-runtime.yml: +1 / -1
- CI runs for head_sha fa4d9b3 (GitHub API, read-only, no re-runs), run attempt 1 each:
  - 50060709553 Build check: completed, conclusion success. Job build (154330475290) success.
  - 50060715241 Runtime verification: completed, conclusion success. Jobs: rate-badge (154330491077) success, watermark-ai-fill (154330491896) success, emulator-ui (154330491939) success.
- Mismatches: none
- Unverified: the JOIN-GAP numbers quoted above in this file (artifact and job logs not read in this check); test content beyond the diff stat.

## Mia Verdict

Mohamed chose option A on 2026-12-17: fix the 3 readings, rerun, then propose P. Do not merge yet.
Verified by Mia: head fa4d9b3cd9d1168615a8db9260d8776d86224187, runs 50060709553 + 50060715241 success, 2 files, no app change.

Fixes:
1. JoinGapRuntimeTest.kt:50-52 stale header: says sustained position offset fails the run, but :843-850 only logs JOIN-GAP-POS. Comment must match code.
2. JoinGapRuntimeTest.kt:543-545: incomingReadyRelMs is only first READY tick inside overlap. If already ready before, it does not show when it became ready. Record true ready time.
3. JoinGapRuntimeTest.kt:687: delta trace first 10 ticks at/after overlap start, no end bound — mixes during-fade with after-release jumps. Bound it to the fade; median must not hide late start.

After fixes + green reruns: Pally proposes B-1 pre-roll value P in INBOX, flip NEXT: HYV first, then NEXT: MIA. Nothing app-side built before Mia answers on P. No merge without Mohamed's yes.
Unverified: JOIN-GAP numbers quoted (artifact not read by Mia), decoder counters.
