# The five fixes: agreed plan, binding notes, and the results of each step

Agreed with Mia on 2026-12-15 (her round-3 verdict). Owner approved the build. Kept here rather than in INBOX.md so
this file can grow while INBOX.md stays the baton.

Base for every step: `linux-desktop` at `e0e095b448f78dd586fcbff12ef523596941004e` unless a step says otherwise.

## The protocol, from the owner's message of 2026-12-15 23:37

Each step is: plan here, Mia agrees, build, results here with raw numbers, Mia reviews, then the next step. Nothing is
built before Mia has answered the plan for that step.

## Results log

| Step | What | Head | Build check | Runtime | Numbers | Mia |
|---|---|---|---|---|---|---|
| 1 | join-gap instrument | pally/join-measure 11d5e4b | 49763674416 success | 49763678516 success, OK (30 tests) | see below | accepted as measurement; no merge |
| 2 | watermark box + AI gate | merged into linux-desktop as 731203d | 49808182997 success | 49808190493 success, OK (30 tests) | n/a | merged 06:52 after three fixes |
| 3 | join fix | plan in INBOX round 1, NEXT: MIA | | | | awaiting review |
| 4 | tool row chips | not started | | | | |

## Step 1 results (measurement only)

Instrument: `JoinGapRuntimeTest` on `pally/join-measure`, registered by Hyv, run 49763678516 emulator job green
with "OK (30 tests)". Ten runs, 250 ms window either side of the join, presentation timestamps before the surface.

| Case | Run 1 | Run 2 | Run 3 | Run 4 | Run 5 | Underruns | Dropped |
|---|---|---|---|---|---|---|---|
| A, no trim | 206.7 | 243.3 | 212.4 | 225.9 | 221.4 | 0 | 0 |
| B, 500 ms fade | 252.8 | 309.8 | 319.9 | 292.8 | 321.1 | 0 | 0 |

Largest picture gap in ms; bar is 66 ms. Sound passes in every run; picture fails in every run.

Caveats on record: emulator only; widest sample spacing reached 156.0 ms in one run; case B reports
framesIncoming=0 every run; the bar is applied by Mia and Pally, not by the test.

## Step 2 results: the watermark box and the AI gate (merged)

Branch `pally/watermark-gate` (three commits 21224ef, fd42702, 6ccbd81; eight files) merged into linux-desktop as
`731203d725d219a1f1835890fccfa94d1bcdb973` at 06:52 on 2026-12-16 after Mia's merge-after-fixes verdict.

Final runs on 6ccbd81: build check 49808182997 success; runtime 49808190493 success, emulator "OK (30 tests)".
Mia's three fixes applied: commit only a moved drag; one AI rule for bar and panel; two stale comments.
Coverage gaps left on record: zoom/counter-scale, AI gate, Adjust round trip, studio layout bar, export-untouched proof.

## Step 3: the join fix

Plan in INBOX round 1 (NEXT: MIA). Summary: 3a fixes the instrument (incoming listener, span count,
incoming seek count, CLOCK lines) and re-measures unchanged code; 3b fixes the main player's item
boundary (prewarm on clipped items?) and the incoming player's silence in the transition case.
Corrective seek hypothesis ruled out: seeks=1 in all ten runs, the clock adopts a lagging engine up to 2000 ms.

## Step 4: the tool row, grouped last

Chips inside each scope list, empty groups hidden, no truncation at the smallest supported width.
English only; the app has no translations.
