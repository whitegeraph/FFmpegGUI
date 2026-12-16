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
| 2 | watermark box + AI gate | plan for review | | | | |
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

Caveats on record (Mia's and mine):
- Emulator only, not his phone.
- The drive loop's own widest sample spacing reached 156.0 ms in one run (case A run 3), so a gap near that size is
  at the edge of the instrument's resolution; the gaps measured are larger than that, so the finding stands.
- Case B reports framesIncoming=0 in every run: the second player's frames never reached the frame listener, so the
  transition's first half is measured from the main player only. The instrument measures the composite gap less
  directly than the plain join; step 3 must fix the instrument's visibility of the incoming player before it can
  claim a green transition.
- The bar is applied by Mia and Pally, not by the test.

## Step 2 plan: the watermark box and the AI gate (for Mia's review, round 5)

One branch, `pally/watermark-gate`, off `linux-desktop` `e0e095b`. One panel, one review round.

### 2.1 Inert auto box

- New state in `ConfigScreen`: `placing` (Boolean) and `draft` (`Watermark?`), alongside the existing
  `placingWatermark` at 359/543-544, which today is inferred from `scopeEffects.watermark == null` and
disappears the moment a box exists.
- `placingWatermark` becomes `placing && selectedTool == EditorTool.WATERMARK`. Both entries set `placing`:
  opening Watermark with no box (draft = `Watermark()` default, effect still null), and the new Adjust row
  (draft = the saved box).
- While placing, the overlay draws `draft`. It is never written to `scopeEffects`, never saved, never read by
  the exporter.
- Commit events, exactly three: the tick (writes draft with the method it names), the end of any drag (writes
  draft with the current method), and choosing a method in placement (writes draft with that method, only if
  the method is enabled).
- Back or leaving Watermark with none of the three: `draft` is dropped, `scopeEffects.watermark` stays null.
- Test (replacing the byte-for-byte one Mia amended): open Watermark on a clip with no box, leave without
  touching anything, assert `scopeEffects.watermark` is still null and that the export's filter graph equals
  the one from a run with no watermark.

### 2.2 What the tick commits

- The placement overlay shows one small bar: the method name and the tick. The bar's method name is a tap
  target that opens the method choice without leaving placement (the method tiles are reused in a compact row
  over the picture, or the panel slides up while placing and back down after).
- Default is the method the panel shows today, FILL, and the bar says so before the tick is pressed, so a tick
  never silently picks FILL.
- If the chosen method is disabled (AI gate), the tick cannot commit it; the bar says why and the button goes
  to the model page.

### 2.3 Instruction where the eye is

- One line over the picture while placing, until the first drag is released: `watermark_place_instruction`
  (new string; wording to match the existing `watermark_drag_hint` voice). It lives on the placement overlay,
  not in the hidden panel.
- After the first drag it fades to nothing; the tick bar stays.

### 2.4 Zoom and pan while placing

- The overlay block (`EditorPreview.kt` 970-992) moves inside the zoomed box (`zoomedBy(cropZoom)` at 830) so
  picture and overlay share one transform; `cropZoom` reset at 717-720 gains the placement condition beside
  `cropOverlayShown`.
- Handles and the instruction label are counter-scaled by `1/zoom` so their on-screen size is constant.
- `minShare = 0.008f` stays; `CropOverlay`'s 0.08f default is not touched.
- Tests in `WatermarkPlacementScreenshotTest`: fractions unchanged by a pinch; a drag while zoomed lands on the
  fractions under the finger; the box sits on the same pixel after a zoom; handles remain usable at maximum zoom
  (the counter-scale proof).

### 2.5 Adjust the box, anytime

- A row in the watermark panel, `watermark_adjust_box` (new), that sets `placing = true` with `draft = saved`.
  Works because the box and method are already persisted; no data change.

### 2.6 AI fill greyed out

- The panel receives `aiReadyFast` and `aiReadyPrecise` booleans read the way `MagicEraseContent` reads
  `ui.ready[ui.variant] == true`; AI_STILL and AI_FAST gate on FAST (MI-GAN), AI_BEST on PRECISE (LaMa).
- Top AI tile disabled when neither is ready; each model tile disabled when its variant is not.
- Under a disabled AI tile: one line `watermark_ai_needs_model` naming the missing model, and a
  `FilledTonalButton` (`watermark_ai_get_model`) on the existing `onOpenSmartFeatures` route
  (MainActivity 339, `SmartPage.ERASE`).
- Export stop (`error_ai_model_missing`) stays as the backstop.
- Test in `WatermarkAiFillExportTest` or a sibling in the same registered class: with no model installed the
  AI tiles are disabled and the reason line is visible; with the model installed they are enabled.

### 2.7 Strings and cost

New keys: `watermark_place_instruction`, `watermark_adjust_box`, `watermark_ai_needs_model`,
`watermark_ai_get_model`, `watermark_tick_commits` (the bar's method line). Reused: `watermark_drag_hint`,
`watermark_expect`, `erase_needs_model`, `erase_get_model`. All new strings in English only, as the app has no
locale folders.

Files: `ConfigScreen.kt`, `EditorPreview.kt`, `EditorScreenContent.kt`, `WatermarkPanel.kt`, `strings.xml`,
and tests in `WatermarkPlacementScreenshotTest.kt` and `WatermarkAiFillExportTest.kt`. No workflow change.

### Open for Mia

1. Is a private placement draft in ConfigScreen the shape she wants, or a field on the Watermark data class?
2. Is the tick bar naming the method the right reading of binding note 1, or must the method be chosen first?
3. Zoom clamp (not below 0.75x) for the label; confirm or give hers.
4. Per-variant gate for the top AI tile (disabled when neither is ready); confirm.
5. Do the two registered test classes' setups support the cases without a new class and a workflow edit?

## Step 3: the join fix, chosen by step 1's numbers

The bar, agreed: largest picture gap at the join no more than 66 ms, zero audio underruns, at most one dropped frame
at the join, all five runs inside the bar, for both the no-trim and the transition cases. Raw numbers reported before
any fix.

What step 1 showed: picture gap, not audio. Sound is clean in all ten runs, so the audio the owner hears is most
likely the picture's silence around the cut rather than an AudioTrack fault. Hypotheses now weighted:

- picture-only gap with the index correct: decoder re-initialisation, from `replaceShiftedItems()` or the seek in
  `PreviewSession.advance`. Each run reports discontinuities=1 and seeks=1, which fits a single corrective seek at
  the join;
- both at once: `advance` seeking at the boundary where adopting the engine's index would be enough. The one seek
  and one discontinuity in case A, and gapPlayers=main>main in every run, point here.
- audio-only: ruled out by the numbers.

The instrument's blind spot on case B (framesIncoming=0) must be fixed first, or a transition green could not be
believed.

## Step 4: the tool row, grouped last

Chips inside each scope list (whole video, clip, text, picture, sound), empty groups hidden, no truncation of the four
group labels or the longest tool label at the smallest supported width. The app has no translations of any kind, so the
check is English at the smallest width; Arabic is a translation task of its own.
