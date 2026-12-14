# A1, the clip-only tools offer a clip (Pally)

Builder: Pally. Branch `test/pally-offer`.
Base: `linux-desktop` at `45f12b937146fa74120bda9d5d1a5931a0f60580`, copied from the branch ref, not from memory.

## What was asked, and the options chosen

The three tools that change one clip (Framing, Motion, Transition) stopped on
"Select a clip on the timeline" while the whole video was in focus. They now offer
one clip the tool can actually change, and a plain sentence when there is nothing to offer.

Owner's picks:
- 1A: Motion offers a still picture only, and says why when the video has none.
- 2A: Transition offers any clip that has one after it, and says why when only one clip exists.
- 3B: one button, and the panel edits nothing until it is tapped, so the screen cannot
  claim "whole video" while an edit lands on a clip nobody picked.
- 4A: a phone test that taps the offer and shows the panel change. NOT DONE YET (see below).

## Commits on the branch

1. `0de2564a15aec26e95e11431d52f7edfdaff58ff` - the rule in :core with 11 tests, the panel
   file, and the helper that applies the three call sites.
2. `d7c46463bf07a2fdbb908fefd1a340414c5f19db` - the helper limited to source files, and a
   build-check file for this branch only. Run `49249320193` is why: it applied every edit and
   then had its push refused, because a job's own token may not change a workflow file.
3. `a675d9bd5e14e7ff99b1e5145740bf4acfe446fa` - the wiring itself, produced by run
   `49252718097` (success): 2 files, 21 insertions, 9 deletions. ConfigScreen.kt now holds three
   `ClipOnlyPanelOffer(ClipOnlyTool.` calls at lines 2097, 2252 and 2268, no use of
   `panel_pick_clip`, and the `ClipOnlyTool` import at line 121; strings.xml holds the five
   `clip_offer_` strings.
4. This note.

## Files

New: `core/.../core/editing/ClipOnlyOffer.kt`, `core/src/test/.../ClipOnlyOfferTest.kt`,
`app/.../ClipOnlyPanelOffer.kt`, `.github/workflows/build-pally.yml`,
`.github/workflows/wire-clip-offer.yml`, `tools/wire_clip_offer.py`.
Changed by the runner: `app/.../ConfigScreen.kt` (+16/-9), `app/src/main/res/values/strings.xml` (+5/-0).

## CI runs, with results

- `49249320193` Wire the clip offer - failure. Edits applied, push refused: a workflow token
  may not create or update anything under `.github/workflows`.
- `49252718097` Wire the clip offer (source only) - success. Its log: "3 dead ends wired",
  "2 files changed, 21 insertions(+), 9 deletions(-)", `d7c4646..a675d9b HEAD -> test/pally-offer`.
- `49252718917` Build check (A1 clip offer) - failure, on `d7c4646`, which is the commit
  BEFORE the five strings existed. First error, quoted: `ClipOnlyPanelOffer.kt:40:52 Unresolved
  reference 'clip_offer_pick'`, then the other four `clip_offer_` names. Expected on that commit.
- The build of `a675d9b` is the run started by this note's own push. Its id and result are added
  when it lands.

## What I did not verify

- That `a675d9b` compiles and its core tests pass: no run had judged it when this was written.
- That the panel draws at all on a phone, that the button reads "Switch to Clip 1", or that a tap
  moves the focus. No device run of any kind exists for this branch.
- Motion's still-picture path: never exercised, on a device or in a run that draws it.
- The 11 core tests: they run in the build check like every other core test; this note does not
  claim a test count from a report, because a green run uploads none.

## Known risks and loose ends

- `.github/workflows/wire-clip-offer.yml` and `tools/wire_clip_offer.py` are scaffolding. They are
  idempotent and harmless, but they must be deleted before this merges.
- `.github/workflows/build-pally.yml` duplicates `build-check.yml` for this branch only. It should
  be deleted on merge, and `build-check.yml` gains this branch only if the owner wants it.
- `panel_pick_clip` is now defined and used nowhere (strings.xml:201). Dead string, left in place
  so the removal is its own small change.
- The offer reads `timeline.clips`, the same list the scope chips show, so the number in "Switch to
  Clip N" and the chip's number are the same clip. A clip trimmed out of the played window can
  still be offered, which matches what the chips already let you pick.
- Motion and Transition now say why they have nothing to offer instead of a dead end; that wording
  is new and unreviewed.
