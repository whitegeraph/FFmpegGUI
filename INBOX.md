TASK_ID: strings-truth
BRANCH: merged into linux-desktop; pally/strings-truth deleted
HEAD_SHA: e0e095b448f78dd586fcbff12ef523596941004e
BASE_SHA: 75a1482e0300f8779da6941b736b950f48b995b5
NEXT: NONE

## Merged

`pally/strings-truth` at `2ce7fdc` is merged into `linux-desktop`, which is now
`e0e095b448f78dd586fcbff12ef523596941004e`, parents `75a1482e` and `2ce7fdc`. Master
untouched at `5744861`.

Mia's verdict was merge with nothing blocking, and the owner's approval is recorded here.
Both checks were green on the merged head: build check `49620778929`, runtime verification
`49620785790` with the emulator job finishing 29 of 29 tests and none failed.

The two PanelHints Mia flagged as pre-existing literals (`AudioPanels.kt:600` and `:604`)
are outside what he asked for: one is a second hint in the same block, and the other is the
long vibrato explainer. They are untouched and not lost; they are the next obvious pair if
he wants the count lower.

## What landed

Twelve literals became thirteen keys in `strings.xml`, wording unchanged: the voice presets
title, the blocked-effect hint, the render-blocked banner (scope list as an argument), the
blocked tile's suffix (`\u0020` before the bracket, because Android trims a leading space),
the two clip-scope notes, the colour recipes title and hint, the sound-cue button and its
hint, the normalise clip hint, and the photosensitivity warning. `CreativePanels.kt` gained
`androidx.compose.ui.res.stringResource`. Two log lines stayed literals, and no string value
holds a bare apostrophe.

`docs/FEATURES.md` now matches the code at `e0e095b`: 109 transition kinds in twelve families,
24 looks all named, ten easings with ease in and ease out apart, eleven filters besides None,
and Kokoro's 49 offered voices beside the model's 54 speakers with the five Japanese ones
said plainly. Piper's 125 in 34 languages, Spleeter's five stems, the three cut-out models
and the seven-page tour were already true and are unchanged.

## Loose ends

- `helpers/strings-fix` is still on the remote from an earlier attempt. It holds nothing that
  is not in linux-desktop now. Deleting it is a one-line push whenever the owner says so.
- The device check's Gradle route prints "Finished N tests" rather than "OK (N tests)"; both
  are the same 29 tests.
