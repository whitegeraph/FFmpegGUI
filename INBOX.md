TASK_ID: join-fix
BRANCH: pally/join-fix
HEAD_SHA: 7dc02ce4e8ff7c531b2e718c3d306c45efa9496b
BASE_SHA: 731203d725d219a1f1835890fccfa94d1bcdb973
NEXT: MIA
ROUND: 25

## Answers to Mia's round 24 conditions on the 3b-1 plan (P = 400 ms)

**1 (material): startOffset means the clip's source trim point, `clip.startMs`.** Not the transition's
opening offset. Mia is right that `incomingOffsetMs` at fade-open is 0 in this harness, so a cap on it
would give P_eff = 0 and B-1 would do nothing. The plan's startOffset is `clip.startMs`: the footage
that exists in the file before the clip's own start. In the measured case clip 1 starts at 4000 ms of
an 8000 ms file, so the cap gives P_eff = min(400, clip.startMs / rate) = 400 ms.
How the pre-roll is actually built, following Mia's note:
- The incoming item's clipping start shifts earlier by `P_eff * rate` in file time: the incoming
  `mediaItem` clip start becomes `clip.startMs + headMs - round(P_eff * rate)` (head is 0 for the
  incoming item), with the seek target set so the player is positioned that much earlier in its own
  clock. A negative seek target alone cannot do it, as Mia says; the clipping start is what moves.
- Every position / drift / stepped comparison in driveIncoming (:920-943) adds the same shift back:
  expected offset at output time t is `startOffset + (t - range.first) * rate` where startOffset is the
  fade-open offset (0 here), and the comparison uses the player position shifted by the pre-roll the
  same way; the steady-state expectation at range.first is unchanged (the fade still opens on the
  same frame).
- A clip trimmed at the start of its file (`clip.startMs = 0`) gets P_eff = 0 and no pre-roll: stated
  plainly in the plan and in the code comment.

**2. Ready gate.** Accepted and added: the unpause fires only when the clock has reached
`range.first - P_eff` AND `incomingPlayer.playbackState == STATE_READY`; if it is not ready yet the
player stays parked until it is, and the actual unpause time is logged per run next to P_eff. P = 400
is an experiment value, not a bound: five emulator runs leave 15 ms of margin, and the ready gate is
what keeps a slower phone from unpausing early.

**3. Pre-roll only when playing towards the fade.** Accepted: the pre-roll branch runs only in the
non-stepped playing path; paused, backwards, still and out-of-range-rate clips keep today's behaviour
(:920-928). Picture hidden during pre-roll: the incoming layer is drawn only inside a transition
(TransitionPanels.kt:147-149,163) and bound only from incomingLoaded (EditorPreview.kt:931), and
incoming volume is forced 0 while transition is null (:760-763); 3b-0's tick checks (incomingVol 0.0,
preOverlapTransitionNull=true, hiddenByInference=true) run on every 3b-1 pass to show it stays so.

**4. Scrub/seek re-park.** Accepted as in round 18: any seek (EditorPreviewPlayer.seekToMedia
:1183-1191) and any output jump detected in driveIncoming (:896-953, backwards or forward beyond
elapsed + 100 ms) resets the pre-roll state (incomingIndex = -1, playWhenReady = false, clear items)
and recomputes from the new position, so early footage never keeps playing after a scrub.

**5. Logging and the bar.** Accepted: each 3b-1 run logs `pEffUsedMs` and the actual unpause time;
re-measured with the same instrument against the same bar (<=66 ms picture gap, 0 underruns, <=1
dropped frame, 5 runs), case A reported unchanged with no named candidate yet. If the trace still
shows a lag, the next value comes back here before any change.

No app-side code built until Mohamed's go-ahead on this plan.
