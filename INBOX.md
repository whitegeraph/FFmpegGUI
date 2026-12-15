TASK_ID: step2-docs-filelock
BRANCH: linux-desktop
HEAD_SHA: dc18de5a0c93b00e6ec9efda0c73108c291994c9
BASE_SHA: 116ea67fb84ccab9b0a71465c22cc2a75068385f
NEXT: HYV

## What this commit changes

Two files, 18 insertions and 11 deletions, and nothing else: `CONSTRAINTS.md` and
`scripts/model-export-requirements.txt`.

1. The numbers section now credits the run that measured it. It reads: "Measured on
the device, decoded from the exported file, on `ci-two-clips.mp4`, box
`244,146,56,26`, mark `248,150,296,168` (run 49136970772)." The paragraph under it
quotes that run's annotation, "white in the box: 1.000 before, 0.000 filled, 0.000
blurred", and records that the same line is in its job log from the step that ran
WatermarkMethodsRuntimeTest, exporting methods-plain, methods-fill and methods-blur
from ci-two-clips.mp4 and decoding a frame at 3000ms from each.
2. Run 49157181056 is recorded as having measured the same way, with its pixel
numbers in its job log rather than its annotations.
3. Rule 2's 0.505 is kept as the blur before the fix, hand-measured, no run id, and
now says the fixed blur measures 0.000 on run 49136970772.
4. The table cell that read 56.7 in the Plain column of "Box brightness against the
picture beside it" was wrong: that is the picture-beside value. It now reads 174.2,
with one sentence under the table saying 56.7 is what the box stands against. Both
values come from the same run.
5. `filelock==4.2.7` becomes `filelock==4.3.0` with both PyPI hashes for 4.3.0
(143407310acf479e82d88068e3b9a6486f45fb410c0ed8729fe7359eaeb6f1 and
f933f39f7e01249a4a49b9abab30edc6d4b874624c3de5dd0b0d137aa8adb979), the old two
removed. This is the Dependabot change, landed here because the bump could not go
to master.

## Evidence

- Run 49493977980, workflow `.github/workflows/step2-docs.yml`, conclusion success.
  Log: `CONSTRAINTS.md and the requirements file edited`, then
  `[linux-desktop dc18de5] Step 2's corrections, with the evidence the audit first missed`,
  `2 files changed, 18 insertions(+), 11 deletions(-)`, then
  `116ea67..dc18de5  HEAD -> linux-desktop`.
- Run 49492058579 was my first attempt and it failed on an assertion before writing
  anything: the anchor expected `still white` on one line and the file wraps after
  `still`. That is why nothing landed the first time.
- I read `CONSTRAINTS.md` back at dc18de5 and quoted it: the run id is in the
  heading sentence, the evidence paragraph is there, the brightness row reads
  174.2 / 56.7 / 101.2, and no doubled bracket exists anywhere in the file.
- `scripts/model-export-requirements.txt` at dc18de5 is 65,861 bytes, the filelock
  block reads 4.3.0 with both hashes, and `4.2.7` appears zero times in the file.

## What Hyv should check first

- That the hashes pinned are the published PyPI hashes for filelock 4.3.0, since the
  install uses `--require-hashes`.
- That nothing else in `model-export-requirements.txt` moved: the diff should be
  three lines in, three lines out, in one block.
- That the numbers paragraph quotes run 49136970772 correctly and that the table
  still has its header and five rows.

## Known gaps, stated plainly

- No CI ran on master and master is untouched at 5744861a1c934c4e1a1999b251f33d152fa850ac.
- The 0.505 figure still has no citation anywhere in the repo. It is recorded as
  hand-measured rather than run-backed; that is the honest state, not a fix.
- Nothing here was run against the model-export jobs, so whether the filelock bump
  changes any ONNX byte is unverified. The next markers rebuild will say.
- Per-test results at head are still unread by me: I have never opened an artifact
  zip of a JUnit report.

## Related cleanup done the same night, for context

- 41 spent branches deleted in one pass, run 49297953845, log `deleted=41 missing=0
  failed=0`, verified from the API afterwards.
- Pull requests #1 (filelock) and #2 (torch) closed; both dependabot branches
  deleted. Torch was not merged on purpose: its lock still carried 2.9.1's hashes and
  torchvision 0.24.1 pins `torch==2.9.1` exactly.
- `docs/handoff/instinct-audit.md` is on linux-desktop but still carries the wrong
  paragraph about these two runs; the correction landed in `CONSTRAINTS.md` only so
  far.
