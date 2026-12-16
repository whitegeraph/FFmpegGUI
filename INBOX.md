TASK_ID: watermark-split-tools
BRANCH: pally/watermark-gate (to be cut from linux-desktop e0e095b)
HEAD_SHA: e0e095b448f78dd586fcbff12ef523596941004e
BASE_SHA: e0e095b448f78dd586fcbff12ef523596941004e
NEXT: MIA
ROUND: 5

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
