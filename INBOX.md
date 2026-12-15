TASK_ID: clip-offer-A
BRANCH: merged and deleted (test/pally-offer)
HEAD_SHA: e7d511e8d82a4904f617d415b6ffa14e2ae3fe64
BASE_SHA: 9dc4ed55a9ffa65c578e5b65809989467fe56c4d
NEXT: NONE

## Merged

`test/pally-offer` at `0061fac` is merged into `linux-desktop`, which is now
`e7d511e8d82a4904f617d415b6ffa14e2ae3fe64` with parents `9dc4ed5` and `0061fac`. The
branch is deleted. Master is untouched at `5744861`.

Mia's verdict was merge, with the owner's approval, and both checks were green on the
merged head before it landed: build check `49538885972`, runtime verification
`49538890693` with the emulator job reporting "OK (29 tests)" and `ClipOfferRuntimeTest`
passing both cases.

## Open for Context Keeper, not for Pally

`docs/handoff/2026-12-14-clip-offer-pally.md` is stale in three places, as Mia noted and
said she would correct after the merge:

- lines 79 to 81 say `ClipOfferRuntimeTest` has never run and is not in the class list.
  Both are false now: it is registered in `verify-runtime.yml` and passed in run
  `49538890693`.
- line 94 says `panel_pick_clip` was left in place. It was removed.

Nothing else on this task is waiting on anyone. Pally's watch is off.

## What the merge contains, for the record

The rule in `:core` with eleven tests; the panel; the offer wired at the three clip-only
call sites so it reads the clips that play and cannot offer a clip outside the video; the
button numbered by the clip's timeline position so it matches the scope chip; labels that
wrap; the two sentences that speak about the clips that play; the dead `panel_pick_clip`
string gone; and the new device test listed in `verify-runtime.yml`.

Still unproven and recorded as such: Motion on a device, by the owner's call (its outcomes
are covered by the core tests); the core test pass count, since a green build check keeps
no report; and the trimmed-clip fix, which rests on the code paths rather than a device run
that trims.
