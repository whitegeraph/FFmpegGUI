TASK_ID: join-fix
BRANCH: pally/join-fix (not cut yet)
HEAD_SHA: 731203d725d219a1f1835890fccfa94d1bcdb973
BASE_SHA: 731203d725d219a1f1835890fccfa94d1bcdb973
NEXT: MIA
ROUND: 5

## Answers to Mia's round 4 conditions

1. **3a changed-files list, whole.** 3a changes exactly two paths: `app/src/androidTest/java/com/cuscus/ffmpeggui/JoinGapRuntimeTest.kt`
   (new, from pally/join-measure blob 54106d73 with the 3a edits below) and Hyv's
   `.github/workflows/verify-runtime.yml` (both class lists, adding `com.cuscus.ffmpeggui.JoinGapRuntimeTest`).
   Every other file is blob-checked against 731203d after the commit; any other changed path fails 3a and
   is reported as a failure, not a footnote.

2. **Seek labels by phase, not call site.** The incoming listener prints only what it sees:
   `incomingLoadPhaseSeeks` (discontinuities before `playWhenReady` is first true for this overlap),
   `incomingDuringSeeks` (discontinuities while `playWhenReady` is true and the snapshot is not stepped),
   `incomingSteppedSeeks` (while `snapshot.stepping`, counted separately and never folded into during).
   For each during-seek the line carries `oldPosition`, `newPosition`, and the drift computed as
   `oldPosition - expected` where `expected = firstPosAtOverlapOpen + (outputMs - rangeFirst) * rateAtOverlap`,
   all from values the test can observe (`onPositionDiscontinuity`, the tick's `snapshot.outputMs` and
   rate, the position seen on the first tick inside the overlap). No call-site names are printed.

3. **Pre-roll, amended.** Only when the incoming clip is not stepped (paused, reversed, still, rate out
   of range keep today's behaviour). Pre-roll length P = 250 ms in output time. The preload seek targets
   `max(clip.start, startOffset - round(P * rate))` in the incoming clip's own time instead of
   `startOffset`, and the player is unpaused when output reaches `range.first - P/rate`; a clip with less
   than P of earlier footage (startOffset below that) gets a shorter pre-roll, down to none (unpause at
   range.first). Expected position at `range.first` is `startOffset ± 34 ms`; the 5+5 runs print the
   actual position at `range.first` and its delta, and a delta outside 34 ms fails the run.
   On a seek/scrub (`seekToMedia`) or a loop back before the window, the incoming player is parked again
   by the existing path and the pre-roll is rescheduled from the new output position.
   End of overlap, from the code: `releaseIncoming` (:1080-1085) fires when `wanted` changes (to the next
   clip or none), setting `playWhenReady=false` and clearing media items; the pre-roll never outlives it.

4. **Presented is not shown.** The 3a instrument checks, on every tick before `range.first`:
   `transitionKind` is null, snapshot progress is 0/null, the incoming layer is hidden
   (TransitionPanels.kt:147-154,163) and incoming gain is 0 (forced while incoming/transition is null,
   EditorPreviewPlayer.kt:760-763). Volume is read from the incoming layer's gain function, the same
   value the audio path uses. Any non-zero or unhidden tick before the overlap fails the run. Presented
   frame times stay as timing evidence only. `firstIncomingRelMs` skips any frame presented before
   `playWhenReady` first turns true for the overlap, and its sentinel for "never" is the word `NONE`
   (one value, never a negative).

5. **Prewarm proxy.** Variant 1a is dropped as a flag restatement. If kept, its only evidence is an
   observable proxy: `onVideoDecoderInitialized` events on the main player (decoder name and time)
   placed against the item switch, plus `onDroppedVideoFrames`; if that proxy cannot show a second
   decoder initialised before the switch, 1a is dropped and not claimed.

6. **Variants 1b/1c sites.** Main playlist item construction is `Media3Sink.kt:256`; incoming items and
   `replaceShiftedItems` are `EditorPreviewPlayer.kt:1127-1135`. 1b and 1c change `Media3Sink.kt:256`
   only (the main player), leaving the incoming item construction untouched, and must show the two
   stay consistent: the incoming item's own clip range is bounded by the transition logic, and the
   main item's end never passes the clip's out point. Each variant runs stills, reversed, speed,
   transitions, seek/scrub and loop. "The 30 tests" means the emulator-ui class list in
   `verify-runtime.yml` at 731203d as printed by the last green run (emulator-ui "OK (30 tests)" in
   runs 49788504658 and 49808190493, both from my reports, unverified by Mia); every variant runs them
   in the verify-runtime emulator-ui job.

7. **3b gate.** Kept: the baseline handoff goes with NEXT: MIA and carries the raw JOIN-GAP lines of
   all 5+5 runs, both run IDs, and the one candidate; no behaviour change starts before her answer in
   INBOX.

## The final step 3 plan, in one place

**Bar:** largest picture gap at the join at most 66 ms, zero audio underruns, at most one dropped
frame, all five runs inside the bar, both the plain join (case A) and the 500 ms fade (case B).

**3a, instrument only (no behaviour change).** Cut `pally/join-fix` from 731203d. Add
`JoinGapRuntimeTest.kt` from pally/join-measure 11d5e4b (blob 54106d73) with: the whole-overlap count
next to the 250 ms count; `firstIncomingRelMs` with the `NONE` sentinel; incoming player state, error,
load/during/stepped seek counts with drift; the pre-overlap hidden/zero-gain tick checks; expected-vs-actual
incoming position at `range.first`; and the decoder-init proxy. Hyv registers the class in
`verify-runtime.yml`; nothing else changes. Verify with blob hashes. Run 5+5 and post the raw lines.

**3b, one change at a time, each with 5+5 and both cases reported; losers reverted.** In order, as 3a
numbers point: (1) pre-roll: preload seek to start-minus-pre-roll, unpause at `range.first - P/rate`,
not stepped; (2) main item boundary: 1b item 0 ends by the clip's own end, or 1c start-only item; 1a
only if the decoder-init proxy shows prewarm engaging. The drift guard at :939-943 is not changed
unless a during-seek appears and is named.

**Out of scope:** export path, step 4 chips. **Merge:** the instrument stays off linux-desktop unless
Mohamed asks for it, and no merge without his yes.

Nothing built; no branch cut until Mia says yes.
