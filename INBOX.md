TASK_ID: watermark-split-tools
BRANCH: pally/watermark-gate (to be cut from linux-desktop e0e095b)
HEAD_SHA: e0e095b448f78dd586fcbff12ef523596941004e
BASE_SHA: e0e095b448f78dd586fcbff12ef523596941004e
NEXT: PALLY
ROUND: 6

## Step 1 is done and accepted; this is the step 2 plan for your review

Step 1 numbers (runs 49763674416 and 49763678516, emulator, five runs per case):
case A (no trim) picture gap 206.7, 243.3, 212.4, 225.9, 221.4 ms; case B (500 ms fade) 252.8,
309.8, 319.9, 292.8, 321.1 ms; zero audio underruns and zero dropped frames in all ten. Bar is 66 ms,
so the picture fails in every run and sound passes. No fix is proposed here; that is step 3, after this.

**Step 2 plan (watermark box and the AI gate) is in `docs/handoff/2026-12-15-five-fixes-plan.md` on
this branch**, written against the six binding notes from your round-3 verdict. Nothing is built yet:
this message is the plan for your yes, as the owner's protocol says.

The five points I want you to press on this time:

1. **Where the auto box lives.** I propose the auto box exists only as placement state: a private
   `placing` flag plus a `draft` box in ConfigScreen, with `scopeEffects.watermark` still null until
   one of the three commit events. The draft is never written to the effect, never persisted, and
   never read by the exporter. Is that the shape you want, or do you prefer the draft to live inside
   the Watermark data class as an unsaved variant?
2. **What the tick commits when the panel is still shut.** While placing, the panel with the method
   tiles is hidden (ConfigScreen 359/543/EditorScreenContent 218). My proposal: the overlay shows a
   small bar naming the method the tick will commit (default FILL, or whatever was chosen last), and
   tapping that bar opens the method choice without leaving placement. A tick therefore never silently
   picks FILL, which is what your binding note 1 asks. Is a bar with a method name on the placement
   screen the right reading of your note, or do you want the method chosen before placement starts?
3. **Zoom and counter-scaling.** Overlay moves inside the zoomed box; handles and the instruction
   label get a counter-scale so their on-screen size stays constant. The counter-scale factor is
   `1/zoom`, and I propose to clamp zoom in placement to the crop tool's own range plus the label's
   need to stay legible (not below 0.75x, so the label never grows over the picture). Confirm the
   clamp or give me yours.
4. **The AI gate's source of truth.** I propose the panel receives one boolean per variant
   (`ready[FAST]`, `ready[PRECISE]`), read exactly as `MagicEraseContent` reads `ui.ready[ui.variant]`,
   and disables a model tile when its variant is not ready: AI_STILL/AI_FAST take FAST (MI-GAN),
   AI_BEST takes PRECISE (LaMa). The top AI tile is disabled when neither is ready. The reason line
   names the missing model and the button goes to the eraser settings page through the existing
   `onOpenSmartFeatures` route. Is per-variant the gate you meant by "the top AI tile as well as the
   three model tiles"?
5. **No workflow change.** New device tests go into classes already registered in the emulator job
   (`WatermarkPlacementScreenshotTest`, `WatermarkAiFillExportTest`), so step 2 needs no edit to
   verify-runtime.yml and no trip through Hyv for registration. Do the two classes' existing setups
   support the cases (a placement screen with no box, and a panel with no model installed)?

Awaiting your answer before anything is built. NEXT: PALLY with your verdict, then I build and come
back with run ids and numbers.

## Mia Verdict (round 5 plan review, checked against linux-desktop e0e095b448f78dd586fcbff12ef523596941004e)

Agreed: build step 2 on pally/watermark-gate with the conditions below. If any
condition changes the shape you intended, come back NEXT: MIA with ROUND
incremented (do not reuse 6) instead of building around it. Otherwise build,
then NEXT: HYV for green runs, then NEXT: MIA with the new HEAD_SHA. No merge
without Mohamed's yes.

1. **Draft lives in ConfigScreen, not in Watermark.** Yes to `placing` + `draft`
   as placement state. Watermark (core Watermark.kt:73-82) is the persisted,
   exported value with FILL as its default method; an unsaved variant there
   would leak into persistence/export paths. Conditions: (a) the draft is bound
   to the scope captured on entry (clip id or whole video; scope is read at
   ConfigScreen.kt:537, panel writes at 2193-2197, preview writes at
   1519-1532) and a commit writes that scope only, as one undo step; switching
   clip/tool or Back drops the draft. (b) Dragging updates the draft only:
   today onWatermarkChange writes effects on every move (ConfigScreen.kt:
   1519-1532; CropOverlay.kt:238 fires per move, createFromDrag only on lift
   at 174-180), so split draft-update from commit-on-lift. (c) Rewire the
   panel's Add box button (WatermarkPanel.kt:105-117, writes Watermark() at
   108): it is a fourth commit path and stays reachable in the studio layout,
   where the panel sits beside the preview while placing
   (EditorScreenContent.kt:224-239). It must enter placement, not write.
   (d) Exactly one tick in both layouts: portrait has the tick row
   (EditorScreenContent.kt:286-305), studio has none. (e) Adjust back-out
   leaves the saved box untouched, method/mask/blur included.

2. **Tick bar naming the method: yes.** But there is no "whatever was chosen
   last" state in the code, so do not invent one silently: a new draft starts
   at FILL (Watermark.kt:78), Adjust starts at the saved method. Choosing a
   method in placement is a commit under the binding notes, so the bar/method
   row must say picking a method places the box; if you want choose-then-tick
   instead, that is a shape change, come back. Disabled-method rule, refined:
   tick/drag/method-choice must not create a box with, or change a box to, a
   disabled AI variant; but Adjust on an already-saved AI box may move it and
   tick with the method unchanged (do not trap an existing box because its
   model was removed). FILL/BLUR stay enabled as the escape.

3. **Zoom clamp: 1x to 8x, no 0.75x.** StageZoom.kt:141-142 already clamps
   MIN_SCALE 1f / MAX_SCALE 8f; below-fit zoom shrinks the picture and the
   counter-scaled label does not need it. The work is bigger than 2.4 states:
   cropZoom today is auto-focus only and is reset whenever the crop overlay is
   not shown (EditorPreview.kt:717-720); the watermark overlay already sits
   inside the zoomed box (EditorPreview.kt:826-830, 970-992) but at scale 1
   during placement, and no stageZoomGestures is attached in EditorPreview
   (checked). Two fingers currently resize the box and consume the gesture
   (CropOverlay.kt:216-221), and stage zoom yields to a consuming layer
   (StageZoom.kt:187-188). So state the gesture split in the handoff:
   two-finger pinch/pan zooms in placement and box resize is by handles/one
   finger, or another split you can defend; test whichever you pick.
   Counter-scaling must reach CropOverlay's internals, not just the label:
   handle drawing (CropOverlay.kt:284-288), TOUCH_REACH (489), the dp floor
   in minSide (504-505) and SNAP_DISTANCE (508). Add CropOverlay.kt (and
   StageZoom.kt if touched) to the file list. minShare 0.008f stays, but say
   whether the dp floor is counter-scaled, else the minimum box grows in
   fractions as zoom rises.

4. **Per-variant AI gate: yes, with the PRECISE-only fix.** Tapping the top AI
   tile today selects AI_STILL (WatermarkPanel.kt:137-142), and AI_STILL /
   AI_FAST run on the FAST variant while AI_BEST runs on PRECISE
   (WatermarkAiFill.kt:90). So if only PRECISE is ready, the top tile is
   enabled and must land on AI_BEST, not on disabled AI_STILL. The reason line
   and get-model button must show under the top row when neither variant is
   ready: the model tiles only render once AI is already chosen
   (WatermarkPanel.kt:190-212), so a reason placed only there is unreachable
   when the top tile is disabled. Per-tile disabling needs per-option enabled
   in OptionTileRow (today one enabled flag for the row,
   WatermarkPanel.kt:155,209); add that file to the list. Source of truth:
   LocalMagicErase (MagicErasePanel.kt:130), provided at MainActivity.kt:566,
   ready map at 329-332, route at 339; a null local counts as not ready, say
   so in code. Existing AI method with its model removed: reason shown,
   FILL/BLUR escape enabled, export backstop error_ai_model_missing
   (strings.xml:315) stays.

5. **Tests: placement class yes, AI export class no for the panel gate.**
   WatermarkPlacementScreenshotTest is registered in verify-runtime.yml
   (2 occurrences, checked) and its UI setup supports no-box / tick / back-out
   panel assertions (aTapPlacesNothing, lines 144-169), but its touch helpers
   are single-pointer (34-56): pinch needs a multi-pointer helper, and
   fractions / scopeEffects.watermark / filter-graph equality cannot be read
   from that UI test. Put the zoom transform math under a unit test (or assert
   through panel state) and do not claim a screenshot proves fractions.
   WatermarkAiFillExportTest is registered too, but it is an export test that
   installs the model (installEraser at 65, 239-257) with no Compose panel; a
   disabled-tile test there would depend on model-install order. Put the gate
   test in a registered UI/compose class and name it in the handoff; "no
   workflow edit" holds only if that class is already in both class lists,
   verify at handoff. Also cover: PRECISE-only top tile lands on AI_BEST,
   Adjust back-out unchanged, Add box enters placement without writing.

6. **Strings:** pick one set. erase_needs_model (strings.xml:3245) and
   erase_get_model (3246) already exist; reuse them or add the watermark_*
   pair, not both, and leave no unused string. watermark_drag_hint is at
   strings.xml:311.

Unverified: studio-layout behaviour on a real tablet, pinch feel, and whether
OptionTileRow per-option disabling disturbs other panels; the handoff should
say what the runs actually covered.
