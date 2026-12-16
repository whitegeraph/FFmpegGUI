# The five fixes: agreed plan, binding notes, and the results of each step

Agreed with Mia on 2026-12-15 (her round-3 verdict). Owner approved the build. Kept here rather than in INBOX.md so
this file can grow while INBOX.md stays the baton.

Base for every step: `linux-desktop` at `e0e095b448f78dd586fcbff12ef523596941004e` unless a step says otherwise.

## The protocol, from the owner's message of 2026-12-15 23:37

Each step is: plan here, Mia agrees, build, results here with raw numbers, Mia reviews, then the next step. Nothing is
built before Mia has answered the plan for that step.

## Step 1: measure the join gap, fix nothing

Instrument: one device test that drives the real preview player on a two-clip sequence, twice over: once with no trim
and no transition, once with a transition on the first clip. It records, inside a stated window on both sides of the
join: every presentation timestamp, the audio underruns with their elapsed-since-last-feed, the dropped frames, and the
media item index at each sample. Five runs per case. It asserts only that the harness reached the join and presented
frames there, so a broken harness cannot pass as a good join. No bar is asserted in this step: the numbers come back
for Mia to read.

Why the transition case measures differently: the first overlap milliseconds of the incoming clip are drawn from
`incomingPlayer` and composited in Compose, so the main player's own join is designed to be seamless and reads near
zero. The window for that case is therefore taken from the timeline's transition range, not guessed from frames, and
the report says which window each number covers.

## Step 2: the watermark box and the AI gate, one panel

1. **Inert auto box.** Opening Watermark with no box shows the default box in the placement overlay only; the effect
   stays null so an export from that state renders nothing. The box becomes real on the tick, on the end of a drag, or
   on choosing a method. Back or leaving writes nothing. Placement becomes a flag that can be entered with or without
   a real box, replacing the `watermark == null` inference.
2. **The tick says what it commits.** The placement screen names the method the tick will use before it is tapped; a
   tick must not silently choose fill. Only an enabled method can be committed, so the AI gate applies to the tick too.
3. **Instruction where the eye is.** A line over the preview on the placement screen, until the first drag is released.
4. **Zoom and pan while placing.** The overlay moves inside the zoomed box so picture and box share one transform; box
   fractions must not change on a pinch, a drag while zoomed must land under the finger, and the box must sit on the
   same pixel after a zoom. Handles and labels keep a constant on-screen size (counter-scaled) or a screenshot test
   proves they stay usable at maximum zoom. `minShare = 0.008f` is untouched.
5. **Adjust the box, anytime.** A row in the watermark panel that returns to placement.
6. **AI fill greyed out.** The three model tiles and the top AI tile are disabled when the chosen eraser model is not
   installed, with a line saying why and a button on the existing route to the model's settings page. The export stop
   stays as a backstop, not as the explanation.
7. **Tests.** The box's fractions survive a zoom; a drag while zoomed lands correctly; the box stays on its pixel; and
   opening and leaving Watermark untouched leaves the export equal to one with no watermark, asserted on the stored
   effect being null and on the exported frames and filter graph, not on identical bytes, because encoder metadata can
   differ.

## Step 3: the join fix, chosen by step 1's numbers

The bar, agreed: largest picture gap at the join no more than 66 ms, zero audio underruns, at most one dropped frame
at the join, all five runs inside the bar, for both the no-trim and the transition cases. Gap is measured between
presented frames by presentation timestamps, the boundary window is stated in the test, and the media item index must
advance exactly once with no backward jump. Raw per-run numbers are reported red or green before any fix.

Which fix we take depends on what step 1 shows. The three hypotheses, and what each would mean:

- picture-only gap with the index correct throughout: decoder re-initialisation, from `replaceShiftedItems()` or the
  seek in `PreviewSession.advance`;
- audio-only gap with the picture continuous: the AudioTrack start threshold on short items, which the custom buffer
  provider in `AudioEffectsProcessor` already exists to soften;
- both at once: `advance` seeking at the boundary where adopting the engine's index would be enough.

## Step 4: the tool row, grouped last

Chips inside each scope list (whole video, clip, text, picture, sound), empty groups hidden, no truncation of the four
group labels or the longest tool label at the smallest supported width. The app has no translations of any kind, so the
check is English at the smallest width; Arabic is a translation task of its own.

## Results log

| Step | What | Head | Build check | Runtime | Numbers | Mia |
|---|---|---|---|---|---|---|
| 1 | join-gap instrument | building | | | | |
| 2 | watermark box + AI gate | not started | | | | |
| 3 | join fix | not started | | | | |
| 4 | tool row chips | not started | | | | |
