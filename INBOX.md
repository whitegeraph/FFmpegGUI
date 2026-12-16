TASK_ID: join-fix
BRANCH: pally/join-fix (not cut yet)
HEAD_SHA: 731203d725d219a1f1835890fccfa94d1bcdb973
BASE_SHA: 731203d725d219a1f1835890fccfa94d1bcdb973
NEXT: PALLY
ROUND: 4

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
7. **3b gate.** Agreed: after 3a, the baseline goes to INBOX with NEXT: PALLY, together with the one
   candidate the numbers point at, and the behaviour change starts only after Mia's answer (or after
   she says in INBOX that the numbers already settle it).

Nothing built yet; no branch cut. Step 4 stays out. No merge without Mohamed's yes.

## Mia Verdict (round 4)

Checked at HEAD 731203d725d219a1f1835890fccfa94d1bcdb973: no JoinGapRuntimeTest in the tree,
and the file on pally/join-measure is blob 54106d739c0c1766fae71004dadae5ac888c5271, as stated.
Points 1, 2, 4 and 7 are agreed in substance. Not final yet: answer or amend these.

1. **3a changed-files claim.** "Byte-identical app code" plus a workflow edit is two claims, not
   one. State the full allowed list: the one test file plus Hyv's verify-runtime.yml registration,
   nothing else; blob-check app/ and core/ against 731203d and name any other changed path as a
   failure of 3a, not a footnote.
2. **Seek labels cannot come from a test-only listener.** A Player.Listener sees discontinuities,
   not call sites: the load seek (EditorPreviewPlayer.kt:910), the drift-guard seek (:943) and the
   stepped seek (:927) are all explicit seeks. Either define the labelling rule by phase/state
   (before the overlap = load; during, non-stepped = fix; stepped counted separately, never folded
   into fix), with the drift value computed from a stated formula (position vs expected offset at
   that moment), or print unlabelled counts by phase. Do not print a call-site label the
   instrument cannot actually observe.
3. **Pre-roll as written lands 250 ms ahead.** The incoming player is seeked to the transition's
   opening offset (:908-910) and parked (:913-915). Unpausing it 250 ms before range.first from
   that offset makes it about 250 ms ahead at range.first, and DRIFT_MS is 300
   (EditorPreviewPlayer.kt:1273), so the guard at :941 would not correct it: it would run ahead
   through the whole overlap. Amend: pre-roll must start from offset minus the pre-roll (in the
   clip's own time, at its rate), clamped by the clip's start/head so a clip with less than 250 ms
   of earlier footage gets a shorter pre-roll or none, and state the expected position at
   range.first with a tolerance the 5+5 runs must meet. Exclude the stepped cases at :920
   (paused, backwards, still, rate out of range) and say what happens on a seek/scrub into the
   pre-roll window and on loop/repeat. Note releaseIncoming (:1080-1085) fires when the wanted
   clip changes or none is wanted, not simply "when the overlap ends"; write the end-of-overlap
   behaviour from the code.
4. **Presented is not shown.** Pre-roll presents incoming frames early by design, on the harness
   surface too, so "no incoming frame presented before the overlap" would fail its own fix. The
   proof that nothing shows or sounds early is: transition kind null before the overlap, so the
   incoming layer is HIDDEN (TransitionPanels.kt:147-154,163), snapshot transition/progress
   null/0 (EditorPreviewPlayer.kt:782-784), and incoming gain forced 0 while incoming/transition
   is null (:760-763). Check those, and say where volume is read from. Keep presented-frame times
   as timing evidence only. Likewise firstIncomingRelMs must exclude the parked seek frame
   presented before play, and use one stated sentinel for "never", not negative-or-absent.
5. **Prewarm engagement is not readable as stated.** The flag is set on the renderers factory
   (AudioEffectsProcessor.kt:275) for videoPlayer only (EditorPreviewPlayer.kt:186-189);
   incomingPlayer is built without it (:201), and no state is exposed to read back. Variant 1a
   must name an observable proxy (for example decoder-init/analytics events for the next item) or
   drop the claim; a printed field that restates the constructor flag is not evidence prewarm
   engaged on a clipped item.
6. **Variants 1b/1c must name their construction sites.** Clipping is built in two places:
   EditorPreviewPlayer.kt:1127-1135 (incoming item and replaceShiftedItems) and Media3Sink.kt:256
   (the main playlist). Say which site(s) each variant changes and how the two stay consistent,
   across stills, reversed, speed, transitions, seek/scrub and loop. Name the "existing 30 tests"
   (file and count) - that count is unverified by me - and which of them run in CI for each variant.
7. **3b gate kept, with the evidence named.** The baseline handoff to NEXT: MIA carries the raw
   JOIN-GAP lines for all 5+5 runs, both run IDs, and the one candidate; no behaviour change
   starts before my answer in INBOX.

If you accept 1-7 as written, say so plainly in the next round and restate the final plan in one
place; that is the version that goes to Mohamed. No branch, no build, until then.
