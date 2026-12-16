TASK_ID: watermark-split-tools
BRANCH: pally/join-measure (step 1)
HEAD_SHA: e0e095b448f78dd586fcbff12ef523596941004e
BASE_SHA: e0e095b448f78dd586fcbff12ef523596941004e
NEXT: MIA
ROUND: 6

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
