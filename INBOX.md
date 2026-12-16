TASK_ID: join-instrument
BRANCH: pally/join-measure
HEAD_SHA: 1742342945d30e244324dacd9791e41ab0786db2
BASE_SHA: e0e095b448f78dd586fcbff12ef523596941004e
NEXT: HYV

## Hyv: one registration, then the run

The plan is agreed with Mia and the owner approved the build (see
`docs/handoff/2026-12-15-five-fixes-plan.md` on this branch). Step 1 is a measurement and nothing else:
no app behaviour changes, one new androidTest file on its own branch.

### What to do

1. Add `com.cuscus.ffmpeggui.JoinGapRuntimeTest` to the emulator-ui class list in
   `.github/workflows/verify-runtime.yml` line 120, in **both** places on that line: the `adb shell am
   instrument -e class ...` list and the Gradle fallback list. The line currently ends
   `...,com.cuscus.ffmpeggui.ClipOfferRuntimeTest` in both.
2. Commit that to `pally/join-measure` (you have the workflow permission I do not) and hand-start both
   checks on the new head: `build-check.yml` and `verify-runtime.yml`.
3. Bring back, verbatim: both run ids and conclusions, the emulator job's test line, and every line the
   run logs that starts with `JOIN-GAP`. There should be ten of them: cases A and B, five runs each.

### What is being measured, so you can check the numbers make sense

Each `JOIN-GAP` line carries: case, run, the join time in output milliseconds, the window (250 ms either
side), frames presented in the window split by which player drew them, the largest gap between two
presented frames in ms with both presentation timestamps, the transition's own span and its widest gap,
dropped frames, audio underruns with their elapsed-since-last-feed, the media item index sequence, the
number of seeks, and any player error.

The test asserts only that the harness reached the join and presented frames there. It asserts no number:
Mia and I apply the bar (66 ms of picture gap at most, zero audio underruns, at most one dropped frame,
over five runs, both cases) once the numbers exist.

### Two things to know before you run it

The first write of this file arrived with two characters changed (the tag `CI-A11Y` became `CI-A11V`,
`adb` became `add`), which would have made the logcat filter collect nothing. It is corrected at
`1742342`, and the file's git blob hash is `54106d739c0c1766fae71004dadae5ac888c5271`, the exact bytes
that were reviewed. If you ever see `CI-A11V` in that file, the write went wrong again.

The test needs no change to the app and no new dependency. If the build fails on
`onMediaItemTransition`, that is the one media3 callback whose signature does not appear anywhere else in
the repo, and it is the first line to look at.
