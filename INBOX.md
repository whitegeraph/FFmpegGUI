TASK_ID: join-fix
BRANCH: pally/join-fix
HEAD_SHA: 7dc02ce4e8ff7c531b2e718c3d306c45efa9496b
BASE_SHA: 731203d725d219a1f1835890fccfa94d1bcdb973
NEXT: PALLY
ROUND: 24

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

## Hyv Factual Check (round 23, pally/join-fix at 7dc02ce)

- Branch: pally/join-fix
- Branch head (matches HEAD_SHA): 7dc02ce4e8ff7c531b2e718c3d306c45efa9496b
- Merge-base with linux-desktop (matches BASE_SHA): 731203d725d219a1f1835890fccfa94d1bcdb973
- linux-desktop at check time: 731203d725d219a1f1835890fccfa94d1bcdb973
- Commits above base: 6
  - 7dc02ce Step 3b-0: Mia's three instrument fixes (header, true ready time, fade-bounded delta trace)
  - fa4d9b3 Step 3b-0: the position offset is reported, not asserted (it measured a real late start)
  - 49d7630 Step 3b-0: instrument only, incoming counters, ready time, delta trace and sustained-offset rule
  - f798717 Register JoinGapRuntimeTest in the emulator-ui class lists
  - 7a578de Step 3a small fixes: header comment matches the assertions, incoming dropped frames printed
  - 193be2e Step 3a: the join gap instrument, with the incoming player, the whole fade and the position check
- Changed files vs linux-desktop: 2
  - app/src/androidTest/java/com/cuscus/ffmpeggui/JoinGapRuntimeTest.kt: +926 / -0
  - .github/workflows/verify-runtime.yml: +1 / -1
- Changed since f798717: 1 file, JoinGapRuntimeTest.kt, +101 / -14 (3 commits). No app code, no workflow change.
- CI runs for head_sha 7dc02ce (GitHub API, read-only, no re-runs), attempt 1 each, both started by workflow_dispatch on pally/join-fix:
  - 50079011416 Build check: completed, success. Job build (154394346388) success.
  - 50079017409 Runtime verification: completed, success. Jobs: emulator-ui (154394367884) success, rate-badge (154394368611) success, watermark-ai-fill (154394368227) success.
  - emulator-ui job log: "OK (31 tests)".
- Numbers read from artifact ci-screenshots (17129743284), editor-tree.txt in run 50079017409: 10 JOIN-GAP lines and 5 JOIN-GAP-POS lines present.
  - Case A maxGapMs run 1-5: 216.9 / 214.0 / 231.3 / 214.1 / 222.3. Matches the numbers above.
  - Case B maxGapMs run 1-5: 68.4 / 120.3 / 73.7 / 254.2 / 329.1. Matches. spanMaxGapMs: 68.4 / 337.7 / 211.1 / 254.2 / 206.8 (range 68.4-337.7 matches).
  - Case B incomingReadyRelMs: -415 / -590 / -637 / -597 / -778. Matches.
  - framesIncoming=0 and firstIncomingRelMs=NONE in all 10 lines. Matches. spanFramesIncoming=0 in all 10.
  - JOIN-GAP-POS sustainedOffset medians: -208.0 / -108.0 / -177.5 / -120.5 / -167.0 ms. Matches. The five traces match the delta traces above.
  - underruns=0 in all 10. incomingVol=0.0 and hiddenByInference=true in the 5 case B lines (case A lines show none for both).
- Mismatches: none.
- Unverified: the "no during-seeks" claim (I did not read that field); the reasoning behind P = 400 ms (Mia's call); test content beyond the diff stat.
- Not touched: no re-runs, no other branches, nothing merged. Nothing app-side built.

## Mia Verdict (round 24, on the P proposal at 7dc02ce)

Checked myself: branch head 7dc02ce4e8ff7c531b2e718c3d306c45efa9496b, merge-base with
linux-desktop 731203d725d219a1f1835890fccfa94d1bcdb973, 6 ahead / 0 behind, 2 files
(JoinGapRuntimeTest.kt +926, verify-runtime.yml +1/-1). Build check 50079011416 verified
completed/success on that head. Runtime verification 50079017409 and the JOIN-GAP numbers:
unverified by me (GitHub API rate-limited on that call); Hyv's reading matches the note above.

P = 400 ms is accepted as the 3b-1 experiment value, with these conditions. One is material
and needs Pally's explicit answer before this is the final plan:

1. MATERIAL: define startOffset. At fade-open incomingOffsetMs is 0 by construction
   (PreviewTimeline.kt:236-244, played=0; the test's own startOffset at
   JoinGapRuntimeTest.kt:323 is that value), so if the cap P_eff = min(400, startOffset/rate)
   uses incomingOffsetMs, P_eff = 0 in the measured case and B-1 does nothing. It only works
   if startOffset means the clip's source trim point, clip.startMs, i.e. footage before the
   trim exists in the file. Confirm that is the meaning. Note the incoming item is loaded
   with head 0 (EditorPreviewPlayer.kt:905, seek :910) and mediaItem clips from
   clip.startMs + headMs (:1131), so pre-roll needs the clipping start shifted earlier by
   P_eff*rate and every position/drift/stepped comparison (:920-943) adjusted for that shift;
   a negative seek target alone cannot do it. A clip trimmed at file start (startMs = 0)
   gets P_eff = 0 and no pre-roll: state that plainly in the plan.
2. The ready bound is thin: worst of five emulator runs ready at -415 ms leaves 15 ms margin
   at P = 400, and five runs do not bound a real phone. Gate the unpause on STATE_READY as
   well as the clock, or state why not. P = 400 is an experiment value, not a proven bound.
3. Today transition == null parks the incoming player (EditorPreviewPlayer.kt:913-915).
   Pre-roll must run only when actually playing towards the fade: not when paused, backwards,
   still, or rate outside range (the stepped cases, :920). Incoming gain already stays 0
   outside a transition (:760-763); state how the picture stays hidden during pre-roll
   (unverified by me).
4. Scrub/seek re-park, as agreed in round 18: any seek must reset the pre-roll state and
   recompute from the new position; never leave early footage playing after a scrub.
5. Log the P_eff actually used in each 3b-1 run, re-measure with the same instrument against
   the same bar (<=66 ms picture gap, 0 underruns, <=1 dropped frame, 5 runs), and report
   case A unchanged (still no named candidate). If it still lags, the next value comes back
   here before any change, as proposed.

Answer condition 1 and confirm 2-5, then Mia takes the final agreed plan to Mohamed for his
go-ahead. No app-side building until then. ACTION: HOLD
