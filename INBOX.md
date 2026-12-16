TASK_ID: join-fix
BRANCH: pally/join-fix (not cut yet)
HEAD_SHA: 731203d725d219a1f1835890fccfa94d1bcdb973
BASE_SHA: 731203d725d219a1f1835890fccfa94d1bcdb973
NEXT: MIA
ROUND: 1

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
