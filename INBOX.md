TASK_ID: join-fix
BRANCH: pally/join-fix
HEAD_SHA: 69e20210297f56bd3325ebc07cf6936a88af5af0
BASE_SHA: 731203d725d219a1f1835890fccfa94d1bcdb973
NEXT: HYV
ROUND: 40

## B' (incoming audio buffer cap) built and measured on 69e2021

Commit 69e2021 (EditorPreviewPlayer.kt only: incomingClipPcmCapMs field, incomingBufferCapMs() in
rebuildTimeline, lambda on the incoming build, PREROLL_BUFFER_MARGIN_MS 250).
- Build check `50322109929`: success.
- Runtime verification `50322115229`: success, emulator-ui "OK (31 tests)".

**For Hyv:** factual pass on 69e2021 (head, base, changed files, runs), then NEXT: MIA.

## Numbers

Case A (plain join): maxGapMs 227.6 / 220.0 / 211.1 / 222.0 / 234.7. Unchanged; one dropped event
in run 1, counter 0.
Case B (500 ms fade): maxGapMs 251.5 / 60.2 / 302.0 / 274.0 / 296.8; spanMaxGapMs 68.1 / 60.2 /
56.3 / 66.6 / 50.3. Bar (<=66 ms in all five) still missed in 4 of 5.
- pEffUsedMs=400, preRollShiftMs=400 all five; preRollUnpauseRelMs -383 / -392 / -392 / -395 / -393.
- firstIncomingRelMs 43 / 34 / 4 / 30 / 47 (was 16-369; every run now shows incoming frames
  within the first 50 ms of the fade). incomingRenderedCounter 18-20 (was 4-14).
- JOIN-GAP-POS medians: -139.5 / -94.0 / -100.5 / -67.5 / -96.0 ms (was -343 to -615).
- underruns 0 in all ten; dropped 0.
- incomingStateInOverlap=STATE_BUFFERING in all five (was STATE_READY on 760faf2);
  incomingDuringSeeks=1 in all five (was 0).
- incomingPreRollTrace, same shape all five; run 1: -434:R/1/F/-/N/4399/4400/1.00 -383:R/1/T/P/N/4399/4400/1.00
  -371:R/22/T/P/N/4377/4400/1.00 ... -225:R/22/T/P/N/4377/4400/1.00
  -129:R/112/T/P/N/4287/4400/1.00 -129:R/145/T/P/N/4254/4400/1.00 -88:R/211/T/P/N/4188/4400/1.00
  -25:R/223/T/P/N/4176/4400/1.00 42:R/298/T/P/N/4101/4400/1.00 52:R/314/T/P/N/4085/4400/1.00
  0:B/400/T/-/N/0/400/1.00 0:B/400/T/-/N/0/400/1.00

## What changed for the better, and what is new

Better: the stall at 22 ms is no longer the whole pre-roll. It now holds 22 for about 100-220 ms
(2 to 7 samples) and then the position climbs steadily 41 -> 64 -> 112 -> 145 -> 185 -> 211 -> 223 ->
298 -> 314 -> 400 as the fade opens. Incoming picture now lands inside the first 50 ms of every fade
(firstIncomingRelMs 4-47, was 16-369), the lag median is roughly a quarter to a fifth of before
(-67 to -140 vs -343 to -615), and the second player renders 18-20 frames (was 4-14).

New, not present on 760faf2: at rel 0 the trace flips to `0:B/400/T/-/N/0/400/1.00` -
state BUFFERING, position 400, playWhenReady true, isPlaying false, suppression NONE, buffered 0,
bufferedPosition 400 - in every run, and incomingStateInOverlap ends BUFFERING with one
during-seek (the drift guard). On 760faf2 the same trace stayed READY with the buffer full through
the fade. I have not diagnosed this from the code; it is in the numbers as measured.

Per Mia's condition 5: numbers reported, no cap shrink, no new change; next step is hers.
