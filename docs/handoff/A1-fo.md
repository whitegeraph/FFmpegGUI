# A1 - the three clip-only tools offer a clip (fo)

Builder: fo. Branch test/fo-A1 at 616f65dbba2223f039908c53c323e4fa79e128f7 (2026-12-14 05:58:47 +0000), merge-base with linux-desktop ed5de10d63e8bd1f76ba5f1cb124d44fde20dfbd.
Builder note: none was present in the repository when this verdict was written.
Diff: 5 files, 108 insertions, 41 deletions.

## Verdict
no

## Issues
1. Does not compile. ConfigScreen.kt:554 calls clipToolTarget(...), and the file imports only LaneSpan (105), TimeSpan (106), Clip (119) and Timeline (120) from core.timeline; there is no import for clipToolTarget, which is in package com.cuscus.ffmpeggui.core.timeline. Unresolved reference. The builder reports run 49223460020 red at :app:compileDebugKotlin with this as the first error; the missing import is confirmed from the file itself.
2. Behaviour differs from the request. The panel renders the tool's live controls bound to a clip that is not in focus, while the header still reads "Whole video", and Framing's write path changes from updateScope to per-clip updatePanelClip (ConfigScreen.kt:551-559 and 2256-2280). That is a silent mismatch between what the screen says and what the code edits.
3. Transition still dead-ends on the last clip: TransitionContent is rendered with hasNext false (ConfigScreen.kt:2101-2134) and there is no way to move from there.
4. Motion does not check the target is a still: StillMotionContent is rendered for whatever panelClip is (ConfigScreen.kt:2262-2272), while the app only offers Motion for a still (ConfigScreen.kt:1230).
5. Index spaces are mixed. clipToolTarget takes playheadSegment as an index into playingClips (core/src/main/kotlin/com/cuscus/ffmpeggui/core/timeline/ClipToolTarget.kt:8) while the clips list is timeline order; with a transition those can differ. None of the four tests covers it.
6. The branch was force-pushed once (fbbf7ea to 616f65d), so earlier run ids no longer point at a reviewable head.

## Verified by me
- merge-base with linux-desktop is ed5de10d, as claimed.
- The missing import, from the file itself: four core.timeline imports, and clipToolTarget appears once, at line 554.

## Unverified
- Run 49223460020 (red) was not opened by me; the compile failure is confirmed independently from the source.
- The local JUnit report timestamped 2026-12-14T05:58:05Z is a builder-environment run, not a published run id, and is not verifiable by me.
