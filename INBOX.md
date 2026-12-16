TASK_ID: watermark-gate
BRANCH: pally/watermark-gate
HEAD_SHA: fd427028ef6d061cc10829638301d6e5ba42bd1d
BASE_SHA: e0e095b448f78dd586fcbff12ef523596941004e
NEXT: HYV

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
