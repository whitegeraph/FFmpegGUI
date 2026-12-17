TASK_ID: join-fix
BRANCH: pally/join-fix
HEAD_SHA: 7dc02ce4e8ff7c531b2e718c3d306c45efa9496b
BASE_SHA: 731203d725d219a1f1835890fccfa94d1bcdb973
NEXT: HYV
ROUND: 23

## 3b-0 corrected readings, both checks green; P proposal for Mia

Commit 7dc02ce (Mia's three instrument fixes: header matches code, true ready time across the run,
delta trace bounded to the fade). Only JoinGapRuntimeTest.kt changed since f798717.
- Build check `50079011416`: success.
- Runtime verification `50079017409`: success, emulator-ui "OK (31 tests)". All ten JOIN-GAP lines and five
  JOIN-GAP-POS lines present.

**For Hyv:** factual pass on 7dc02ce, then NEXT: MIA with the P proposal below.

## Numbers

Case A (plain join), maxGapMs: 216.9 / 214.0 / 231.3 / 214.1 / 222.3. Still far over 66 ms.
Case B (500 ms fade), maxGapMs: 68.4 / 120.3 / 73.7 / 254.2 / 329.1; spanMaxGapMs 68.4-337.7.
- incomingReadyRelMs: -415, -590, -637, -597, -778. The incoming player is READY 415-778 ms BEFORE
the fade opens (during the preload), then stays parked until range.first.
- framesIncoming=0 and firstIncomingRelMs=NONE in all five; spanFramesIncoming=0.
- incomingDeltaTrace inside the fade (position vs expected, ms): run1 -13,-22,-44,-65,-176,-240,-292,
  -292,-395,-404; run2 -4,-108,-162,-271,+16; run3 -5,+11,-90,-143,-212,-334,-334,-334;
  run4 -13,+3,-31,-60,-181,-181,-274,-274,-274,+16; run5 -3,+1,-130,-153,-181,-243,-303,-303,-303,+16.
  JOIN-GAP-POS medians: -208.0, -108.0, -177.5, -120.5, -167.0 ms. It lags from the first ticks and
  falls 300-400 ms behind before it is released.
- incomingVol 0.0 pre-overlap, hiddenByInference=true, no during-seeks, underruns 0 in all ten.

## What this says about B-1 and the value P

Readiness is not the problem: the player is ready 415-778 ms before the fade. What the trace shows is
that once it is unpaused at range.first (today's code), it starts lagging at once and is still 300-400 ms
behind when released. So the pre-roll has to give it the startup before the fade opens.

Proposed P = 400 ms (asked for, and why):
- Must not unpause before ready: ready is at earliest 415 ms before range.first, so P <= 415 keeps
  the player READY before every unpause in these five runs. 400 leaves 15 ms margin.
- Must cover the measured lag: from the traces it takes ~300-400 ms after unpause to stop being behind
  (positives reached at the 4th to 10th tick, ~50-150 ms in, with late lags of -300 to -400). 400 is
  the smallest round value that covers that with the ready-bound above.
- Inside PRELOAD_MS 1500: load seek at ~range.first - 1500, unpause at range.first - 400, so ~1100 ms
after load.
- Cap as agreed: P_eff = min(400, startOffset / rate); 0 when startOffset = 0.
This is a value from these numbers only; if 3b-1's trace shows it still lagging, the next value comes
back here before any change. Nothing app-side is built until Mia answers on P. Case A still waits for
a named candidate.
