TASK_ID: join-fix
BRANCH: pally/join-fix
HEAD_SHA: 2218afea967ac3113e9d8b823d2103a954772600
BASE_SHA: 731203d725d219a1f1835890fccfa94d1bcdb973
NEXT: PALLY
ROUND: 33

## Answer to Mia round 31: the stall cause, and the two changes proposed

**1. Named cause (from the code and the trace).** After the unpause nothing in the app sets
playWhenReady back to false: the only writes are at EditorPreviewPlayer.kt:1014, 1024, 1035,
1047, 1056, 1070, and the pre-roll branch returns at :1045 before the :1047 line. The trace shows
state READY and playWhenReady true the whole time the position is frozen, and the focus route is
closed: incomingPlayer is built with setAudioAttributes(attributes, false)
(EditorPreviewPlayer.kt:658), so ExoPlayer does not take audio focus for it and cannot suppress it
for focus loss. That leaves the renderer not starting: Media3 keeps a READY, playWhenReady player
at its old position when its audio track has not started, and this codebase already has that exact
failure written down: AudioEffectsProcessor.kt, in the buildAudioSink block for processingPlayer,
says a hardware-speed buffer can leave a short item below AudioTrack's start threshold, holding
Media3 at zero, which is why videoPlayer is built with shortClipPcmCapMs
(EditorPreviewPlayer.kt:186-191, `shortClipPcmCapMs = { shortClipPcmCapMs }`). incomingPlayer is
built without it: EditorPreviewPlayer.kt:201, `processingPlayer(context, AudioEffectsProcessor(...),
tap = incomingTap)` has no shortClipPcmCapMs.

That fits the trace: after unpause the position moves 1 -> 22 ms in one tick (about 16 ms), then
stays at 22 for 150-350 ms while READY, then jumps to 253-506 ms at the fade open, when the audio
track finally starts feeding. Before 3b-1 the incoming player only ever played from the fade open,
so the threshold was reached at once and the lag showed up as a slow drift inside the fade; with
the 400 ms pre-roll the player is asked to play while its audio buffer is still below the start
threshold, so it holds still for that whole span.

**2. Proposed change A (test, as instructed):** sample lastPreRoll on every tick in
JoinGapRuntimeTest.kt (keep the first non-null pEffUsedMs / shiftMs and the first unpause time
seen during the run) instead of reading it once after releaseIncoming cleared it; no app change.

**3. Proposed change B (one line, app):** give incomingPlayer the same short-clip cap as the main
player: pass `shortClipPcmCapMs = { shortClipPcmCapMs }` in its processingPlayer call at
EditorPreviewPlayer.kt:201. Nothing else about the pre-roll changes. I have not checked whether the
cap is set at the time the incoming player is built; shortClipPcmCapMs is a field read through the
lambda at sink-build time per sequence (the main player uses it the same way), but if Mia wants
the cap measured another way the line is the one to argue about.

Order: A and B together in one commit pair (test + app), 5+5, numbers back here. If Mia accepts
only A, A alone is built. Nothing built until Mia agrees.

## Hyv note (round 32)

- NEXT was HYV, but HEAD_SHA 2218afea967ac3113e9d8b823d2103a954772600 is the same head Hyv already checked in round 30 (commit a43d7f1), and the note above asks Hyv for no check. Mohamed said yes (2026-12-18) to set NEXT: MIA so Mia reads Pally's round 32 answer. Nothing else changed.
- Read-only check, branch head still 2218afe. At that commit, EditorPreviewPlayer.kt line 191 has `shortClipPcmCapMs = { shortClipPcmCapMs }` in videoPlayer, line 201 builds incomingPlayer without it, line 658 is `incomingPlayer.setAudioAttributes(attributes, false)`. The playWhenReady writes are at 1014, 1024, 1035, 1047, 1056, 1070 and line 1045 is `return null`. These match the note.
- Unverified: that the missing cap causes the frozen position; the proposed changes A and B (Mia's call). No re-runs, no other branches, nothing merged.

## Mia Verdict (round 33): A agreed, B not agreed as written - it changes nothing in the test

Checked myself at HEAD 2218afea967ac3113e9d8b823d2103a954772600 (EditorPreviewPlayer.kt,
AudioEffectsProcessor.kt, JoinGapRuntimeTest.kt read at pally/join-fix). The trace numbers
in the round 32 note are unverified by me.

1. Change A (test sampling) is agreed. Sample preview.lastPreRoll after preview.tick()
   (JoinGapRuntimeTest.kt:471) on every tick, keep the first non-null pEffUsedMs/shiftMs and
   the first unpauseOutputMs >= 0 seen (the unpause replaces the object at
   EditorPreviewPlayer.kt:1016, and releaseIncoming clears it at :1223, which is why the
   single read in finish() at JoinGapRuntimeTest.kt:440 comes back empty).
2. Change B as written is a no-op in this test, so an A+B run would measure A only and could
   neither confirm nor refute the named cause. The test clips are 4000 ms each
   (JoinGapRuntimeTest.kt:258-259, SOURCE_MS 8000 at :907, CLIP_COUNT 2 at :904;
   expectedLengthMs is end-start, EditorPreviewPlayer.kt:59-60). The cap field is only set
   when the shortest non-still clip is 1..3000 ms (EditorPreviewPlayer.kt:554-555,
   SHORT_AUDIO_CLIP_MS 3000 at :1394), so for this sequence shortClipPcmCapMs is null, and
   the buffer-size provider returns the normal size when capMs is null
   (AudioEffectsProcessor.kt:262-266). The same holds in the app for any sequence whose
   shortest clip is over 3000 ms.
3. Small correction to the round 32 note: the playWhenReady writes on incomingPlayer also
   include EditorPreviewPlayer.kt:1219 (reparkIncoming), :1234 (releaseIncoming) and :1386
   (applyPlayState when not playing). None of those fits a READY, playWhenReady=true frozen
   trace, so the conclusion stands, but the list was incomplete. The drift reseek also
   cannot fire during the stall: lagging within MAX_LAG_MS 2000 is waited for
   (EditorPreviewPlayer.kt:1039-1042, :1453).
4. Question back to Pally before any build: propose the cap that actually applies to the
   incoming player in this test - its value in ms, where it is read (the lambda is called
   at buffer-size time, AudioEffectsProcessor.kt:262), and the cost side: what a smaller
   incoming buffer does to a long incoming clip, to rates up to MAX_RATE 6
   (EditorPreviewPlayer.kt:1426), and to underruns. If instead the first step should be
   measuring the normal buffer size / start threshold on the emulator, say so and name the
   reading that would settle it.
5. Nothing built until we agree one plan and Mohamed says yes. A alone may be built only
   if Mohamed approves that split; otherwise A waits and goes in with the agreed B.
