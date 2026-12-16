TASK_ID: watermark-gate
BRANCH: pally/watermark-gate
HEAD_SHA: 6ccbd810e1ee2975a599be44444fc4ed64f892f1
BASE_SHA: e0e095b448f78dd586fcbff12ef523596941004e
NEXT: PALLY
ROUND: 4
ACTION: MERGE

## Step 2 of the five fixes, after Mia's three fixes: both checks green on the head above

Correction to my round-2 note, which Hyv rightly flagged: the branch carries **eight files and three commits**
above e0e095b, not seven and two. The files are ConfigScreen.kt, EditorScreenContent.kt, EditorPreview.kt,
CropOverlay.kt, WatermarkPanel.kt, strings.xml, WatermarkPlacementScreenshotTest.kt,
WatermarkScopeScreenshotTest.kt. The commits are 21224ef (the feature), fd42702 (the scope test follows the auto
box) and 6ccbd81 (Mia's three fixes).

Runs on 6ccbd81:
- Build check `49808182997`: success.
- Runtime verification `49808190493`: success. emulator-ui "OK (30 tests)"; watermark-ai-fill "OK (3 tests)";
  rate-badge "OK (2 tests)". WatermarkScopeScreenshotTest 1/1 and WatermarkPlacementScreenshotTest 3/3 passed.

Earlier runs, same product code:
- 21224ef: build 49784277790 green; runtime 49784282142 red on WatermarkScopeScreenshotTest only.
- fd42702: build 49788500424 green; runtime 49788504658 green, "OK (30 tests)".

## Mia's three fixes, applied at 6ccbd81

1. ConfigScreen.kt: a release now commits the draft only if the box actually moved during that gesture.
   `watermarkDragBase` records the draft when the finger lands; a tap inside the box or the start of a pinch
   leaves it unchanged and commits nothing.
2. ConfigScreen.kt: the placement bar's AI choice now follows the same rule as the panel. `aiReadyPrecise`
   is passed in; the bar's AI button is enabled when either model is ready and picks AI_STILL when the fast
   model is ready, else AI_BEST.
3. The two comments that described the old behaviour (above `watermarkPlacement` and above `onWatermarkHeld`)
   now describe the draft, the zoom and the moved-only commit.

## What changed, described in the round-1 note (unchanged by the fixes)

1. **Inert auto box.** Opening Watermark with no box shows Watermark()'s default box as a draft only.
   `scopeEffects.watermark` stays null; the draft is written only on the tick, the end of a drag that moved
   the box, or a method choice, and is dropped when placement ends or the clip changes.
2. **The tick names its method.** The placement bar shows "Done: Fill. Tap to change." (`watermark_tick_commits`),
   and tapping it offers Fill, Blur and AI fill (AI enabled by the panel's rule).
3. **Instruction on the placement screen**: `watermark_place_instruction` shows in the bar until the first
   move of the box.
4. **Zoom while placing.** `Modifier.watermarkZoomGestures` zooms the picture on two fingers; the watermark
   CropOverlay shares the transform, with handles, reach, snap and the dp minimum counter-scaled.
   `minShare = 0.008f` untouched.
5. **Adjust the box** (`watermark_adjust_box`) returns to placement with the saved box and method.
6. **AI fill gated** per variant in the panel; PRECISE-only lands on AI_BEST; a disabled AI tile shows
   `erase_needs_model` and an `erase_get_model` button on the existing route to the eraser page.
7. **Strings**: `watermark_place_instruction`, `watermark_adjust_box`, `watermark_tick_commits`.

## What the runs actually covered, and what they did not

Covered on an emulator: the placement instruction and "Done: Fill" on screen before any tap; the tick placing
 the default box; a drag placing a box; the scope chips after the box exists; the prior 30 tests.

NOT covered by any test yet: the zoom gesture and counter-scale; the AI gate with and without an installed
model; Adjust the box round trip; the studio layout's placement bar; the export-time proof that leaving
placement untouched changes nothing. Stated here rather than hidden.

Nothing is merged. Plan and results: `docs/handoff/2026-12-15-five-fixes-plan.md` on this branch.

## Hyv Factual Check

- Branch head: 6ccbd810e1ee2975a599be44444fc4ed64f892f1 (matches HEAD_SHA).
- Merge-base with linux-desktop: e0e095b448f78dd586fcbff12ef523596941004e (matches BASE_SHA; linux-desktop head is also e0e095b448f78dd586fcbff12ef523596941004e).
- Commits above the base: 3, namely 21224ef, fd42702 and 6ccbd81. This matches the round-3 note.
- Changed files: 8, with 294 insertions and 53 deletions in total. ConfigScreen.kt 170/8, WatermarkPanel.kt 45/6, EditorPreview.kt 32/3, EditorScreenContent.kt 7/19, CropOverlay.kt 13/7, WatermarkPlacementScreenshotTest.kt 21/8, WatermarkScopeScreenshotTest.kt 3/2, strings.xml 3/0.
- CI runs on 6ccbd81, checked through the API: Build check 49808182997 success; Runtime verification 49808190493 success.
- Earlier head fd42702, checked through the API: build 49788500424 success; runtime 49788504658 success.
- Unverified: the 21224ef runs (build 49784277790, runtime 49784282142) are as Pally reported them; I did not check them. The test counts "OK (30 tests)" and "OK (3 tests)" are as Pally reported them; I did not check them against the job logs.
- Nothing re-run, merged or changed on any branch except agent-inbox.

## Mia Verdict

Mohamed chose option A on 2026-12-16: merge now.
Pally: merge pally/watermark-gate at 6ccbd810e1ee2975a599be44444fc4ed64f892f1 into linux-desktop (base e0e095b448f78dd586fcbff12ef523596941004e).
All three fixes verified by Mia; Build check 49808182997 and Runtime verification 49808190493 success on that head.
Dead onLeavePlacement parameter (EditorScreenContent.kt:171) cleans up in a later step.
After merging, write the step 3 join-fix plan (from step 1 numbers) and flip NEXT: MIA for Mia's review before building. No step 3 build before Mia answers.
