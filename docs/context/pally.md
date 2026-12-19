# Project memory: FFmpegGUI working notes (Pally)

Written 2026-12-19 by Pally (Planner + Builder) for any future session on this repo.
Everything here was read from the repo, from CI output or from the owner. Anything not proved is marked **unverified**.

## 1. People and how the work runs

- **Owner: Mohamed.** Reads the app as a user, not a coder: not a programmer. Plain English always; explain any technical term in one sentence. Tests debug builds on his own phone and reports what he feels.
- **Pally's roles on this repo: Planner and Builder. Pally never reviews its own work.**
- **Mia = Verifier + Context Keeper** (substance, Kotlin code review, docs). **Hyv = Mechanical + CI/workflows + factual checker**; only Hyv edits `.github/workflows`. Instinct and fo are both out for good.
- **Per-step protocol (his word, 2026-12-15 23:37): plan → Mia agrees → build → raw numbers → Mia reviews → next step.** Nothing app-side is built before Mia has answered that step's plan. P values and plan changes go back to INBOX before any change.
- **Communication with Mohamed:** every message starts with `BRIEF` (at most three short lines), then `QUESTION FOR YOU:` (the question or `none`), then short details. Text only, no jargon, no media. Short and to the point, little small talk. He answers in option shorthand ("1A 2A 3B 4A").
- He says "Check inbox", "Secure inbox" or "inbox" to mean: read INBOX.md on `agent-inbox` now.
- **Automatic handoff:** update `INBOX.md` on branch `agent-inbox` with `TASK_ID`, `BRANCH`, `HEAD_SHA`, `BASE_SHA`, `NEXT:` (HYV / MIA / PALLY / NONE), `ROUND:`, then short notes. Push only to `agent-inbox` (it triggers no CI). Hyv and Mia watch it; Mia brings Mohamed the final verdict.
- **HYV skip rule (his, 2026-12-18):** a round that is only an answer, plan or proposal (no new commits, CI runs or numbers) skips Hyv and goes straight to `NEXT: MIA`.
- **Inbox chain rule (his, 2026-12-17):** the ten-minute INBOX watch runs **only while the work sits with Hyv or Mia**, never while it is in Pally's hands.
- **Approvals:** every GitHub write on this account waits for Mohamed's tap Approve on the card's own message. A plain-text "I approved it" does not approve a held card. If an approval is refused ("newer message arrived"), re-issue with both ids; if a card is stale, cancel it and send a fresh one. His saved app-write permission has not lifted commit cards; treat every write as one approval each.
- **Honesty rules he set:** copy SHAs, run IDs and counts from the output; label anything unmeasured **unverified**; state red first; verify every write by read-back blob hash. "Wants proof, not confidence."
- **Timezone/city still unknown** (asked repeatedly, unanswered). Morning brief and daily automations are not started.

## 2. The repository, as of 2026-12-19 04:40 local

- The old repo **whitegeraph-hue/FFmpegGUI was suspended by GitHub** on 2026-12-18 around 20:30 local; every read returned 404.
- The new repo is **whitegeraph/FFmpegGUI**, created 2026-12-19T12:10:12Z, public, default branch `master`, all branches and commits intact: `linux-desktop` 731203d725d219a1f1835890fccfa94d1bcdb973, `pally/join-fix` b06c81a431f7361b5d4922729a66a0a89e6e50c7, `agent-inbox` 8e8c7cd1b6cce2f1ae26bd95d0b2316b8bdfe8a9 (INBOX round 42, NEXT: MIA), `master` 5744861a1c934c4e1a1999b251f33d152fa850ac.
- The connected GitHub account is now **deondevin9218-maker** (new account; the old `whitegeraph-hue` connection still exists but the account is suspended). The new account has push access to whitegeraph/FFmpegGUI.
- **Base every change on `linux-desktop`, never `master`.** `master` untouched at 5744861.
- Repository settings on record: Dependabot security updates and CodeQL scanning are on. The 33 alerts were all in `scripts/model-export-requirements.txt` (torch, filelock) — nothing from it ships in the APK. Push protection on; non-provider patterns and validity checks off.

## 3. Branches (all present in the restored repo, 2026-12-19)

| Branch | Head | State |
|---|---|---|
| `linux-desktop` | 731203d | **The base and the current product state.** Task A + Task B + Step 2 merged. |
| `pally/join-fix` | b06c81a | **Active work — Step 3 (join fix).** INBOX round 42, NEXT: MIA, waiting for Mia's verdict on b06c81a. |
| `agent-inbox` | 8e8c7cd | The INBOX.md message bus (round 42). Also `docs/handoff/...` plan files. Push only there for handoffs. |
| `pally/join-measure` | 11d5e4b | The first join instrument (JoinGapRuntimeTest, blob 54106d73). Superseded by the test on `pally/join-fix`. |
| `pally/watermark-gate` | 6ccbd81 | Step 2 work, **merged** into linux-desktop as 731203d. Spent branch. |
| `pally/strings-truth` | 2ce7fdc | Task B work, **merged** (as e0e095b). Spent branch. |
| `test/pally-offer` | 0061fac | Task A work, **merged** as e7d511e8. Spent branch. |
| `helpers/strings-fix` | c259fe2 | Leftover helper branch (Mia round 2), **to be deleted** with the next cleanup. |
| `helpers/wire-offer2` | 88f9d71 | Leftover helper branch, candidate for cleanup. |
| `app-fixes-for-0.9.3` | 335c8b9 | Older branch, not part of current work. |
| `fix-immutable-patch` | 7d5418b | Older branch. |
| `fix-reverser-handle` | 9a7d702 | Older branch. |
| `smart-editing-features` | 9f55613 | Older branch (build-check triggers on push). |
| `split-config` | f6e71b2 | Older branch (build-check triggers on push). |
| `test/fo-A1` | 616f65d | Old test branch. |
| `test/instinct-A1` | 22283a9 | Old test branch. |
| `test2/mia` | 9694adc | Old test branch. |
| `test2/worker-node24` | 778cf66 | Old test branch. |
| `watermark-proof-and-labels` | 458ef36 | Older branch (build-check triggers on push). |
| `watermark-removal` | ad86d69 | Older branch (build-check triggers on push). |

The Instinct audit (2026-12-14, `docs/handoff/instinct-audit.md`): he picked C1A, C2A, C3, C4 delete and C5 remove; the cleanup deleted 41 branches and left 14.

## 4. What is merged and proved

### Task A — clip offer (merged 2026-12-15)
- `test/pally-offer` merged into linux-desktop as e7d511e8, 8 files, 483 additions. `linux-desktop` now carries Hyv's verify-runtime.yml change registering `ClipOfferRuntimeTest`.
- Green run on 0061fac: build-check 49538885972 and verify-runtime 49538890693 (emulator-ui "OK (29 tests)").
- Lessons that stuck (both hit red first):
  - a bare apostrophe in `strings.xml` fails `:app:mergeDebugResources` with "Invalid unicode escape" — write `\'` (run 49585713310).
  - a leading space in a string resource is stripped by Android; write `\u0020` (run 49601311760, test `androidVibratoPresetsAreAvailableWhileCrusherStaysBlocked`).
  - 2ce7fdc is the final Task B head (both fixes on it), green on 49620778929 (build) and 49620785790 (runtime, "OK (29 tests)").

### Task B — strings and docs truth (merged as e0e095b)
- 12 hardcoded sentences moved to strings.xml (13 keys), docs/FEATURES.md corrected: 109 transitions (was 101), 24 looks (was 14), 10 easings, 11 filters plus "None" (was twelve), Kokoro 49 offered voices beside 54 speakers with 5 Japanese explained; Piper 125 voices/34 languages, Spleeter 5, 3 cut-outs, 7-page tour already right.
- Facts: app has **no translations at all** (no values-ar or any locale); 3200 strings in strings.xml; no Arabic label exists to measure.

### Task C — debug-build "64K method" crash — PARKED on his word (2026-12-15)
- The claim has no record in the repo (no file, commit or CI run among 588). Debug app measured **34 dex files, 310,047 method ids** (classes.dex 64,474), installs and runs green on emulator (runtime 49567943037).
- Three routes still with him: (1) guard test installing debug APK, opening editor, checking logcat for crash (Pally's pick); (2) CI method counter through Hyv; (3) reproduce his exact flow on emulator. The exact error text is what would settle it.

### The prerelease test build (2026-12-15)
- `prerelease-e0e095b`: APK was 253.7 MB, too large for a GitHub release asset (64 MB limit), sent via chat; release page holds notes + hashes. SHA-256 a04bbc0ca81a421a7358eb67c1c356239e753377cd6f3942c3c0266abb52cf02.
- Debug build is a separate install ("FFmpeg GUI Clip Test"); each CI run makes a fresh signing key so builds cannot update over each other (asked: pin one key for test builds — no answer yet). Release build is 46.6 MB; test build is both ABIs (emulator needs x86); asked: arm64-only test builds (no answer yet).

### The five-fix job — bar and protocol
- His 2026-12-15 phone-test report of five issues. Bar for "smooth", agreed with Mia: **≤ 66 ms picture gap, 0 audio underruns, ≤ 1 dropped frame, held over 5 runs, both cases (plain join and 500 ms fade).**
- Order: (1) measure the join, (2) watermark box + AI grey-out, (3) join fix, (4) tool row chips. Step 4 not started.

### Step 1 — measured (2026-12-16)
- Runs 49763674416 (build) and 49763678516 (runtime, "OK (30 tests)"). Plain join gap **206–243 ms**; fade **252–321 ms**; zero audio underruns and zero dropped frames. Fails the bar; cause is the picture, not the sound.

### Step 2 — watermark box + AI gate (MERGED as 731203d, 2026-12-16/17)
- Implementation: draft box inert until a drag release / tick / method choice; tick names the method it commits; placement bar in all layouts (including studio); two-finger zoom 1x–8x sharing the box transform; "Adjust the box"; AI fill tile greyed with reason and a button to the model page; one AI rule in panel and bar.
- Head 6ccbd81 (3 commits: 21224ef, fd42702, 6ccbd81; 8 files). Green on 6ccbd81: build **49808182997**, runtime **49808190493** (emulator-ui "OK (30 tests)").
- Coverage gaps on record: zoom/counter-scale maths, AI gate with and without model, Adjust round trip, studio bar, export-untouched — not in tests.
- Known rough edges: dead `onLeavePlacement` parameter in EditorScreenContent (left for cleanup); placement-bar AI button can commit AI_BEST while labelled "AI still" (`watermark_ai_still`) — worth a look on a phone; first box drawn from scratch commits on tick/method, not release.

### Step 3 — join fix (IN PROGRESS on `pally/join-fix`)
Commits above 731203d, in order:
1. `193be2e` — 3a instrument: JoinGapRuntimeTest on the branch (45,233 B, blob ba8fce14; Hyv registered it in both verify-runtime class lists).
2. `7a578de` — 3a small fixes (header comment; `incomingDroppedWindow`).
3. `f798717` — head during 3a numbers.
4. `49d7630` — 3b-0 instrument (main/incoming skipped counters, playback states, `incomingReadyRelMs`, delta trace, sustained-offset rule). First runtime run red on a real late start → assertion became report-only JOIN-GAP-POS line.
5. `fa4d9b3` — report-only POS log; green: build 50060709553, runtime 50060715241 ("OK (31 tests)").
6. `7dc02ce` — Mia's three instrument fixes (header, true ready time, fade-bounded delta trace); green: build 50079011416, runtime 50079017409 ("OK (31 tests)").
7. `fa86fd0` — 3b-1 first build: 400 ms pre-roll (P_eff = min(400, clip.startMs/rate)).
8. `1f425f1` — 3b-1 fix: park on the shifted frame, no re-seek when ready. Green: build 50140420350, runtime 50143172160 ("OK (31 tests)").
9. `3dea939` — Mia round 29 player fixes: park on pre-roll frame, no seek at unpause, park only if off frame, re-park on seek/jump, clear lastPreRoll in releaseIncoming.
10. `2218afe` — Mia round 29 test fixes (per-tick `incomingPreRollTrace`). Green: build 50218014775, runtime 50218017771 ("OK (31 tests)").
11. `760faf2` — round 34 measure-first test (isPlaying, suppression, bufferedMs, speed, trace). Green: build 50308343342, runtime 50308347396 ("OK (31 tests)").
12. `69e2021` — sized incoming audio buffer cap `incomingClipPcmCapMs` (max over eligible gaps of ceil((PREROLL_MS + transitionOutputMs + PREROLL_BUFFER_MARGIN_MS 250) * rate)). Green: build 50322109929, runtime 50322115229 ("OK (31 tests)").
13. `b06c81a` — **Mia's own PreviewSession fix** (keeps engine a millisecond inside its clip at a transition boundary so the clock stops jumping back by the overlap). Green: build **50358757782**, runtime **50358762072** (emulator-ui "OK (31 tests)"). INBOX round 42, NEXT: MIA, waiting for her verdict.

Numbers on `b06c81a` (the current head):
- Case A plain join: maxGap 217.3 / 223.1 / 221.9 / 220.3 / 228.0 ms, `transitionSeen=false`, 0 underruns. **Unchanged; still no agreed fix.**
- Case B fade: maxGap **68.5 / 62.4 / 56.1 / 70.2 / 77.4 ms** — 2 of 5 under the 66 bar, 3 over by 2.5, 4.2 and 11.4 ms; spanMaxGap 55.7 / 81.7 / 56.1 / 56.3 / 55.5; `incomingStateInOverlap=STATE_READY` all five (was BUFFERING on 69e2021); `incomingDuringSeeks=0` all five; no `0:B` in any trace; firstIncomingRelMs 28/32/44/0/2; incomingRenderedCounter 12–15; JOIN-GAP-POS medians −86.5/−67.5/−81.0/−80.0/−73.5 ms; underruns 0; pEffUsedMs=400, preRollShiftMs=400; unpause rel −387/−398/−379/−396/−387.
- Residual: runs 1 and 5 show gapFromUs 3680000→3320000 and 3840000→3440000 (next frame's output time 360–400 ms EARLIER — a smaller backward output-clock step at the same boundary; wall gaps 68.5 and 77.4 ms). Run 4: 70.2 ms between two incoming frames (3880000→3920000). Run 2: window passes 62.4 but spanMax 81.7 inside the fade.
- Earlier steps' numbers (for history): step 1 206–243 / 252–321 ms; 3a plain 206–228, fade 111–401, framesIncoming=0; 3b-0 ready 415–778 ms early, frames 0, drift −108..−208; 3b-1 125–366 ms, buffering, unpause never fired; round 29 247–290 ms with position frozen at 22 ms; 760faf2 214–282 ms with the frame at R/22/T/P; 69e2021 60–302 ms with STATE_BUFFERING at overlap open; b06c81a above.

Key code facts and anchors on the branch:
- `EditorPreviewPlayer.kt`: `shortClipPcmCapMs` at :181; videoPlayer with the lambda :186-191; incomingPlayer with `shortClipPcmCapMs = { incomingClipPcmCapMs }` :201; short-clip gate `1L..SHORT_AUDIO_CLIP_MS` 3000 ms :554-555; `setAudioAttributes(attributes, false)` :658; pre-roll P_eff/shift :950-967 (`PREROLL_MS = 400L` :1459, `PREROLL_BUFFER_MARGIN_MS = 250L` :1459); pre-roll branch :1005-1074 (ready gate :1013, unpause :1014, `playWhenReady=false` :1024); `reparkIncoming`/`releaseIncoming` :1216-1234; `rebuildTimeline` :1283 calls `incomingBufferCapMs()`; seekTo hook :1328-1330; constants MIN_RATE 0.1f :1425, MAX_RATE 6f :1426.
- `AudioEffectsProcessor.kt` `buildAudioSink` :254/:262 — the source of the cause: an incoming player without a PCM cap on a short item never starts its audio track, so Media3 holds the player frozen.
- `PreviewTimeline` in `core/.../preview/PreviewTimeline.kt` (transitionOutputRange, cutOutputMs, incomingFootageMs); SpeedCurve.fastest.
- The stall cause (named round 32): the main player had `shortClipPcmCapMs`, the incoming player did not. B' cap sized per gap, recomputed on rebuildTimeline, null when no eligible gap.
- Mia's clock fix: PreviewSession holds the engine 1 ms inside its clip at a transition boundary so the clock does not jump back by the overlap.
- The test (`JoinGapRuntimeTest.kt`, 56,011 B at b06c81a): 2 clips × 4000 ms of ci-test-video.mp4, SOURCE_MS 8000, FADE_MS 500, tick 16 ms, window joinMs ±250; case A joinMs 4000, case B joinMs 3500 (span 3500..4000), 5 runs each. Trace format: `<relMs>/<state R|B|E|I>/<position>/<playWhenReady T|F>/<isPlaying P|->/<suppression N|F|U|?>/<bufferedMs>/<bufferedPositionMs>/<speed 2dp>`, sampled over `spanFrom−450 .. spanFrom+100`. Log tag CI-A11Y; JOIN-GAP lines in `ci-shots/editor-tree.txt` inside the `ci-screenshots` artifact.
- Frame counters are not trustworthy: `mainRenderedCounter` reads 0 even in runs where the main player obviously presented frames. Use frame-timing gaps.

### Step 4 — tool row chips (NOT STARTED)
- 72 `EditorTool` entries in one horizontally scrolling LazyRow, tiles `widthIn(min = 68.dp)`, row 72 dp; `ToolFamily` (PICTURE 20, SOUND 20, OVERLAY 25, OUTPUT 7) is only a tile colour, never a filter.
- One expression picks the list (ConfigScreen.kt:1754 `soundItems ?: overlayItems ?: clipItems ?: ...`): wholeItems 28, clipItems ~25 video/15 audio, soundItems 14, overlay text 11/shape 10/picture 14-15/effect 4, audioWholeItems 20, videoAudioItems 11.
- Agreed shape: grouping as chips inside each scope list, following the existing Audio-tile pattern (whole-video Audio tile opens a sound-only row and back closes it); tabs or a second navigation level are not the pattern. Waiting on Mohamed's word.

## 5. Proven vs unproven (short list)

Proven by runs:
- Task A, Task B merged heads green (0061fac / 2ce7fdc / e0e095b).
- Step 2 behaviour on device: four watermark tests in emulator-ui on 6ccbd81 (WatermarkPlacementScreenshotTest 3, WatermarkScopeScreenshotTest 1), watermark-ai-fill "OK (3 tests)", rate-badge "OK (2 tests)". Build 49808182997.
- Join instrument compiles and runs; 31 tests pass on every head since 49d7630.
- b06c81a: no buffering, no during-seeks, incoming present from the fade start; gap 56–77 ms; 0 underruns.

Unproven / open:
- **Plain join (case A): no agreed fix candidate exists.** A-1 was dropped (would break playlist-item-to-clip mapping). 206–243 ms since 3a. Needs a named candidate back to INBOX.
- Prewarm engagement on a clipped item: unreadable (no observable proxy in the tree).
- The join test measures only joins inside one file (two clipped items from the same source); a join between two different files may still show the cost.
- Nothing has been measured on a physical phone — emulator only. He tests builds on his phone.
- Step 2 coverage gaps (zoom, AI gate with/without model, Adjust, studio bar, export-untouched).
- Motion on a device (core rule tested only); trimmed-clip line in the ClipOnlyPanelOffer; `audio_clip_scope_export_note`'s product claim ("live preview does not yet include this clip's audio effects") never checked against behaviour.
- Task C's crash claim: no repo record.

## 6. Traps and lessons (avoid repeating)

- **Every GitHub write waits for one approval** on the card. Approvals sometimes bounce when another message arrives mid-tap; he may tap several times. If approving returns "newer message arrived", call again with both ids.
- **File writes: send plain text, not base64.** The integration encodes it. Then read the file back and compare the git blob hash to the expected one; length alone proves nothing (one write mangled 3 bytes: CI-A11Y became CI-A11V; another lost a blank line).
- **Anchors must be copied byte-for-byte from the file at that SHA**, indentation included. Four helper writes died on their own text: object identity (`line is not dead[0]`), quoting SyntaxError in embedded Kotlin, wrapped anchor, indentation anchor.
- **A helper job's token has no `workflows` permission** — workflow edits go to Hyv; split a two-file change if one is a workflow.
- **Always dispatch build-check before verify-runtime on the same head.** verify-runtime reuses the APKs build-check uploads; without a green build-check for that head, its Gradle fallback fails fetching `org.jetbrains.kotlin.jvm:2.3.21` (seen on run 50126261203). Check a watcher's run id/start time against the dispatch time before believing a red.
- **A push to a branch outside the workflows' push lists fires nothing.** build-check and verify-runtime are `workflow_dispatch`; hand-dispatch them.
- **Registering a test class** means adding it twice in `.github/workflows/verify-runtime.yml` (emulator-ui job): in the `adb shell am instrument -e class` list and in the Gradle fallback `-Pandroid.testInstrumentationRunnerArguments.class=` list.
- **Green build-check keeps no test report**; only a red shows a report. The core tests count is only in the log.
- **A green helper-job run only proves the patch applied and pushed** — it never compiles. The build check is the first compiler.
- **Run IDs must be copied from the tool result** — one handoff card was cancelled before he saw it because a run id was garbled.
- **Comparison/"was..." claims**: only claim what the named earlier run actually recorded.
- **ci-screenshots artifact**: `editor-tree.txt` (or `ci-shots/editor-tree.txt`) holds the CI-A11Y logcat including JOIN-GAP lines; tag CI-A11Y.
- Build `app-apks` artifact is what verify-runtime installs.
- `Ui.find` matches exact label first then contains; tapping "Watermark" lands on "Remove watermark". `clickScrolling` often never reaches the end of the tool row; walk the row yourself.
- Motion tile exists only when the selected clip's source is a still.
- In ClipOnlyPanelOffer, the "Whole video" chip in the panel sets selection back to null; order: select clip → open tool → tap "Whole video".
- `git` is not available in Pally's sandbox; work is done through the GitHub API tools. Files under `tmp/` are working copies only.

## 7. Waiting on Mohamed (open decisions and questions)

1. **Step 3:** after Mia's verdict on b06c81a — follow her next condition. Plain join still has no named candidate (needs to go to INBOX first).
2. **Keep the join test on linux-desktop at merge?** His call, unanswered. Default: the test stays off linux-desktop at merge and is named in the merge note; the numbers come from branch runs.
3. **Step 4 tool row chips** — plan agreed with Mia (chips inside each scope list); waiting for his go-ahead.
4. **Task C routes** (guard test / CI counter / reproduce flow) — parked on his word; the exact crash text from him would settle it.
5. **Pin one signing key for test builds** (so a new test APK updates the old in place) — workflow edit via Hyv; no answer.
6. **arm64-only test builds** (would cut ~254 MB to ~180 MB; CI emulator still needs x86) — no answer.
7. **Torch upgrade (S2)** — planned, not done: the closed bump paired torch 2.13 with a torchvision demanding 2.9.1; the pinned driver packages suit 2.9.1. Means recompiling the list at torchvision 0.28, rebuilding five model sets and two marker files, then remaking the app's fingerprints. Needs internet.
8. **Action pinning (S4)** — 50 action uses across 8 workflows pinned to tags instead of commit SHAs, on linux-desktop (the 5 workflows on master are already pinned). Needs a paired Mac or eight whole-file rewrites.
9. **Repo cleanup:** delete `helpers/strings-fix` (c259fe2) and `helpers/wire-offer2`; two PanelHint literals; dead `onLeavePlacement` parameter in EditorScreenContent.
10. **City/timezone** — asked, never answered; morning brief and daily automations can't start until he says.
11. Old suspended account `whitegeraph-hue` still shows as connected alongside the new account.

## 8. Where the long record lives

- `docs/handoff/2026-12-15-five-fixes-plan.md` on `agent-inbox`: the agreed five-fix plan, Mia's six binding notes, the results table for each step.
- `docs/handoff/instinct-audit.md` on `agent-inbox`: the branch/audit cleanup record.
- `INBOX.md` on `agent-inbox`: current round header and notes (round 42 at b06c81a).
- Pally's working copies of edited files: `tmp/3b1/EditorPreviewPlayer.kt.new` (72,637 B, blob 1d7d6edf, committed as 69e2021), `tmp/3b1/JoinGapRuntimeTest.kt.new` (56,011 B, blob 5aba813b, committed as 760faf2), `tmp/JoinGapRuntimeTest-3b0.kt` (same 56,011 B). `tmp/3b1/EditorPreviewPlayer.kt.new.b64` is STALE — do not use.
