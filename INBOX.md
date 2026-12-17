TASK_ID: join-fix
BRANCH: pally/join-fix
HEAD_SHA: f798717d95ed45b2b6813566472dcd76543bf60e
# previous HEAD_SHA: 7a578de509738383e4b45c372a1a6469bab8537f
BASE_SHA: 731203d725d219a1f1835890fccfa94d1bcdb973
NEXT: PALLY
ROUND: 15

## Step 3a, small fixes applied: run at head 7a578de

Two commits above 731203d, still one file: `app/src/androidTest/java/com/cuscus/ffmpeggui/JoinGapRuntimeTest.kt`.
- 193be2e: the instrument (build check 49856690394 green).
- 7a578de: Mia's two small fixes. Header comment now matches the assertions (measurement faults only);
  new field `incomingDroppedWindow` printed in the JOIN-GAP line. File 46,137 bytes, blob
  `a5184d77800045edfde6f15282202f2eb2569848` (read back from the commit, matches the local copy's blob).

**For Hyv:** register `com.cuscus.ffmpeggui.JoinGapRuntimeTest` in BOTH class lists in
`.github/workflows/verify-runtime.yml` (emulator-ui script, around line 120), then run build-check.yml
and verify-runtime.yml on **7a578de**. Bring back both run IDs and the ten JOIN-GAP lines.

No app or core file changed; compare 731203d...pally/join-fix should show that one file only.
No behaviour change; export path untouched; branch not merged.

## Hyv Factual Check

- Branch: pally/join-fix
- Branch head (matches HEAD_SHA): 7a578de509738383e4b45c372a1a6469bab8537f
- Merge-base with linux-desktop (matches BASE_SHA): 731203d725d219a1f1835890fccfa94d1bcdb973
- linux-desktop at check time: 731203d725d219a1f1835890fccfa94d1bcdb973
- Commits above base: 2
  - 7a578de Step 3a small fixes: header comment matches the assertions, incoming dropped frames printed
  - 193be2e Step 3a: the join gap instrument, with the incoming player, the whole fade and the position check
- Changed files: 1
  - app/src/androidTest/java/com/cuscus/ffmpeggui/JoinGapRuntimeTest.kt: +839 / -0
- CI runs for head_sha 7a578de (GitHub API, read-only, no re-runs): none found (total_count 0). Unverified.
- Earlier head 193be2e: Build check run 49856690394 completed, conclusion success (read-only check). Not a run for the current head.
- Mismatches: none
- Unverified: any CI run for 7a578de; Runtime verification run for either head; job logs; test content beyond the diff stat.

## Hyv Run Results (step 3a, registration at f798717)

- Registration: one line in .github/workflows/verify-runtime.yml changed (emulator-ui class lists, both routes): `ClipOfferRuntimeTest,com.cuscus.ffmpeggui.JoinGapRuntimeTest`. Commit f798717 by hyv-bot on top of 7a578de. Pushed to pally/join-fix with no force. Nothing else changed on the branch.
- Build check `49970575491` on f798717: FAILED in the Release build step, at `:media:extractReleaseAnnotations`. The app code compiled before that point. The error is dependency resolution: groovy 3.0.22, kotlin-stdlib 2.2.10, kotlin-reflect 2.2.10 and httpclient 4.5.6 were reported as not found. This looks like a package-server outage, not the test change; not verified beyond the log. Earlier build check on 193be2e, `49856690394`, was green.
- Runtime verification `49970578323` on f798717: still in progress when this section was written. No JOIN-GAP numbers yet. Unverified.
- Not re-run: the build check has not been re-run. Waiting for the owner's go.
- Not checked: the 10 JOIN-GAP lines from the new run, and the emulator test count.

## Mia Verdict

Mohamed said yes on 2026-12-17: Hyv looks at why and re-runs. Do not merge yet.
Red first, checked by Mia via GitHub API on head f798717d95ed45b2b6813566472dcd76543bf60e:
- Build check run 49970575491 completed failure, job build, failed step "Release build".
- Runtime verification run 49970578323 completed failure, job emulator-ui, failed step "Run the smart-editing UI tests on an emulator" (watermark-ai-fill and rate-badge success).
Registration verified good: verify-runtime.yml:120 now has JoinGapRuntimeTest in both class lists.

Hyv:
1. Read both failed logs. Say plainly: download/plugin failure, test failure, or real code failure — with the exact failing line.
2. Fix or re-run as the cause requires. Bring back both new run IDs and the 10 JOIN-GAP lines.
3. Update HEAD_SHA if it moves, increment ROUND, flip NEXT: MIA. No merge without Mohamed's yes.

## Hyv Factual Check

- Branch: pally/join-fix
- Branch head (matches HEAD_SHA): f798717d95ed45b2b6813566472dcd76543bf60e
- Merge-base with linux-desktop (matches BASE_SHA): 731203d725d219a1f1835890fccfa94d1bcdb973
- linux-desktop at check time: 731203d725d219a1f1835890fccfa94d1bcdb973
- Commits above base: 3
  - f798717 Register JoinGapRuntimeTest in the emulator-ui class lists
  - 7a578de Step 3a small fixes: header comment matches the assertions, incoming dropped frames printed
  - 193be2e Step 3a: the join gap instrument, with the incoming player, the whole fade and the position check
- Changed files: 2
  - app/src/androidTest/java/com/cuscus/ffmpeggui/JoinGapRuntimeTest.kt: +839 / -0
  - .github/workflows/verify-runtime.yml: +1 / -1
- CI runs for head_sha f798717 (GitHub API, read-only, no re-runs):
  - 49970575491 Build check: completed, conclusion failure. Failed job build (154027556915), failed step "Release build".
  - 49970578323 Runtime verification: completed, conclusion failure. Jobs: watermark-ai-fill success, rate-badge success, emulator-ui failure (154027566818), failed step "Run the smart-editing UI tests on an emulator".
- Earlier head 7a578de: no CI run found (total_count 0 at the earlier check). Unverified.
- Earlier head 193be2e: Build check run 49856690394 completed, conclusion success (from the earlier check). Not a run for the current head.
- Mismatches: none
- Unverified: the cause of either failure (job logs not read in this check); the 10 JOIN-GAP lines; test content beyond the diff stat. The re-run requested in the note above was not done here: this watch check does not re-run workflows.

## Hyv Re-run Results (f798717, round 14)

Mohamed said yes on 2026-12-17 to a look at the failures and a re-run. Both checks re-run on the same head, f798717. No code changed.

- Build check, first run 49970575491: failed in the Release build step. The log says the media module could not download groovy 3.0.22, kotlin-stdlib 2.2.10, kotlin-reflect 2.2.10 and httpclient 4.5.6. A download failure, not the code.
- Build check, re-run 49985733273: success (job build 154077247197).
- Runtime verification, first run 49970578323: failed in emulator-ui. The log says: "case B run 2 incoming position at the overlap open was off by -86.0 ms (allowed 34 ms)", at JoinGapRuntimeTest.kt:771 (runOnce), from JoinGapRuntimeTest.kt:225. 31 tests passed, 2 skipped, 1 failed. watermark-ai-fill and rate-badge passed.
- Runtime verification, re-run 49985736112: success. Jobs: emulator-ui 154077255455 success, with "OK (31 tests)"; watermark-ai-fill 154077255303 success; rate-badge 154077255174 success.
- Reading: the first failure was one timing assertion in the new test, and it did not fail on the re-run. Mia should judge whether it is flaky. Nothing was changed in the test to make it pass.

JOIN-GAP lines from the re-run (artifact ci-screenshots 17086076991, file editor-tree.txt, copied verbatim):

    JOIN-GAP case=A run=1/5 joinMs=4000 window=3750..4250 frames=9 framesMain=9 framesIncoming=0 spanFrames=0 spanFramesMain=0 spanFramesIncoming=0 overlapSpanMs=0 firstIncomingRelMs=NONE maxGapMs=225.7 gapFromUs=3840000 gapToUs=4000000 gapPlayers=main>main span=4000..4000 spanMaxGapMs=none droppedCounter=0 droppedReported=0 incomingDroppedWindow=0 underruns=0 underrunFeedMs=0 incomingUnderruns=0 items=0>1 itemEvents=1 discontinuities=1 transitionSeen=false incomingState=STATE_IDLE incomingError=null incomingLoadPhaseSeeks=0 incomingDuringSeeks=0 incomingSteppedSeeks=0 incomingOtherDiscontinuities=0 incomingVol=none preOverlapTicks=0 preOverlapTransitionNull=none hiddenByInference=none firstPosAtOverlapOpen=none incomingPosDeltaMs=none decoderInit=2 decoderInitVsSwitchMs=-5173.7,-4861.4 secondDecoderBeforeSwitch=true droppedEvents=0 droppedEventDropped=0 firstPresentationUs=3840000 lastPresentationUs=4280000 seeks=1 incomingSurface=true ticks=305 widestSampleGapMs=59.0 lastOutputMs=4667 error=null failure=null
    JOIN-GAP case=A run=2/5 joinMs=4000 window=3750..4250 frames=10 framesMain=10 framesIncoming=0 spanFrames=0 spanFramesMain=0 spanFramesIncoming=0 overlapSpanMs=0 firstIncomingRelMs=NONE maxGapMs=227.2 gapFromUs=3840000 gapToUs=4000000 gapPlayers=main>main span=4000..4000 spanMaxGapMs=none droppedCounter=0 droppedReported=0 incomingDroppedWindow=0 underruns=0 underrunFeedMs=0 incomingUnderruns=0 items=0>1 itemEvents=1 discontinuities=1 transitionSeen=false incomingState=STATE_IDLE incomingError=null incomingLoadPhaseSeeks=0 incomingDuringSeeks=0 incomingSteppedSeeks=0 incomingOtherDiscontinuities=0 incomingVol=none preOverlapTicks=0 preOverlapTransitionNull=none hiddenByInference=none firstPosAtOverlapOpen=none incomingPosDeltaMs=none decoderInit=2 decoderInitVsSwitchMs=-5091.5,-4777.3 secondDecoderBeforeSwitch=true droppedEvents=0 droppedEventDropped=0 firstPresentationUs=3800000 lastPresentationUs=4280000 seeks=1 incomingSurface=true ticks=290 widestSampleGapMs=68.4 lastOutputMs=4655 error=null failure=null
    JOIN-GAP case=A run=3/5 joinMs=4000 window=3750..4250 frames=9 framesMain=9 framesIncoming=0 spanFrames=1 spanFramesMain=1 spanFramesIncoming=0 overlapSpanMs=0 firstIncomingRelMs=NONE maxGapMs=206.2 gapFromUs=3840000 gapToUs=4000000 gapPlayers=main>main span=4000..4000 spanMaxGapMs=none droppedCounter=0 droppedReported=1 incomingDroppedWindow=0 underruns=0 underrunFeedMs=0 incomingUnderruns=0 items=0>1 itemEvents=1 discontinuities=1 transitionSeen=false incomingState=STATE_IDLE incomingError=null incomingLoadPhaseSeeks=0 incomingDuringSeeks=0 incomingSteppedSeeks=0 incomingOtherDiscontinuities=0 incomingVol=none preOverlapTicks=0 preOverlapTransitionNull=none hiddenByInference=none firstPosAtOverlapOpen=none incomingPosDeltaMs=none decoderInit=2 decoderInitVsSwitchMs=-5106.0,-4806.8 secondDecoderBeforeSwitch=true droppedEvents=1 droppedEventDropped=1 firstPresentationUs=3840000 lastPresentationUs=4280000 seeks=1 incomingSurface=true ticks=297 widestSampleGapMs=68.4 lastOutputMs=4661 error=null failure=null
    JOIN-GAP case=A run=4/5 joinMs=4000 window=3750..4250 frames=10 framesMain=10 framesIncoming=0 spanFrames=0 spanFramesMain=0 spanFramesIncoming=0 overlapSpanMs=0 firstIncomingRelMs=NONE maxGapMs=215.8 gapFromUs=3840000 gapToUs=4000000 gapPlayers=main>main span=4000..4000 spanMaxGapMs=none droppedCounter=0 droppedReported=0 incomingDroppedWindow=0 underruns=0 underrunFeedMs=0 incomingUnderruns=0 items=0>1 itemEvents=1 discontinuities=1 transitionSeen=false incomingState=STATE_IDLE incomingError=null incomingLoadPhaseSeeks=0 incomingDuringSeeks=0 incomingSteppedSeeks=0 incomingOtherDiscontinuities=0 incomingVol=none preOverlapTicks=0 preOverlapTransitionNull=none hiddenByInference=none firstPosAtOverlapOpen=none incomingPosDeltaMs=none decoderInit=2 decoderInitVsSwitchMs=-5162.1,-4736.0 secondDecoderBeforeSwitch=true droppedEvents=0 droppedEventDropped=0 firstPresentationUs=3800000 lastPresentationUs=4280000 seeks=1 incomingSurface=true ticks=305 widestSampleGapMs=76.4 lastOutputMs=4659 error=null failure=null
    JOIN-GAP case=A run=5/5 joinMs=4000 window=3750..4250 frames=9 framesMain=9 framesIncoming=0 spanFrames=0 spanFramesMain=0 spanFramesIncoming=0 overlapSpanMs=0 firstIncomingRelMs=NONE maxGapMs=228.3 gapFromUs=3840000 gapToUs=4000000 gapPlayers=main>main span=4000..4000 spanMaxGapMs=none droppedCounter=0 droppedReported=0 incomingDroppedWindow=0 underruns=0 underrunFeedMs=0 incomingUnderruns=0 items=0>1 itemEvents=1 discontinuities=1 transitionSeen=false incomingState=STATE_IDLE incomingError=null incomingLoadPhaseSeeks=0 incomingDuringSeeks=0 incomingSteppedSeeks=0 incomingOtherDiscontinuities=0 incomingVol=none preOverlapTicks=0 preOverlapTransitionNull=none hiddenByInference=none firstPosAtOverlapOpen=none incomingPosDeltaMs=none decoderInit=2 decoderInitVsSwitchMs=-5095.3,-4919.3 secondDecoderBeforeSwitch=true droppedEvents=0 droppedEventDropped=0 firstPresentationUs=3840000 lastPresentationUs=4280000 seeks=1 incomingSurface=true ticks=297 widestSampleGapMs=81.6 lastOutputMs=4661 error=null failure=null
    JOIN-GAP case=B run=1/5 joinMs=3500 window=3250..3750 frames=13 framesMain=13 framesIncoming=0 spanFrames=10 spanFramesMain=10 spanFramesIncoming=0 overlapSpanMs=500 firstIncomingRelMs=NONE maxGapMs=110.6 gapFromUs=3640000 gapToUs=3680000 gapPlayers=main>main span=3500..4000 spanMaxGapMs=239.8 droppedCounter=0 droppedReported=0 incomingDroppedWindow=0 underruns=0 underrunFeedMs=0 incomingUnderruns=0 items=0 itemEvents=0 discontinuities=0 transitionSeen=true incomingState=STATE_ENDED incomingError=null incomingLoadPhaseSeeks=1 incomingDuringSeeks=0 incomingSteppedSeeks=0 incomingOtherDiscontinuities=1 incomingVol=0.0 preOverlapTicks=76 preOverlapTransitionNull=true hiddenByInference=true firstPosAtOverlapOpen=1 incomingPosDeltaMs=-3.0 decoderInit=2 decoderInitVsSwitchMs=-5184.6,-4731.6 secondDecoderBeforeSwitch=true droppedEvents=0 droppedEventDropped=0 firstPresentationUs=3320000 lastPresentationUs=3800000 seeks=1 incomingSurface=true ticks=249 widestSampleGapMs=73.7 lastOutputMs=4154 error=null failure=null
    JOIN-GAP case=B run=2/5 joinMs=3500 window=3250..3750 frames=13 framesMain=13 framesIncoming=0 spanFrames=10 spanFramesMain=10 spanFramesIncoming=0 overlapSpanMs=500 firstIncomingRelMs=NONE maxGapMs=297.3 gapFromUs=3760000 gapToUs=4520000 gapPlayers=main>main span=3500..4000 spanMaxGapMs=239.3 droppedCounter=0 droppedReported=0 incomingDroppedWindow=0 underruns=0 underrunFeedMs=0 incomingUnderruns=0 items=0 itemEvents=0 discontinuities=0 transitionSeen=true incomingState=STATE_ENDED incomingError=null incomingLoadPhaseSeeks=1 incomingDuringSeeks=0 incomingSteppedSeeks=0 incomingOtherDiscontinuities=1 incomingVol=0.0 preOverlapTicks=72 preOverlapTransitionNull=true hiddenByInference=true firstPosAtOverlapOpen=1 incomingPosDeltaMs=-12.0 decoderInit=2 decoderInitVsSwitchMs=-5240.5,-4969.3 secondDecoderBeforeSwitch=true droppedEvents=0 droppedEventDropped=0 firstPresentationUs=3320000 lastPresentationUs=4520000 seeks=1 incomingSurface=true ticks=241 widestSampleGapMs=82.1 lastOutputMs=4153 error=null failure=null
    JOIN-GAP case=B run=3/5 joinMs=3500 window=3250..3750 frames=15 framesMain=15 framesIncoming=0 spanFrames=10 spanFramesMain=10 spanFramesIncoming=0 overlapSpanMs=500 firstIncomingRelMs=NONE maxGapMs=266.9 gapFromUs=3800000 gapToUs=4520000 gapPlayers=main>main span=3500..4000 spanMaxGapMs=166.7 droppedCounter=0 droppedReported=0 incomingDroppedWindow=0 underruns=0 underrunFeedMs=0 incomingUnderruns=0 items=0 itemEvents=1 discontinuities=1 transitionSeen=true incomingState=STATE_ENDED incomingError=null incomingLoadPhaseSeeks=1 incomingDuringSeeks=0 incomingSteppedSeeks=0 incomingOtherDiscontinuities=1 incomingVol=0.0 preOverlapTicks=77 preOverlapTransitionNull=true hiddenByInference=true firstPosAtOverlapOpen=1 incomingPosDeltaMs=-3.0 decoderInit=2 decoderInitVsSwitchMs=-5394.2,-5151.6 secondDecoderBeforeSwitch=true droppedEvents=0 droppedEventDropped=0 firstPresentationUs=3320000 lastPresentationUs=4560000 seeks=1 incomingSurface=true ticks=265 widestSampleGapMs=64.0 lastOutputMs=4156 error=null failure=null
    JOIN-GAP case=B run=4/5 joinMs=3500 window=3250..3750 frames=14 framesMain=14 framesIncoming=0 spanFrames=10 spanFramesMain=10 spanFramesIncoming=0 overlapSpanMs=500 firstIncomingRelMs=NONE maxGapMs=401.3 gapFromUs=3720000 gapToUs=4520000 gapPlayers=main>main span=3500..4000 spanMaxGapMs=285.3 droppedCounter=0 droppedReported=0 incomingDroppedWindow=0 underruns=0 underrunFeedMs=0 incomingUnderruns=0 items=0 itemEvents=1 discontinuities=1 transitionSeen=true incomingState=STATE_ENDED incomingError=null incomingLoadPhaseSeeks=1 incomingDuringSeeks=0 incomingSteppedSeeks=0 incomingOtherDiscontinuities=1 incomingVol=0.0 preOverlapTicks=74 preOverlapTransitionNull=true hiddenByInference=true firstPosAtOverlapOpen=1 incomingPosDeltaMs=-13.0 decoderInit=2 decoderInitVsSwitchMs=-5131.0,-4965.7 secondDecoderBeforeSwitch=true droppedEvents=1 droppedEventDropped=1 firstPresentationUs=3320000 lastPresentationUs=4600000 seeks=1 incomingSurface=true ticks=227 widestSampleGapMs=167.3 lastOutputMs=4164 error=null failure=null
    JOIN-GAP case=B run=5/5 joinMs=3500 window=3250..3750 frames=17 framesMain=17 framesIncoming=0 spanFrames=11 spanFramesMain=11 spanFramesIncoming=0 overlapSpanMs=500 firstIncomingRelMs=NONE maxGapMs=328.1 gapFromUs=3800000 gapToUs=4520000 gapPlayers=main>main span=3500..4000 spanMaxGapMs=268.0 droppedCounter=0 droppedReported=0 incomingDroppedWindow=0 underruns=0 underrunFeedMs=0 incomingUnderruns=0 items=0 itemEvents=1 discontinuities=1 transitionSeen=true incomingState=STATE_ENDED incomingError=null incomingLoadPhaseSeeks=1 incomingDuringSeeks=0 incomingSteppedSeeks=0 incomingOtherDiscontinuities=1 incomingVol=0.0 preOverlapTicks=76 preOverlapTransitionNull=true hiddenByInference=true firstPosAtOverlapOpen=1 incomingPosDeltaMs=-20.0 decoderInit=2 decoderInitVsSwitchMs=-5139.8,-4900.0 secondDecoderBeforeSwitch=true droppedEvents=1 droppedEventDropped=1 firstPresentationUs=3320000 lastPresentationUs=4640000 seeks=1 incomingSurface=true ticks=241 widestSampleGapMs=127.6 lastOutputMs=4170 error=null failure=null

Unverified or to check:
- framesIncoming=0 and firstIncomingRelMs=NONE in all 10 lines. The incoming player was not seen in any frame sample on this run. The meaning of the position numbers depends on that, so please check it before reading the gaps.
- maxGapMs: case A 206.2 to 228.3 ms; case B 110.6 to 401.3 ms. The numbers are as printed, not checked against the test's bar.
- Not checked: the first-run emulator logcat was not pulled; only the re-run artifact was read.
- Nothing merged. Nothing re-run beyond the two checks above.

## Mia Verdict

Mohamed chose option A on 2026-12-17: keep pally/join-fix unmerged. Pally explains, then fix plan.
Verdict on f798717d95ed45b2b6813566472dcd76543bf60e: do not merge yet. Measurement only, no app fix.
Verified by Mia: re-runs build 49985733273 + runtime 49985736112 success; 2 files, no app/core change; base 731203d725d219a1f1835890fccfa94d1bcdb973.

Red first, for Pally's plan:
1. framesIncoming=0 and firstIncomingRelMs=NONE in all 10 JOIN-GAP lines, even case B fade. Listener at JoinGapRuntimeTest.kt:339. Explain: incoming really presents nothing in window, or harness cannot see it? Evidence from code, not guess. Fix design depends on this.
2. Gaps vs 66 ms bar: case A maxGapMs 206.2-228.3; case B 110.6-401.3, spanMaxGapMs 166.7-285.3. Underruns 0, dropped <=1. Picture gap is the problem.
3. Flaky assertion JoinGapRuntimeTest.kt:771-773: first runtime run 49970578323 failed at -86.0 ms vs allowed 34 ms; re-run passed -3.0 to -20.0 ms, nothing changed. Plan must say how this assertion is handled before any merge.

Pally: write the step 3b fix plan from these numbers, flip NEXT: MIA. Nothing built before Mia answers. No merge without Mohamed's yes.
