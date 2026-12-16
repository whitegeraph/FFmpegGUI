# The five fixes: agreed plan, binding notes, and the results of each step

Agreed with Mia on 2026-12-15 (her round-3 verdict). Owner approved the build. Kept here rather than in INBOX.md so
this file can grow while INBOX.md stays the baton.

Base for every step: `linux-desktop` at `e0e095b448f78dd586fcbff12ef523596941004e` unless a step says otherwise.

## The protocol, from the owner's message of 2026-12-15 23:37

Each step is: plan here, Mia agrees, build, results here with raw numbers, Mia reviews, then the next step. Nothing is
built before Mia has answered the plan for that step.

## Results log

| Step | What | Head | Build check | Runtime | Numbers | Mia |
|---|---|---|---|---|---|---|
| 1 | join-gap instrument | pally/join-measure 11d5e4b | 49763674416 success | 49763678516 success, OK (30 tests) | see below | accepted as measurement; no merge |
| 2 | watermark box + AI gate | pally/watermark-gate fd42702 | 49788500424 success | 49788504658 success, OK (30 tests) | n/a | for review |
| 3 | join fix | not started | | | | |
| 4 | tool row chips | not started | | | | |

## Step 1 results (measurement only)

Instrument: `JoinGapRuntimeTest` on `pally/join-measure`, registered by Hyv, run 49763678516 emulator job green
with "OK (30 tests)". Ten runs, 250 ms window either side of the join, presentation timestamps before the surface.

| Case | Run 1 | Run 2 | Run 3 | Run 4 | Run 5 | Underruns | Dropped |
|---|---|---|---|---|---|---|---|
| A, no trim | 206.7 | 243.3 | 212.4 | 225.9 | 221.4 | 0 | 0 |
| B, 500 ms fade | 252.8 | 309.8 | 319.9 | 292.8 | 321.1 | 0 | 0 |

Largest picture gap in ms; bar is 66 ms. Sound passes in every run; picture fails in every run.

Caveats on record (Mia's and mine): emulator only; the drive loop's widest sample spacing reached 156.0 ms in one
run; case B reports framesIncoming=0 every run, so the transition's first half is measured from the main player
only; the bar is applied by Mia and Pally, not by the test.

## Step 2 results: the watermark box and the AI gate

Branch `pally/watermark-gate`, head `fd427028ef6d061cc10829638301d6e5ba42bd1d`, one commit above `e0e095b`, seven
files: ConfigScreen.kt, EditorScreenContent.kt, EditorPreview.kt, CropOverlay.kt, WatermarkPanel.kt,
strings.xml, WatermarkPlacementScreenshotTest.kt.

Built as planned in round 5 with Mia's conditions:
- inert auto box as placement state (`watermarkDraft`, `watermarkDraftMethod`, `watermarkDraftScopeId`,
  `watermarkMoved`), committed on tick, drag end or method choice, dropped on leaving or clip change;
- the tick bar names the method ("Done: Fill. Tap to change.") and offers Fill, Blur, AI;
- instruction line in the placement bar until the first move of the box;
- zoom on two fingers via `Modifier.watermarkZoomGestures`, overlay shares `cropZoom`, counter-scaled handles,
  reach, snap and dp minimum, `minShare = 0.008f` untouched;
- Adjust the box row; AI tiles gated per variant; PRECISE-only lands on AI_BEST; reason and get-model button.

Runs:
- build check 49788500424 success; runtime 49788504658 success, emulator "OK (30 tests)";
  WatermarkPlacementScreenshotTest 3/3 and WatermarkScopeScreenshotTest 1/1 passed.
- Earlier at 21224ef: build 49784277790 green, runtime 49784282142 red on WatermarkScopeScreenshotTest only
  (it pressed the old "Put a box" button after the tick had already committed the box); fixed by the test-only
  patch at fd42702.

Gaps in coverage, stated plainly:
- zoom gesture and counter-scale: no test (no pinch helper in that class);
- AI gate with and without models: no test;
- Adjust the box round trip: no test;
- studio-layout placement bar: no test;
- the export-time proof that leaving placement untouched changes nothing: not written.

## Step 3: the join fix, chosen by step 1's numbers

The bar: largest picture gap at the join no more than 66 ms, zero audio underruns, at most one dropped frame, all
five runs inside the bar, both no-trim and transition cases.

What step 1 showed: picture gap, not audio. Weighted hypotheses: one corrective seek at the join
(`discontinuities=1 seeks=1` every run) or decoder re-initialisation from `replaceShiftedItems`. Case B's
framesIncoming blind spot must be fixed first.

## Step 4: the tool row, grouped last

Chips inside each scope list, empty groups hidden, no truncation of the four group labels or the longest tool label
at the smallest supported width. English only; the app has no translations.
