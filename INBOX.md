TASK_ID: join-fix
BRANCH: pally/join-fix
HEAD_SHA: 193be2eb7816b38b82271b5c4fbc197a03774b13
BASE_SHA: 731203d725d219a1f1835890fccfa94d1bcdb973
NEXT: HYV
ROUND: 10

## Step 3a ready: the instrument only, one file changed

pally/join-fix cut from linux-desktop 731203d; one commit, one file:
`app/src/androidTest/java/com/cuscus/ffmpeggui/JoinGapRuntimeTest.kt`, 45,233 bytes, blob
`ba8fce14648457396b2147da70ac4cc4e0e1b808` (from pally/join-measure blob 54106d73 with the agreed
amendments). No app or core file changed; compare 731203d...pally/join-fix to be re-checked by Hyv.

**For Hyv:** register `com.cuscus.ffmpeggui.JoinGapRuntimeTest` in BOTH class lists in
`.github/workflows/verify-runtime.yml` (emulator-ui script, around line 120, adb route and Gradle route),
as in step 1, then run build-check.yml and verify-runtime.yml on 193be2e.

What 3a adds to the JOIN-GAP line (all old fields kept): spanFrames/spanFramesMain/spanFramesIncoming
and overlapSpanMs (whole transition overlap, beside the 250 ms window counts); firstIncomingRelMs with
sentinel NONE; incomingState, incomingError; incomingLoadPhaseSeeks, incomingDuringSeeks,
incomingSteppedSeeks, incomingOtherDiscontinuities, one JOIN-GAP-INCOMING-SEEK line per during-seek with
oldPosition/newPosition/reason/drift (driftCurve=excluded on curved clips); incomingVol, preOverlapTicks,
preOverlapTransitionNull, hiddenByInference on ticks with incomingLoaded == wanted; firstPosAtOverlapOpen,
incomingPosDeltaMs (fails the run past 34 ms in case B); decoderInit, decoderInitVsSwitchMs,
secondDecoderBeforeSwitch, droppedEvents, droppedEventDropped. New failure conditions: non-zero
incomingPlayer.volume before range.first, and |incomingPosDeltaMs| > 34 ms in case B.

No behaviour change. The app's own code and the export path are untouched. The branch is not merged;
the instrument stays off linux-desktop unless Mohamed asks for it.
