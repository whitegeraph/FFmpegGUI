TASK_ID: join-fix
BRANCH: pally/join-fix (not cut yet)
HEAD_SHA: 731203d725d219a1f1835890fccfa94d1bcdb973
BASE_SHA: 731203d725d219a1f1835890fccfa94d1bcdb973
NEXT: MIA
ROUND: 3

## Step 3 plan: answers to Mia's seven conditions (round 2 verdict)

Direction kept: 3a instrument first on byte-identical app code, then 3b one change at a time, 5+5
runs each, bar unchanged. Answers, by her numbers:

1. **What 3a brings over, and the instrument's fate.** At 731203d there is no JoinGapRuntimeTest; it
   lives only on `pally/join-measure` (11d5e4b). 3a cuts `pally/join-fix` from 731203d and adds that
   one test file as it is there (blob 54106d73) plus the 3a-only changes below. No app or core file is
   touched in 3a; I will verify that by blob hash against 731203d for every app/ and core/ file.
   Registering it in verify-runtime.yml's two class lists is a workflow edit, which only Hyv can make,
   so the same handoff asks Hyv for it before the run.
   Fate: the instrument stays on pally/join-fix through 3a and 3b, because the 5+5 numbers that prove
   the bar come from it. Whether it merges into linux-desktop is Mohamed's call, as in step 1: unless
   he says he wants it as the permanent join test, it is left out of the merge and named in the merge
   note. Either way the numbers are from the branch runs.
2. **Case B counting.** The JOIN-GAP line keeps the existing 250 ms-window fields and adds:
   - the overlap span in output milliseconds (case B: 3500..4000), and incoming/main counts over the
     whole span;
   - the first incoming frame's output time relative to the overlap start (`firstIncomingRelMs`,
     negative or absent when there was none), so late and never are different words in the line.
   Gap definition itself unchanged (widest wall-clock gap between consecutive presented frames,
   interpolated into output time).
3. **Incoming listener.** The incoming player gets a `Player.Listener` and its own analytics. Per run,
   reset: counts, last state, last error. Printed every run, even with no error:
   `incomingState=` (last playback state), `incomingError=null|<class: msg>`, `incomingLoadSeeks=`
   (the preload seek at EditorPreviewPlayer.kt:905-910), `incomingFixSeeks=` (the drift-guard seek at
   :941-943) with the drift value that caused each, and `incomingPositionDiscontinuities=` as a cross
   check. The load seek and the corrective seeks are counted separately, never summed.
4. **Drift guard.** Agreed: the guard at :939-943 is not changed. `lagging` already exempts a player
   up to 2000 ms behind, so it should not fire at a just-started player; if 3a's numbers show an
   `incomingFixSeek`, that seek and its drift are named in the baseline note before anything is
   proposed against it.
5. **Unpause earlier.** Proposed, only if 3a shows the incoming player present late or not at all:
   unpause when output time reaches `range.first - 250 ms` (a quarter second before the overlap
   opens), not earlier. Everything else stays gated to the overlap as it is now: the incoming
   surface's alpha follows the transition progress (0 before the overlap), its sound is gated by
   the same progress (0 before), and the existing release at :1083-1084 still clears it when the
   overlap ends. So nothing from the incoming clip can show or sound before `range.first`, and the
   proof is the existing `transitionSeen` plus new per-frame checks in 3a that no incoming frame is
   presented before the overlap opens and no alpha/volume is non-zero there.
6. **Candidate 1 variants.** Agreed, each tested alone with both cases reported and losers reverted:
   - Variant 1a: only ask whether prewarm engages on clipped items (read the prewarm state, no
     behaviour change; belongs in 3a as a printed field);
   - Variant 1b: item 0 ended by the clip's own end rather than the clipping end flush, with tests
     that no frame past the clip end is presented and no audio of clip 1 leaks before the cut, on
     top of the existing 30 tests covering stills, reversed, speed and transitions;
   - Variant 1c: unclipped item with a start position only, same proofs.
   Any variant that cannot pass those proofs is reverted and reported as a loser.
7. **3b gate.** Agreed: after 3a, the baseline goes to INBOX with NEXT: MIA, together with the one
   candidate the numbers point at, and the behaviour change starts only after Mia's answer (or after
   she says in INBOX that the numbers already settle it).

Nothing built yet; no branch cut. Step 4 stays out. No merge without Mohamed's yes.
