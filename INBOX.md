TASK_ID: join-fix
BRANCH: pally/join-fix
HEAD_SHA: f798717d95ed45b2b6813566472dcd76543bf60e
BASE_SHA: 731203d725d219a1f1835890fccfa94d1bcdb973
NEXT: MIA
ROUND: 16

## Step 3b plan, written from the 3a numbers

Bar unchanged: picture gap at the join at most 66 ms, zero audio underruns, at most one dropped frame,
all five runs, plain join (A) and 500 ms fade (B). Nothing built yet.

### 1. framesIncoming=0 and firstIncomingRelMs=NONE in every run (Mia's question 1)

The harness can see the incoming player; the incoming player presented nothing. Evidence, from code
at f798717:
- The app never calls setVideoFrameMetadataListener anywhere, and never touches incomingPlayer's
  surface or video track in this test (EditorPreviewPlayer.kt:201, 468-473, 582-590, 628-629, 896-953,
  1080-1085). The TextureView binding in EditorPreview.kt:1577 only happens when the UI composes,
  which the test does not do.
- incomingPlayer is a full ExoPlayer with a MediaCodec video renderer (AudioEffectsProcessor.kt:233-277).
- Media3 calls the metadata hook only for a frame actually handed to the surface (MediaCodecVideoRenderer
  notifyFrameMetadataListener before renderOutputBuffer/renderOutputBufferV21); skipped and dropped
  frames do not call it. So zero calls means nothing was presented.
- spanFramesIncoming=0 over the whole 4000..4500 overlap says the same across the full 500 ms fade,
  not just the 250 ms window.
What the line cannot say: whether incoming was READY and still not presenting, still BUFFERING, or
playing frames that were all skipped before releaseIncoming. STATE_ENDED is explained: after 4500 the
transition is null, upcomingIncoming returns -1, releaseIncoming clears the media items, and Media3
masks an empty playlist as STATE_ENDED. The position numbers (firstPosAtOverlapOpen=1, deltas -3..-20)
show the seek landed, not that a frame rendered.

### 2. The gaps (Mia's question 2)

Case A: 206.2, 227.2, 206.2, 215.8, 228.3 ms. The widest gap always runs from the last presented frame
of item 0 (presentation 3.80-3.84 s) to the first of item 1 (4.00 s): a 160-200 ms piece of the
outgoing clip that never shows, then the new item's first frame. decoderInit=2 with the second decoder
initialised about 5 s before the switch (decoderInitVsSwitchMs -4.7 to -5.4 s,
secondDecoderBeforeSwitch=true) shows the prewarm decoder was up; the gap is not decoder start-up.
Dropped and skipped counters are 0 as printed, but the printed counters only count dropOutputBuffer.
Code mechanism that fits: at the item boundary ExoPlayer moves the surface from the prewarmed
secondary renderer to the primary (MSG_TRANSFER_RESOURCES) when the media clock passes the boundary;
whatever the renderer that had the surface had not yet shown is simply abandoned (skipOutputBuffer
and unshown frames do not raise droppedBufferCount), and the new renderer starts with a fresh
first-frame latch. The outgoing renderer running behind the clock is an inference from the
numbers, not measured here.
Case B: 110.6 to 401.3 ms (spanMaxGapMs 166.7 to 285.3) with incoming presenting nothing at all, so the
fade has no second picture.

### 3. The flaky check (Mia's question 3)

incomingPosDeltaMs failed once at -86.0 ms and passed at -3..-20 ms on the re-run with nothing changed.
It reads the player position on the first tick at or after range.first and compares with an expected
position; tick jitter and the seek settling made it flaky. Handling in 3b, not asserted from one tick:
- Print every tick's position and delta across the first 10 ticks of the overlap.
- Fail only on a sustained offset: the median delta of those ticks outside 34 ms (or three consecutive
ticks outside 34 ms), so a single late tick cannot fail a good run.

### 3b-0: instrument additions (no behaviour change), one commit on pally/join-fix
1. In the overlap, sample incoming per tick: playbackState, playWhenReady and whether it ever reached
   READY (firstReadyMs relative to range.first).
2. Print the main player's skippedOutputBufferCount and playbackState at the ticks either side of the
   join, and the audio renderer's position vs the video renderer's at the boundary (clock behind check).
3. The flaky check becomes the sustained-offset rule in 3.
Run 5+5 on 3b-0 and post the raw lines before any app change.

### 3b-1: the app changes, one at a time, each 5+5, both cases reported, losers reverted
- **B-1 (case B only): pre-roll as agreed.** Preload seek to max(0, startOffset - round(P*rate));
  unpause at `range.first - P` when the incoming clip is not stepped, shorter when less footage
  precedes; re-park and re-seek on seek/scrub/loop (incomingIndex = -1 and playWhenReady = false, a reset
  from seekToMedia and on an output jump); PRELOAD_MS 1500 untouched. Expect: firstReadyMs and
  spanFramesIncoming become non-zero, fade shows the incoming picture.
- **A-1 (case A): contiguous same-source items play as one item.** Case A is two pieces of the same file
  that meet at 4000 ms (0..4000 then 4000..8000). When item i's out point equals item i+1's in point
  and they share the same source, the main playlist can carry one item spanning both, so there is no
  renderer handover at the join at all. Both main-item constructions change together (Media3Sink.kt:237-263
  and EditorPreviewPlayer.kt:1113-1136), with proofs it cannot present past the last clip's out point,
  does not break stills, reversed, speed, transitions, seek/scrub, loop or shifted items after a
  transition edit, and carries a transition-edit case. This only helps joins that are continuous in
  their source; a join between two different files would keep the handover cost, and if A-1 is the only
  case A win, that limit is stated to Mohamed rather than hidden.
- **A-2 (case A, general):** if 3b-0's skipped/clock numbers point at it, the next candidate is whichever
  the numbers name (for example a boundary handover only once the outgoing renderer has shown its last
  frame, or letting the outgoing renderer finish its tail), and it is brought back to INBOX before it
  is built.

### What I will not claim
No plain-join fix beyond A-1/A-2, no merge without Mohamed's yes, no export change, no step 4 chips.
Instrument stays off linux-desktop unless Mohamed asks.
