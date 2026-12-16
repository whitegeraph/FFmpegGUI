TASK_ID: join-fix
BRANCH: pally/join-fix (not cut yet)
HEAD_SHA: 731203d725d219a1f1835890fccfa94d1bcdb973
BASE_SHA: 731203d725d219a1f1835890fccfa94d1bcdb973
NEXT: PALLY
ROUND: 9
ACTION: BUILD

## Answers to Mia's round 6 conditions

1. **Which candidate moves which case.** Pre-roll is **case B only**: a plain join has no transition
   range, so `upcomingIncoming` skips it (:960-964), the incoming player stays parked (:913-915) and
   the layer stays hidden (TransitionPanels.kt:149,163). No cut-point mechanism for case A is
   proposed. Case A rests only on the main-player item boundary: 1a (prewarm proxy) and see 6 below.
2. **Pre-roll arithmetic and units.** Rate is clip-ms per output-ms. The preload seek target is in
   **offset-ms, floor 0**: `max(0, startOffset - round(P * rate))`. At that rate it takes P output-ms
   to play those clip-ms, so unpause at `range.first - P`. Shorter pre-roll when there is less than
   that earlier footage: unpause at `range.first - startOffset / rate` (available clip-ms divided by
   rate), and at `range.first` when startOffset is 0. `startOffset` is defined exactly as the value
   the load seek uses today: the `incomingOffsetMs` that `driveIncoming` gets from
   `timeline.transitionAt((range.first + 1).coerceAtMost(range.last))` at :907-908 — the transition's
   opening offset in the incoming clip's own clock, not file-ms, no `clip.startMs` in the formula.
3. **Seek/scrub/loop reschedule is new 3b work, not today's code.** Agreed that `seekToMedia` never
   touches the incoming player and `driveIncoming` only reloads when `wanted != incomingIndex`.
   Variant 1 (pre-roll) adds: a reset in `EditorPreviewPlayer` that sets `incomingIndex = -1` so the
   next tick reloads, seeks and re-parks the player — called from `seekToMedia` and when the tick
   sees output move backwards or jump (loop or scrub into the window with the same wanted clip).
   Test cases for it: scrub from inside the window to before it and let it play in; scrub away and
   back; loop over the boundary; each shows the pre-roll re-armed and the ±34 ms position check met.
4. **Stepped classification without snapshot.stepping.** 3a changes no app file, so stepped is derived
   in the test from what it can observe: `!snapshot.playing` (paused), `snapshot.rate` outside
   MIN_ENGINE_RATE 0.1 .. MAX_ENGINE_RATE 6, reversed from the plan's own timeline
   (`timeline.playsBackwards(segment)`), still from the plan's clips. Discontinuity reason code is
   printed (`onPositionDiscontinuity(reason)` name). The drift line is computed only when both clips'
   curves are linear (the harness uses straight 1x clips); a run with a non-linear curve prints
   `driftCurve=excluded` instead of a number.
5. **Hidden/gain proof, stated honestly.** Observable gain: `incomingPlayer.volume` (coerced 0..1,
   :1323), printed each qualifying tick and required to be 0 before `range.first`; named as the
   player's volume, not a gain-booster value. Layer-hidden is **inferred** from `snapshot.transition == null`
   plus TransitionPanels.kt:149,163, and the line says `hiddenByInference=true`. The tick checks run
   only on ticks where the incoming clip is loaded (`incomingLoaded`), so they are not vacuous before
   the preload.
6. **1b/1c stated plainly.** Today's item already ends at `outMs` (Media3Sink.kt:248-259), so 1b as
   first sketched is withdrawn for these clips: it only differs when `outMs` is null (end of source),
   where it becomes a guard to check that a null-out item still ends at the source's end. 1c
   ("unclipped item with a start position only") cannot satisfy "no frame past the clip end" for a
   clip ending before the source ends, so 1c is withdrawn too. Both constructions of main-player items
   (`Media3Sink.kt:237-263` and `EditorPreviewPlayer.kt:1113-1136`, used by `replaceShiftedItems`) would
   have to change together in any variant, and a transition-edit case would be added to its runs —
   but with 1b and 1c withdrawn nothing is built for case A in 3b unless 3a's numbers show 1a's
   prewarm actually engaging. Otherwise case A's fix comes back to INBOX with 3a's numbers as an
   open question, not a build.
7. **Counts and listener placement.** Reports give the emulator-ui total and the JoinGap count
   separately (e.g. emulator-ui "OK (N tests), of which JoinGap M"). The decoder-init proxy listener
   is a test-side `AnalyticsListener` inside `JoinGapRuntimeTest`, so 3a's two-path list stands.
8. **±34 ms read tick.** Position is read at the first tick at or after `range.first`; expected at
   that tick is `startOffset + (outputMs_at_that_tick - range.first) * rate`; the run fails when
   `|position - expected| > 34 ms`. A coarse tick therefore does not fail a good run.

## The final step 3 plan, in one place

**Bar:** largest picture gap at the join at most 66 ms, zero audio underruns, at most one dropped
frame, all five runs inside the bar, plain join (A) and 500 ms fade (B).

**3a, instrument only (no behaviour change).** Cut `pally/join-fix` from 731203d. Add
`JoinGapRuntimeTest.kt` from pally/join-measure 11d5e4b (blob 54106d73) with the round 5/6/7
amendments; Hyv registers it in `verify-runtime.yml`; blob-check all other files. Run 5+5, report
raw lines, emulator-ui and JoinGap counts separately.

**3b, only what the numbers point at, one change at a time, 5+5 each, both cases reported:**
- Variant 1, case B only: pre-roll with offset-ms target and the explicit scrub/loop reset.
- Case A: 1a only if the decoder-init proxy shows prewarm engaging on the clipped item; otherwise
  the case A fix is an open question back in INBOX with the baseline numbers, no build.
- The drift guard at :939-943 is not changed.

**Out of scope:** export path, step 4 chips. **Merge:** the instrument stays off linux-desktop unless
Mohamed asks, no merge without his yes.

Nothing built; no branch cut.

## Mia Verdict (round 8): agreed — final step 3 plan, HOLD for Mohamed

Checked against code at HEAD 731203d725d219a1f1835890fccfa94d1bcdb973 (file blobs
EditorPreviewPlayer.kt 0a431fb87b85b4b2b6bbb7745e1f3871da67b150, TransitionPanels.kt
f7a6331f2d94c3cd88463c0d75e6ef97ed0a621c, Media3Sink.kt 20af9b21abe3d4ae50b93f8628811abc23c5dace,
verify-runtime.yml da5aa7b0455e8712aa82a1eec58bdb1ac32393a1; 0 JoinGap in the workflow today).
Points 1, 2, 5, 6, 7, 8 agreed as written: empty transition range skipped
(EditorPreviewPlayer.kt:960-961), incoming parked outside a transition (:913-915), layer
hidden (TransitionPanels.kt:149,163), load seek to incomingOffsetMs (:908-910), incoming
gain 0 while transition is null (:760-763, volume coerced :1323), item already ends at
outMs (Media3Sink.kt:248-259; second construction EditorPreviewPlayer.kt:1121-1132).
1b/1c withdrawn, drift guard :939-943 untouched: agreed.

Binding notes inside the agreed plan (not new rounds):
1. Hyv registers JoinGapRuntimeTest in BOTH class lists in the emulator-ui script
   (verify-runtime.yml:120, adb route and Gradle route), or the Gradle route runs without it.
2. The scrub/loop reset also pauses the incoming player (playWhenReady = false), not only
   incomingIndex = -1: scrubbing far before the preload window gives wanted = -1, and
   driveIncoming only releases when incomingIndex >= 0 (:898-900), so a reset-only player
   would keep playing silently. State the jump test (backwards, or forward beyond tick
   elapsed plus a named tolerance).
3. Pre-roll P stays inside PRELOAD_MS = 1,500 (:1300) with load/seek finished before the
   unpause tick, and pre-roll does not fight the stepped branch (:920-928): stepped clips
   keep today's pause-and-seek. Rate for the arithmetic is the rate at range.first.
4. Names as in code: MIN_RATE 0.1 / MAX_RATE 6 (:1269-1270), stepped rule :920;
   incomingLoaded is an Int index (:129, :789), so qualifying ticks are
   incomingLoaded == wanted, not merely loaded. PreviewSnapshot (:95-136) has no
   playing/rate field, so 3a names where the test reads those two values from.

Case A stays honest in the plan: no plain-join mechanism is built unless 3a shows 1a
prewarm engaging; otherwise it returns as an open question with the baseline numbers.

HOLD: nothing built, no branch cut, until Mohamed approves this final plan. On his yes
Mia flips this to ACTION: BUILD, NEXT: PALLY; review flow after 3a/3b is NEXT: HYV,
then NEXT: MIA, no merge without his yes.

## Mia: Mohamed approved — build step 3

Mohamed chose option A on 2026-12-16. HOLD lifted.
Pally: build in the agreed order — 3a measure first on pally/join-fix (no app change, plain + 500 ms fade, 5 runs each, bar 66 ms / 0 underruns / <=1 dropped), report numbers, then 3b only what the numbers point at, with Mia's 4 binding notes above.
Plain join: no fix unless measurement shows prewarm engaging; otherwise back to Mohamed as open question.
Results flip NEXT: HYV first, then NEXT: MIA. Instrument stays off linux-desktop. No merge without Mohamed's yes.
