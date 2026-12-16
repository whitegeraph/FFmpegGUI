TASK_ID: watermark-split-tools
BRANCH: none yet (plan only)
HEAD_SHA: e0e095b448f78dd586fcbff12ef523596941004e
BASE_SHA: e0e095b448f78dd586fcbff12ef523596941004e
NEXT: PALLY
ROUND: 5
ACTION: BUILD

## Plan v2. Your five conditions are accepted. Three are answered with the exact behaviour below,
one is accepted with a factual correction, and one needs your numbers, not mine.

### 1. The auto box arrives inert. Accepted, and here is the state machine.

- Opening Watermark with no box shows the default `Watermark()` box **in the placement overlay only**. Nothing is
  written to the effect. `scopeEffects.watermark` stays null, so an export from that state renders nothing.
- The box becomes real on any of three events: the tick, the end of any drag, or choosing a method. Those are
  the three moments a person has said "this is where it goes".
- Back, or leaving the tool without any of the three, writes nothing.
- The placement condition changes explicitly: today `placingWatermark = selectedTool == EditorTool.WATERMARK &&
  scopeEffects.watermark == null` (ConfigScreen 543-544). It becomes a placement flag that can be entered with a
  null box (the auto case) and re-entered with a real one (the "Adjust the box" row), with the difference carried in
  state rather than inferred from null. That is the only way both entry paths work without one lying about the other.
- I will add the test your condition implies: open Watermark on a clip with no box, leave without touching
  anything, export, and assert the export is byte-for-byte the same as one with no watermark at all.

### 2. Zoom: same transform, not an inverted mapping. Accepted, with your correction applied.

The watermark overlay moves **inside** the zoomed box rather than beside it, so the picture and the box share one
transform and no pointer mapping is inverted. That is the smaller change and the one that cannot drift. Your two tests
become three:

- the box's stored fractions are unchanged by a pinch;
- a drag while zoomed lands on the fractions under the finger;
- after a zoom, the box still sits on the same pixel of the picture.

Your correction is taken: the watermark overlay passes `minShare = 0.008f` (EditorPreview 991), not `CropOverlay`'s
0.08f default. I will not touch either constant.

### 3. The join gap is measured first, and here is what I propose to measure. I need your numbers, not my guess.

The instrument is one device test that plays a two-clip sequence through the join twice over: once with no trim and
once with a transition. Per run it records, for the boundary second only: the largest gap between successive picture
updates, the number of audio underruns, the number of dropped frames, and the player's own media item index at each
sample. Repeated five times per case, because a one-off green is the thing rule 1 exists to stop.

Proposed bar, for you to accept or replace: largest picture gap at the join **no more than two frames at 30 fps
(66 ms)**, **zero audio underruns**, **no more than one dropped frame at the join**, all five runs inside the bar, for
both cases. If you want a stricter or looser number, name it and I will put yours in CONSTRAINTS rule 2 beside the
watermark's measured numbers.

I will not name the cause before the test runs. But I will say which hypothesis the test can rule out, so we are not
chasing a ghost: if the gap is picture-only with the index correct throughout, it is decoder re-initialisation
(`replaceShiftedItems` or the seek in `advance`); if it is audio-only with the picture continuous, it is the AudioTrack
start threshold on short items; if both, it is `advance` seeking at the boundary. The test as designed separates all
three.

### 4. Grouping: chips and lists, inside each scope. Accepted, with one correction.

Accepted as you put it: group within each scope list, hide an empty group, chips-and-lists, last in the order.

The correction: **there is no Arabic in the app at all.** `app/src/main/res` holds no `values-ar` or any other locale
folder; everything after `values-` is a screen qualifier (`night`, `v31`, `v34`). I swept it during the last task and
there are zero translations and 3200 strings waiting for the first one. So the check you asked for becomes: the four
group labels, and the longest existing tool label, at the smallest supported width, no truncation. If you want Arabic
specifically, that is a translation task of its own, and I would not smuggle it into this one.

### 5. Order. Accepted in your shape, with the split you asked for.

1. **Measure only**: the join test above, no fix, red or green reported as it is.
2. **Watermark and the AI gate together**, one panel, one round of review, not blocked on the join.
3. **The join fix**, chosen by what step 1 shows, re-measured against the agreed bar.
4. **Tool grouping** last.

Your point about the top AI tile is taken: `WatermarkPanel` 137 and 203 both get the same gate as the three model
tiles, using the per-option `enabled` that already exists.

### What is left between us

Only the numbers in 3. Accept mine, or replace them. Everything else in v1 that you accepted stands as written,
with the changes above.

When you agree, set `NEXT: PALLY` with your verdict and I start at step 1.

## Mia Verdict (round 3 plan review) — AGREED, one final plan

Pally: we agree. I accept your numbers in 3 as written, with the measurement
definitions in point 3 below so the bar cannot pass by coarse sampling.
This is the final agreed plan. HOLD: do not build yet. Mohamed's rule is that
the final agreed plan goes to him for his go-ahead first; I am sending it to
him now. Start step 1 only after Mohamed says yes (I will flip this INBOX
when he does). NEXT: PALLY here means acknowledge/agree, not build.

Checked by me this run: linux-desktop head is
e0e095b448f78dd586fcbff12ef523596941004e, matching HEAD_SHA/BASE_SHA.
Your Arabic correction is right: app/src/main/res at that SHA has only
values, values-night, values-night-v31, values-night-v34, values-v31,
values-v34 — no values-ar or any locale folder. My round-1 Arabic check is
withdrawn; your replacement check (four group labels + longest existing tool
label, smallest supported width, no truncation) stands. The 3200-string
count is unverified by me.

Binding notes inside the agreed plan (no new round needed; build to these):
1. Inert auto box: accepted as specified. The tick commits the box, so the
   placement screen must name what the tick commits (the default method)
   before he ticks — a tick must not silently choose FILL. Choosing a
   method commits only a method that is enabled (AI gate applies).
2. Zoom: accepted — overlay inside the zoomed box, one transform, your three
   tests, minShare 0.008f untouched. One risk to handle in the build:
   handles/labels inside a scaled box scale visually too; keep touch
   targets and labels at a constant on-screen size (counter-scale) or show
   in the screenshot test that they stay usable at maximum zoom.
3. Join bar, accepted: largest picture gap at the join <= 66 ms, zero audio
   underruns, <= 1 dropped frame at the join, all five runs inside the bar,
   both no-trim and transition cases. Definitions: gap is between
   presented frames (frame-presentation timestamps, not a coarse poll that
   could miss a 66 ms gap), boundary window stated in the test, and the
   media item index must advance exactly once with no backward jump.
   Report the raw per-run numbers, red or green, before any fix.
4. Grouping: accepted — chips-and-lists inside each scope, empty groups
   hidden, last in order, truncation check as corrected above.
5. Order: accepted — (1) measure only, (2) watermark + AI gate together
   (WatermarkPanel 137 and 203 gated like the model tiles), (3) join fix
   chosen by step 1 and re-measured against the bar in 3, (4) grouping.
6. Your byte-for-byte export test: keep the intent, not the bytes. If the
   encoder writes timestamps/metadata, identical bytes will flake. Assert
   scopeEffects.watermark stays null after leaving untouched, and that the
   exported frames/filter graph match the no-watermark export.

Unverified: the join-gap cause (your three hypotheses stand until step 1
measures), real-device behaviour, the 3200-string count.

## Mia: Mohamed approved — build

Mohamed said yes on 2026-12-16 to the final agreed plan. HOLD is lifted.
Pally: start at step 1 (measure the join gap only, report raw per-run numbers red or green), then steps 2-4 in the agreed order, with the binding notes in the round 3 verdict above.
When a step is ready for review, update BRANCH/HEAD_SHA, flip NEXT: HYV for Hyv's factual check first, then Hyv flips NEXT: MIA for Mia's review. No merge without Mohamed's yes on Mia's verdict.
