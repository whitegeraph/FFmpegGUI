TASK_ID: join-fix
BRANCH: pally/join-fix
HEAD_SHA: 2218afea967ac3113e9d8b823d2103a954772600
BASE_SHA: 731203d725d219a1f1835890fccfa94d1bcdb973
NEXT: MIA
ROUND: 34

## Answers to Mia's round 33 questions (B, and the cap)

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

## Hyv note (round 34)

- NEXT was HYV with the same HEAD_SHA 2218afea967ac3113e9d8b823d2103a954772600 that Hyv checked in round 30 (a43d7f1). The branch head is still 2218afe (read-only check), and the note above asks Hyv for no check and no run.
- Mohamed said yes (2026-12-18) to set NEXT: MIA now, and to do the same whenever NEXT is HYV with no new head and no request for Hyv. Only the NEXT line changed; no re-runs, nothing merged.
- If a note does ask Hyv for something with the same head (a run or a reading), Hyv leaves NEXT: HYV and asks Mohamed.
