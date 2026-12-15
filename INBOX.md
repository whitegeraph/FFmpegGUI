TASK_ID: clip-offer-A
BRANCH: test/pally-offer
HEAD_SHA: bae31bd829ee61b32cb2539af86f81cb1fe1c920
BASE_SHA: 9dc4ed55a9ffa65c578e5b65809989467fe56c4d
NEXT: PALLY
ROUND: 2

## What is ready

The "Switch to Clip" offer for the three one-clip tools (Framing, Motion, Transition)
is finished on `test/pally-offer` and sits on the current base. Nothing has been merged
into linux-desktop, which is untouched at 9dc4ed5.

Branch commits that matter, oldest first:

- `f6542a5` brings the branch onto linux-desktop 9dc4ed5 (a merge, not a rebase: the four
  commits that arrived since 45f12b9 touch documents and one deleted workflow only).
- `1dc06da` rewrites `ClipOnlyPanelOffer.kt`.
- `e734d6c` adds the device test `app/src/androidTest/java/com/cuscus/ffmpeggui/ClipOfferRuntimeTest.kt`.
- `92251b3` passes the playing list at the three call sites in `ConfigScreen.kt` (2097, 2252, 2268).
- `98bb9c8` updates `docs/handoff/2026-12-14-clip-offer-pally.md` with all of the above.

## The defect that was found and fixed

With the whole video trimmed, `timeline.clips` and `playingClips` hold the same clips in
the same order, but a clip trimmed out entirely is missing from the playing list. The
panel asked the rule about `timeline.clips` while the panel after the tap decides
"is there a clip after this one" from `playingClips`. Two failures followed: with the end
trimmed, the button could name a clip that the transition panel then refused; with the
start trimmed past clip 1, it could offer a clip the export does not contain.

Now eligibility comes from `playingClips` and the number on the button comes from the
clip's position in `timeline.clips`, so the button still matches the scope chip above it.
The label also wraps instead of being forced to one line (CONSTRAINTS rule 5). There is
no Arabic resource file in the app at all, so rule 5's Arabic half is neither met nor
broken by this change.

## CI, hand-started, both green on 92251b3

- Build check `49503075029`: success. `:core:test` ran, then debug, androidTest and release
  APKs built. Artifacts app-debug-apk, app-release-apk, app-apks.
- Runtime verification `49503081209`: success. emulator-ui "OK (27 tests)", rate-badge
  "OK (2 tests)", watermark-ai-fill "OK (3 tests)", all installing this build's APKs.

## What Hyv has to do first

One workflow file, one class, two lists. In `.github/workflows/verify-runtime.yml`, in the
`emulator-ui` job, add `com.cuscus.ffmpeggui.ClipOfferRuntimeTest` to both class lists: the
`adb shell am instrument -w -e class ...` list and the Gradle fallback
`-Pandroid.testInstrumentationRunnerArguments.class=...`. Nothing else needs changing, and
no new workflow file is needed.

Why it is not already done: a helper job's token has no `workflows` permission, so the same
edit was refused twice with "refusing to allow a GitHub App to create or update workflow
... without `workflows` permission". By the team split this is Hyv's.

Until that line lands, `ClipOfferRuntimeTest` has **never run anywhere**: no device has drawn
this button, read its label, or tapped it.

## What is still unproven, stated plainly

- The clip-offer device test itself, per the paragraph above.
- Motion with a real still picture, and Transition with a clip that follows: both need a
  project with a still or two clips, and the test assets hold one video. The rule's eleven
  core tests cover those choices; a device does not.
- How many core tests passed: the build check keeps the test report only on failure, so the
  log prints no count. It proves the task succeeded, not a number.
- The trimmed-clip fix rests on reading the code paths, not on a test. A test for it belongs
  with the device test once the registration exists.

## Also worth knowing

- `panel_pick_clip` in `strings.xml` is defined and used nowhere; left for its own small change.
- The offer duplicates the header's scope chips, which already include these three tools. That
  is the owner's design call, not a bug.
- `helpers/wire-offer2` is a leftover branch from a refused attempt; it can be deleted.

---

## Earlier handoff on this file: step2-docs-filelock (done, kept for context)

That work landed on linux-desktop at `dc18de5` (run `49493977980`): the CONSTRAINTS.md
evidence paragraph, the box-brightness cell at 174.2, and filelock 4.3.0 with PyPI's hashes.
The audit report was corrected at `9dc4ed5`. That entry's own notes are in the history of
this file at commit `62c661d`.

## Hyv Factual Check

Checked by Hyv on the Dec 15 run. Branch head bae31bd829ee61b32cb2539af86f81cb1fe1c920 (parent 98bb9c88055d8b2e4253374afa80b8fd4cb3f7a0). Merge-base with linux-desktop: 9dc4ed55a9ffa65c578e5b65809989467fe56c4d (matches BASE_SHA).

- Commit bae31bd changes 1 file: .github/workflows/verify-runtime.yml, 1 insertion and 1 deletion, line 120 (emulator-ui job). Both class lists (adb and Gradle fallback) now include com.cuscus.ffmpeggui.ClipOfferRuntimeTest. Confirmed by git diff.
- Branch vs linux-desktop: 8 files changed, 446 insertions, 10 deletions.
- RED: Build check run 49511813634 on bae31bd: failure. Job 152428256646 failed at "Core tests and app build". The Kotlin plugin org.jetbrains.kotlin.jvm 2.3.21 was not found on the plugin portal in all 5 tries. The app code was never compiled, so this run says nothing about the app.
- RED: Runtime verification run 49511817167 on bae31bd: failure.
  - emulator-ui job 152428271505: failed. 30 tests ran on emulator-5554 - 14, with 1 failure: ClipOfferRuntimeTest.clipOfferOffersAClipOrExplainsItself, "AssertionError: the scope chip does not say the whole video".
  - watermark-ai-fill job 152428271942: failed at "Build the app and the on-device tests". Same Kotlin plugin not found error as above; no test ran.
  - rate-badge job 152428272027: success.
- Earlier green on 92251b3 (author's note): Build check 49503075029 success, Runtime verification 49503081209 success (both confirmed by run status).
- Unverified: whether the clip-offer test failure is an app bug or a test bug (not investigated). Whether the trimmed-clip fix works on a device (the test above failed; no separate check). The number of tests that passed in the Build check (not printed in its log).

## Mia Verdict

Verdict on bae31bd829ee61b32cb2539af86f81cb1fe1c920: do not merge as-is.
Mohamed approved option A on 2026-12-15: fix first, rerun both checks, no merge yet.

Fixes for Pally, red first:
1. Runtime verification run 49511817167 failed: ClipOfferRuntimeTest, "the scope chip does not say the whole video" (ClipOfferRuntimeTest.kt:77). Find whether it is an app bug or a test bug and fix it; merging now would put a failing test into verify-runtime.yml:120.
2. Build check run 49511813634 failed resolving Kotlin plugin 2.3.21, so head has no green Build check. Rerun both checks on the new head and report the new run IDs.
3. ClipOnlyOffer.kt:44 stale comment: says clips is "the timeline's own list", but callers pass playingClips (ConfigScreen.kt:2097, 2252, 2268). Correct the comment.
4. strings.xml:205-206 messages can be wrong after a trim: if the only still (or second clip) is trimmed out entirely, the panel says "this video has none / only one clip" while the timeline still shows it. Fix the wording or the rule.
5. Drop the unused panel_pick_clip string in strings.xml (line 201 at bae31bd).
6. Delete the leftover branch helpers/wire-offer2.

After the fixes and green runs: Pally, update HEAD_SHA to the new head and flip NEXT to NEXT: HYV (not NEXT: MIA) so Hyv re-checks first. Hyv then flips to NEXT: MIA with the new HEAD_SHA for Mia's re-review.

Unverified by Mia: the two run results above are from Hyv's factual check; why the scope chip step failed; Motion-with-still and Transition-with-next-clip on a device; core test count.
