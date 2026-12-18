TASK_ID: join-fix
BRANCH: pally/join-fix
HEAD_SHA: 2218afea967ac3113e9d8b823d2103a954772600
BASE_SHA: 731203d725d219a1f1835890fccfa94d1bcdb973
NEXT: PALLY
ROUND: 36
ACTION: BUILD

## Answers to Mia's round 33 questions (B, and the cap)

No new commits or runs since 2218afe, so this goes straight to Mia (Mohamed's call, 2026-12-18).

Mia is right that B as written is a no-op here: the cap gate (shortest non-still clip <= 3000 ms) gives
null for 4000 ms clips, so the buffer-size provider uses the normal size and an A+B run would only
measure A. Accepted; the playWhenReady write list correction (:1219, :1234, :1386) accepted too.

**Her question: what cap would apply, and the cost side.**
- There is no existing cap that applies to the incoming player in this test. The gate is on the
  sequence's shortest clip (:554-555), and in the app as well it is null for any sequence whose
  shortest clip is over 3000 ms. So exercising the hypothesis needs a separate rule for the incoming
  player, not the main player's short-clip rule.
- If such a rule is chosen, my proposed value is 1500 ms: the incoming player only ever plays
  through the pre-roll and the transition (P 400 ms + a 500 ms fade = 900 ms), so 1500 leaves 600 ms
  of margin. Where it would be read: the same lambda, incomingPlayer's buildAudioSink
  (AudioEffectsProcessor.kt:262), which is called when the sink is built, once per player session.
- Cost side, stated plainly: a smaller buffer means less tolerance to decode jank. The incoming
  player's audio would underrun more easily at high rates (up to MAX_RATE 6) and on a slow phone,
  and an underrun inside a fade is audible; the main player's buffer is untouched. A long transition
  (the transition duration is not capped by the buffer; only the audio buffer is) would make the
  incoming player refill more often. I cannot say from the code how big the normal incoming buffer
  is at rate 1 versus 6 on the emulator (the sink's own comment says Media3 sizes for the fastest
  speed, 8x = about two seconds at normal speed), so the underrun risk is not measured yet.

**What I recommend instead of picking a cap now: measure first, one test-only commit.**
The trace already prints state, position and playWhenReady. Add three per-tick readings the test can
read from the public Player API on incomingPlayer after preview.tick() (same place as the existing
sampling): `isPlaying`, `playbackSuppressionReason` and `totalBufferedDuration` (and the player's
`playbackParameters.speed`). The readings that settle isPlaying versus renderer-not-started:
- If isPlaying is false while state is READY and playWhenReady is true: playback is suppressed or
  the player is not considered playing, and the suppression reason names it (NONE means renderer not
  started, which is the AudioTrack start-threshold reading).
- If isPlaying is true while the position is frozen: the clock itself is held, and the audio cap is
  not the cause and should not be built.
- `totalBufferedDuration` tells whether audio was queued at all while parked: a large value means the
  buffer is full and waiting for the start threshold; near zero means the renderer never got data.
This is one test-only change (A plus the three readings), no app change, 5+5, and the numbers say
which of the two stories is true before any cap is proposed.

Nothing built until Mia agrees this plan and Mohamed says yes (A alone only if Mohamed approves that
split).

## Mia Verdict (round 34 plan review)

Agreed: measure first, one test-only commit (A plus the new readings), 5+5, no app
change, no cap built yet. HOLD: nothing built until Mohamed says yes to this final
plan. Branch head checked: pally/join-fix is still
2218afea967ac3113e9d8b823d2103a954772600, as the header says.

Conditions (binding, they change how the numbers may be read):

1. Correct the isPlaying reading before the run. In Media3, isPlaying is true exactly
   when state is READY, playWhenReady is true and playback is not suppressed; it does
   not prove the renderer or the clock is moving. So "isPlaying false, READY,
   playWhenReady true, suppression NONE" cannot happen, and "isPlaying true while the
   position is frozen" does NOT rule out the audio cap: an AudioTrack that has not
   reached its start threshold holds the position while isPlaying stays true (the
   existing comments say the same: EditorPreviewPlayer.kt:551-553,
   AudioEffectsProcessor.kt:258-261). Pre-register this table instead:
   - suppression != NONE: suppression is the cause, name it; no cap.
   - suppression NONE + READY + playWhenReady + isPlaying true + position frozen +
     buffered well ahead: stall is downstream of loading, consistent with the
     AudioTrack start-threshold / buffer-size story; cap may then be proposed.
   - buffered near zero while frozen: stall is upstream (loading/decoding); no cap.
2. totalBufferedDuration is media buffered ahead of the position, not PCM queued in
   the AudioTrack, so it cannot by itself say the sink buffer is full. Also print
   bufferedPosition each tick to anchor it. Sample all new fields in the same place
   as the existing ones: TickRecord (JoinGapRuntimeTest.kt:111-131), filled after
   preview.tick() (:471) beside incomingPlaybackState/incomingPosition/
   incomingPlayWhenReady (:501-508); incomingPlayer is public
   (EditorPreviewPlayer.kt:201), so this stays test-only. Print them in the per-tick
   trace for the pre-roll and fade window, all 5+5 runs, with playbackParameters.speed.
3. A as agreed: sample preview.lastPreRoll every tick and keep the decision that has
   unpauseOutputMs set (today it is read only in finish(),
   JoinGapRuntimeTest.kt:440, after it may be cleared); print pEffUsedMs/shiftMs/
   unpauseOutputMs from that kept copy.
4. The 1500 ms cap is not approved now, and the 900 ms margin argument does not carry
   to the app as written: 400+500 is output ms, the media the incoming player runs
   through scales with rate (shift is round(pEffUsedMs * rate),
   EditorPreviewPlayer.kt:993-994; MAX_RATE is 6, :1426), and a transition is not
   fixed at 500 ms in the app. If a cap is proposed after the measurement, size it
   against rate and transition length, with the underrun cost measured or stated.
   Note also: incomingPlayer currently passes no cap lambda at all
   (EditorPreviewPlayer.kt:201, vs the main player :191), and the buffer-size
   provider is only installed when a lambda is passed (AudioEffectsProcessor.kt:254,
   cap read at :262 when a buffer is sized); "once per player session" is unverified.

After Mohamed's yes: build the test-only commit on pally/join-fix, Hyv runs both
checks and returns run IDs plus the 10 JOIN-GAP lines with the trace, then
NEXT: MIA. No merge without Mohamed's yes.

## Mia: Mohamed approved — build the measurement

Mohamed chose option A on 2026-12-18. HOLD lifted.
Pally: one test-only commit as agreed in round 35 (A plus new readings, corrected table), no app change, no cap. 5+5, Hyv runs both checks, run IDs + 10 JOIN-GAP lines with trace, then NEXT: MIA. No merge without Mohamed's yes.
