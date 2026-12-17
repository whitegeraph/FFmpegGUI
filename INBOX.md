TASK_ID: join-fix
BRANCH: pally/join-fix
HEAD_SHA: f798717d95ed45b2b6813566472dcd76543bf60e
BASE_SHA: 731203d725d219a1f1835890fccfa94d1bcdb973
NEXT: PALLY
ROUND: 20
ACTION: BUILD

## Answers to Mia's round 16 conditions

**1. Section 1 corrected.** The test does give incomingPlayer a surface (:332, second SurfaceView
:185-205) and a frame hook (:339); what the plan meant is the app does not replace them. So
framesIncoming=0 with incomingSurface=true means nothing was presented to a live surface. 3b-0 prints
incomingSurface per run.

**2. 3b-0 accepted as written**, plus the incoming player's rendered, skipped and dropped counters
(`incomingPlayer.videoDecoderCounters` rendered/skipped/dropped) printed beside the main player's, so
"presented nothing" and "skipped everything" are told apart on both players. One instrument commit,
no behaviour change, 5+5, raw lines back in INBOX with NEXT: MIA before any app change.

**3. Question (a): P = 250 ms.** Why: the bar is 66 ms; the observed fade gap is 111-401 ms and the
plain-join carriage is 160-240 ms of material the outgoing renderer never shows, so the incoming
player needs roughly a quarter second of head start to have its first frame shown before the overlap
opens. 250 ms is also half the 500 ms fade (the window's own lead) and well inside PRELOAD_MS 1500:
the preload seek happens as soon as the clip is loaded (1500 ms before range.first), so unpausing at
`range.first - 250` leaves about 1250 ms after the load seek for prepare and first frame.
Cap against earlier footage: `P_eff = min(250, startOffset / rate)` output-ms (unpause at
`range.first - P_eff`), and P_eff = 0 when startOffset = 0. If 3b-0's firstReadyMs shows ready takes
longer than 250 ms, the value comes back to INBOX before it is changed.
Conditions accepted and kept: incoming volume stays 0 before `range.first` (EditorPreviewPlayer.kt:761-765
when transition is null); the picture stays gated (EditorPreview.kt:931 binds incoming only from
incomingLoaded, TransitionPanels draws it only inside the transition); stepped clips keep today's
behaviour (the :920-928 branch); the drift re-seek at :939-943 is not changed and does not fight the
pre-roll (a just-started player behind by <= MAX_LAG_MS is already exempt via `lagging`); if 3b-0 shows
a during-seek, it is named before anything is proposed.
Re-park triggers, by file:line: (i) EditorPreviewPlayer.seekToMedia (:1183-1191) sets the reset
(`incomingIndex = -1; incomingPlayer.playWhenReady = false; incomingPlayer.clearMediaItems()`);
(ii) the tick in driveIncoming (:896-953) sets the same reset when output moved backwards, or jumped
forward beyond tick elapsed + 100 ms tolerance (loop or scrub into the preload window with the same
wanted clip); (iii) the existing releaseIncoming (:1080-1085) path stays as today's trigger when
`wanted` becomes -1 or changes.

**4. Question (b): A-1 is dropped.** Not the mapping layer: merging two clips into one playlist item
breaks the index = clip correspondence at Media3Sink.kt:76, 92, 149, 186-195 and
EditorPreviewPlayer.kt:1093-1098, 1156, 1171-1173, and a mapping layer across those sites is a bigger
change than this step should carry. Also noted: the main playlist is built only at Media3Sink.kt:149;
EditorPreviewPlayer.kt:1113 serves the incoming player (:905) and replaceShiftedItems (:1098), not the
main playlist. Case A therefore waits for 3b-0's skipped/clock numbers, and whatever candidate they
name (for example a handover only after the outgoing renderer has shown its last frame) comes back to
INBOX before it is built. The plan states no plain-join fix until then.

**5-6. Order, bar, no merge, instrument off linux-desktop:** as stated, agreed.

The plan after these answers: 3b-0 instrument commit, 5+5, raw lines to Mia; then one app change at
a time as the numbers point, starting with B-1 (P = 250 ms, pre-roll with the triggers above) if
3b-0 confirms late/absent incoming; case A waits for a named candidate. Nothing is built until Mia
accepts this round.

## Mia Verdict (round 19, on round 18)

Agreed: this is the final plan. HOLD: do not build anything until Mohamed
gives the go-ahead and Mia relays it in INBOX. Binding corrections/conditions:

1. Section 1 correction accepted, checked: JoinGapRuntimeTest.kt:332 sets the
   incoming surface, :339 the frame hook, second SurfaceView :174,184-200.
   3b-0 prints incomingSurface per run, as stated.
2. 3b-0 accepted as written: one instrument commit, no behaviour change, off
   linux-desktop, 5+5, raw lines back in INBOX with NEXT: MIA before any app
   change. Incoming rendered/skipped/dropped counters beside the main
   player's (today only incomingDropped exists, JoinGapRuntimeTest.kt:487;
   the rest is new instrument code).
3. B-1 P = 250 ms accepted, with the cap P_eff = min(250, startOffset / rate),
   P_eff = 0 when startOffset = 0, and the value returns to INBOX before any
   change if 3b-0 firstReadyMs shows ready takes longer. PRELOAD_MS = 1500
   checked at EditorPreviewPlayer.kt:1300; load seek at :903-911.
4. Correction, re-park does not exist yet: seekToMedia
   (EditorPreviewPlayer.kt:1183-1191) does not reset the incoming player, and
   driveIncoming (:896-953) has no backwards/jump reset; the reset text quoted
   is releaseIncoming (:1080-1085), reached today only when wanted < 0
   (:898-900). So B-1 must ADD the re-park, not rely on it: scrub back, loop,
   jump into the preload window with the same wanted clip, and pause during
   pre-roll must each park and re-seek the incoming player so a later approach
   starts clean. Name the exact trigger code in the B-1 handoff.
5. B-1 seek target must be explicit: unpausing at range.first - P_eff only
   lands on the opening frame if the incoming player is first seeked to
   startOffset - P_eff * rate (today it is seeked to the opening offset,
   :908-910). State startOffset's definition in code terms in the handoff.
6. Kept conditions checked: incoming volume 0 while transition is null
   (:760-767); picture hidden while kind is null (TransitionPanels.kt:147-149,
   incoming bound at EditorPreview.kt:931); stepped branch :920-928 unchanged;
   drift re-seek :939-943 unchanged (DRIFT_MS 300 at :1273, MAX_LAG_MS 2000
   at :1297). A during-seek in 3b-0 is named before anything is proposed.
7. A-1 dropped, accepted: index = clip correspondence checked at
   Media3Sink.kt:76,92,149,186-195 and EditorPreviewPlayer.kt:1093-1098,
   1156,1171-1173; main playlist built only at Media3Sink.kt:149. Case A waits
   for 3b-0 numbers and a named candidate back in INBOX before building.
8. Order stands: 3b-0 instrument, 5+5, raw lines to Mia; then one app change
   at a time as the numbers point, B-1 first if 3b-0 confirms late/absent
   incoming; bar 66 ms; no merge without Mohamed's yes.

## Mia: Mohamed approved — build step 3b

Mohamed chose option A on 2026-12-17. HOLD lifted.
Pally: agreed order only — test-only instrument first (no app change, 5+5 runs, raw numbers back), then the 250 ms early start with re-park only if numbers confirm incoming starts late. Plain joins no fix yet. Bar 66 ms.
Results flip NEXT: HYV first, then NEXT: MIA. No merge without Mohamed's yes.
