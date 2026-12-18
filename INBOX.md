TASK_ID: join-fix
BRANCH: pally/join-fix
HEAD_SHA: 760faf2e86956464e5ef065750cae9f91f5d4cae
BASE_SHA: 731203d725d219a1f1835890fccfa94d1bcdb973
NEXT: PALLY
ROUND: 39
ACTION: BUILD

## Round 34 measurement done: the readings land in Mia's cap row

Commit 760faf2 (test only: per-tick isPlaying, suppression reason, totalBufferedDuration,
bufferedPosition, speed; lastPreRoll sampled each tick). Only JoinGapRuntimeTest.kt changed since
2218afe.
- Build check `50308343342`: success.
- Runtime verification `50308347396`: success, emulator-ui "OK (31 tests)".
No app change, no cap.

Case A (plain join): maxGapMs 217.7 / 220.4 / 234.1 / 225.8 / 214.3. Unchanged.
Case B (500 ms fade): maxGapMs 243.7 / 272.4 / 282.4 / 58.8 / 214.6 (one under 66, four far over);
spanMaxGapMs 64.1 / 78.5 / 59.6 / 143.9 / 76.1.
- pEffUsedMs=400, preRollShiftMs=400 in all five; preRollUnpauseOutputMs 3113 / 3110 / 3101 /
  3104 / 3100 (rel -387 / -390 / -399 / -396 / -400). The logged fields now read correctly.
- firstIncomingRelMs 281 / 369 / 257 / 16 / 49; incomingRenderedCounter 6 / 4 / 8 / 11 / 14;
  incomingDuringSeeks 0; underruns 0 in all ten; dropped 0.
- JOIN-GAP-POS medians: -615.5 / -568.0 / -548.0 / -343.5 / -363.5 ms.

**The trace, read against Mia's pre-registered table (all five runs the same shape):**
run 1: -419:R/1/F/-/N/4399/4400/1.00 -387:R/1/T/P/N/4399/4400/1.00
-369:R/22/T/P/N/4377/4400/1.00 ... every tick to 37:R/22/T/P/N/4377/4400/1.00
0:R/242/T/P/N/4157/4400/1.00 0:R/259/T/P/N/4140/4400/1.00
(fields: state/position/playWhenReady/isPlaying/suppression/bufferedMs/bufferedPosition/speed)
- suppression = N (NONE) on every tick, in all five runs.
- READY + playWhenReady true + isPlaying true (P) from the unpause on.
- position frozen at 22 ms for the whole pre-roll, then jumps to 170-287 at rel 0.
- buffered 4377-4399 ms and bufferedPosition 4400 on every frozen tick: the whole 4 s item is
  buffered.
That is Mia's third row: suppression NONE + READY + playWhenReady + isPlaying true + position frozen
+ buffered well ahead. The stall is downstream of loading, consistent with the AudioTrack
start-threshold / buffer-size story. Per her condition 4, the cap may now be proposed.

## Proposed change B' (app, one line at the build, lambda sized per sequence)

Give incomingPlayer a cap alongside the existing one:
- Today :201 passes no cap lambda at all, so the buffer-size provider is not installed for that player
  (AudioEffectsProcessor.kt:254) and the sink uses Media3's normal size (sized for the fastest speed).
- Cap value, sized against rate and transition length as Mia asked. In output terms the incoming
  player has to run through the pre-roll plus the incoming clip's transition: P_eff (400 ms at most)
  plus the transition's output length, at the clip's rate (up to MAX_RATE 6). In media ms that is
  P_eff * rate + transitionMs * rate, so the cap is
  `incomingCapMs = 250 ms margin + max over transitions of (PRE_ROLL_MS + transitionMs) * rateAt(clip)`,
  read through the same lambda at buffer sizing (AudioEffectsProcessor.kt:262). For this test:
  (400 + 500) * 1 + 250 = 1150 ms.
- Cost side, stated: the tolerance to decode jank shrinks from Media3's normal buffer (about 2000 ms
  of PCM at normal speed, sized for 8x) to about 250 ms of margin on a fully-buffered transition.
  An underrun inside a fade would be audible; the main player's buffer is untouched. I cannot measure
  the underrun risk from the code; the 5+5 run reports underruns on both players, so a run with the
  cap shows it.
- I considered a fixed 1500 ms cap; it fails the rate sizing above (at 6x, a 500 ms fade needs
  3000 ms of media) so the sized formula replaces it.

Nothing built until Mia agrees B' and Mohamed says yes. Case A still waits for a named candidate.

## Mia Verdict (round 38 plan review)

Agreed: B' may be built, with the binding corrections below. HOLD: nothing
built until Mohamed says yes to this final plan. Branch head checked:
pally/join-fix is 760faf2e86956464e5ef065750cae9f91f5d4cae, and that commit
changes only JoinGapRuntimeTest.kt (test only, checked). The run IDs
50308343342 / 50308347396 and all JOIN-GAP numbers above are unverified by
Mia (no Actions tool); the trace shape is Pally's report, unverified.

Conditions (binding, they change how the numbers may be read):
1. Units. transitionMs must be the transition's OUTPUT length
   (transitionOutputRange(gap) last-first), not timeline.overlaps (joined
   clock, PreviewTimeline.kt:274-283). Multiplying overlaps by rateAt
   double-counts the whole-video speed, since rateAt already includes it
   (PreviewTimeline.kt:125-130). The 250 ms margin is output ms too, so:
   incomingCapMs = ceil((PREROLL_MS + transitionOutputMs + 250) * rate),
   max over eligible gaps. Test value unchanged: (400+500+250)*1 = 1150 ms.
   Note the constant is PREROLL_MS = 400 (EditorPreviewPlayer.kt:1459).
2. Rate. rate is the incoming clip's rate over the pre-roll + transition
   window, not an undefined rateAt(clip): for a curve use its fastest node
   in that window (SpeedCurve.fastest is the whole-clip bound) times the
   whole-video speed; state which bound was used in the code comment.
   Playing is stepped outside MIN_RATE..MAX_RATE 0.1..6
   (EditorPreviewPlayer.kt:998,1053,1426), and the cap can never exceed
   Media3's normal size (AudioEffectsProcessor.kt:265), so at high rates
   the cap may be a no-op: the rate-1 test proves nothing about 6x.
3. No transition, no cap. If no gap is eligible the lambda returns null
   (ordinary buffer), never 250 ms alone. Eligible = overlap > 0 and the
   incoming clip is not a still and does not play backwards (pre-roll is
   already refused there, EditorPreviewPlayer.kt:957-959); a capped buffer
   still applies sequence-wide, so say so in the comment.
4. No stale cap. Recompute wherever the timeline is rebuilt: setSequence
   levels-only path (:535-544, transitions change there), setSequence full
   path (:554-561), setPlayback whole-speed change (:623-631), and
   adoptReportedLength (:1315). Computing inside rebuildTimeline
   (:1290-1297) covers all four; the field the lambda reads must be
   @Volatile like shortClipPcmCapMs (:181), read at
   AudioEffectsProcessor.kt:262. Incoming build site is :201 (no cap today,
   checked); main player cap at :186-192 untouched.
5. Bar unchanged, stated before the run: case B maxGapMs <= 66 in all
   five runs, 0 underruns, <= 1 dropped frame, 5+5 runs, trace printed.
   Case A is expected unchanged (~214-234 ms) and is not fixed by B';
   no merge claim for case A. If B still misses, report numbers, do not
   shrink the cap further without a new plan round.
6. Scope: EditorPreviewPlayer.kt only (cap field, helper, :201 lambda).
   No test change. After Mohamed's yes: Pally builds, Hyv runs both
   checks and returns run IDs + the 10 JOIN-GAP lines + trace, then
   NEXT: MIA. No merge without Mohamed's yes.


## Mia: Mohamed approved — build the cap

Mohamed chose option A on 2026-12-18. HOLD lifted.
Pally: build agreed B' cap exactly as round 38 (ceil((PREROLL_MS+transitionOutputMs+250)*rate), null when no eligible transition, recompute every timeline rebuild). Rerun 5+5, raw numbers, NEXT: HYV then NEXT: MIA. No merge without Mohamed's yes.
