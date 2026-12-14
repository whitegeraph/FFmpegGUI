# A1 - the three clip-only tools offer a clip (Pally)

Builder: Pally. Branch test/pally-A1 at 4014f0d242895c050db689be632643fdeb6be3a8 (2026-12-14 05:17:07 +0200), cut from linux-desktop ed5de10d63e8bd1f76ba5f1cb124d44fde20dfbd.
Builder note: none was present in the repository when this verdict was written.
Diff: 5 files, 193 insertions, 0 deletions (git diff --stat linux-desktop...test/pally-A1).

## Verdict
merge after fixes

## Issues
1. The wiring is not applied. docs/pally-A1-configscreen-wiring.patch is committed but ConfigScreen.kt on the branch is byte-identical to linux-desktop (git diff --quiet exits 0), so nothing calls ClipOnlyToolOffer and the three dead ends are unchanged on the branch.
2. The rule is tool-agnostic. core/src/main/kotlin/com/cuscus/ffmpeggui/core/editing/ClipToolOffer.kt:35 takes no tool, so all three tools are offered the same clip. Motion's row entry exists only for a still (ConfigScreen.kt:1230), so offering a video clip leads to a clip where Motion is absent. Transition passes hasNext into TransitionContent (ConfigScreen.kt:2098, 2109), so offering the last clip lands in a panel that cannot act.
3. The button reuses scope_clip "Clip %1$d" (app/src/main/java/com/cuscus/ffmpeggui/ClipOnlyToolOffer.kt:47), so it reads like the header chip beside it; a tap on the chip can satisfy an assertion meant to prove the offer.
4. No run on a patched tree, no device run, nothing shows the panel rendering or a tap taking the offer.

## Verified by me
- The patch applies cleanly to linux-desktop's ConfigScreen.kt (patch -p1, no rejects). The result hashes to 34759dc49203224dd2bb374df9f3d1942e445238, matching the builder's claim. The patched file has 3 ClipOnlyToolOffer calls and 0 panel_pick_clip.
- selectClip is (String?) -> Unit at ConfigScreen.kt:641, matching the composable's onPickClip parameter.

## Unverified
- Run 49204257169 (green build-check on 4014f0d) was not opened by me. The claim that :core:test executed is unverified, and a green build-check uploads no JUnit report, so the six tests have no artifact behind them.
