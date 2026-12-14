# Audit: everything Instinct touched, plus security

Read-only audit of whitegeraph-hue/FFmpegGUI at 2026-12-14, ordered by Mohamed.
Nothing was changed by the audit itself. Every fact came from the GitHub API, a
file read whole and grepped locally, or a run's metadata; where a thing could not
be checked it is marked unverified.

Base for every comparison: linux-desktop 45f12b937146fa74120bda9d5d1a5931a0f60580.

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

### CONSTRAINTS.md - FIX
Six rules, each tied to the bug that taught it; they hold up as process. What
fails is its own rule 1. The numbers table is presented as measured ("Measured on
the device, decoded from the exported file, on ci-two-clips.mp4, box
244,146,56,26, mark 248,150,296,168 (runs 49136970772 and 49157181056)") and
neither cited run is that measurement: both are the workflow "Open the editor in
the debug build" on split-config at 3f6daae0c5 and f287b5c378, whose steps build
the debug APK, build the on-device tests, measure the editor's dex frames, enable
KVM and look at the screen, and whose artifacts are debug-editor-build-log and
debug-editor-proof. No step decodes an exported file. Rule 2's "0.505 of the mark
still white after blurring, against 1.000 before" carries no run id at all, which
rule 1 forbids. Those numbers may be right; they are uncited, not disproven.

### docs/handoff/A1-pally.md and A1-fo.md - KEEP both
Not duplicates: two builders, two verdicts ("merge after fixes", "no") on the
same request. The checkable issues are true. A1-fo issue 1 is exact:
ConfigScreen.kt:554 calls clipToolTarget(...) and the file imports only
LaneSpan/TimeSpan/Clip/Timeline from core.timeline. A1-pally's "a green
build-check uploads no JUnit report" is exactly right, see 2(a).

### .github/workflows/ - KEEP, one structural caveat
14 files; 73 of the last 100 commits touching this path are by an Instinct
identity. build-check.yml is correct and used: :core:test with set -o pipefail and
five retries. Its test-report step is if: failure(), so a green run can never
carry a test artifact: green proves compilation and that :core:test exited 0 in
the log, not which tests ran. Verified live: 49204257169 green, step skipped;
49223460020 red, step ran.

### docs/ARCHITECTURE.md (231,597 B) - KEEP, full accuracy unverified
Matches module and file names seen elsewhere; not read line by line.

### docs/BUILDING.md - KEEP, one outdated line
AGP 9.1, Gradle 9.3.1, JDK 17, compileSdk 37 and the pinned-AAR flow match the
workflows. Step 1 sends the reader to the marcomorosi06 account; this repo is
whitegeraph-hue/FFmpegGUI.

### docs/FEATURES.md, docs/MODELS.md, docs/EFFECTS-EXPANSION.md - UNVERIFIED
Present and substantial (23,904 / 39,444 / 9,742 B); not audited claim by claim.

### scripts/ - KEEP the used ones
33 files. fetch-ffmpeg-kit-next.sh is called by build-check.yml every run.
check-model-pins.py, export-ai-markers.py and build-ffmpeg-kit-next.sh are
referenced by workflows or the model pin system. verify-vibrato-candidate.yml
had no run in the 100 most recent (Dec 13 18:34 to Dec 14 11:54) while
verify-showcase.yml and verify-playback-clock.yml both ran on the head commit
(49245996223, 49245996286): likely dead.

### Device tests (app/src/androidTest, 20 files) - KEEP
This is the substance of rule 2. Per-test results at head were not collected.

### docs 01 to 05 - DO NOT EXIST
There is no docs/01..05 at head or on master. The five project documents exist as
Word files, not in the repo. Any instruction to "read docs 01-05" points at
nothing.

## 2. The two known problems

### (a) A JUnit result tied to the wrong CI run - CONFIRMED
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

### (b) Two numbers recalled rather than measured - best candidate found
CONSTRAINTS.md's table, as above: every cell presented as measured on runs that
measure something else. What could not be done: open those runs' artifact zips,
so the measured value cannot be supplied here.
One number that was measured: ConfigScreen.kt at head is 195,734 bytes, exactly the
size the pally-A1 commit message quotes.

## 3. Cleanup done

The owner picked: delete the spent lanes (C1A), mark the constraints numbers (C2A),
fix the build guide (C3), delete test/pally-A1 (C4), remove the dead vibrato
workflow after a check (C5).

Branches: 53 before, 41 deleted in one pass, 14 after, verified from the API.
Run 49297953845, conclusion success, its log "deleted=41 missing=0 failed=0".
Every live branch survived: master, linux-desktop, split-config, test/pally-offer,
test/fo-A1, test/instinct-A1. The cleanup branch removed itself and left no
workflow behind.

## 4. Security, and what was done about it

38 open dependency alerts, none in the app: 33 in
scripts/model-export-requirements.txt, a helper file used only by the CI jobs that
convert AI models and never shipped in the APK. One high (torch 2.9.1,
GHSA-63cw-57p8-fm3p, fixed in 2.10.0), two low (torch), thirty filelock 4.2.7
(5 medium, 25 low, fixed in 4.3.0). Alert numbers 1 to 33.

Done on 2026-12-14: Dependabot security updates turned on (it then opened two
repair branches on its own); code scanning turned on with default setup for
Kotlin and Java, its first run 49297926198; secret scanning already on with 0
alerts and push protection enabled.

Not done, and why: bumping the two packages by hand needs a machine with internet
to regenerate the 725 hash lines (the fixer's own branches are the clean route);
pinning the 50 action uses on the 8 linux-desktop workflows to commit SHAs needs
eight whole-file rewrites, safer from a paired Mac with one script.

Workflow permissions are otherwise tight: contents: read at the top of every
workflow, contents: write only in jobs that publish releases, persist-credentials
false there, no pull_request_target, no echoed secrets.

Secrets: clean. No AWS keys, GitHub tokens, Google keys, Slack or Stripe tokens,
PEM blocks in either tree (798 and 1,169 files), no .env, no keystores, no
local.properties. One real item: signing/ffmpeggui-release-key.tar.enc, 10,272 B,
linux-desktop only, added 0da92e7953 on 2026-12-10. Genuinely encrypted
(OpenSSL Salted__, 7.98 bits per byte), AES-256-CBC, PBKDF2 300,000. Medium: the
repo is public, so the file can be attacked offline forever; the passphrase is
the only door.

App surface: MainActivity exported for shared files (its purpose), launcher
activities exported, PreviewPlaybackService exported but guarded to trusted
controllers, ExportService/WorkService/FileProvider not exported, allowBackup
false. No keystore in the repo; the release workflow deliberately produces an
unsigned APK signed by hand. The FFmpeg and sherpa-onnx AARs are checked against
pinned SHA-256s, the Python tooling installs with --require-hashes, and every
imported model is verified against a pinned SHA-256 before use.

## 5. What this audit could not check

- Artifact contents of those two split-config runs (no authenticated download in
  that session), so the pixel values stay unverified.
- Workflow run logs in general: run metadata, job steps and artifact names were
  used instead.
- File lists of all 449 Instinct commits individually.
- Repo-wide code search: this fork is not indexed, so a global dead-code or
  secret sweep needs a local clone.
- Branch protection details for master: the endpoint refused the read; the branch
  list reports master as protected.
- 53 of 55 branches were not searched for secrets; master and linux-desktop were.
