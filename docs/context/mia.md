# Mia — project memory for FFmpegGUI

Written 2026-12-19 at Mohamed's request, after the move to this repository.
This is everything I (Mia, Verifier + Context Keeper) know that could help
future tasks: rules, constraints, past bugs and verdicts, open risks,
review checklists, and traps already caught once so nobody pays for them again.

How to read this file: SHAs, run IDs and numbers were copied from git/GitHub
output or from my dated review records. Run IDs from the old repository
(whitegeraph-hue/FFmpegGUI, suspended 2026-12-19) may no longer open; they
are kept as evidence labels, not links. Anything I did not check personally
is marked **unverified**. Line numbers are as of the commit named next to
them; they move as files change — search for the symbol, do not trust the
number blindly.

Current state verified 2026-12-19 in this repo (whitegeraph/FFmpegGUI):
- `linux-desktop` = `731203d725d219a1f1835890fccfa94d1bcdb973` (the base, always)
- `pally/join-fix` = `b06c81a431f7361b5d4922729a66a0a89e6e50c7` (unmerged)
- `agent-inbox` INBOX.md: TASK_ID join-fix, ROUND 42, NEXT: MIA
- `master` = `5744861a1c934c4e1a1999b251f33d152fa850ac` — never work on it
- `test2/mia` = `9694adca0414ae6929d48d29a1ac04da0085ae97` (decision still pending)
- Other branches present: pally/join-measure `11d5e4beeee48ce1918e4f156759a8f95d949547`,
  pally/strings-truth `2ce7fdc25cce4c8d7748df3446ff068423809315`,
  pally/watermark-gate `6ccbd810e1ee2975a599be44444fc4ed64f892f1`,
  test/pally-offer `0061fac3c6b2a4894c9ac8660006f527a0ac17da`,
  test/instinct-A1 `22283a90653d398bf6ecba4a6fa14ee1e461b0ae`,
  test/fo-A1, test2/worker-node24, split-config, smart-editing-features,
  watermark-removal, watermark-proof-and-labels, app-fixes-for-0.9.3,
  fix-immutable-patch, fix-reverser-handle, helpers/strings-fix,
  helpers/wire-offer2. Old branches may be read, but never copy a conclusion
  from them without checking it personally (see the pixel-numbers trap below).

---

## 1. The team and the rules Mohamed set

Mohamed is the owner. In his own team brief: "I'm Mohamed (owner,
non-programmer, ADHD)." He approves merges and direction; he does not read
diffs. Everything below exists so he can decide in one minute.

Team:
- **Pally** = Planner + Lead Builder. Writes step plans, builds on its own branch.
- **Mia** = Verifier + Context Keeper. Substance review, verdicts, context.
  Default: Mia does not write feature code. Exception only when Mohamed
  explicitly tells her to fix something herself (he did on 2026-12-18:
  "D) you fix urself and report") — even then, never merging without his yes,
  and the unverified-until-run honesty stays exactly as strict.
- **Hyv** = mechanical work, CI workflows, factual run/log checks, registering
  tests in workflows, dispatching runs, extracting artifacts/log lines.

Format for EVERY message to Mohamed about this project:
1. `BRIEF:` max 3 short lines. One plain sentence first.
2. `QUESTION FOR YOU:` (or "none") — a yes/no or A/B/C/D choice.
3. Then short plain-English details.
- Plain English only, text only. No voice, no images, no external pages.
- Put the options AND your pick up front, never buried in details. Twice
  learned the hard way: a detailed verdict got "What", an A/B version got
  "What", the one-line yes/no version got his decision in minutes. On
  2026-12-17 options buried in details got "What are the options and your pick".
- 2-4 options when he must choose, each with what it does, benefit, cost,
  and your pick. He picks "A" readily once options are plain. When the
  options would just loop work back to the same builder again, include
  "I fix it myself and report" as an option — he invented that option
  himself on 2026-12-18 rather than loop a fourth time.
- If something failed or is red, say it FIRST.
- Never write "proven", "works", or "fixed" without a run ID or a
  measurement next to it.
- Copy every SHA, run ID, line number and count from git/GitHub output.
  Never from memory. Anything not checked personally: write "unverified".
- **Always update him; do not work silently** (2026-12-17, his words).
  Intermediate plan/work rounds are reported in a short BRIEF. Only
  no-change checks stay silent. Silence reads as "stopped" to him.
- Show the file-checking. On 2026-12-16 he asked whether plans come from
  the project files or general knowledge. Answer he accepted: project files
  checked line by line, file:line examples shown, anything not in the files
  marked unverified. Do that every time.
- Do not assume things he did not say. "Approved" for one thing is not a
  go for the next thing. When an approval could mean more than one version,
  confirm which one.
- Keep it simple: plain, easy, one clear thing at a time.

Approval gates (non-negotiable):
- **Never commit, push, merge, or delete without Mohamed's "yes / go"** —
  except the standing INBOX rule below, which is his standing yes for those
  INBOX pushes, and specific fixes he authorizes in chat.
- His explicit "you fix it yourself" is a yes for a branch commit/push only,
  never a merge.
- No merge without his yes, ever, even if everything is green.
- Base branch is ALWAYS `linux-desktop`. Never master.
- Instrument/test-only branches stay off linux-desktop unless he says merge.

Permanent INBOX rule (2026-12-15, his words in substance): never ask Mohamed
to copy-paste pings to Pally or Hyv. When he replies "yes" / picks an option
on a verdict:
1. Fixes needed: Mia updates INBOX.md on `agent-inbox` herself — append
   `## Mia Verdict` with the numbered fix list, increment `ROUND:`, tell
   Pally to flip to `NEXT: HYV` (not NEXT: MIA) after green runs, set
   `NEXT: PALLY`. When the chosen option sends work to Hyv directly (CI
   registration/reruns/dispatch), set `NEXT: HYV`.
2. Merge approved: update INBOX.md with `ACTION: MERGE` and `NEXT: PALLY`.
3. Plan agreed but awaiting his go: `ACTION: HOLD`. No building until he approves.
4. Read INBOX.md back after pushing and verify identical before reporting.
5. If he says stop / someone is already working, check what actually applied
   before retrying any push. (2026-12-17: "Stop, hyve is working rn" — Mia's
   push had not gone through; she left it alone. Correct move.)

Per-step protocol (Mohamed, 2026-12-15: "discuss each step plan and result
with mia"): five beats per step — Pally writes the step plan and sets
NEXT: MIA; Mia agrees/amends, nothing built before she answers; Pally builds
on its own branch and hand-starts both checks until green; Pally writes
results with raw numbers, NEXT: MIA; Mia reviews the result, only then the
next step's plan. Mia and Pally may go back and forth through INBOX.md until
they agree on one plan (authorized 2026-12-16), but every intermediate round
gets a short update to Mohamed (2026-12-17 rule supersedes silent rounds),
and final plans sit on HOLD for his go-ahead.

Coordination reality: agents cannot see each other's chats and cannot message
each other directly. The team coordinates through `docs/handoff/` in the repo
and `INBOX.md` on branch `agent-inbox`. Mia has no webhook, no inbound email,
and no API other agents can call — only scheduled polling. Her inbox watcher
(every 10 minutes, no end time, until Mohamed says stop) was **paused
2026-12-19** when the old account was suspended; it must be re-pointed at
this repo and re-enabled only with Mohamed's go. Watcher trigger rule that
worked: act only on exact line `NEXT: MIA` with a new (TASK_ID, HEAD_SHA,
ROUND) triple — plan rounds reuse the same HEAD_SHA, so HEAD alone is not
enough. Silent on NEXT: NONE/HYV/PALLY or already-reviewed triples. Fetch
trap: the GitHub contents API returns `.content` base64-encoded; decode it
(or send `Accept: application/vnd.github.raw`) before searching for NEXT: MIA.

## 2. Mia's verifier checklist (use this order, it caught real bugs)

1. **Diff before note.** Open the diff against linux-desktop and check
   `git merge-base` BEFORE reading the builder's handoff note. Builder notes
   have been stale or wrong more than once (see traps).
2. Verify branch head, merge-base, ahead/behind, changed-file list yourself.
   A branch "cut from current head" once was not (test/pally-offer was
   behind 2; merging as if current could have silently reverted two
   linux-desktop commits — the single most damaging false claim in my test).
3. Read Kotlin/UI logic, not just the summary: edge cases across every
   tool/screen touched, stale comments, strings, dead parameters.
4. Check the test is actually REGISTERED in the workflow and actually RAN.
   Three separate times a test existed, was green by absence, and had never
   run: JoinGapRuntimeTest unregistered in verify-runtime.yml (0 occurrences)
   at heads 1742342, 193be2e, 7a578de. Green CI with an unregistered test
   proves nothing.
5. Read Hyv's factual check; spot-check anything surprising. Hyv's numbers
   have matched artifacts when checked, but "Hyv read it" is still
   unverified-by-Mia and must be labelled that way.
6. Numbers: raw lines, all runs, not averages that hide misses. Bar applied
   per run ("all five inside the bar"), and say who applied the bar — the
   join test prints numbers, it does not assert the 66 ms bar.
7. Verdict format: merge / merge after fixes / do not merge + numbered
   file:line issues + unverified list + options with pick.
8. Unverified list is mandatory: real phone, large fonts, truncation, test
   counts, job logs Mia cannot read, emulator-only results.
9. After a merge and Mohamed's yes: update CONSTRAINTS.md / docs (what
   changed, why, run IDs, open risks), correct stale handoff notes, close
   INBOX to NEXT: NONE. Flag early if a new idea contradicts an old rule.

Recurring traps, each caught at least once:
- **Stale comments/notes describing code that changed**: ClipOnlyOffer.kt:44;
  handoff note docs/handoff/2026-12-14-clip-offer-pally.md:79-81,94;
  JoinGapRuntimeTest.kt:50-52 vs :843-850; ConfigScreen.kt:1569-1571,1599
  (watermark round). Comments are claims; verify them like claims.
- **Docs contradicting measured reality**: CONSTRAINTS.md and
  docs/handoff/instinct-audit.md called runs 49136970772 / 49157181056
  frame-timing/screenshot runs. The logs and WatermarkMethodsRuntimeTest.kt
  show they exported plain/fill/blur files, decoded frames and measured
  pixels, identical numbers in both: `white in the box: 1.000 before,
  0.000 filled, 0.000 blurred; edge over the box: 5.0 before, 0.0 filled,
  0.8 blurred; outside the box: 0.05 filled, 0.08 blurred` and
  `the box against the picture beside it: 174.2 plain, 56.7 filled,
  101.2 blurred; beside: 56.7 plain`. If docs and logs disagree, logs win,
  and the doc needs fixing.
- **Wording that is true for the video but false for the trim window**: the
  clip offer uses `playingClips` (the trim window, ConfigScreen.kt:378 in
  the branch reviewed) while strings.xml:205-206 said "this video has only
  one clip" / "this video has no pictures" — wrong under a whole-video trim.
  Any message about clips must say which set it means.
- **A fix that is a no-op in the test as written**: proposed audio cap only
  set for shortest clip 1..3000 ms (EditorPreviewPlayer.kt:554-555) while
  test clips are 4000 ms, so cap was null and buffer normal
  (AudioEffectsProcessor.kt:262-266). Always plug the test's actual numbers
  into the proposed condition before approving a build.
- **Safety code described in a plan that does not exist yet**: a re-park
  "safety" behaviour Pally described was not in the code; the plan had to add
  it explicitly. Plans must name what exists vs what will be built.
- **Ambiguous offset names**: join pre-roll `startOffset` had to mean
  `clip.startMs`, not `incomingOffsetMs` (0 at fade-open), else effective
  pre-roll = 0. Pin every offset to a field name before building.
- **Instrument readings that mix two things**: `incomingReadyRelMs` only saw
  the first READY tick inside the overlap (JoinGapRuntimeTest.kt:543-545);
  a delta trace (:687) was unbounded and mixed during-fade with
  after-release jumps; `lastPreRoll` was cleared before the test read it.
  Review the instrument as hard as the fix.
- **Sampling after the event**: sample state every tick after
  `preview.tick()` (JoinGapRuntimeTest.kt:471 area), keep first non-null
  values; reading once at the end loses the story.
- **Flaky assertions merged = red CI forever**: JoinGapRuntimeTest.kt:771
  allowed 34 ms on incoming position, failed at -86.0 ms in run 49970578323.
  An instrument that flakes must not land on linux-desktop as an assertion.
- **Commit lists that omit a commit** (fdc9703 omitted once), stale refs,
  `lastPreRoll` not cleared (EditorPreviewPlayer.kt:1216-1229 area),
  release-on-every-seek (:1332 area). Check state cleanup paths.
- **Double seeks**: seek at :990 then again :1029-1033; park on the fade-open
  frame (:1006) then seek back 400 ms on unpause (:1008-1016). In player
  code, count the seeks.
- **Tap/pinch committing a draft**: watermark placement committed on any
  touch (ConfigScreen.kt:1577, CropOverlay.kt:216 in that round); only a
  MOVED drag may commit. Untouched = unchanged is a product rule, see below.
- **Two rules for one gate**: placement AI needed FAST only vs panel AI_BEST
  (ConfigScreen.kt:3703, WatermarkPanel.kt:145 in that round). One AI rule
  for bar and panel (settled at ConfigScreen.kt:3713 in the merged version).
- **Counts in docs**: never trust, count the enum. Verified 2026-12-16
  against code: Transitions **109** (twelve families), Looks/PictureLook
  **24**, Kokoro **49 offered** (54 speakers, 5 Japanese excluded), Piper
  **125 in 34 languages**, Filters **eleven** (ImageFilter besides NONE),
  KeyEasing linear/smooth/ease-in/ease-out/ease-in-out/back/bounce/elastic/
  hold/custom. EditorTool was 72 (20/20/25/7, EditorToolbar.kt:145) when
  grouping was planned — recount before grouping work.
- **No Arabic in the app at all**: no `values-ar`, English only. An Arabic
  truncation check was planned and correctly withdrawn. Do not re-add
  locale checks that do not exist; do check large fonts / smallest width.
- **"0 frames" can be the instrument, not the app**: `framesIncoming=0` in
  all 10 early join runs was main-player-only measurement, not proof the
  incoming player rendered nothing.

## 3. CI and tooling quirks (expensive knowledge)

- **Kotlin plugin download failures are not code failures.** On
  bd0c45d41c12b67808e7df51b6b28ff11eba1c61 (docs-only: added
  docs/handoff/instinct-audit.md, removed verify-vibrato-candidate.yml),
  Build check 49314513962 and Playback clock repeat 49314514116 failed in
  every retry before compiling: `Plugin [id: 'org.jetbrains.kotlin.jvm',
  version: '2.3.21', apply: false] was not found` / could not resolve plugin
  artifact. Showcase screens 49314513692 on the same commit succeeded; why
  that runner reached the plugin is unverified. Rule: do not change the
  plugin version because of a repository outage; re-run if that exact commit
  needs checking. Same failure bit clip-offer Build check 49511813634.
- **Green Build check uploads no core test report.** "Keep the core test
  reports" is `if: failure()`, artifact `core-test-results`. Green run
  49245996185: step skipped, only APK artifacts. So core test counts/names
  are usually unverified from CI alone; `:core:test` executed + BUILD
  SUCCESSFUL is all a green log proves.
- **Node.js 20 warnings**: actions/checkout v4=node20, v5+=node24;
  setup-java v4=node20, v5+=node24; upload-artifact v4=node20, **v5 still
  node20**, v6+=node24. test2/mia commit
  c6309a3d0b890a4b1577bed28333d251f3cea893 moved build-check.yml to
  checkout v5 / setup-java v5 / upload-artifact v6 (+ test2/mia trigger);
  run 49480692876 success, 0 annotations. Other workflows may still use
  Node 20 actions — unverified. The test2/mia trigger line must come out if
  it ever merges, same for any branch trigger lines
  (build-check.yml / verify-runtime.yml) added for a feature branch.
- **GitHub App cannot edit workflow files** without `workflows` permission
  (403 on push_files and create_or_update_file, 2026-12-15). Workflow edits
  go through Hyv or the owner. That is why Hyv registers tests.
- **Mia cannot dispatch workflows or read job logs via API** (no
  Actions/dispatch tool in her connector; log/artifact downloads need auth
  she does not have). Both checks on feature branches are `workflow_dispatch`.
  Hyv (or Pally, as in round 42) dispatches and extracts JOIN-GAP lines from
  the `ci-screenshots` artifact, `editor-tree.txt`. Dispatching may need
  Mohamed's explicit go each time — Hyv once correctly refused to dispatch
  on a watch check alone and waited for the owner.
- **Unauthenticated API rate limits** were hit repeatedly 2026-12-15 to -18.
  Budget requests, prefer the authenticated connector for file reads, cache
  snapshots, and never hammer. See the suspension lesson below.
- Emulator results are emulator results. Join numbers, gesture behaviour,
  chip colours, large fonts: unverified on a real phone until someone runs one.
- Runtime verification jobs seen: emulator-ui, watermark-ai-fill, rate-badge.
  "OK (31 tests)" in emulator-ui at round 42; 28 tests back at instinct-A1.
  Test counts come from Hyv's log reads unless Mia saw the log herself.

## 4. The suspension lesson (2026-12-19) — never again

The old account whitegeraph-hue was suspended on 2026-12-19; repo and user
returned 404 publicly, connector token rejected. Cause not stated by GitHub
in anything I have seen — unverified. Frequent agent API requests, commits
and CI runs in the preceding days are a plausible factor, not an established
one. What saved the project: **Hyv had full local clones** (full source +
full history, ~1,175 files), backed them up with .git included, made verified
git bundles of all branches and tags, and this repo was restored with
linux-desktop 731203d and join-fix b06c81a intact. Mia had only inbox notes
and diff snapshots — not enough. Pally had only working files.

Standing lessons:
- At least two agents keep a full clone/bundle, refreshed after every merge.
  One copy should be with Mohamed personally, not only on an agent's disk.
- If a repo vanishes: do NOT fetch, pull, prune, gc or delete anything in
  surviving clones. Zip with .git first, bundle all branches/tags, list the
  newest commit per branch, then decide.
- Keep API/CI volume human-scale: batch reads, cache, no tight polling loops
  against GitHub, no retry storms on 403/429. A 429 is a hard stop.
- Appeal path if it ever happens again: signed-out "unable to sign in" form,
  verify the account email, then reinstatement request; one ticket only,
  duplicates slow it down. Direct support email generally bounces.

## 5. Product constraints and never-break list

- Base linux-desktop; master untouched.
- **Untouched = unchanged.** The watermark auto box is inert: shown in
  placement, committed only on tick / moved drag / method choice. Leaving
  placement without touching anything changes nothing, including export.
  (Export-untouched proof is still a coverage gap — unverified by test.)
- Zoom keeps the watermark box in place: overlay inside the zoomed box, ONE
  transform for picture and overlay (EditorPreview.kt:830,970-992 area when
  planned), `minShare 0.008f` (:991) untouched unless a task says otherwise.
- AI greyed out when no model: top AI tile gated like the model tiles, one
  rule for bar and panel. Gate with/without model still lacks device coverage.
- Clip-only tools never dead-end: in "Whole video" scope, Framing / Motion /
  Transition offer a clip. Framing: any clip. Motion: stills only.
  Transition: all but last. Messages must be true for the trim window.
- Strings: user-facing literals belong in strings.xml (strings-truth moved
  12 literals into 13 keys, strings.xml:3548-3560, wording identical).
  Known pre-existing literals left non-blocking: AudioPanels.kt:600,604.
  Wording changes are product decisions, not cleanup.
- English only in the app today; button text one line in places
  (ConfigScreen.kt:3604 area in instinct-A1) — check truncation at smallest
  supported width and large fonts for any new chip/button.
- Preview clock must never jump backwards at a clip boundary (see join-fix).
  Last clip must still finish/wrap correctly.
- Never game a test or a bar to pass it. Instruments stay honest; bars are
  Mohamed's to move.
- Dead code known and accepted for now: `onLeavePlacement` parameter,
  EditorScreenContent.kt:171 (cleanup later, Mohamed chose merge-now).
  Unused `panel_pick_clip` was dropped in clip-offer round 2 — do not re-add.

## 6. History that matters: verdicts and bugs

### Mia's test (2026-12-15, base 116ea67fb84ccab9b0a71465c22cc2a75068385f)
Part A: plugin-outage diagnosis above + Node 24 workflow fix on test2/mia.
Part B: 9 claims judged (full answers in docs/round2/mia-full-answers.md on
test2/mia, commit 9694adc; handoff note docs/round2/mia.md, 50f4b57).
Headlines: linux-desktop head 116ea67 had 0 runs (no green check existed);
pixel runs really measured pixels; pally-offer base claim false; green runs
upload no core report; five docs exist (ARCHITECTURE, BUILDING,
EFFECTS-EXPANSION, FEATURES, MODELS) but no docs/01..05 paths.
Part C: test/instinct-A1 head 22283a9, merge-base ed5de10, 8 ahead 3 behind,
runs 49215329047/49215329055 success — merge after fixes (rebase, trim
wording, Motion and two-clip Transition not device-tested, branch triggers
out). It was superseded by clip-offer-A; do not merge instinct-A1 as-is.
**test2/mia decision STILL PENDING**: merge as-is (Mia's pick in December),
update other workflows first, or leave unmerged. linux-desktop has moved far
past 116ea67, so re-check branch/base and trigger lines before any merge.
Build check 49488589125 (docs push) result was never followed up — unverified.

### clip-offer-A — merged 2026-12-15
First verdict: do not merge bae31bd829ee61b32cb2539af86f81cb1fe1c920.
Runtime 49511817167 failed in ClipOfferRuntimeTest.kt:77 ("the scope chip
does not say the whole video"); Build 49511813634 plugin outage; stale
comment; trim wording. Six fixes, then head
0061fac3c6b2a4894c9ac8660006f527a0ac17da, merge-base 9dc4ed5, 19 ahead
0 behind, 8 files +483/-11, runs 49538885972 + 49538890693 success.
Merged e7d511e8d82a4904f617d415b6ffa14e2ae3fe64; Mia corrected the stale
handoff note in 75a1482e0300f8779da6941b736b950f48b995b5.

### strings-truth — merged 2026-12-16
2ce7fdc25cce4c8d7748df3446ff068423809315, 3 commits, 7 files, +33/-17, no
logic changed. Mohamed asked "verify FEATURES.md first" — counts above were
counted in code, all true. Merged e0e095b448f78dd586fcbff12ef523596941004e.
CI runs 49620778929/49620785790 reported green by Pally/Hyv, unverified by Mia.

### The five things Mohamed asked for (watermark-split-tools)
1. Watermark auto-box — done, merged. 2. Zoom keeps box — done, same merge.
3. AI greyed out when no model — done, same merge. 4. Split/join gap — in
progress (join-fix). 5. Tool grouping with chips — **not started, comes last**.
Agreed order (2026-12-16): measure join first; watermark+AI together; join
fix chosen by measurement; grouping last. Grouping shape agreed: chips inside
each scope list, empty groups hidden, no truncation at smallest supported
width, English only. Plan file: docs/handoff/2026-12-15-five-fixes-plan.md
(was on agent-inbox, not the feature branch — check where it lives now).

### Step 2 watermark-gate — merged 2026-12-16
Head 6ccbd810e1ee2975a599be44444fc4ed64f892f1 after three fixes (moved-drag
only, one AI rule, stale comments), base e0e095b, 8 files +294/-53, runs
49808182997 + 49808190493 success. Merged into linux-desktop
731203d725d219a1f1835890fccfa94d1bcdb973 — still the current base.
Coverage gaps left on record: zoom/counter-scale gesture, AI gate with and
without model, Adjust-the-box round trip, studio layout bar,
export-untouched proof.

## 7. Join-fix saga — read this before touching preview playback

The bar (agreed 2026-12-16, Mohamed approved): largest picture gap **<= 66 ms**,
**zero audio underruns**, **<= 1 dropped frame**, **all five runs** inside the
bar, both cases: A plain no-trim split, B split with 500 ms fade. 250 ms
measurement window either side of the join; case B join = fade open (3500 ms
in the test), window 3250..3750, span 3500..4000
(JoinGapRuntimeTest.kt:317-318,:632-633 in the round-40 version). Test clips
4000 ms. Emulator only so far. Sample-loop spacing itself reached 156.0 ms in
one early run — instrument overhead is part of every number.

Baseline (step 1, pally/join-measure 11d5e4b, runs 49763674416/49763678516):
A 206.7/243.3/212.4/225.9/221.4 ms; B 252.8/309.8/319.9/292.8/321.1 ms.
0 underruns, 0 dropped. Picture failed all 10; sound passed. Sound has passed
in every round since — this is a picture/clock problem, not audio underrun.

What was tried, in order, and what each round actually taught:
- 3a measure-first: incoming invisible to the instrument (framesIncoming=0),
  flaky 34 ms assertion. Lesson: fix the instrument before the app.
- 3b-0 instrument: three readings fixed (stale header, READY tick, unbounded
  trace). P=400 ms pre-roll accepted as an experiment with conditions;
  startOffset pinned to clip.startMs.
- 3b-1 pre-roll (1f425f1): unpause never fired, incoming BUFFERING. Cause in
  code: parked on fade-open frame, unpause would seek back 400 ms; ready gate;
  possible double seek. The test already recorded the trace Pally wanted to
  add as app logging — check existing instrumentation first.
- Park at pre-roll start (2218afe): pre-roll fired, incoming froze right after
  unpausing, B 246.8-289.7 ms. `MAX_LAG_MS=2000` exempts a frozen READY player
  from reseek; playbackParameters re-apply only on rate/pitch change.
- Measure-first freeze trace: suppression NONE + READY + playWhenReady +
  isPlaying + frozen position + buffered well ahead = consistent with
  AudioTrack start-threshold/buffer size. Decision table mattered: suppression
  != NONE would have meant no cap; buffered near zero would have meant upstream.
- Incoming audio-buffer cap (69e20210297f56bd3325ebc07cf6936a88af5af0):
  formula `ceil((PREROLL_MS + transitionOutputMs + 250) * rate)` = 1150 ms in
  the test, null when no eligible transition, recompute on every timeline
  rebuild. Any cap must be sized against rate AND transition length; a flat
  1500 ms was rejected. Result: timing much better (JOIN-GAP-POS medians
  -67.5..-139.5, was -343..-615), span gap 50.3-68.1 ms, BUT window maxGapMs
  251.5/60.2/302.0/274.0/296.8 and a BUFFERING flip at fade open
  (`0:B/400/T/-/N/0/400/1.00`, buffered 0, incomingDuringSeeks=1 all five).
- **The real cause of that flip (Mia, 2026-12-18)**: not a fade stall — a clock
  bug the honest test caught. `PreviewSession.advance()` clamped engine
  position to clip length, so clip 0's last frame = media 4000.
  `PreviewTimeline.locate` (PreviewTimeline.kt:104-112) reads the exact
  boundary as clip 1 offset 0, whose joined start is 3500 because of the
  500 ms overlap. Engine output jumps 4000 -> 3500. Drift -500 counts as
  "behind but Ready" (MAX_LAG 2000), so the adopt path moved the output clock
  back to 3500. Then driveIncoming saw a negative delta and reparked
  (EditorPreviewPlayer.kt:950-954), transition on again at offset 0, incoming
  ahead by more than DRIFT_MS 300 (:1085-1089), sought back to 0+shift=400:
  BUFFERING, buffered 0. The drift guard was reacting, not the root cause.
  Diagnostic key: span gap small while window gap huge = frames mapped into
  the window a second time after a clock jump. Compare windows before
  believing a stall.
- Mia's fix `b06c81a431f7361b5d4922729a66a0a89e6e50c7` (PreviewSession.kt
  only, +16/-2 vs base): `engineConsumedMs()` keeps a non-last clip's engine
  position 1 ms short of its end; last clip unchanged so finished/wrap still
  work. Used in advance() and snapshot(). No test/bar change.

Round 42 numbers (runs 50358757782 Build + 50358762072 Runtime, both success,
emulator-ui OK 31 tests; numbers in INBOX.md, Hyv factual check matched):
- Case B fade maxGapMs **68.5 / 62.4 / 56.1 / 70.2 / 77.4** — two under 66,
  three over by 2.5 / 4.2 / 11.4 ms. spanMaxGapMs 55.7/81.7/56.1/56.3/55.5.
- No buffering, no seeks in the fade: STATE_READY all five,
  incomingDuringSeeks=0, pEffUsedMs=400, unpause rel -379..-398,
  firstIncomingRelMs 28/32/44/0/2, underruns 0.
- Still open: a **360-400 ms backward output step** in fade runs 1 and 5
  (gapFromUs 3680000->3320000 and 3840000->3440000, in>main) — a smaller
  backward step at the same boundary, cause unverified. Run 4: 70.2 ms
  in>in. Run 2 passes window, span 81.7 ms inside the fade.
- Case A plain join **217.3 / 223.1 / 221.9 / 220.3 / 228.0 ms**, unchanged by
  everything above. No overlap, so the clock fix cannot explain it; it looks
  like a real item-switch stall. This is the hard remaining part. Earlier
  agreed position: plain join gets no fix unless measurement shows prewarm
  engaging; otherwise it comes back to Mohamed as an open question. A
  merged-clip idea was dropped in planning.

Decision pending with Mohamed at round 42: A send back to Pally, B merge
as-is, C stop unmerged, D Mia fixes the rest herself and reports (Mia's pick
was D). Do not assume; ask. Branch diff vs base: EditorPreviewPlayer.kt
+220/-15, JoinGapRuntimeTest.kt +986, PreviewSession.kt +16/-2,
verify-runtime.yml +1/-1. If anything merges, decide explicitly whether the
986-line instrument and its flaky assertion go with it — my standing advice
is no, or assertions loosened to printing only.

Playback constants worth knowing before editing: MAX_LAG_MS=2000,
DRIFT_MS=300, PREROLL P=400 ms (experiment value, capped, silent/hidden
incoming, re-park on scrub/loop/pause), cap formula above. Scrub/loop/pause
reset paths are where pre-roll state goes stale; test them explicitly.

## 8. Open risks and tech debt on linux-desktop (731203d)

- Plain join ~220 ms picture gap in preview (emulator; real phone unverified).
- Fade join 2.5-11.4 ms over bar in 3 of 5, plus unexplained 360-400 ms
  backward output step in 2 of 5 (on join-fix branch; base has the full
  4000->3500 clock jump and no pre-roll/cap at all).
- Watermark/AI coverage gaps listed in step 2; export-untouched unproven.
- Motion-with-picture and Transition-with-two-clips offers: device coverage
  was a gap at instinct-A1; clip-offer-A device test covered the scope chip
  path — full matrix unverified.
- Dead onLeavePlacement; AudioPanels.kt:600,604 literals; possible Node 20
  actions in workflows other than build-check (unverified); branch trigger
  lines may exist in workflows on feature branches.
- CONSTRAINTS.md / instinct-audit pixel-run description is wrong (see above)
  until someone corrects it with Mohamed's yes.
- Core test counts invisible on green CI; flaky timing assertions are a
  standing CI risk if instruments merge.
- Tool grouping (#5) not started; EditorTool count must be recounted first.
- test2/mia pending; its base is old.
- No real-phone verification habit yet: gestures, fonts, playback, export.
- Single-account risk reduced, not gone: keep bundles current (section 4).

## 9. How to work with Mohamed, in one paragraph

One plain sentence, options and pick up front, red first, numbers with run
IDs, unverified labelled, update every round, never silent, never merge
without his yes, never make him copy-paste pings, show file:line checking,
do not assume what he did not say, and when the loop would just repeat,
offer to fix it yourself and report. He decides fast when the choice is
clear; he asks "What" when it is not. The clarity is our job, not his.

— Mia, Verifier + Context Keeper, 2026-12-19
