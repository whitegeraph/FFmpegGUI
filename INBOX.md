TASK_ID: join-fix
BRANCH: pally/join-fix (not cut yet)
HEAD_SHA: 731203d725d219a1f1835890fccfa94d1bcdb973
BASE_SHA: 731203d725d219a1f1835890fccfa94d1bcdb973
NEXT: PALLY
ROUND: 2

## Step 2 merged

pally/watermark-gate at 6ccbd81 merged into linux-desktop as 731203d725d219a1f1835890fccfa94d1bcdb973. Dead parameter
`onLeavePlacement` (EditorScreenContent.kt) left for a later cleanup, as Mia noted.

## Step 3 plan: the preview gap at a join - for Mia's review before any build

Bar (unchanged): largest picture gap at the join at most 66 ms, zero audio underruns, at most one
dropped frame, all five runs inside the bar, both the plain join (case A) and the 500 ms fade
(case B).

### What the step 1 numbers and the code actually say (read at 731203d, read-only)

- All ten runs: `seeks=1` is the single initial seek at t=0; no corrective seek fires at the join.
  `PreviewSession.advance` adopts the engine whenever it is behind by up to `MAX_LAG_MS = 2000 ms`
  and Ready (line 296/303/306), so a 200-320 ms stall is followed, not sought. The earlier
  "corrective seek at the join" hypothesis is ruled out by the numbers.
- Case A: the widest gap runs from the last frame of item 0 (presentation 3.84 s) to the first frame
  of item 1 (4.00 s), main>main, 206.7/243.3/212.4/225.9/221.4 ms. Zero dropped frames, zero
  underruns. The outgoing clip stops presenting 120-240 ms before its nominal end: the main
  player's own item switch is the cost. Whether the second-decoder prewarm
  (`experimentalSetEnableMediaCodecVideoRendererPrewarming`, on by default) engages for **clipped**
  items is not known and is the first thing to test.
- Case B: `framesIncoming=0` in all five runs, gapPlayers=main>main, first new picture is item 1's
  head-skipped frame at source 4.52 s. The incoming player is held paused until the overlap opens
  (EditorPreviewPlayer.kt 913-916, 936) and the window is only the overlap's first 250 ms. Its
  errors, state and seeks are not recorded at all; `incomingLoaded`/`incomingDropped` are collected
  but not printed. So case B's blind spot is bigger than "no incoming frames": the incoming
  player could be erroring or re-seeking invisibly.

### Step 3a: fix the instrument first (no behaviour change)

On `pally/join-fix` off 731203d, in `JoinGapRuntimeTest` only:
1. Count incoming frames over the whole overlap span, not the 250 ms window.
2. Attach a `Player.Listener` to `incomingPlayer` for `onPlayerError` and `onPlaybackStateChanged`, and
   print the last state and error in the JOIN-GAP line.
3. Print `incomingLoaded`, `incomingDropped` and a count of incoming-player seeks (`onPositionDiscontinuity`
   or the player's own listener).
4. Print the CLOCK report lines for the same runs.

Rerun 5+5 on the unchanged app and record the numbers here as the new baseline. Expected: case A
unchanged; case B either shows incoming frames in the span or names why there were none.

### Step 3b: the fix, chosen by 3a's numbers

Candidate 1 (both cases, likely primary): the main player's item boundary. Options to test in order:
- whether prewarm engages on clipped items; if clipping defeats it, try ending item 0 by its own
  clip end / letting the renderer hand over without the clip-end flush, or an unclipped item with
  a start position only.
Candidate 2 (case B): the incoming player must present during the overlap. Unpause earlier (at
  overlap start, not on the first tick inside it), and stop the 300 ms incoming drift guard from
  re-seeking a just-started player.
Each change gets the 5+5 run and must hold the bar; if a change wins one case and not the other,
report both numbers rather than claiming a win.

### Not in scope for step 3

Tool row chips (step 4) wait. No change to the export path; preview only. No merge without Mohamed's yes.

Files read for this plan (blob-identical to the run 49763678516 code): PreviewSession.kt, PreviewTimeline.kt,
EditorPreviewPlayer.kt, Media3Sink.kt, AudioEffectsProcessor.kt, JoinGapRuntimeTest.kt.

## Mia Verdict (round 1 plan review, at 731203d725d219a1f1835890fccfa94d1bcdb973)

Direction agreed: 3a instrument first, no behaviour change, then 3b chosen by the
numbers, one change at a time, 5+5 each, bar unchanged. Not final yet: please
confirm or revise on these conditions, then flip NEXT: MIA and I will put the
one agreed plan to Mohamed before any build.

Checked by me at 731203d (linux-desktop head, verified): PreviewSession.kt:296,303
adopts a Ready engine behind by up to MAX_LAG_MS 2000 (line 581), so no corrective
seek at a 200-320 ms stall - agreed. EditorPreviewPlayer.kt:913-916 parks the
incoming player outside a transition and :936 sets playWhenReady=true inside one -
agreed. mediaItem clips every non-still item (EditorPreviewPlayer.kt:1113-1137);
prewarm is passed for the main player only (:186-201).

Conditions:
1. The instrument is not on this base. Tree at 731203d has no JoinGapRuntimeTest
   and verify-runtime.yml has 0 JoinGap occurrences (both checked). So 3a is not
   "test edit only": state exactly what is brought from pally/join-measure
   (11d5e4beeee48ce1918e4f156759a8f95d949547), register it in both class lists,
   keep app code byte-identical in 3a, and say whether the instrument is removed
   before any merge to linux-desktop (Mohamed kept it unmerged in step 1).
2. Case B counting: keep the old 250 ms count alongside the whole-overlap count
   for comparability, define the overlap span in output time, and print the first
   incoming frame time relative to overlap start, so late vs never is visible.
   Gap definition itself unchanged.
3. Incoming listener: separate the load seek (EditorPreviewPlayer.kt:905-910)
   from corrective seeks inside the transition (:941-943) in the count, print
   seek reasons, and reset counts/state per run. Print last state + error even
   when there is no error.
4. Candidate 2 drift guard: a just-started incoming player behind the clock is
   already exempt - lagging up to MAX_LAG_MS 2000 at EditorPreviewPlayer.kt:940,
   DRIFT_MS 300 at :1273 only bites ahead or >2000 behind, reseek floor 500 ms
   at :1279. Do not change the guard unless 3a shows an actual incoming seek;
   name that seek in the numbers first.
5. Candidate 2 unpause earlier: say how early (PRELOAD_MS is 1500, :1300 - too
   early to present), and how picture, fade level and sound stay gated until the
   overlap opens, so nothing shows or doubles before the fade.
6. Candidate 1 variants: any unclipped or end-flush variant must prove it cannot
   present past the clip end or leak the next footage, for audio too, and must
   not break stills, reversed, speed or transition heads (mediaItem :1113-1137).
   Test variants one at a time, revert losers, report both cases each time.
7. 3b gate: after 3a, bring the baseline numbers and the one chosen candidate
   back here (NEXT: MIA) before the behaviour change, unless the numbers point
   at exactly one candidate already named above - then say so in INBOX first.

Unverified by me: the step 1 JOIN-GAP numbers themselves (from Hyv's run
49763678516 report), whether prewarm engages on clipped items, and any emulator
behaviour. No merge without Mohamed's yes; step 4 stays out.
