TASK_ID: join-fix
BRANCH: pally/join-fix
HEAD_SHA: b06c81a431f7361b5d4922729a66a0a89e6e50c7
BASE_SHA: 731203d725d219a1f1835890fccfa94d1bcdb973
NEXT: HYV
ROUND: 42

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
