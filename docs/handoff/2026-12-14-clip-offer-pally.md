# A1, the clip-only tools offer a clip (Pally)

Builder: Pally. Branch `test/pally-offer` (deleted after the merge).
Brought onto `linux-desktop` `9dc4ed55a9ffa65c578e5b65809989467fe56c4d` on 2026-12-15.
Merged into `linux-desktop` on 2026-12-15 at `0061fac3c6b2a4894c9ac8660006f527a0ac17da`;
merge commit `e7d511e8d82a4904f617d415b6ffa14e2ae3fe64`. Corrected by Mia after the merge.
Originally cut from `linux-desktop` at `45f12b937146fa74120bda9d5d1a5931a0f60580`.

## What was asked, and the options chosen

The three tools that change one clip (Framing, Motion, Transition) stopped on
"Select a clip on the timeline" while the whole video was in focus. They now offer
one clip the tool can actually change, and a plain sentence when there is nothing to offer.

Owner's picks:
- 1A: Motion offers a still picture only, and says why when the video has none.
- 2A: Transition offers any clip that has one after it, and says why when only one clip exists.
- 3B: one button, and the panel edits nothing until it is tapped, so the screen cannot
  claim "whole video" while an edit lands on a clip nobody picked.
- 4A: a phone test that taps the offer and shows the panel change.

## Commits on the branch, in order

1. `0de2564a15aec26e95e11431d52f7edfdaff58ff` - the rule in :core with 11 tests and the panel file.
2. `d7c46463bf07a2fdbb908fefd1a340414c5f19db` - the helper limited to source files, plus a
   build-check file for this branch only. Run `49249320193` is why: it applied every edit and then
   had its push refused, because a job's own token may not change a workflow file.
3. `a675d9bd5e14e7ff99b1e5145740bf4acfe446fa` - the wiring, from run `49252718097` (success):
   2 files, 21 insertions, 9 deletions. Three `ClipOnlyPanelOffer(ClipOnlyTool.` calls at
   ConfigScreen.kt 2097, 2252 and 2268; the `ClipOnlyTool` import at line 121; five
   `clip_offer_` strings in strings.xml.
4. This note, then a report-on-green tweak, then the three scaffolding files removed in
   `19a49ed5e2dffd23d2f642ed0e3200bd44c7624e`.
5. `f6542a5ff20ae4f64b7e525502494561b4f8a060` - 2026-12-15, the branch brought onto linux-desktop
   `9dc4ed5`. Four commits had landed there since the branch was cut, all in documents plus one
   deleted workflow, and neither file this branch edits had moved since `45f12b9`, so nothing was
   stale (rule 6).
6. `1dc06daa0a3aadfce8a9de2afe8ed1752aa96652` - the defect below, fixed in the panel.
7. `e734d6c43ad873cef3eb922562cfef08f161d167` - the 4A device test.
8. `92251b38310d5cff971c472618bec1efc1a6acb2` - the three call sites pass both lists. Until this
   commit the branch did not compile: step 6 added a required parameter.

## The defect found on 2026-12-15, and why it was not cosmetic

With the whole video trimmed, the clips that play and the timeline's clips hold the same
clips in the same order, but a clip trimmed out entirely is absent from the playing list.
The panel asked the rule about `timeline.clips` while the panel that follows the tap decides
"is there a clip after this one" from `playingClips`. Two ways that went wrong:

- end trimmed so clip 3 does not play, playhead on clip 2: the button said "Switch to Clip 2"
  and the transition panel then refused it, because clip 2 was the last one that plays.
- start trimmed past clip 1: the button offered clip 1, which the export does not contain.

Fixed by giving the rule the clips that play and the timeline list only for the number on the
button, so the number still matches the scope chip. Rule 5's label check: the button's label no
longer forces one line, so a long label wraps instead of being cut. Note there is no Arabic
resource file in the app at all, so the Arabic half of rule 5 cannot be met or broken here.

## CI, with run ids

Hand-started on `92251b3` (neither shared workflow lists this branch, and both take a manual
dispatch, so no workflow file was added):

- Build check `49503075029` (run 412) - success, 09:00:33 to 09:10:50 UTC. `:core:test` ran from
  09:04:13 to 09:05:20, then "BUILD SUCCESSFUL in 4m 30s / 92 actionable tasks: 92 executed".
  Release build "BUILD SUCCESSFUL in 5m 10s". Artifacts: app-debug-apk (102 MB), app-release-apk
  (46.6 MB), app-apks (116.6 MB, holding app-debug.apk and app-debug-androidTest.apk). "Keep the
  core test reports" was skipped, as it only runs on failure: the log prints no test count, so
  **the number of core tests that passed is not measured**, only that the task succeeded.
- Runtime verification `49503081209` (run 360) - success. emulator-ui "OK (27 tests)",
  rate-badge "OK (2 tests)", watermark-ai-fill "OK (3 tests)", all three installing this build's
  APKs rather than rebuilding.

Earlier, for the record: `49249320193` failure (push refused by the workflow-file rule),
`49252718097` success (the wiring), `49252718917` failure on `d7c4646` which predates the five
strings, and `49280239991` success at `b09fd8b` (the build that produced the installable app
with the clip offer).

## What is not proven

- Proven since this note was written: `ClipOfferRuntimeTest` is registered in both class lists in `verify-runtime.yml` and ran in
  Runtime verification run `49538890693` on the merged head `0061fac3c6b2a4894c9ac8660006f527a0ac17da`
  (success; Build check run `49538885972` also success). Pally reports the emulator job said
  "OK (29 tests)" with both clip-offer cases passing; that count is unverified by Mia.
- Motion with a real still picture, and Transition with a clip after it: both need a project with a
  still or two clips, and the test assets hold one video. The rule's own 11 core tests cover the
  choices; a device does not.
- The 11 core tests' pass count: not measured, see the build check above.
- The trimmed-clip fix rests on the code paths, not a device test: the panel is given the
  playing list and the eligibility rule matches ids; the device route never trims.

## Known risks and loose ends

- `panel_pick_clip` was removed before the merge; it is not in strings.xml on linux-desktop.
- The offer duplicates the header's scope chips, which already include Framing, Motion and
  Transition: two controls for one decision on one panel. That is the owner's design call, not a bug.
- `.github/workflows/build-pally.yml`, `wire-clip-offer.yml` and `tools/wire_clip_offer.py` are gone,
  removed in `19a49ed5`. Nothing on this branch starts CI now, which is why the runs above were
  hand-started.
- `NoClips` is unreachable in the app: the timeline refuses to remove its last clip, so the
  "There are no clips to change yet." string exists for the rule's tests only.
