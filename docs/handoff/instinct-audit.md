# Audit: everything Instinct touched, plus security

Read-only audit of whitegeraph-hue/FFmpegGUI, ordered by Mohamed. Every fact came
from the GitHub API, a file read whole and grepped locally, or a run's metadata;
where a thing could not be checked it says so.

First read at linux-desktop 45f12b9 on 2026-12-14. Corrected on 2026-12-15 against
dc18de5, after the owner pointed out that one paragraph of it was wrong. The
correction is recorded in the last section rather than quietly rewritten, because
an audit that hides its own error is worth nothing.

## 0. Scope: "Instinct" is five identities

Over 559 commits reachable from linux-desktop:

| author string | commits |
|---|---|
| Instinct Agent <agent@instinct.com> | 197 |
| Instinct agent <agent@instinct.local> | 148 |
| Instinct <instinct@local> | 68 |
| Instinct (for whitegeraph-hue) <352237100+whitegeraph-hue@users.noreply.github.com> | 33 |
| Instinct <instinct@users.noreply.github.com> | 3 |
| **total** | **449 of 559 (80%)** |

Others: marcomorosi06 59, Marco 12, whitegeraph-hue 34, Mohamed 1, FFmpegGUI
contributors 4. First Instinct commit 2026-11-22T11:51Z, last 2026-12-14T03:12Z.
Any per-author claim has to name which spelling.

## 1. What exists, and its verdict

### CONSTRAINTS.md - corrected, and the correction is in the file
Six rules, each tied to the bug that taught it. What was wrong was not the rules but
the provenance of its numbers table, and my first reading of it said the opposite of
the truth: the table WAS measured, by run 49136970772, whose annotation reads "white in
the box: 1.000 before, 0.000 filled, 0.000 blurred" and whose log shows
WatermarkMethodsRuntimeTest exporting methods-plain, methods-fill and methods-blur from
ci-two-clips.mp4 and decoding a frame at 3000ms from each. Run 49157181056 measured
the same way and carries its numbers in its log rather than its annotations. Two
things in the table were genuinely wrong and are fixed: the brightness row's Plain
cell held 56.7, which is the picture-beside value, where the box reads 174.2; and
rule 2's 0.505 has no run id anywhere, which is now stated as hand-measured with the
fixed blur at 0.000 from the run above.

### docs/handoff/A1-pally.md and A1-fo.md - keep both
Not duplicates: two builders, two verdicts ("merge after fixes", "no") on the same
request. The checkable issues are true. A1-fo issue 1 is exact: ConfigScreen.kt:554
calls clipToolTarget(...) and the file imports only LaneSpan/TimeSpan/Clip/Timeline
from core.timeline. A1-pally's "a green build-check uploads no JUnit report" is
exactly right, see 2(a).

### .github/workflows/ - keep, one structural caveat
14 files on linux-desktop after the vibrato removal; 73 of the last 100 commits
touching this path are by an Instinct identity. build-check.yml is correct and used:
:core:test with set -o pipefail and five retries. Its test-report step is
if: failure(), so a green run can never carry a test artifact: green proves
compilation and that :core:test exited 0 in the log, not which tests ran. Verified
live: 49204257169 green, that step skipped; 49223460020 red, it ran.

### docs/ARCHITECTURE.md (231,597 B) - keep, full accuracy unverified
Matches module and file names seen elsewhere; not read line by line.

### docs/BUILDING.md - fixed 2026-12-15
Step 1 told the reader to clone the original author's fork; it now points at this
one, in commit 116ea67, and the original author's name appears in the file zero
times.

### docs/FEATURES.md, docs/MODELS.md, docs/EFFECTS-EXPANSION.md - unverified
Present and substantial (23,904 / 39,444 / 9,742 B); not audited claim by claim.

### scripts/ - keep the used ones
33 files. fetch-ffmpeg-kit-next.sh is called by build-check.yml every run.
check-model-pins.py, export-ai-markers.py and build-ffmpeg-kit-next.sh are
referenced by workflows or the model pin system. verify-vibrato-candidate.yml was
removed 2026-12-14; its script stays as a hand tool.

### Device tests (app/src/androidTest, 20 files) - keep
This is the substance of rule 2. Per-test results at head were never collected by me.

### docs 01 to 05 - do not exist
There is no docs/01..05 at head or on master. The five project documents exist as
Word files, not in the repo. Any instruction to "read docs 01-05" points at nothing.

## 2. The two known problems

### (a) A JUnit result tied to the wrong CI run - confirmed
- The claim: the A1 work is backed by green build-check run 49204257169 on
  test/pally-A1 at 4014f0d242895c050db689be632643fdeb6be3a8, with "six cases" of
  :core:test.
- That run: one job, success, core step success, "Keep the core test reports"
  skipped, artifact list empty. No JUnit XML exists for it.
- The report that does exist belongs to the other builder's red run 49223460020 on
  test/fo-A1 at 616f65dbba2223f039908c53c323e4fa79e128f7, failure at
  :app:compileDebugKotlin, artifacts core-test-results id 16723170018 (134,201 B)
  and build-check-log id 16722149815 (4,302 B).
So the only JUnit XML in that pair came from a run that went red on the app, and a
green run from another branch was quoted for the tests.

### (b) The numbers that had no run behind them - resolved for the table, open for 0.505
- The numbers table: it was measured, by 49136970772, as quoted in section 1. My first
  reading said no step decoded an exported file; that was wrong.
- One table cell was copied from the wrong column: the brightness Plain cell held the
  picture-beside value. Fixed 2026-12-15.
- Rule 2's 0.505 of the mark still white after blurring has no run id anywhere in the
  repo. It is now recorded as a hand measurement, with the run-backed fixed blur of
  0.000 beside it. Nobody has yet shown where 0.505 came from.

## 3. Cleanup, done

The owner picked: delete the spent lanes (C1A), mark or fix the numbers (C2A), fix the
build guide (C3), delete test/pally-A1 (C4), remove the dead vibrato workflow after a
check (C5).

- Branches: 53 before, 41 deleted in one pass, 14 after, verified from the API. Run
  49297953845, conclusion success, log "deleted=41 missing=0 failed=0". Every live
  branch survived: master, linux-desktop, split-config, test/pally-offer, test/fo-A1,
  test/instinct-A1. The cleanup branch removed itself and left no workflow behind.
- test/fo-docs deleted 2026-12-15, its two document edits having landed with wording
  corrections.
- test/pally-offer: the three helper files removed in 19a49ed (the code-rewriting
  workflow, its Python script, the second build-check copy). That commit has no CI on
  purpose: the workflow that ran on that branch was one of the files it removed. Its
  last green is run 49280239991 at b09fd8b, which also produced the installable app.
- Pull requests #1 (filelock) and #2 (torch) closed, and both dependabot branches
  deleted. Filelock's change landed on linux-desktop instead, with PyPI's hashes.
  Torch was refused: its lock still carried 2.9.1's hashes, torchvision 0.24.1 pins
  torch==2.9.1 exactly, and 2.13 expects a different driver stack.

## 4. Security, and what was done about it

33 open dependency alerts, none in the app: all in
scripts/model-export-requirements.txt, a helper file used only by the CI jobs that
convert AI models and never shipped in the APK. One high (torch 2.9.1,
GHSA-63cw-57p8-fm3p, fixed in 2.10.0), two low (torch), thirty filelock 4.2.7
(5 medium, 25 low, fixed in 4.3.0).

Done on 2026-12-14 and 15: Dependabot security updates turned on; code scanning turned
on with default setup for Kotlin and Java, first run 49297926198; filelock bumped to
4.3.0 on linux-desktop; secret scanning already on, 0 alerts, push protection
enabled.

Still open, and why: torch needs a deliberate upgrade (torchvision 0.28, the five
model sets rebuilt, the fingerprints in the app remade) rather than a merge; the 50
action uses on the 8 linux-desktop workflows are pinned to tags, not commit SHAs, and
rewriting eight files is safer from one script than by hand.

Workflow permissions are otherwise tight: contents: read at the top of every workflow,
contents: write only in jobs that publish releases, persist-credentials false there,
no pull_request_target, no echoed secrets.

Secrets: clean. No AWS keys, GitHub tokens, Google keys, Slack or Stripe tokens, PEM
blocks in either tree (798 and 1,169 files), no .env, no keystores, no
local.properties. One real item: signing/ffmpeggui-release-key.tar.enc, 10,272 B,
linux-desktop only, added 0da92e7953 on 2026-12-10. Genuinely encrypted (OpenSSL
Salted__, 7.98 bits per byte), AES-256-CBC, PBKDF2 300,000. Medium: the repo is
public, so the file can be attacked offline forever, and the passphrase is the only
door.

App surface: MainActivity exported for shared files (its purpose), launcher
activities exported, PreviewPlaybackService exported but guarded to trusted
controllers, ExportService/WorkService/FileProvider not exported, allowBackup false.
No keystore in the repo; the release workflow deliberately produces an unsigned APK
signed by hand. The FFmpeg and sherpa-onnx AARs are checked against pinned SHA-256s,
the Python tooling installs with --require-hashes, and every imported model is
verified against a pinned SHA-256 before use.

## 5. What this audit could not check

- Artifact contents: no JUnit zip was ever opened, so per-test results at head and the
  pixel values inside the proof artifacts stay unverified.
- Whether the filelock bump changes any ONNX byte: unverified until the next markers
  rebuild runs.
- Repo-wide code search: this fork is not indexed, so a global dead-code or secret
  sweep needs a local clone.
- Branch protection details for master: the endpoint refused the read; the branch list
  reports master as protected.
- 53 of 55 branches were not searched for secrets; master and linux-desktop were.
- File lists of all 449 Instinct commits individually.

## 6. Correction of this audit, 2026-12-15

The owner read run 49136970772 and said its annotation carries pixel numbers, which
this audit had denied. He was right, and a check of the run's annotations and log
confirmed it for both cited runs. Three things changed here: that paragraph is
replaced with the quoted evidence; "38 open dependency alerts" became the measured
33; and the build guide is recorded as fixed rather than pending. The lesson is the
one CONSTRAINTS.md already states: a claim carries its run id, and this audit made a
claim about a run it had not opened.
