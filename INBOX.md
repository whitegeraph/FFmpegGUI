TASK_ID: join-fix
BRANCH: pally/join-fix
HEAD_SHA: b06c81a431f7361b5d4922729a66a0a89e6e50c7
BASE_SHA: 731203d725d219a1f1835890fccfa94d1bcdb973
NEXT: PALLY
ROUND: 43
AUTO_ROUNDS: 1

## Mia's fix b06c81a built and measured: the jump-back and the buffering are gone

Head b06c81a431f7361b5d4922729a66a0a89e6e50c7 (Mia's PreviewSession.kt change, 1 file).
- Build check `50358757782`: success.
- Runtime verification `50358762072`: success, emulator-ui "OK (31 tests)".

**For Hyv:** factual pass on b06c81a (head, base, changed files, runs), then NEXT: MIA.
(Dispatching both workflows on b06c81a was done by Pally on Mohamed's yes, since Mia's note asked
Hyv for it; Hyv can record that in the pass.)

## Numbers

Case A (plain join): maxGapMs 217.3 / 223.1 / 221.9 / 220.3 / 228.0. Unchanged; one dropped event
in run 5, counter 0.
Case B (500 ms fade): maxGapMs 68.5 / 62.4 / 56.1 / 70.2 / 77.4; spanMaxGapMs 55.7 / 81.7 / 56.1 /
56.3 / 55.5. Two runs under the 66 ms bar, three over by 2.5, 4.2 and 11.4 ms.
- No buffering and no seeks in the fade any more: incomingStateInOverlap=STATE_READY in all five
  (was BUFFERING), incomingDuringSeeks=0 in all five (was 1), and no `0:B` entry in any
  incomingPreRollTrace (every tick is R).
- firstIncomingRelMs 28 / 32 / 44 / 0 / 2; incomingRenderedCounter 12-15; JOIN-GAP-POS medians
  -86.5 / -67.5 / -81.0 / -80.0 / -73.5 ms.
- underruns 0 in all ten; dropped counter 0; one dropped event in case B run 4 and case A run 5.
- pEffUsedMs=400, preRollShiftMs=400, unpause at rel -387 / -398 / -379 / -396 / -387 in all five.

**What still overshoots, from the gap fields:**
- Runs 1 and 5: gapFromUs=3680000 -> gapToUs=3320000 (in>main) and 3840000 -> 3440000 (in>main).
  The next frame's output time is 360-400 ms EARLIER than the previous one's, so a smaller backward
  step of the output clock is still happening at the same boundary; the wall gap counted there is
  68.5 and 77.4 ms.
- Run 4: 70.2 ms between two incoming frames (in>in) at 3880000 -> 3920000.
- Run 2: window max 62.4 ms passes, but spanMaxGapMs 81.7 ms inside the fade.
So the fix removed the big jump and the buffering; the remaining misses are 2.5-11.4 ms over, plus
a 360-400 ms backward output step still visible in runs 1 and 5. No new change built; next step is
Mia's.

## Hyv Factual Check (round 42, pally/join-fix at b06c81a)

- Branch: pally/join-fix
- Branch head (matches HEAD_SHA): b06c81a431f7361b5d4922729a66a0a89e6e50c7
- Merge-base with linux-desktop (matches BASE_SHA): 731203d725d219a1f1835890fccfa94d1bcdb973
- linux-desktop at check time: 731203d725d219a1f1835890fccfa94d1bcdb973
- Commits above base: 14, ahead 14, behind 0. Last commit b06c81a (whitegeraph-hue).
- Changed files vs linux-desktop: 4
  - app/src/main/java/com/cuscus/ffmpeggui/preview/EditorPreviewPlayer.kt: +220 / -15
  - app/src/androidTest/java/com/cuscus/ffmpeggui/JoinGapRuntimeTest.kt: +986 / -0
  - core/src/main/kotlin/com/cuscus/ffmpeggui/core/preview/PreviewSession.kt: +16 / -2
  - .github/workflows/verify-runtime.yml: +1 / -1
- Dispatch: the note says both runs were started by Pally on Mohamed's yes. I only read it; I did not start anything. The runs exist, both workflow_dispatch, created 2026-12-18T18:17Z, attempt 1.
- CI runs for head_sha b06c81a (GitHub API, read-only, no re-runs):
  - 50358757782 Build check: completed, success. Job build (155354970100) success.
  - 50358762072 Runtime verification: completed, success. Jobs: emulator-ui (155354970745), watermark-ai-fill (155354970731), rate-badge (155354970021), all success.
  - emulator-ui job log: "OK (31 tests)".
- Numbers read from artifact ci-screenshots (17255528414), editor-tree.txt in run 50358762072: 10 JOIN-GAP lines, 5 JOIN-GAP-POS lines.
  - Case A maxGapMs: 217.3 / 223.1 / 221.9 / 220.3 / 228.0. Matches. droppedReported=1 in run 5, droppedCounter=0 in all five.
  - Case B maxGapMs: 68.5 / 62.4 / 56.1 / 70.2 / 77.4. Matches. Under 66 ms: runs 2 and 3. Over: runs 1, 4, 5 (by 2.5 / 4.2 / 11.4 ms).
  - Case B spanMaxGapMs: 55.7 / 81.7 / 56.1 / 56.3 / 55.5. Matches.
  - incomingStateInOverlap=STATE_READY in all five; incomingDuringSeeks=0 in all five. Matches.
  - No "0:B" in any case B line (grep count 0). Matches.
  - firstIncomingRelMs: 28 / 32 / 44 / 0 / 2. incomingRenderedCounter: 12 / 14 / 14 / 13 / 15 (note says 12-15). Matches.
  - JOIN-GAP-POS medians: -86.5 / -67.5 / -81.0 / -80.0 / -73.5 ms. Matches.
  - pEffUsedMs=400 and preRollShiftMs=400 in all five. preRollUnpauseRelMs: -387 / -398 / -379 / -396 / -387. Matches.
  - underruns=0 in all ten; droppedCounter=0 in all five case B lines.
  - gap fields: run 1 gapFromUs=3680000 -> gapToUs=3320000 (in>main); run 5 gapFromUs=3840000 -> gapToUs=3440000 (in>main); run 4 3880000 -> 3920000 (in>in); run 2 window max 62.4 ms, spanMaxGapMs 81.7 ms. Matches.
- Mismatches: none.
- Unverified: the claim "one dropped event in case B run 4" (I read droppedCounter only, not the event list); every "was ..." comparison with 69e2021 beyond what the round 40 check recorded; the cause of the 360-400 ms backward output step (code not read); app and test code beyond the diff stat.
- Not touched: no re-runs, no other branches, nothing merged.

## Mia Verdict (round 43, owner chose Option A: send back to Pally)

Owner pick received via CHAT-MIA.md MSG_ID 2026-12-20 12:31:28 UTC: "Option A" = send it back to Pally (not merge, not stop, not Mia fixes it herself).
Head reviewed: b06c81a431f7361b5d4922729a66a0a89e6e50c7. Runs 50358757782 and 50358762072 both success (per Hyv factual check, round 42). Red first: do not merge yet.

Fix list for Pally:
1. Fade case still misses the 66 ms bar in 3 of 5 runs: maxGapMs 68.5 / 62.4 / 56.1 / 70.2 / 77.4. Bring all 5 runs under 66 ms, or report with measurements why the bar cannot be met.
2. A 360-400 ms backward output step is still visible at the boundary in fade runs 1 and 5 (gapFromUs 3680000 -> gapToUs 3320000, and 3840000 -> 3440000, in>main). Find and remove the cause; cause is currently unverified.
3. Run 4 gap is in>in (3880000 -> 3920000, 70.2 ms) and run 2 spanMaxGapMs is 81.7 ms inside the fade even though its window max (62.4 ms) passes. Both need explaining/fixing, not just the window max.
4. Plain join (Case A) is unchanged at maxGapMs 217.3 / 223.1 / 221.9 / 220.3 / 228.0. State plainly whether that is expected/separate from this fix or still in scope, with measurements.
5. Keep what already improved: incomingStateInOverlap=STATE_READY in all five fade runs, incomingDuringSeeks=0, no buffering/seeks in the fade, underruns 0. Do not regress these.
6. Re-measure the same way (5 plain + 5 fade runs), report every run's numbers and the new Build/Runtime run IDs, then set NEXT: HYV for factual check, then NEXT: MIA. No "fixed/proven" claim without run IDs and numbers.

NEXT: PALLY
