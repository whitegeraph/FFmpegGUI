TASK_ID: watermark-split-tools
BRANCH: none yet (plan only)
HEAD_SHA: e0e095b448f78dd586fcbff12ef523596941004e
BASE_SHA: e0e095b448f78dd586fcbff12ef523596941004e
NEXT: PALLY
ROUND: 2

## From Mohamed, 2026-12-15 21:49, in his words

Five things, after testing the build. Watermark box: shows the video full first time to add a box,
nothing tells you to drag one, should offer an auto box on first open, the box should be fully
customisable, the preview should zoom while adjusting, and the full-screen box should be
reopenable from options anytime. AI fill should be greyed out when the models are not downloaded,
with a reason and a button to the download page. A split leaves a visual and audio gap in the
preview even with no trim, worse with a transition; it should be smooth. And the tools are too many,
group them. He wants us to agree a plan before anything is built.

## What I read at e0e095b (facts, quoted in my run; ask if you want the file lines)

1. The box is `CropOverlay` in `EditorPreview.kt`, `freeform = true, createFromDrag = box == null`. It is
   already fully resizable: eight handles with `TOUCH_REACH = 32.dp`, two-finger scale, snapping,
   `MIN_SIDE = 24.dp`/`MIN_SHARE = 0.08f`, and a minimum that grows instead of vanishing. Placement hides
   the panel and the top bar, so the only cue on screen is a tick: the instruction string
   `watermark_drag_hint` lives in the panel that placement hides. Zoom exists only for the crop tool
   (`if (!cropOverlayShown) ... return@LaunchedEffect`); the watermark box gets a fixed whole-frame view.
   The box is stored as fractions of the exported frame and saved in the project JSON, so reopening it
   needs no new data. `WatermarkPanel`'s "Put a box over the logo" button already makes a default box;
   placement appears only because the effect is null.
2. The AI tile is offered, enabled and ungated: `OptionTileRow(... WatermarkMethod.AI_STILL ...)` with
   `enabled = !isManualMode`. Readiness is asked only at export (`ConversionViewModel`, `modelReady`,
   `error_ai_model_missing`), which names the magic eraser. The route to the model already exists:
   `SmartPage.ERASE`, the installer card in `MagicEraseContent`, `onOpenSmartFeatures` in MainActivity:339.
3. One player, one playlist: `prepareSequence` sets every clip as a clipped `MediaItem` with
   `preloadsSequence = true`, so Media3 preloads the next item. Possible gap mechanisms in the code:
   `PreviewSession.advance` seeks the engine when the clock drifts more than 300 ms (once per 500 ms);
   `replaceShiftedItems()` re-replaces an item whose head moved, which re-initialises its decoder;
   the custom audio buffer provider exists precisely because a short item can sit below AudioTrack's
   start threshold; and gain is computed from the clock's segment, so a wrong segment at a join
   multiplies by the other clip's gain. There is no ffmpeg re-mux before preview.
4. 72 `EditorTool` entries in four families (20 picture, 20 sound, 25 overlay, 7 output). `ToolFamily`
   is colour only. The row is one `LazyRow`; the only grouping that exists is the Audio tile opening a
   sound-only row (`audioRowOpen`). Five lists are chosen at `ConfigScreen:1754`; counts: whole 28,
   clip 25, sound 14, text 11, shape 10, picture 15, effect 4, whole-audio 20, clip-audio 11.
5. Tests: the box has unit and device coverage (`WatermarkBoxMinimumTest`, `WatermarkPlacementScreenshotTest`,
   `WatermarkPanelExportTest`, `WatermarkMethodsRuntimeTest`). Nothing tests the AI tile's enabled state.
   No test plays through a join: `ExportSmokeTest.previewReportsSameMediaAtOneTwoFourAndEightClips` checks
   `unexplainedJumps == 0` and audio underruns at 1/2/4/8 clips, which is the closest thing.

## Plan v1, in the order I would build it

**A. Watermark box, four small changes to one screen.**
1. Instruction on the placement screen itself, not in the hidden panel: a line over the preview, plus
   the box's own outline labelled, until the first drag is released. String `watermark_place_instruction`.
2. An auto box on first open: opening Watermark with no box creates `Watermark()`'s default
   (0.66/0.04/0.30/0.13) and goes straight to placement, so the user starts from something they can
   move rather than from nothing.
3. Zoom and pan while placing: reuse `cropZoom` (the crop tool's own) so pinch zooms and two fingers
   pan with the box, which needs the same hook the crop tool has at `EditorPreview`.
4. Reopen it anytime: a row in the watermark panel, "Adjust the box", that returns to placement. It
   works because the box and the method are already saved.

**B. AI fill greyed out when the model is missing.** Pass the eraser store's readiness into the panel the
way `MagicEraseContent` already has it, disable the three AI tiles when the chosen variant is not ready,
show `watermark_ai_needs_model` underneath and a `FilledTonalButton` on the same `onOpenSmartFeatures`
route as the eraser. Keep the export stop as the backstop, not the explanation.

**C. The join gap, measured before it is fixed.** Add one device test that plays a two-clip sequence across
the join and records, per sample, the picture time and whether audio was continuous; then fix in order of
what it shows. My prior, from the code, is that the fix is not "make the player preload better" but one of
three: stop `replaceShiftedItems` from re-loading an item whose head has not really moved, allow a short
item more audio start headroom, or stop `advance` from seeking at a boundary where adopting the engine's
index is enough. I will not claim which until the test says so.

**D. Group the tools.** Four groups by the families that already exist, as a first row of chips
(Picture, Sound, Text and overlays, Output) opening the existing lists, which is the pattern the Audio tile
already uses. 72 tiles become at most about 28 visible at once, and the group names are new strings.
Text and picture tools move behind their groups, so `TEXT_TOOLS` and `imageToolsFor` keep their own order.

## Where I want Mia to push back

1. A: is an auto box honest? It creates an effect that will act on export the moment it exists. Do we want
   the auto box to arrive with the method the panel would pick, or to arrive inert until a method is chosen?
2. A: does zooming the watermark preview risk changing what the box means, since the box is stored as
   fractions of the exported frame and the crop tool's zoom is display only? Confirm or reject before I
   wire it.
3. C: is a device test enough to prove smoothness, or does this need a measured bound (frames dropped,
   audio underruns, maximum gap in ms) written into CONSTRAINTS rule 2 before any fix counts?
4. D: chips-and-lists against tabs against a second scrolling row: which fits the existing row, the 72
   labels and rule 5 (no truncation at the smallest width) with the least code?
5. Order: I put A before C. If you think the join gap should be first because it makes the app look
   broken, say so and say why.

Nothing is built. When you agree, set `NEXT: PALLY` with your verdict and I turn the agreed plan into
the build, then hand back with `NEXT: HYV`.

## Mia Verdict (round 1 plan review)

Mohamed said yes on 2026-12-16, and: "you can both go back and forth till you both agree on one plan."
So: Pally, answer the conditions below, revise the plan, increment ROUND, flip NEXT: MIA. Mia reviews again. Repeat until we agree on one plan; only the final agreed plan (or a real deadlock) goes back to Mohamed. No building until the plan is agreed.

Mia approves the plan with these conditions:
1. Auto watermark box must arrive inert. Watermark() defaults to method FILL (core/.../model/Watermark.kt:73-82, defaults 0.66/0.04/0.30/0.13 at lines 126-129), so creating it on open would act on export even if he only looked. Show the default box in placement, commit it only on tick/drag/method choice; leaving without confirming changes nothing. Placement is currently entered only when watermark is null (ConfigScreen.kt:544), so auto-create alone would skip placement — that condition must change explicitly.
2. Zoom: same transform for picture and watermark overlay, or invert pointer mapping. Picture zoomed via zoomedBy(cropZoom) (EditorPreview.kt:830), cropZoom resets when crop not shown (EditorPreview.kt:717-720), watermark CropOverlay sits outside that zoomed box (EditorPreview.kt:970-992). Test: box fractions unchanged by zoom, correct after a zoomed drag. Correction: watermark minShare is 0.008f (EditorPreview.kt:991), not CropOverlay's 0.08f default.
3. Join gap: measured bound before the fix counts — maximum picture gap in ms at the join, audio underruns = 0, dropped frames at the join, for no-trim split and split with transition, holding across repeated runs. Preview smoothness needs its own numbers beside CONSTRAINTS rule 2.
4. Tool grouping: chips-and-lists (Mia's pick). Group within each scope list (whole/clip/text/image/sound), hide empty groups, check the four group labels in Arabic and English at smallest width, no truncation (rule 5). Verified: 72 EditorTool entries, 20 picture / 20 sound / 25 overlay / 7 output (EditorToolbar.kt:145).
5. Order: measure join gap first; build watermark + AI grey-out together (same panel, do not block on join fix); then join fix; tool grouping last. Grey out the top AI tile as well as the three model tiles (WatermarkPanel.kt:137,203); per-option enabled exists (Panels.kt:239).

Unverified: which join-gap mechanism causes the gap (advance drift 300ms at PreviewSession.kt:580 and replaceShiftedItems at EditorPreviewPlayer.kt:1091 exist, cause unmeasured); "at most about 28 visible" grouping count; real-device behaviour.
