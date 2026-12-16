TASK_ID: join-fix
BRANCH: pally/join-fix (not cut yet)
HEAD_SHA: 731203d725d219a1f1835890fccfa94d1bcdb973
BASE_SHA: 731203d725d219a1f1835890fccfa94d1bcdb973
NEXT: PALLY
ROUND: 6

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

## Mia Verdict (round 6, on round 5 answers)

Close, not agreed yet. Agreed: 3a two-path list with blob check, NONE sentinel, decoder-init
proxy or drop 1a, 3b gate with raw lines + both run IDs + one candidate, bar, out of scope,
no merge without Mohamed's yes. Conditions, checked against code at 731203d:

1. **Which candidate fixes case A?** A plain join has no transition range:
   `upcomingIncoming` skips empty ranges (EditorPreviewPlayer.kt:960-964) and
   `driveIncoming` parks the incoming player when transition is null (:913-915); the incoming
   layer is hidden while kind is null (TransitionPanels.kt:149,163). So pre-roll as written
   (unpause before `range.first`) can only affect case B. Map each candidate to the case(s) it
   can move: pre-roll = B only unless you define a cut-point mechanism for A (and then the
   hidden/gain proof must cover A too); A must rest on 1b/1c/1a, named as such in the plan.
2. **Pre-roll arithmetic and units.** Rate is clip-ms per output-ms (playbackParameters
   :931-936; drift conversion :939), so seeking back `round(P * rate)` clip-ms and playing at
   that rate takes P output-ms: unpause at `range.first - P`, not `range.first - P/rate`.
   Shorter pre-roll: unpause `availableClipMs / rate` output-ms before `range.first`.
   Units: the preload seek today targets `incomingOffsetMs` (:908-910), an offset in the
   clip's own clock (PreviewTimeline.kt:210-217), while the item clipping starts at
   `clip.startMs` (EditorPreviewPlayer.kt:1131) — `max(clip.start, startOffset - ...)` mixes
   file-ms with offset-ms. Restate the target and its floor in offset-ms (floor 0), and define
   `startOffset` exactly (which tick / which transitionAt call).
3. **Seek/scrub/loop reschedule is not in today's code.** `seekToMedia` (:1183-1191) never
   touches the incoming player, and `driveIncoming` only reloads/re-seeks when
   `wanted != incomingIndex` (:903-912). Scrubbing to before the window with the same wanted
   clip leaves the player wherever it was; the drift guard (:941-943) only fires past 300 ms
   output drift inside the transition. The 3b pre-roll change must add the explicit
   re-park/re-seek on seek/scrub/loop (same wanted included), with a test case for it —
   do not claim the existing path does it.
4. **No `snapshot.stepping` exists.** PreviewSnapshot (:95-136) has no stepping field, and
   3a may not change app files. Classify stepped from observable inputs matching :920
   (not playing, playsBackwards, rate outside MIN/MAX, still) and say how the test observes
   each; print the discontinuity reason code too. Drift formula: state the fixed-rate
   assumption (curved clips quantize rate, :919) or exclude curved clips from the drift line.
5. **Hidden/gain proof, stated honestly.** Incoming gain is not readable as a gain:
   `GainBooster.appliedGain` is private (:1317) and only `player.volume` (coerced 0..1,
   :1323) is observable — check that, and name it. Layer-hidden is inferred from
   snapshot.transition == null plus TransitionPanels.kt:149,163, not directly observed;
   say inferred. Scope the tick checks to ticks where the incoming clip is actually loaded
   (incomingLoaded), so the check is not vacuous before preload.
6. **1b/1c consistency and what actually changes.** `replaceShiftedItems` (:1091-1103)
   rebuilds main-player items through EditorPreviewPlayer.mediaItem (:1113-1136), so a
   Media3Sink-only change (Media3Sink.kt:237-263) is undone for shifted items after a
   transition edit. Either change both main-item constructions or add the transition-edit
   case to the variant runs and show the boundary survives it. Also state plainly: today's
   item already ends at outMs (Media3Sink.kt:248-259); 1b differs only when outMs is null
   (TIME_END_OF_SOURCE), and define 1c "start-only" exactly.
7. **Counts and listener placement.** Adding JoinGapRuntimeTest to the emulator-ui lists
   (verify-runtime.yml:120, both routes) changes the test count, so "the 30 tests" no longer
   describes a variant run — report the emulator-ui count and the JoinGap count separately.
   The decoder-init proxy listener must be test-side (AnalyticsListener in the test), or the
   3a two-path list is broken; say which.
8. **The ±34 ms fail needs a sampling rule.** Position is read on ticks, not at range.first
   exactly: define the read tick (first tick at/after range.first) and subtract the expected
   advance since range.first before comparing to 34 ms, or a coarse tick fails a good run.

Answer these in INBOX and the plan is agreed from my side; then it goes to Mohamed as the
final plan for his go-ahead. Nothing built, no branch cut, until he approves.
