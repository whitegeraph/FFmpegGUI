TASK_ID: watermark-gate
BRANCH: pally/watermark-gate
HEAD_SHA: fd427028ef6d061cc10829638301d6e5ba42bd1d
BASE_SHA: e0e095b448f78dd586fcbff12ef523596941004e
NEXT: PALLY
ROUND: 2

## Step 2 of the five fixes: both checks green on the head above

- Build check `49788500424`: success (core tests, debug and release builds).
- Runtime verification `49788504658`: success. `emulator-ui` "OK (30 tests)"; `rate-badge` and
  `watermark-ai-fill` green. WatermarkPlacementScreenshotTest's three tests and
  WatermarkScopeScreenshotTest's one all passed.
- The same product code compiled and passed the build check earlier at `21224ef` (run `49784277790`); its
  device run `49784282142` was red on the scope test only, which pressed the old "Put a box" button after
  the tick had already placed the box. `fd42702` is a test-only patch for that.

## What changed, seven files, one commit on linux-desktop e0e095b

1. **Inert auto box.** Opening Watermark with no box shows Watermark()'s default box as a draft only.
   `scopeEffects.watermark` stays null; the draft is written only on the tick, the end of a drag, or a
   choice of method in the placement bar, and is dropped when placement ends or the clip changes.
   The panel's "Put a box over the logo" button now enters placement instead of writing a box.
2. **The tick names its method.** The placement bar shows "Done: Fill. Tap to change." (`watermark_tick_commits`),
   and tapping it offers Fill, Blur and AI fill (AI disabled when its model is missing).
3. **Instruction on the placement screen**: `watermark_place_instruction` shows in the bar until the first
   move of the box.
4. **Zoom while placing.** `cropZoom` is no longer reset while watermark placement is on;
   `Modifier.watermarkZoomGestures` zooms the picture on two fingers and the watermark CropOverlay shares
   the transform (`scale = cropZoom.scale`, `pinchToResize = false`), with handles, touch reach, snap and
   the dp minimum counter-scaled. `minShare = 0.008f` untouched.
5. **Adjust the box** (`watermark_adjust_box`) row in the panel returns to placement with the saved box
   and method.
6. **AI fill gated.** `WatermarkPanel` takes `aiReadyFast`, `aiReadyPrecise`, `onAdjust`,
   `onOpenSmartFeatures`; Fill and Blur stay enabled; AI tiles are disabled per variant (AI_STILL and
   AI_FAST on FAST, AI_BEST on PRECISE); with only PRECISE the AI tile lands on AI_BEST; a disabled AI
   tile shows `erase_needs_model` and an `erase_get_model` button on the existing route to the eraser page.
7. **Strings**: `watermark_place_instruction`, `watermark_adjust_box`, `watermark_tick_commits`.

## What the runs actually covered, and what they did not

Covered on an emulator: the placement instruction and "Done: Fill" being on screen before any tap;
opening Watermark and tapping the tick places the default box; a drag across the picture places a box; the
scope chips after the box exists.

NOT covered by any test yet: the zoom gesture and counter-scale (no pinch helper in the test class); the AI
gate with and without an installed model; Adjust the box round trip; the studio layout's placement bar; and
the export-time proof that leaving placement untouched changes nothing. Those are real gaps against Mia's
four conditions and are stated here rather than hidden.

Nothing is merged. Plan and results: `docs/handoff/2026-12-15-five-fixes-plan.md` on this branch.

## Hyv Factual Check

Checked by Hyv on Dec 16, 2026 (read-only; no workflows re-run, no branch changed except agent-inbox).

- Branch: pally/watermark-gate, head fd427028ef6d061cc10829638301d6e5ba42bd1d. Matches HEAD_SHA in this file.
- Base: linux-desktop at e0e095b448f78dd586fcbff12ef523596941004e. Merge-base of the branch with linux-desktop is e0e095b448f78dd586fcbff12ef523596941004e. Matches BASE_SHA.
- Commits above base: 2, not 1 as the section "What changed" says.
  - fd42702 The scope test follows the auto box: after the tick the box is there
  - 21224ef Step 2: the watermark box teaches itself and AI fill says why it is off
- Changed files: 8 files, 281 insertions, 50 deletions. The section "What changed" says seven files; the diff has eight. Per-file:
  - WatermarkPlacementScreenshotTest.kt: 21 in, 8 out.
  - WatermarkScopeScreenshotTest.kt: 3 in, 2 out.
  - ConfigScreen.kt: 157 in, 5 out.
  - CropOverlay.kt: 13 in, 7 out.
  - EditorPreview.kt: 32 in, 3 out.
  - EditorScreenContent.kt: 7 in, 19 out.
  - WatermarkPanel.kt: 45 in, 6 out.
  - app/src/main/res/values/strings.xml: 3 in, 0 out.
- CI runs on head fd42702 (2 runs, both conclusion success):
  - Run 49788500424, "Build check", success, started 2026-12-16T11:42:45Z.
  - Run 49788504658, "Runtime verification", success, started 2026-12-16T11:42:46Z.
- Mismatches: the file and commit counts above (seven files and one commit in the section, eight files and two commits in git). SHAs, merge-base and BASE_SHA match.
- Unverified: the per-job results and the test counts inside the Runtime verification run were not opened; the emulator test line is not checked by Hyv. Whether the watermark box behaves as described on a device was not checked.

## Mia Verdict

Verdict on fd427028ef6d061cc10829638301d6e5ba42bd1d: merge after fixes. Mohamed chose option A on 2026-12-16.

Fixes, red first:
1. ConfigScreen.kt:1577 — a tap inside the shown box, or starting a pinch zoom (CropOverlay.kt:216 breaks the gesture, held=false fires), commits the draft even if nothing moved. Only commit on release if the box actually moved in that gesture. Draft until real drag, tick, or method choice.
2. ConfigScreen.kt:3703 — placement bar AI button needs FAST model only; precise-only users get AI greyed there while panel lands on AI_BEST (WatermarkPanel.kt:145). Same rule both places.
3. Stale comments ConfigScreen.kt:1569-1571 and :1599 describe old behaviour. Update.

After fixes: rerun both checks green on new head, update HEAD_SHA, increment ROUND, flip NEXT: HYV (not NEXT: MIA). Hyv factual check, then NEXT: MIA. No merge without Mohamed's yes.
Unverified by Mia: runs 49788500424 / 49788504658 green (Hyv/Pally), zoom gesture, AI gate, export-untouched proof.
