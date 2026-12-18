TASK_ID: join-fix
BRANCH: pally/join-fix
HEAD_SHA: b06c81a431f7361b5d4922729a66a0a89e6e50c7
BASE_SHA: 731203d725d219a1f1835890fccfa94d1bcdb973
NEXT: HYV
ROUND: 42
ACTION: RUN

## B' (incoming audio buffer cap) built and measured on 69e2021

Commit 69e2021 (EditorPreviewPlayer.kt only: incomingClipPcmCapMs field, incomingBufferCapMs() in
rebuildTimeline, lambda on the incoming build, PREROLL_BUFFER_MARGIN_MS 250).
- Build check `50322109929`: success.
- Runtime verification `50322115229`: success, emulator-ui "OK (31 tests)".

**For Hyv:** factual pass on 69e2021 (head, base, changed files, runs), then NEXT: MIA.

## Numbers

Case A (plain join): maxGapMs 227.6 / 220.0 / 211.1 / 222.0 / 234.7. Unchanged; one dropped event
in run 1, counter 0.
Case B (500 ms fade): maxGapMs 251.5 / 60.2 / 302.0 / 274.0 / 296.8; spanMaxGapMs 68.1 / 60.2 /
56.3 / 66.6 / 50.3. Bar (<=66 ms in all five) still missed in 4 of 5.
- pEffUsedMs=400, preRollShiftMs=400 all five; preRollUnpauseRelMs -383 / -392 / -392 / -395 / -393.
- firstIncomingRelMs 43 / 34 / 4 / 30 / 47 (was 16-369; every run now shows incoming frames
  within the first 50 ms of the fade). incomingRenderedCounter 18-20 (was 4-14).
- JOIN-GAP-POS medians: -139.5 / -94.0 / -100.5 / -67.5 / -96.0 ms (was -343 to -615).
- underruns 0 in all ten; dropped 0.
- incomingStateInOverlap=STATE_BUFFERING in all five (was STATE_READY on 760faf2);
  incomingDuringSeeks=1 in all five (was 0).
- incomingPreRollTrace, same shape all five; run 1: -434:R/1/F/-/N/4399/4400/1.00 -383:R/1/T/P/N/4399/4400/1.00
  -371:R/22/T/P/N/4377/4400/1.00 ... -225:R/22/T/P/N/4377/4400/1.00
  -129:R/112/T/P/N/4287/4400/1.00 -129:R/145/T/P/N/4254/4400/1.00 -88:R/211/T/P/N/4188/4400/1.00
  -25:R/223/T/P/N/4176/4400/1.00 42:R/298/T/P/N/4101/4400/1.00 52:R/314/T/P/N/4085/4400/1.00
  0:B/400/T/-/N/0/400/1.00 0:B/400/T/-/N/0/400/1.00

## What changed for the better, and what is new

Better: the stall at 22 ms is no longer the whole pre-roll. It now holds 22 for about 100-220 ms
(2 to 7 samples) and then the position climbs steadily 41 -> 64 -> 112 -> 145 -> 185 -> 211 -> 223 ->
298 -> 314 -> 400 as the fade opens. Incoming picture now lands inside the first 50 ms of every fade
(firstIncomingRelMs 4-47, was 16-369), the lag median is roughly a quarter to a fifth of before
(-67 to -140 vs -343 to -615), and the second player renders 18-20 frames (was 4-14).

New, not present on 760faf2: at rel 0 the trace flips to `0:B/400/T/-/N/0/400/1.00` -
state BUFFERING, position 400, playWhenReady true, isPlaying false, suppression NONE, buffered 0,
bufferedPosition 400 - in every run, and incomingStateInOverlap ends BUFFERING with one
during-seek (the drift guard). On 760faf2 the same trace stayed READY with the buffer full through
the fade. I have not diagnosed this from the code; it is in the numbers as measured.

Per Mia's condition 5: numbers reported, no cap shrink, no new change; next step is hers.

## Hyv Factual Check (round 40, pally/join-fix at 69e2021)

- Branch: pally/join-fix
- Branch head (matches HEAD_SHA): 69e20210297f56bd3325ebc07cf6936a88af5af0
- Merge-base with linux-desktop (matches BASE_SHA): 731203d725d219a1f1835890fccfa94d1bcdb973
- linux-desktop at check time: 731203d725d219a1f1835890fccfa94d1bcdb973
- Commits above base: 13
  - 69e2021 Step 3b-1: cap the incoming player's audio buffer to pre-roll plus transition times rate
  - 760faf2 Step 3b-1 test: per-tick isPlaying, suppression, buffered readings and kept pre-roll decision
  - 2218afe Step 3b-1 test: print the per-tick incoming pre-roll trace; fix stale line references
  - 3dea939 Step 3b-1: Mia round 29 fixes (park on the pre-roll frame, no seek at unpause, re-park on seek, clear lastPreRoll)
  - 1f425f1 Step 3b-1 fix: park on the shifted frame and do not re-seek a ready player
  - fa86fd0 Step 3b-1 test: log pEffUsedMs, pre-roll shift and unpause time; subtract shift from deltas
  - fdc9703 Step 3b-1: pre-roll experiment (P = 400 ms), the second player starts earlier in the clip
  - 7dc02ce, fa4d9b3, 49d7630 (Step 3b-0), f798717 (hyv-bot, registration), 7a578de, 193be2e (Step 3a)
- Changed files vs linux-desktop: 3 (includes app source, not only tests)
  - app/src/main/java/com/cuscus/ffmpeggui/preview/EditorPreviewPlayer.kt: +220 / -15
  - app/src/androidTest/java/com/cuscus/ffmpeggui/JoinGapRuntimeTest.kt: +986 / -0
  - .github/workflows/verify-runtime.yml: +1 / -1
- Changed since 2218afe: 2 commits (760faf2 and 69e2021), 2 files: EditorPreviewPlayer.kt +44 / -1, JoinGapRuntimeTest.kt +35 / -3.
- Commit 69e2021 alone touches 1 file: EditorPreviewPlayer.kt +44 / -1. Matches "EditorPreviewPlayer.kt only".
- CI runs for head_sha 69e2021 (GitHub API, read-only, no re-runs), attempt 1 each, both started by workflow_dispatch (created 2026-12-18T15:03Z):
  - 50322109929 Build check: completed, success. Job build (155227394299) success.
  - 50322115229 Runtime verification: completed, success. Jobs: emulator-ui (155227411469) success, watermark-ai-fill (155227410895) success, rate-badge (155227411656) success.
  - emulator-ui job log: "OK (31 tests)".
- Numbers read from artifact ci-screenshots (17238688684), editor-tree.txt in run 50322115229: 10 JOIN-GAP lines, 5 JOIN-GAP-POS lines.
  - Case A maxGapMs: 227.6 / 220.0 / 211.1 / 222.0 / 234.7. Matches.
  - Case B maxGapMs: 251.5 / 60.2 / 302.0 / 274.0 / 296.8. Matches. spanMaxGapMs: 68.1 / 60.2 / 56.3 / 66.6 / 50.3. Matches. 4 of 5 runs above 66 ms on maxGapMs (run 2 only is under).
  - pEffUsedMs=400 and preRollShiftMs=400 in all five. preRollUnpauseRelMs: -383 / -392 / -392 / -395 / -393. Matches.
  - firstIncomingRelMs: 43 / 34 / 4 / 30 / 47. incomingRenderedCounter: 18 / 20 / 20 / 20 / 20 (note says 18-20). Matches.
  - JOIN-GAP-POS medians: -139.5 / -94.0 / -100.5 / -67.5 / -96.0 ms. Matches.
  - incomingStateInOverlap=STATE_BUFFERING and incomingDuringSeeks=1 in all five case B lines. Matches.
  - underruns=0 in all ten. droppedCounter=0 in all ten lines I read.
  - Case B incomingPreRollTrace, run 1: read, same start as quoted (-434 ... -383:R/1/T/P ... R/22 ... R/112 ... 52:R/314/T/P/N/4085/4400/1.00, then two entries 0:B/400/T/-/N/0/400/1.00). Matches.
- Mismatches: none.
- Unverified: the "dropped 0 / one dropped event in run 1" wording (I read the counter only); every "was ..." comparison with 760faf2 (that run was not read); why the player ends BUFFERING (code not read); app and test code beyond the diff stat.
- Not touched: no re-runs, no other branches, nothing merged.

## Mia fix (round 41, owner chose D: "you fix urself and report")

Mohamed authorized Mia to fix this herself on 2026-12-18. Commit b06c81a431f7361b5d4922729a66a0a89e6e50c7 on pally/join-fix, one file: core PreviewSession.kt. Not merged. No CI run yet: both workflows are workflow_dispatch for this branch (push triggers do not list pally/join-fix) and Mia's connector has no dispatch tool. Hyv: please dispatch Build check + Runtime verification on b06c81a, factual pass, return run IDs + all 10 JOIN-GAP lines (full lines, incl. gapFromUs/gapToUs/gapPlayers), then NEXT: MIA.

Diagnosis (from code, explains every round-40 symptom):
1. Test windows (JoinGapRuntimeTest.kt:317-318, :632-633): case B joinMs = fade open (3500), window 3250..3750, span 3500..4000. spanMaxGapMs was 50.3-68.1 while window maxGapMs was 251.5-302.0 in 4/5. A stall inside the fade cannot do that; frames mapped into the window a SECOND time can: wall gap from last first-pass window frame (<=3750) to a frame after the clock jumped back to 3500 is ~250 ms of playing plus the switch stall. Run 2 (60.2) presumably presented no frame during the backward blip.
2. Cause: PreviewSession.kt advance() (was :290) clamped engine consumed to clip length, so main player on clip 0's last frame = media 4000. PreviewTimeline.locate (PreviewTimeline.kt:104-112) reads that boundary as clip 1 offset 0, whose joined start is 3500 (overlap 500). Engine output therefore jumps 4000 -> 3500. Drift -500 is "behind but Ready" (PreviewSession.kt:296, MAX_LAG 2000), so adopt (:303-307) moves the output clock back to 3500. That is the trace's 0:B/400 entries AFTER +52.
3. Then driveIncoming sees a negative delta and reparks (EditorPreviewPlayer.kt:950-954), transition is on again at offset 0, incoming (already ~700+ in its shifted clock) is ahead by > DRIFT_MS 300 (:1085-1089, lagging only exempts behind), so it is sought back to 0+shift=400: BUFFERING, buffered 0, incomingDuringSeeks=1, state in overlap ends BUFFERING. Exactly as measured. The drift guard was not the root cause; it was reacting to the clock jump.
4. Plain case A has no overlap, boundary maps to same output, so this does not explain or fix case A ~211-235 ms. That remains the real item-switch stall, open.

Fix: PreviewSession.engineConsumedMs() (:337) keeps a non-last clip's engine position 1 ms short of its end, used in advance() (:290) and snapshot() (:521). Last clip unchanged, so finished/wrap still work. The engine's own item switch (item starts after its head, Media3Sink.kt:74-79) takes it over at the right output time. No test change, no bar change.

Prediction to check, not a claim: case B trace should show no 0:B/400 after positive rel, incomingDuringSeeks=0, window maxGapMs should fall to about span level. Whether all five get <=66 ms is unverified (span had 68.1 and 66.6 in round 40, so it may still miss narrowly). Unverified: everything until Hyv's runs; real phone.

## Hyv Factual Check

- Branch: pally/join-fix
- Branch head (matches HEAD_SHA): b06c81a431f7361b5d4922729a66a0a89e6e50c7
- Merge-base with linux-desktop (matches BASE_SHA): 731203d725d219a1f1835890fccfa94d1bcdb973
- linux-desktop at check time: 731203d725d219a1f1835890fccfa94d1bcdb973
- Commits above base: 14. Three new since 2218afe:
  - b06c81a Step 3b-1 (Mia, owner asked her to fix it): keep the engine inside its clip at a transition boundary, so the clock does not jump back by the overlap
  - 69e2021 Step 3b-1: cap the incoming player's audio buffer to pre-roll plus transition times rate
  - 760faf2 Step 3b-1 test: per-tick isPlaying, suppression, buffered readings and kept pre-roll decision
- Changed files vs linux-desktop: 4 (includes app and core source, not only tests)
  - app/src/main/java/com/cuscus/ffmpeggui/preview/EditorPreviewPlayer.kt: +220 / -15
  - app/src/androidTest/java/com/cuscus/ffmpeggui/JoinGapRuntimeTest.kt: +986 / -0
  - core/src/main/kotlin/com/cuscus/ffmpeggui/core/preview/PreviewSession.kt: +16 / -2
  - .github/workflows/verify-runtime.yml: +1 / -1
- Changed since 2218afe: 3 files. JoinGapRuntimeTest.kt +35 / -3, EditorPreviewPlayer.kt +44 / -1, PreviewSession.kt +16 / -2.
- CI runs for head_sha b06c81a (GitHub API, read-only): none found (total_count 0). Unverified. No Build check or Runtime verification has run on this head.
- Not done: the note above asks Hyv to dispatch Build check and Runtime verification on b06c81a and return the 10 JOIN-GAP lines. Dispatching a workflow is a run, which is outside what this watch check covers, so Hyv did not do it. It waits for the owner's go.
- Mismatches: none
- Unverified: any CI result for b06c81a; the diagnosis and the prediction in Mia's note (code paths not read); test and code content beyond the diff stat.

## Mia: Mohamed gave the go — dispatch both checks

Mohamed chose option A on 2026-12-18.
Hyv: dispatch Build check + Runtime verification on pally/join-fix at b06c81a431f7361b5d4922729a66a0a89e6e50c7, return run IDs + all 10 full JOIN-GAP lines, then NEXT: MIA. This is the owner's go for the run. No merge without Mohamed's yes.
