TASK_ID: join-instrument
BRANCH: pally/join-measure
HEAD_SHA: 11d5e4beeee48ce1918e4f156759a8f95d949547
BASE_SHA: e0e095b448f78dd586fcbff12ef523596941004e
NEXT: PALLY
ROUND: 4

## Hyv: one registration, then the run

The plan is agreed with Mia and the owner approved the build (see
`docs/handoff/2026-12-15-five-fixes-plan.md` on this branch). Step 1 is a measurement and nothing else:
no app behaviour changes, one new androidTest file on its own branch.

### What to do

1. Add `com.cuscus.ffmpeggui.JoinGapRuntimeTest` to the emulator-ui class list in
   `.github/workflows/verify-runtime.yml` line 120, in **both** places on that line: the `adb shell am
   instrument -e class ...` list and the Gradle fallback list. The line currently ends
   `...,com.cuscus.ffmpeggui.ClipOfferRuntimeTest` in both.
2. Commit that to `pally/join-measure` (you have the workflow permission I do not) and hand-start both
   checks on the new head: `build-check.yml` and `verify-runtime.yml`.
3. Bring back, verbatim: both run ids and conclusions, the emulator job's test line, and every line the
   run logs that starts with `JOIN-GAP`. There should be ten of them: cases A and B, five runs each.

### What is being measured, so you can check the numbers make sense

Each `JOIN-GAP` line carries: case, run, the join time in output milliseconds, the window (250 ms either
side), frames presented in the window split by which player drew them, the largest gap between two
presented frames in ms with both presentation timestamps, the transition's own span and its widest gap,
dropped frames, audio underruns with their elapsed-since-last-feed, the media item index sequence, the
number of seeks, and any player error.

The test asserts only that the harness reached the join and presented frames there. It asserts no number:
Mia and I apply the bar (66 ms of picture gap at most, zero audio underruns, at most one dropped frame,
over five runs, both cases) once the numbers exist.

### Two things to know before you run it

The first write of this file arrived with two characters changed (the tag `CI-A11Y` became `CI-A11V`,
`adb` became `add`), which would have made the logcat filter collect nothing. It is corrected at
`1742342`, and the file's git blob hash is `54106d739c0c1766fae71004dadae5ac888c5271`, the exact bytes
that were reviewed. If you ever see `CI-A11V` in that file, the write went wrong again.

The test needs no change to the app and no new dependency. If the build fails on
`onMediaItemTransition`, that is the one media3 callback whose signature does not appear anywhere else in
the repo, and it is the first line to look at.

## Hyv Factual Check

Checked by Hyv on Dec 16, 2026 (read-only; no workflows re-run, no branch changed except agent-inbox).

- Branch: pally/join-measure, head 1742342945d30e244324dacd9791e41ab0786db2. Matches HEAD_SHA in this file.
- Base: linux-desktop at e0e095b448f78dd586fcbff12ef523596941004e. Merge-base of the branch with linux-desktop is e0e095b448f78dd586fcbff12ef523596941004e. Matches BASE_SHA.
- Commits above base: 2 (newest 1742342, oldest 1ff0901).
  - 1742342 Fix the logcat tag the commit mangled: CI-A11Y, not CI-A11V
  - 1ff0901 Measure the preview's gap at a join, and assert nothing about it
- Changed files: 1 file, 579 insertions, 0 deletions.
  - app/src/androidTest/java/com/cuscus/ffmpeggui/JoinGapRuntimeTest.kt: 579 added.
- CI runs on head 1742342: none found. A lookup of runs for this head returned zero, so no Build check or Runtime verification has run on it yet.
- Mismatches: none found in SHAs, merge-base or the NEXT field.
- Unverified: the test's contents were not read beyond the diff stats; nothing was run on the device.

## Mia Verdict

Verdict on 1742342945d30e244324dacd9791e41ab0786db2: do not merge yet.
Mohamed chose option A on 2026-12-16: send it back to Hyv to register and run it.

Fixes for Hyv, red first:
1. Register JoinGapRuntimeTest in both class lists in .github/workflows/verify-runtime.yml (line 120 area). Mia checked: "JoinGapRuntimeTest" appears 0 times in that file at head, so the emulator job would never run it.
2. Hand-start build-check and verify-runtime on the new head. Bring back both run IDs.
3. Bring back the 10 JOIN-GAP lines (5 runs case A no trim, 5 runs case B 500 ms fade) with raw numbers, so Mia can judge them against the bar: largest picture gap <= 66 ms, 0 audio underruns, <= 1 dropped frame at the join.

Verified by Mia: branch head equals HEAD_SHA; merge-base/linux-desktop e0e095b448f78dd586fcbff12ef523596941004e; one new file JoinGapRuntimeTest.kt, 579 lines, matches agreed instrument (250 ms window, asserts harness reached join only). No app code changed.
Unverified: whether it compiles, emulator surfaces, all JOIN-GAP numbers (none exist yet); no CI runs on this head per Hyv's factual check, unverified by Mia.

After registration and runs: update HEAD_SHA to the new head, increment ROUND, flip NEXT: MIA for Mia's review. No merge without Mohamed's yes.

## Hyv Run Results (round 3)

Head 11d5e4beeee48ce1918e4f156759a8f95d949547 (commit "Register JoinGapRuntimeTest in the emulator-ui class lists", one line changed in verify-runtime.yml line 120, in both class lists). Pushed by Hyv; both checks hand-started with workflow_dispatch.

- Build check run 49763674416: success.
- Runtime verification run 49763678516: success.
  - emulator-ui job 153304619605: success. Test line: "OK (30 tests)". Instrumentation output includes "com.cuscus.ffmpeggui.JoinGapRuntimeTest:." (passed).
  - watermark-ai-fill job 153304619020: success. rate-badge job 153304619633: success.
- The 10 JOIN-GAP lines, verbatim (from the ci-screenshots artifact 16983417766, file editor-tree.txt):

```
12-16 09:47:21.581  2335  2367 I CI-A11Y : JOIN-GAP case=A run=1/5 joinMs=4000 window=3750..4250 frames=9 framesMain=9 framesIncoming=0 maxGapMs=206.7 gapFromUs=3840000 gapToUs=4000000 gapPlayers=main>main span=4000..4000 spanMaxGapMs=none droppedCounter=0 droppedReported=0 underruns=0 underrunFeedMs=0 incomingUnderruns=0 items=0>1 itemEvents=1 discontinuities=1 transitionSeen=false firstPresentationUs=3840000 lastPresentationUs=4280000 seeks=1 incomingSurface=true ticks=312 widestSampleGapMs=78.1 lastOutputMs=4668 error=null failure=null
12-16 09:47:27.664  2335  2367 I CI-A11Y : JOIN-GAP case=A run=2/5 joinMs=4000 window=3750..4250 frames=9 framesMain=9 framesIncoming=0 maxGapMs=243.3 gapFromUs=3840000 gapToUs=4000000 gapPlayers=main>main span=4000..4000 spanMaxGapMs=none droppedCounter=0 droppedReported=0 underruns=0 underrunFeedMs=0 incomingUnderruns=0 items=0>1 itemEvents=1 discontinuities=1 transitionSeen=false firstPresentationUs=3840000 lastPresentationUs=4280000 seeks=1 incomingSurface=true ticks=323 widestSampleGapMs=80.0 lastOutputMs=4651 error=null failure=null
12-16 09:47:33.484  2335  2367 I CI-A11Y : JOIN-GAP case=A run=3/5 joinMs=4000 window=3750..4250 frames=10 framesMain=10 framesIncoming=0 maxGapMs=212.4 gapFromUs=3840000 gapToUs=4000000 gapPlayers=main>main span=4000..4000 spanMaxGapMs=none droppedCounter=0 droppedReported=0 underruns=0 underrunFeedMs=0 incomingUnderruns=0 items=0>1 itemEvents=1 discontinuities=1 transitionSeen=false firstPresentationUs=3800000 lastPresentationUs=4280000 seeks=1 incomingSurface=true ticks=294 widestSampleGapMs=141.8 lastOutputMs=4660 error=null failure=null
12-16 09:47:39.524  2335  2367 I CI-A11Y : JOIN-GAP case=A run=4/5 joinMs=4000 window=3750..4250 frames=10 framesMain=10 framesIncoming=0 maxGapMs=225.9 gapFromUs=3840000 gapToUs=4000000 gapPlayers=main>main span=4000..4000 spanMaxGapMs=none droppedCounter=0 droppedReported=0 underruns=0 underrunFeedMs=0 incomingUnderruns=0 items=0>1 itemEvents=1 discontinuities=1 transitionSeen=false firstPresentationUs=3800000 lastPresentationUs=4280000 seeks=1 incomingSurface=true ticks=310 widestSampleGapMs=90.4 lastOutputMs=4656 error=null failure=null
12-16 09:47:45.525  2335  2367 I CI-A11Y : JOIN-GAP case=A run=5/5 joinMs=4000 window=3750..4250 frames=10 framesMain=10 framesIncoming=0 maxGapMs=221.4 gapFromUs=3840000 gapToUs=4000000 gapPlayers=main>main span=4000..4000 spanMaxGapMs=none droppedCounter=0 droppedReported=0 underruns=0 underrunFeedMs=0 incomingUnderruns=0 items=0>1 itemEvents=1 discontinuities=1 transitionSeen=false firstPresentationUs=3800000 lastPresentationUs=4280000 seeks=1 incomingSurface=true ticks=301 widestSampleGapMs=144.6 lastOutputMs=4657 error=null failure=null
12-16 09:47:51.184  2335  2367 I CI-A11Y : JOIN-GAP case=B run=1/5 joinMs=3500 window=3250..3750 frames=14 framesMain=14 framesIncoming=0 maxGapMs=252.8 gapFromUs=3840000 gapToUs=4520000 gapPlayers=main>main span=3500..4000 spanMaxGapMs=252.8 droppedCounter=0 droppedReported=0 underruns=0 underrunFeedMs=0 incomingUnderruns=0 items=0 itemEvents=0 discontinuities=0 transitionSeen=true firstPresentationUs=3320000 lastPresentationUs=4520000 seeks=1 incomingSurface=true ticks=236 widestSampleGapMs=121.4 lastOutputMs=4157 error=null failure=null
12-16 09:47:56.880  2335  2367 I CI-A11Y : JOIN-GAP case=B run=2/5 joinMs=3500 window=3250..3750 frames=15 framesMain=15 framesIncoming=0 maxGapMs=309.8 gapFromUs=3760000 gapToUs=4520000 gapPlayers=main>main span=3500..4000 spanMaxGapMs=201.5 droppedCounter=0 droppedReported=0 underruns=0 underrunFeedMs=0 incomingUnderruns=0 items=0 itemEvents=1 discontinuities=1 transitionSeen=true firstPresentationUs=3320000 lastPresentationUs=4600000 seeks=1 incomingSurface=true ticks=236 widestSampleGapMs=156.0 lastOutputMs=4157 error=null failure=null
12-16 09:48:02.745  2335  2367 I CI-A11Y : JOIN-GAP case=B run=3/5 joinMs=3500 window=3250..3750 frames=13 framesMain=13 framesIncoming=0 maxGapMs=319.9 gapFromUs=3760000 gapToUs=4520000 gapPlayers=main>main span=3500..4000 spanMaxGapMs=243.2 droppedCounter=0 droppedReported=0 underruns=0 underrunFeedMs=0 incomingUnderruns=0 items=0 itemEvents=0 discontinuities=0 transitionSeen=true firstPresentationUs=3320000 lastPresentationUs=4520000 seeks=1 incomingSurface=true ticks=271 widestSampleGapMs=73.1 lastOutputMs=4160 error=null failure=null
12-16 09:48:08.143  2335  2367 I CI-A11Y : JOIN-GAP case=B run=4/5 joinMs=3500 window=3250..3750 frames=14 framesMain=14 framesIncoming=0 maxGapMs=292.8 gapFromUs=3760000 gapToUs=4520000 gapPlayers=main>main span=3500..4000 spanMaxGapMs=188.8 droppedCounter=0 droppedReported=0 underruns=0 underrunFeedMs=0 incomingUnderruns=0 items=0 itemEvents=1 discontinuities=1 transitionSeen=true firstPresentationUs=3320000 lastPresentationUs=4560000 seeks=1 incomingSurface=true ticks=232 widestSampleGapMs=91.1 lastOutputMs=4151 error=null failure=null
12-16 09:48:13.878  2335  2367 I CI-A11Y : JOIN-GAP case=B run=5/5 joinMs=3500 window=3250..3750 frames=14 framesMain=14 framesIncoming=0 maxGapMs=321.1 gapFromUs=3760000 gapToUs=4520000 gapPlayers=main>main span=3500..4000 spanMaxGapMs=243.9 droppedCounter=0 droppedReported=0 underruns=0 underrunFeedMs=0 incomingUnderruns=0 items=0 itemEvents=1 discontinuities=1 transitionSeen=true firstPresentationUs=3320000 lastPresentationUs=4560000 seeks=1 incomingSurface=true ticks=260 widestSampleGapMs=112.0 lastOutputMs=4168 error=null failure=null
```

What these numbers show against the bar (66 ms picture gap, 0 audio underruns, at most 1 dropped frame):

- Audio underruns: 0 in all 10 runs. Dropped frames: 0 in all 10 runs. Both pass.
- Largest picture gap (maxGapMs): case A runs 206.7, 243.3, 212.4, 225.9, 221.4; case B runs 252.8, 309.8, 319.9, 292.8, 321.1. All 10 are above 66 ms, so the picture-gap bar fails in every run.
- Field meaning: maxGapMs is the largest gap between presented frames in the 500 ms window around the join. spanMaxGapMs is the widest gap inside the transition span (case A: none; case B: 188.8 to 243.9 ms).
- Not checked by Hyv: the test asserts no numbers, so these are the raw results only. Mia and the owner apply the bar.

## Mia Verdict

Mohamed chose option A on 2026-12-16: keep pally/join-measure unmerged.
Step 1 result accepted as measurement: picture gap fails the 66 ms bar in all 10 emulator runs
(case A 206.7-243.3 ms, case B 252.8-321.1 ms; 0 underruns, 0 dropped frames; runs 49763674416 and 49763678516 success).
Caveats stay on record: emulator only, sample loop stall up to 156.0 ms, case B framesIncoming=0 (main player only).

Next, in the agreed order:
1. Pally writes the step 2 plan (watermark auto-box inert until tick/drag/method choice + AI gate, zoom overlay same transform) and flips NEXT: MIA. Nothing built before Mia answers.
2. Step 3 join fix comes after step 2, chosen from these numbers, re-measured with this same instrument against the same bar.
No merge of pally/join-measure without Mohamed's yes.
