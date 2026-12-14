# Constraints

What "good enough to ship" means here, in his terms. Every rule below cost us something; the
bug that taught it is named, so the next lane does not relitigate it. Read this before you
change anything. Do not weaken a rule to make a change pass: if a rule is wrong, change it in
its own commit, say why, and say what replaces it.

## The six rules

**1. A claim carries its run id, and a green that could not have failed does not count.**
Taught by the fill job reporting success while its own log said the instrumentation was never
found and nothing was pulled, and by the debug harness ending in `exit 0` while its annotations
said the suite had crashed. Both looked green from the outside.
In practice: quote the run id, the exact assertion or annotation, and the log line. If the step
that produced a green could have passed while running nothing, it is not green.

**2. Every feature has a device test that measures the exported file, not the code.**
Taught by the blur that read fine and left a white block in the file: 0.505 of the mark still
white after blurring, against 1.000 before (hand-measured, no run id). And by the watermark panel, whose method choice was
only proven once a test drew a box with a finger, tapped the method, exported, and measured the
file the editor wrote.
In practice: the test opens the app, does the gesture a person does, exports, decodes the output
and asserts on pixels.

**3. Nothing ships with a crash reachable by a finger.**
Taught by the box drag: `IllegalArgumentException: Cannot coerce value to an empty range: maximum
-21.0 is less than minimum 0.0`, thrown from a pointer event in `CropOverlay.free`, on the
gesture he does every morning. Drawing and dragging measured the box minimum differently, so a
box drawn below the dragging minimum was already in the crash's range.
In practice: every gesture on the picture is exercised by a device test that drags, resizes and
pinches, and a crash anywhere in it fails the run.

**4. A control that does nothing with no explanation is a bug.**
Taught by a 190x90 drag that made no box and said nothing, and by a scope chip that changed its
own label without changing what ran. He has said twice that this is the worst kind of control.
In practice: if a gesture is refused, say why on screen; if a control can be tapped, something
must change.

**5. Labels never truncate, in Arabic or English.**
Seen in our own export sheet, where the resolution chip read `Origi…` instead of "Original".
A label that is cut is a label that lies about what the control is.
In practice: check the longest label in both languages at the smallest supported width, on a
device, before calling the screen done.

**6. No merge that takes files whole from a branch that is behind.**
Taking a file whole from an older commit silently reverts whatever the target branch changed in
it. It nearly cost us the rate-badge fix, which the release lane had landed on the same file
while a lane was working from a stale checkout.
In practice: rebase on the target first, then take the change, then read `git diff` before
committing. A whole-file copy from a stale branch is never the merge.

## The numbers the next change has to meet

Hand-measured on the device, decoded from the exported file, on `ci-two-clips.mp4`, box
`244,146,56,26`, mark `248,150,296,168` (hand measurement, no run id).

The two runs once cited here,
49136970772 and 49157181056, are frame-timing and screenshot runs on
split-config, not a pixel measurement, as the 2026-12-14 audit found.


| What | Plain | Fill | Blur (after the fix) |
|---|---|---|---|
| White inside the mark | 1.000 | 0.000 | 0.000 |
| Edge over the box | 5.0 | 0.0 | 0.8 |
| Picture outside the box, changed levels | — | 0.05 | 0.08 |
| Box brightness against the picture beside it | 56.7 | 56.7 | 101.2 |

The box's minimum side is **24dp**, one number for drawing, moving, resizing and pinching. A
drag under it grows to it instead of vanishing. A 60x50 drag on a 1080x2400 screen must make a
box, and dragging and resizing that box must not crash.

A blur keeps some of the mark's light: that last row is the honest size of the patch, and a
change that makes it worse is a regression even if the white count still reads zero.

## The floor

- No test skipped, disabled or deleted to reach green.
- No assertion loosened without the new number and the reason in the commit message.
- No build step whose status is the pipe's rather than the build's: `set -o pipefail`.
- No CI step that can pass while running nothing, including one that greps a log that was
  never written.
- This file is not weakened in the same commit as the change it is blocking.
