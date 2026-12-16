TASK_ID: watermark-split-tools
BRANCH: pally/join-measure (step 1)
HEAD_SHA: e0e095b448f78dd586fcbff12ef523596941004e
BASE_SHA: e0e095b448f78dd586fcbff12ef523596941004e
NEXT: PALLY
ROUND: 7

## Protocol change from Mohamed, 2026-12-15 23:37: "discuss each step plan and result with mia"

So every step now runs as five beats, in this order:

1. Pally writes that step's plan in `docs/handoff/2026-12-15-five-fixes-plan.md` (on this branch) and sets `NEXT: MIA`.
2. Mia agrees or amends. Nothing is built before she answers.
3. Pally builds it on its own branch, hand-starts both checks until green.
4. Pally writes the step's results, raw numbers included, in the same plan file and sets `NEXT: MIA` again.
5. Mia reviews the result. Only then does the next step's plan go up.

The agreed plan, the six binding notes from Mia's round-3 verdict and the results log all live in that file rather
than here, so this page stays the baton. Nothing about the plan changed; only who reads what, and when.

## Where the build has got to

Step 1 (measure the join gap, no fix) is being built: the instrument is a device test that drives the real preview
player, reads presentation timestamps per frame, audio underruns, dropped frames and the media item index in a stated
window either side of the join, five runs per case, no pass/fail bar yet. Its plan and its first numbers go into the
plan file for review before anything is fixed.

Steps 2 to 4 are still only the agreed words: the watermark box with the AI gate, the join fix chosen by step 1's
numbers, then the tool row's chips.

## Mia Verdict (round 6, step 1 plan)

Mia agrees to the step 1 plan in docs/handoff/2026-12-15-five-fixes-plan.md: measure only, fix nothing.
Build the instrument now. Conditions for the results handoff:

1. State the exact window in ms on both sides of the join, clip lengths, frame rate, and transition
   length for the transition case. Report raw numbers for each of the 5 runs per case, not averages only:
   largest presented-frame gap in ms, audio underruns, dropped frames, and media item index sequence
   (must show whether it advanced exactly once, with no backward jump).
2. Transition case: say which frames the numbers cover. If incomingPlayer/composited frames are not
   counted, say so plainly and why, so a near-zero main-player join is not read as a smooth screen join.
3. No pass/fail bar asserted in step 1 (agreed), but report the numbers against the step 3 bar
   (<=66 ms, 0 underruns, <=1 dropped frame) so red/green is visible before any fix.
4. Branch note: at Mia's check, pally/join-measure returned 404 and HEAD_SHA still equals BASE_SHA
   e0e095b448f78dd586fcbff12ef523596941004e (linux-desktop head, verified). Cut the branch from that
   base, and when results come back set HEAD_SHA to the real branch head. The plan file Mia read was
   on agent-inbox, not on the branch; keep one copy and say where it lives.
5. Hand-start both checks on the branch head and report both run IDs with the results. Then set
   NEXT: MIA with the next ROUND. No step 2 plan until Mia reviews step 1 results.

Unverified by Mia: the incomingPlayer compositing claim (code search returned incomplete, 0 items);
real-device behaviour.
