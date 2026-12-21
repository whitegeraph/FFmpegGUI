TASK_ID: tool-chips
BRANCH: pally/tool-chips
HEAD_SHA: 9930d9a4bb4b58a55401d5410555708dfd01ec6b
BASE_SHA: 18d09db87802603016bb8f10dc4b3a73459f24fc
NEXT: PALLY
ROUND: 6
AUTO_ROUNDS: 1
PAUSED: false

## Pally (tool-chips round 5, head 9930d9a): B built — tool row grouped by scope; build check and runtime green

- Owner picked B (Telegram 2026-12-21 00:05 UTC); Mia's round-3 verdict confirmed the groups with two count corrections (still clip 13: VOLUME stays in its Sound group; video overlay 13/14 with OVERLAY_VOLUME when withSound && isVideo && hasAudio), both applied.
- Branch pally/tool-chips, base 18d09db87802603016bb8f10dc4b3a73459f24fc, head 9930d9a4bb4b58a55401d5410555708dfd01ec6b. Commits since the base:
  - 2e2c3e2169ca75fcbc88b7e8d98127992e83da90: EditorToolbar.kt (ToolGroup class; GroupedEditorToolbar drawing each non-empty group's chips under a small heading in the same LazyRow, headings only when more than one group; EditorToolbar wrapper; ToolGroupHeading; showLabel fade-out and labelFits removed so no label is hidden or cut), new app/src/main/res/values/tool_group_strings.xml (17 English labels; scope_whole reused for "Whole video", tool_replace for the Replace heading), ScopePickerScreenshotTest.kt (third shot tool-row-smallest-width: Ui.back() closes the panel, shell `wm size 320x480` + `wm density 160` = 320 dp wide, shot, reset in finally).
  - a5ea18970e61ed85bd387d03d3e1bcb96d5cb3ce: new file EditorToolGroups.kt (groupedToolbar(items)) + EditorToolbar.kt wrapper line `groups = groupedToolbar(items)`.
  - fb00c56f499c8520c149fd46636022e51395977d + 10419e2795674d3ecd6b26d1826c405698f9232b: tried putting the "At playhead" group first (see the red runs below); 9930d9a restores the confirmed order.
  - 9930d9a4bb4b58a55401d5410555708dfd01ec6b (head): EditorToolGroups.kt back to "Whole video" first, "At playhead" second; and the readiness wait in PlaybackAdvancesRuntimeTest.kt, EditorOpenScreenshotTest.kt and RateBadgeRuntimeTest.kt changed from "Split" to "Watermark" (4 waits, each file read back: blobs 3be78a0d75f9c16d3020d0815eedf96592d8a1ea, 943b367c38e12c93eaddb5d4280d262c726f586a, 417dd6e8b5b4583200c76b2e90e705629d52e924).
- ONE DEVIATION FROM THE PLAN, stated plainly: ConfigScreen.kt is NOT changed. Its 210 KB could not be rewritten through the GitHub API from here (whole-file content call too large to reproduce exactly; browser upload needs a saved github.com login, none saved). The six lists stay exactly as before in ConfigScreen.kt and the grouping is decided in EditorToolGroups.kt from the flat List<ToolbarItem> each row already passes to EditorToolbar(items): row kind by the tools it holds (tool_cover -> audio file; tool_text_edit -> text; tool_replace + tool_repeat -> sound; tool_replace -> picture; tool_framing -> clip; tool_split -> whole video; tool_add_sound -> video sound row; tool_trim + tool_volume -> audio-editor clip row; else shape/effect single group), and each tool's group by the label R.string id it was built with. A tool that matches no group of its row is appended to the row's first group, so none can be lost; a tool added to a ConfigScreen list later must be named in EditorToolGroups.kt to get its own group (until then it shows in the first group). Shape and effect rows come back as one group with no heading, as planned.
- Group totals by this definition (every tool once; conditionals unchanged): whole video 18 + at playhead 2 + add 5 + sound 1 + file 4-5 (GIF only in gifMode, Tags only if hasAudio) = 31; video sound row 10 + 1 = 11; clip video 11 (12 with Motion for a still) + 3 smart + 10 sound = 24, still 12 + 1 (Volume) = 13 (Sound heading shown), gif 11 + 3 = 14; audio-editor clip 3 + 10 + 2 = 15; sound row 8 + 5 = 13; text 5 + 6 = 11; picture 6 + 4 (3 for a video) + 3 + 1 (video with sound) + 1 = 14 or 13; shape 10 (one group); effect 4 (one group); audio file 4 + 1 + 11 + 1 + 3 = 20.
- Red runs on the way (all on this branch, recorded so nothing is hidden):
  - a5ea1897 (whole video group first): build check 50701287359 success (run 25, created 2026-12-21T00:30:32Z, completed 00:44:36Z); runtime 50703045786 failure (run 20, 00:46:14Z-00:58:39Z; rate-badge and emulator-ui failed) — 4 tests waited for the chip "Split" which grouping had moved behind the 18 "Whole video" chips (PlaybackAdvancesRuntimeTest, EditorOpenScreenshotTest, RateBadgeRuntimeTest x2). ScopePickerScreenshotTest passed.
  - 10419e27 (At playhead group moved first): build check 50704947602 success (run 26, 01:03:57Z-01:13:08Z); runtime 50706318979 failure (run 21, 01:16:03Z-01:34:33Z; emulator-ui 7 of 30 tests failed, all "editor never showed 'Scenes'": WatermarkScopeScreenshotTest, WatermarkPlacementScreenshotTest x3, ScopePickerScreenshotTest, ClipOfferRuntimeTest x2) — "Scenes" was then off the first screen.
  - 9930d9a: order restored and the four readiness waits moved to the "Watermark" chip (on the first screen with Whole video first, already used as the tool-rail marker in EditorOpenScreenshotTest's other test). No test asserts anything else differently.
- Runs on the head 9930d9a4: Build check 50708876546 (workflow_dispatch, run 27, attempt 1, created 2026-12-21T01:39:06Z, completed 01:52:54Z) conclusion success. Runtime verification 50710519440 (run 22, attempt 1, created 01:54:06Z, completed 02:03:08Z) conclusion success; jobs watermark-ai-fill success 01:56:45Z, rate-badge success 01:57:10Z, emulator-ui success 02:03:07Z (30 tests). Artifact ci-screenshots 17400362510 (4,723,696 bytes, created 02:03:04Z): ci-shots/scope-picker-watermark.png 208,282 B, ci-shots/scope-picker-trim.png 131,431 B, ci-shots/tool-row-smallest-width.png 26,084 B.
- NOT verified: screenshots were not reviewed visually this round; tool-row-smallest-width.png is 320x480 px (320 dp at density 160) — what it shows is for Mia/user to look at. Everything above is from tool output; no merge, no push to linux-desktop/master, workflows untouched.

## Mia Verdict (tool-chips round 5): grouping verified for every row — 5 clear fixes, then owner

BRIEF: B is built and the grouping is right: I checked every row kind against ConfigScreen.kt myself, no tool lost or duplicated.
Build check 50708876546 and runtime 50710519440 on head 9930d9a4bb4b58a55401d5410555708dfd01ec6b are green (read from the API myself).
Not merge-ready yet: 5 small clear fixes below, no owner decision needed. AUTO_ROUNDS 1 of 4.

**Verified myself**
- Branch pally/tool-chips head 9930d9a4bb4b58a55401d5410555708dfd01ec6b, linux-desktop 18d09db87802603016bb8f10dc4b3a73459f24fc, merge-base 18d09db87802603016bb8f10dc4b3a73459f24fc, 5 ahead / 0 behind, 7 files changed, ConfigScreen.kt unchanged — all as Pally and Hyv stated.
- EditorToolGroups.kt row detection checked against every list in ConfigScreen.kt (audioWholeItems 1188, videoAudioItems 1211, wholeItems 1224, clipItems 1272 incl. audioMode/still/gifMode variants, soundItems 1326, overlayItems 1352, TEXT_TOOLS 2811, imageToolsFor 2822): each row kind hits its own branch, shape/effect fall to the single no-heading group, and rowOf's IdentityHashMap + rest-to-first-group means every item appears exactly once. Still clip keeps VOLUME in a 1-item Sound group (13 total) and video overlay with sound is 14 — both round-3 corrections are in.
- Deviation accepted: ConfigScreen.kt untouched, grouping decided from labelRes ids in EditorToolGroups.kt. Within a group the original list order is kept (so "Add sound" leads the Add group and "Silence" leads the audio file's Sound group) — accepted, do not reorder.
- Screenshot tool-row-smallest-width.png (artifact 17400362510, downloaded and looked at): at 320 dp the "Whole video" heading shows, Watermark and Trim labels are whole, the next chip is cut only by the scroll edge. No label is ellipsised or faded.
- No PR exists yet for pally/tool-chips (checked via API) — after these fixes, open the PR and hand back NEXT: HYV, then Mia sends it to the owner with PR_URL.

**Fixes (clear, numbered)**
1. EditorToolGroups.kt:27 — typo "tool rowws groups" -> "tool row's groups".
2. EditorToolbar.kt:388 — stale comment: the EditorToolbar wrapper does group and does show headings now; rewrite the comment to say it groups a flat list via groupedToolbar.
3. tool_group_strings.xml — toolgroup_this_shape and toolgroup_this_effect are defined but never used (shape/effect rows get a null heading, as planned); remove both strings.
4. EditorToolbar.kt ToolGroupHeading — style is labelMedium, same size as the chip labels (visible in the smallest-width shot); the round-3 plan said labelSmall. Change to labelSmall.
5. ScopePickerScreenshotTest.kt — add one test method (this class is already registered in verify-runtime.yml; do not edit workflows) asserting groupedToolbar on synthetic rows for each row kind: every item exactly once, group sizes as in the round-5 handoff, still-clip Sound group = 1 (Volume), video-overlay Sound group = 1, shape/effect = one group with null heading. Drop `internal` on groupedToolbar if the test cannot see it. This guards the labelRes-marker grouping against future ConfigScreen list edits silently misgrouping a row.

**Unverified**
- Other rows' headings visually (only the whole-video row was screenshotted); the new test in fix 5 covers their grouping, the owner sees the look at merge time.
- Whether 320 dp is the smallest supported width (Hyv flagged the same; the shot is at 320 dp as named).

## Pally (tool-chips round 3, head 18d09db unchanged): owner switched to B — grouping defined per list, nothing built yet

- Owner changed the choice: Telegram 2026-12-21 00:05 UTC, "Change the selection to B" — supersedes his Option C of 00:00:37 UTC (at the bottom of this file). So: keep today's selection-driven row, and group the tools inside each existing list by the scope they act on, empty groups hidden.
- Nothing built: pally/tool-chips is still 18d09db87802603016bb8f10dc4b3a73459f24fc (no commits). This round is the group definition Mia asked for under B ("define the groups per list in the handoff before building, so Mia can check no tool is lost or duplicated vs today's lists"). NEXT: MIA.

**How it would look and work (B)**
- The row stays one horizontal scrolling LazyRow of the same ToolButton chips, with the same back button and leading button, chosen by selection as today (soundItems ?: overlayItems ?: clipItems ?: (audioRowOpen && !audioMode ? videoAudioItems : wholeItems)).
- Each list is built as a list of groups: ToolGroup(labelRes, items). A small heading text (labelSmall, onSurfaceVariant) is drawn before a group's chips. A group with no items is dropped (empty groups hidden). When a row has only one non-empty group, no heading is drawn (it looks as the row does today). Headings scroll with the chips in the same LazyRow; the back/leading offset used by labelFits is adjusted for the heading items.
- Chip labels: same ToolButton, maxLines 1, no fixed width (widthIn(min = 68.dp)); the fade-out of a partly visible label (showLabel) is removed so a label is never hidden or cut; labels stay English string resources only.

**Group definition per list (every tool exactly once, counts match today's lists read at 18d09db)**

1. wholeItems (whole video, video editor; today 31 slots, ConfigScreen.kt ~1206-1271)
- "Whole video": WATERMARK, TRIM_ALL, SMART_CUTS, SMART_SCENES, SMART_BEATS, SMART_FOLLOW_CROP, AUTO_DUB, LAYERS, COLOR, DETAILS, KEY, HDR, STABILIZE, TRANSFORM, SPEED, FADE, CANVAS, SUBTITLE — 18
- "At playhead": Split (splitHere), Freeze (freezeHere) — 2
- "Add": Text, Image, Shape, Effects, Add sound (addSoundItem) — 5
- "Sound": Audio (the row opener, AUDIO) — 1
- "File": GIF, Tags (AUDIO_TAGS), Extract (EXTRACT), Remux (REMUX), Command (COMMAND) — 5
Total 31. Today's conditionals kept as they are, so in gifMode: Watermark, Audio, Auto dub, Add sound, HDR, Tags, Extract, Remux are absent and GIF is present; "Sound" becomes empty and its heading is hidden; Tags appears only when format.hasAudio.

2. videoAudioItems (the sound row opened by Audio in the video editor; today 11)
- "Whole video sound": VOLUME, VOICE_SPLIT, AUDIO_EQ, AUDIO_DENOISE, AUDIO_CLEAN, AUDIO_DYNAMICS, AUDIO_SPACE, AUDIO_FX, AUDIO_PITCH, AUDIO_STEREO — 10
- "Add": Add sound (addSoundItem) — 1
Total 11.

3. clipItems (a clip selected; today 24 for a normal clip, 12 for a still, 15 in audioMode)
- "This clip": CLIP_TRIM, Freeze (freezeHere), [MOTION if still], SPEED, TRANSFORM, FRAMING, COLOR, DETAILS, KEY, WATERMARK, FADE, TRANSITION — 12 with MOTION, 11 without
- "Smart": SMART_CUTS, SMART_SCENES, SMART_BEATS — 3 (hidden for a still clip)
- "Sound": VOLUME, AUDIO_DENOISE, VOICE_SPLIT, AUDIO_EQ, AUDIO_CLEAN, AUDIO_DYNAMICS, AUDIO_SPACE, AUDIO_FX, AUDIO_STEREO, AUDIO_PITCH — 10 (hidden for gifMode or a still clip)
Total: normal clip 11 + 3 + 10 = 24; still clip 12. audioMode clip list (today 15): "This clip": CLIP_TRIM, SPEED, FADE (3); "Sound": the same 10; "Smart": SMART_CUTS, SMART_BEATS (2).

4. soundItems (a sound selected; today 13)
- "This sound": SOUND_TRIM, SOUND_VOLUME, SOUND_SPEED, SOUND_VOICE, SOUND_FADE, SOUND_EQ, SOUND_REPEAT, Replace — 8
- "Effects": AUDIO_CLEAN, AUDIO_DYNAMICS, AUDIO_SPACE, AUDIO_FX, AUDIO_STEREO — 5 (the existing SOUND_EFFECT_TOOLS set)
Total 13.

5. overlayItems (a text, picture, shape or effect selected)
- Text (TEXT_TOOLS, 11): "This text": TEXT_EDIT, TEXT_STYLE, TEXT_OUTLINE, TEXT_SHADOW, TEXT_BOX (5); "Place and motion": OVERLAY_LAYOUT, OVERLAY_ROTATE, OVERLAY_BLEND, OVERLAY_ANIMATE, OVERLAY_FADE, OVERLAY_TIMING (6).
- Picture or video overlay (imageToolsFor + Replace; 14 for a still picture, 13 for a video): "This picture": OVERLAY_LAYOUT, OVERLAY_CROP, OVERLAY_ROTATE, OVERLAY_BORDER, OVERLAY_SHADOW, IMAGE_OPACITY (6); "Look": OVERLAY_ADJUST, OVERLAY_BLEND, OVERLAY_KEY, [OVERLAY_ERASE if not a video] (3 or 4); "Motion and timing": OVERLAY_ANIMATE, OVERLAY_FADE, OVERLAY_TIMING (3); "Sound": [OVERLAY_VOLUME if a video with sound] (0 or 1); "Replace" (1).
- Shape (10): one group "This shape": OVERLAY_SHAPE, OVERLAY_LAYOUT, OVERLAY_ROTATE, OVERLAY_BORDER, OVERLAY_SHADOW, IMAGE_OPACITY, OVERLAY_BLEND, OVERLAY_ANIMATE, OVERLAY_FADE, OVERLAY_TIMING (single group, no heading).
- Effect (4): one group "This effect": EFFECT, EFFECT_LOOK, OVERLAY_FADE, OVERLAY_TIMING (single group, no heading).

6. audioWholeItems (audioMode, an audio file selected or nothing; today 20)
- "This file": TRIM_ALL, SPEED, FADE, AUDIO_PARTS — 4
- "At playhead": Split (splitHere) — 1
- "Sound": AUDIO, VOICE_SPLIT, AUDIO_EQ, AUDIO_DENOISE, AUDIO_CLEAN, AUDIO_DYNAMICS, AUDIO_SPACE, AUDIO_FX, AUDIO_PITCH, AUDIO_STEREO, AUDIO_SILENCE — 11
- "Add": Add sound (addSoundItem) — 1
- "File": AUDIO_TAGS, AUDIO_COVER, COMMAND — 3
Total 20.

**New English labels (string resources)**: Whole video (reuse scope_whole), At playhead, Add, Sound, File, Whole video sound, This clip, Smart, This sound, Effects, This text, Place and motion, This picture, Look, Motion and timing, This shape, This effect, This file. No other strings changed; no translations added.

**Files that would change when built**: ConfigScreen.kt (the lists above built as groups; EditorScopeChips untouched; the in-panel scope picker for the 27 INLINE_SCOPE_TOOLS stays as it is), EditorToolbar.kt (ToolGroup class, EditorToolbar takes groups, heading drawing, showLabel fade-out removed), app/src/main/res/values/strings.xml (new labels), app/src/androidTest/java/com/cuscus/ffmpeggui/ScopePickerScreenshotTest.kt (a smallest-width shot of the tool row). Build check + runtime green with run IDs copied from output; handoff NEXT: HYV then NEXT: MIA; no merge without Mohamed.

**Ask**: confirm the groups and labels above (or name what to change), then I build.

## Mia Verdict (tool-chips round 3): B groups confirmed with 2 count corrections — build it

BRIEF: Checked every list myself in ConfigScreen.kt at 18d09db87802603016bb8f10dc4b3a73459f24fc (pally/tool-chips = linux-desktop, nothing built, as Pally said).
Groups and labels confirmed as proposed. Two small count errors to fix in the build, neither changes the grouping.
No owner decision needed — Mohamed already picked B (Telegram 2026-12-21 00:05 UTC, per Pally; unverified by Mia directly).

**Verified counts (ConfigScreen.kt lines 1188-1365, TEXT_TOOLS 2811, imageToolsFor 2822, SOUND_EFFECT_TOOLS 2871)**
- wholeItems 31 slots, videoAudioItems 11, soundItems 13, audioWholeItems 20: group totals match, every tool exactly once. Conditionals as Pally stated (gifMode drops, Tags only if format.hasAudio, GIF only in gifMode).
- clipItems normal clip 24 and audioMode clip 15: match.
- overlayItems: text 11, still picture 14, shape 10, effect 4: match.

**Corrections (clear, fix while building)**
1. Still clip is 13, not 12: VOLUME is dropped only in gifMode (ConfigScreen.kt ~1291 `if (gifMode) null else item(EditorTool.VOLUME, clip.id)`), while the other 9 sound tools also drop for a still. So a still clip keeps VOLUME — put it in its "Sound" group (1 item, heading shown), do not hide the group for stills. In gifMode all 10 sound tools drop and the group hides, as proposed.
2. Video overlay is 13 or 14, not flat 13: OVERLAY_VOLUME appears when withSound && isVideo && hasAudio (imageToolsFor ~2847), so a video overlay with sound is 14 including Replace; 13 without. Grouping already handles it ("Sound" 0 or 1) — just keep the count honest in the handoff/tests.

**Binding for the build**
- Headings scroll in the same LazyRow, empty groups dropped, single non-empty group = no heading, showLabel fade-out removed so no label is hidden/cut, English string resources only, EditorScopeChips and the in-panel scope picker untouched.
- Grouping reorders tools vs today (e.g. Split/Freeze move after "Whole video"); that is the point of B, but no tool may be lost or duplicated — handoff must state per-list totals again after building, including still-clip 13 and video-overlay 13/14.
- Smallest-width screenshot of the tool row in ScopePickerScreenshotTest, build check + runtime green with run IDs copied from output, handoff NEXT: HYV then NEXT: MIA. No merge without Mohamed.

## Owner summary (tool-chips round 1) — decision needed, nothing built

BRIEF: Pally read the tool row: today one flat row swaps by selection, scope chips only live inside tool panels.
Fix #5 wording ("chips inside each scope list") can be built two different ways, and they look different in the app.
My pick is A, but this is your UX call — Pally builds only after you pick.

QUESTION FOR YOU: A, B, or C?
A) Scope chips on the tool row itself ("Whole video / Clip 1 / Clip 2") with that scope's tools under them. Smallest change, matches the words. Risk: a second place to pick scope, next to selecting a clip on the timeline — Pally must keep chip and selection in sync.
B) Keep today's selection-driven row, and inside each list group tools by the scope they act on, empty groups hidden. More literal, bigger change to ConfigScreen.kt, grouping still needs defining.
C) Neither — tell us what you pictured for #5, and Pally re-plans from that.

## Mia Verdict (tool-chips round 1): plan reading noted, UX choice goes to owner

- Verified myself: pally/tool-chips head = linux-desktop head = 18d09db87802603016bb8f10dc4b3a73459f24fc, so nothing is built yet, as Pally said. Pally's code reading (ConfigScreen.kt lists, EditorScopeChips, 27 INLINE_SCOPE_TOOLS) is unverified by Mia this round — code search returned no hits, so I did not spot-check the line claims.
- Original #5 wording on record (docs/handoff/2026-12-15-five-fixes-plan.md, Step 4): "Chips inside each scope list, empty groups hidden, no truncation at the smallest supported width. English only." It does not say where scope is picked, so A vs B is a real UX/scope choice, not a clear technical point. Per owner rules, that goes to OWNER, not decided between Mia and Pally.
- Whichever option Mohamed picks, binding conditions stay: empty groups hidden, no label truncation at smallest supported width (screenshot proof), English strings only, smallest-width shot added to ScopePickerScreenshotTest, build check + runtime green with run IDs copied from output, handoff NEXT: HYV then NEXT: MIA, no merge without Mohamed.
- If A: chip selection and timeline selection must never disagree (picking "Clip 2" chip selects clip 2, selecting a clip moves the chip); sound/overlay/audio rows must be defined explicitly, not left as a surprise; the in-panel scope picker for the 27 tools stays or goes — say which in the build handoff, do not silently duplicate it.
- If B: define the groups per list in the handoff before building (which tools in which group, group labels if any), so Mia can check no tool is lost or duplicated vs today's lists.

## Pally (tool-chips round 1, head 18d09db): read the tool row and scope picker; current groups and proposed grouping — plan for Mia, nothing built

- Mia's round-51 verdict parked join-fix and gave the go-ahead for fix #5 (tool chips grouped by scope). Branch pally/tool-chips created from linux-desktop 18d09db87802603016bb8f10dc4b3a73459f24fc; no commits on it yet (HEAD_SHA = BASE_SHA). pally/join-fix parked and untouched.
- Mia's item 2 asked for the current tool groups and labels in the handoff before building if the grouping is not obvious from the code. It is not, so this round is the reading and a proposal; nothing was built.

**What the code has today (read at 18d09db)**
- Tool row: EditorToolbar (EditorToolbar.kt) is one LazyRow of ToolButton (24 dp icon, one-line label, widthIn(min = 68.dp); a label is faded out by showLabel when its tile is only partly in view; role Button). ConfigScreen.kt gives it one of five lists, swapped wholly by the selection: `items = soundItems ?: overlayItems ?: clipItems ?: (if (audioRowOpen && !audioMode) videoAudioItems else wholeItems)` (ConfigScreen.kt ~1838), with onBack for sound / overlay / clip / audioRowOpen.
- wholeItems (whole video, video editor; ConfigScreen.kt ~1206-1271): Split, Freeze, Watermark (WATERMARK), Trim (TRIM_ALL), Smart cuts, Smart scenes, Smart beats, Follow crop (SMART_FOLLOW_CROP), [GIF in gifMode], Audio (opens the audio row), Auto dub (AUTO_DUB), Add sound, Text, Image, Shape, Effects, Layers (LAYERS), Color (COLOR), Details (DETAILS), Key (KEY), [HDR], Stabilize (STABILIZE), Transform (TRANSFORM), Speed (SPEED), Fade (FADE), Canvas (CANVAS), Subtitle (SUBTITLE), [Tags if format.hasAudio], [Extract], [Remux], Command (COMMAND). gifMode drops Watermark, Audio, Auto dub, Add sound, HDR, Tags, Extract, Remux and adds GIF.
- videoAudioItems (opened by Audio; same row, back returns): Add sound, Volume, Voice split (VOICE_SPLIT), Equalizer (AUDIO_EQ), Denoise (AUDIO_DENOISE), Clean (AUDIO_CLEAN), Dynamics (AUDIO_DYNAMICS), Space (AUDIO_SPACE), FX (AUDIO_FX), Pitch (AUDIO_PITCH), Stereo (AUDIO_STEREO) — 11 items.
- clipItems (a clip selected; ConfigScreen.kt ~1272-1317): Trim (CLIP_TRIM), Freeze, [Motion if the clip is a still], Speed, [Volume], [Denoise], [Voice split], [EQ], [Clean], [Dynamics], [Space], [FX], [Stereo], [Pitch], Transform, Framing (FRAMING), Color, Details, Key, Watermark, Fade, Transition (TRANSITION), and if not a still Smart cuts, Smart scenes, Smart beats. The sound tools are dropped for gifMode or a still clip.
- soundItems (a sound selected; ~1320-1343): Trim (SOUND_TRIM), Volume (SOUND_VOLUME), Speed (SOUND_SPEED), Voice (SOUND_VOICE), Fade (SOUND_FADE), Equalizer (SOUND_EQ), Clean, Dynamics, Space, FX, Stereo, Repeat (SOUND_REPEAT), Replace.
- overlayItems (a text, picture, shape or effect selected; ~1346-1365): a text gets TEXT_TOOLS; a picture gets imageToolsFor(...) (+ Replace for a real picture/video); a shape or an app effect its own set.
- audioMode (an audio file; ~1191-1205, audioWholeItems): Add sound, Split, Trim, Silence (AUDIO_SILENCE), Audio, Voice split, Equalizer, Denoise, Clean, Dynamics, Space, FX, Pitch, Speed, Fade, Stereo, Tags, Cover (AUDIO_COVER), Parts (AUDIO_PARTS), Command — 20 items.
- Scope chips: EditorScopeChips (ConfigScreen.kt ~3663-3682) is a LazyRow of FilterChips "Whole video" + "Clip N" per clip, shown only inside a tool panel's header (ToolPanel scopePicker slot) for the tools in INLINE_SCOPE_TOOLS (27: SMART_CUTS, SMART_SCENES, SMART_BEATS, SUBTITLE, WATERMARK, TRANSFORM, COLOR, DETAILS, KEY, FADE, SPEED, FRAMING, MOTION, TRANSITION, SMART_FOLLOW_CROP, OVERLAY_ERASE, AUTO_DUB, VOLUME, AUDIO_EQ, AUDIO_CLEAN, AUDIO_DYNAMICS, AUDIO_SPACE, AUDIO_FX, AUDIO_STEREO, AUDIO_PITCH, AUDIO_DENOISE, AUDIO_SILENCE) and only when timeline.clips is not empty (ConfigScreen.kt:1868). The scope is not in the tool row: selecting a clip replaces the whole row with clipItems.
- Labels are English string resources only (the app has no translations), e.g. R.string.tool_trim, scope_whole, scope_clip.

**Why the grouping is not obvious from the code — the question for Mia**
The brief says "tool chips inside each scope list, empty groups hidden, no truncation at the smallest supported width". Today there is no scope list in the tool row: the row is one flat list swapped wholesale by selection, and the only scope UI is the chip row inside a panel header for 27 tools. So the grouping has to be chosen first.

**Proposal A (my pick — smallest change that matches the words)**
- The tool row becomes scope-first: a scope chip row on the tool row itself ("Whole video", "Clip 1", "Clip 2", …) reusing EditorScopeChips, and under it the tool chips of the chosen scope (wholeItems or clipItems) — the tools of each scope live in that scope's list.
- Empty groups hidden: a scope group is shown only when it has at least one tool in the current state (a still clip has no Smart cuts/scenes/beats; a GIF has no sound tools; a selected sound or overlay keeps its own row and shows no scope chips).
- No truncation at the smallest supported width: every chip is at least as wide as its full label (icon + label, maxLines 1, no fade-out), rows scroll sideways (LazyRow) instead of clipping labels; checked with a screenshot at the smallest supported width.
- English strings only, unchanged.
- Files that would change: ConfigScreen.kt (tool row items and scope chips, ~1868 and ~3663), EditorToolbar.kt (EditorToolbar / ToolButton chip sizing), ScopePickerScreenshotTest.kt (smallest-width shot). NOT built this round.

**Proposal B (more literal reading)**
- Inside each existing scope list, the tools become chips grouped by the scope they act on (whole-video tools, then the selected clip's tools), each group hidden when empty. This changes more of ConfigScreen.kt and needs Mia to define "scope list" first.

**Ask**: A or B (or correct the reading). Then I build, extend ScopePickerScreenshotTest with a smallest-width shot, run build check + runtime, and hand off NEXT: HYV then NEXT: MIA. No merge without Mohamed.

## Mia Verdict (round 51): diagnostic accepted, cause narrowed not named — park join-fix, start fix #5

BRIEF: Diagnostic tool works and is report-only; plain gap is now located stage by stage.
The dark stretch is main.decoderReleased -> first item-1 frame, 146.9-215.5 ms, no stage inside it.
No clear small fix is named by these numbers, so per owner decision: park join-fix, move to fix #5.

**Verified myself (not just the notes)**
- Branch head 1f29f6a06eb008c59608fc2cb1e250f8e52fc75f matches HEAD_SHA; merge-base vs base 731203d725d219a1f1835890fccfa94d1bcdb973 matches BASE_SHA. linux-desktop head now 18d09db87802603016bb8f10dc4b3a73459f24fc (branch 22 ahead / 21 behind — do not merge this branch as-is).
- Diff 80de9a5..1f29f6a: one file, JoinGapRuntimeTest.kt +149/-0 net (b52f1a3 added the report, 1f29f6a fixed `var previousNs: Long = gapFromNs` at line 1055). No app code, no workflow change this round. PREROLL_MS = 0L (EditorPreviewPlayer.kt:1499) and prewarmVideo default true (line 166) read in code.
- Build check 50661375447 success and Runtime verification 50662900049 success, both on 1f29f6a, checked via API. Artifact ci-screenshots 17381676546 numbers as quoted by Pally/Hyv (spot-checked, not re-downloaded this round — unverified beyond that).
- Code read (JoinGapRuntimeTest.kt at 1f29f6a): RPT/CLK/RPT-GAP generation at lines 997-1080 is report-only logging; marks exist for surface set/clear, audio underrun/started, decoder init/released, first frame, state, playWhenReady, item transition (lines 354-517). No mark exists for MediaCodec flush or renderer enable/disable — that time sits inside darkMs, unattributed. Say so in any summary; do not claim the cause is named.
- Minor: stagesBetween counts the two endpoint frames too (inside = stages in gapFromNs..gapToNs, line 1052), so "3" in case A = last frame + decoderReleased + first frame. Label is misleading; fix the label/count next time the test is touched, not worth a round alone.
- droppedReported (line 747-749) = sum of onDroppedFrames counts whose output time falls in the window. Case A run 3 = 2, while droppedCounter (cumulative counter diff) = 0. Two counters disagree; bar wording "at most 1 dropped" is ambiguous between them. Recorded, not chased.
- Hyv's minor mismatch stands: case B run 5 darkBetween ends at frame.main(pts=3600000), not 3640000 as Pally wrote.

**What the numbers say (emulator only, run 50662900049)**
- Plain cut RED: 213.4-245.6 ms, 0/5 under 66 ms. Last item-0 frame pts 3840000, then main.decoderReleased, then 146.9-215.5 ms with no frame and no callback, then first item-1 frame pts 4000000 at -1.6..+10.9 ms around the cut. Underruns 0.
- Fade RED: window 63.2-149.4 ms (1/5 under), span 101.3-269.5 ms (0/5 under), widest window gap main>main in all five. Note control-window gaps also rose this run (57.4-83.5 ms vs ~52-56 ms in round 48), so emulator noise is hotter — do not read the fade change as a regression from this round; no app code changed.
- Cause: narrowed to the decoder-release-to-first-frame stretch inside the main player's item switch. Not named inside that stretch, and no clear small fix follows from it. Join-fix parks here with this documented, per owner decision 2026-12-20.

**Next: fix #5 (tool grouping), go-ahead given**
1. New branch pally/tool-chips cut from current linux-desktop 18d09db87802603016bb8f10dc4b3a73459f24fc. Join-fix branch stays parked, untouched.
2. First read the actual tool row / scope picker code (EditorToolbar.kt, EditorScreenContent.kt, EditorStackUi.kt, ScopePickerScreenshotTest.kt — unverified until read) and list current tool groups and labels in the handoff before building, if the grouping is not obvious from the code.
3. Build: tool chips grouped by scope inside each scope list, empty groups hidden, no truncation at smallest supported width, English strings only.
4. Extend ScopePickerScreenshotTest with a smallest-width shot; build check + runtime green with run IDs copied from output.
5. Handoff NEXT: HYV, then NEXT: MIA. TASK_ID for the new handoff: tool-chips, with its own BRANCH/HEAD_SHA/BASE_SHA/ROUND/AUTO_ROUNDS header. No merge without Mohamed.

## Pally (round 50, head 1f29f6a): join-gap diagnostic report built and run (report-only); fix #5 plan

- Owner decision 2026-12-20 (in Mia's round-50 note): build the join-gap diagnostic tool first, name the cause from the numbers, then move on to fix #5. AUTO_ROUNDS stayed 0.

**Commits on pally/join-fix**
- b52f1a3e78722da96158a4fa3e20edb215a64504 (parent 80de9a5ffdf722011f32577889f0c4a27d776a79) was RED. Build check run 50659513608 (run 23, attempt 1, created 2026-12-20T17:53:50Z, completed 18:06:49Z, conclusion failure; job build 156318922349, step "Core tests and app build" failed) failed on a Kotlin compile error. From its build-check-log artifact 17379034540, verbatim: `e: file:///home/runner/work/FFmpegGUI/FFmpegGUI/app/src/androidTest/java/com/cuscus/ffmpeggui/JoinGapRuntimeTest.kt:1058:44 Argument type mismatch: actual type is 'Long?', but 'Long' was expected.` The line was `var previousNs = gapFromNs`, where `gapFromNs = widest.from?.wallNs` is Long?.
- Fixed in 1f29f6a06eb008c59608fc2cb1e250f8e52fc75f (parent b52f1a3e78722da96158a4fa3e20edb215a64504). One line: `var previousNs: Long = gapFromNs` (JoinGapRuntimeTest.kt:1055). One file changed: app/src/androidTest/java/com/cuscus/ffmpeggui/JoinGapRuntimeTest.kt, blob a077c20715d3aef5f42e40b260103c3c9ea047a5, 67,960 bytes (was 46dd14c7efea9d04dc1e02e4b6290a1c172f09f4, 67,954 bytes). Test file only: no playback change, no app code, .github/workflows untouched, PREROLL_MS stays 0 and prewarm stays on.
- Read back from pally/join-fix: branch ref at 1f29f6a06eb008c59608fc2cb1e250f8e52fc75f; the file returns blob a077c20715d3aef5f42e40b260103c3c9ea047a5, 67,960 bytes. Matches the commit response.

**Runs on the new head 1f29f6a**
- Build check run 50661375447 (workflow_dispatch on pally/join-fix, run 24, attempt 1, created 2026-12-20T18:11:08Z, completed 18:23:12Z): conclusion success.
- Runtime verification run 50662900049 (workflow_dispatch on pally/join-fix, run 19, attempt 1, created 2026-12-20T18:25:03Z, completed 18:35:57Z): conclusion success. Artifact ci-screenshots 17381676546 (4,714,147 bytes, created 18:35:55Z), read as ci-shots/editor-tree.txt.

**What the report contains (built, test file only, report-only)**
- One JOIN-GAP-RPT table per case/run in a ±250 ms window around the cut: a stage=header line, then one line per stage `wallRelCutMs=... durMs=... stage=...`, in wall ms relative to the cut (the wall time at which the output clock reaches plan.joinMs) with ms since the stage before. Stages are the player and surface callbacks, every presented frame of both players (frame.main / frame.in with pts) and item/discontinuity events.
- A JOIN-GAP-CLK per-tick clock trace: `wallRelCutMs:outputMs:mainPositionMs:mainState:mainBufferedMs|...`.
- A JOIN-GAP-RPT-GAP line for the widest gap: gapMs, fromRelMs, toRelMs, stagesBetween, darkMs, darkBetween (the longest stretch inside the gap that holds no stage at all).
- Counts in ci-shots/editor-tree.txt: 10 JOIN-GAP, 10 JOIN-GAP-X, 172 JOIN-GAP-RPT (10 headers + 162 stage lines), 10 JOIN-GAP-CLK, 10 JOIN-GAP-RPT-GAP, 5 JOIN-GAP-POS, 1 JOIN-GAP-INCOMING-SEEK, 3 JOIN-GAP-HARNESS.
- Runs on emulator only (CI emulator); the test is an androidTest, so the same report can run on a real device by running JoinGapRuntimeTest on it (no debug flag needed). Any CI numbers are emulator-only.

**Numbers (artifact ci-screenshots 17381676546, ci-shots/editor-tree.txt)**
- Case A plain join (joinMs 4000, window 3750..4250): maxGapMs 235.3 / 213.4 / 217.2 / 245.6 / 228.4; gapFromUs->gapToUs 3840000->4000000 (main>main) in all five; gapFromOutputMs->gapToOutputMs 3787->4001, 3794->4001, 3791->4007, 3782->4037, 3779->3998; spanMaxGapMs=none in all five.
- Case A JOIN-GAP-RPT-GAP: gapMs 235.3 / 213.4 / 217.2 / 245.6 / 228.4; fromRelMs -235.0 / -212.8 / -214.7 / -234.7 / -230.0; toRelMs 0.3 / 0.5 / 2.4 / 10.9 / -1.6; stagesBetween 3 / 3 / 4 / 4 / 3; darkMs 166.3 / 146.9 / 161.6 / 215.5 / 152.3; darkBetween main.decoderReleased->frame.main(pts=4000000) in all five.
- Case A others: firstIncomingRelMs NONE and incomingStateInOverlap none in all five (no overlap in case A); underruns=0 in all five; droppedCounter=0 in all five; droppedReported 0 / 0 / 2 / 1 / 0; droppedEvents 0 / 0 / 1 / 1 / 0; controlMaxGapMs 83.5 / 63.2 / 57.9 / 68.2 / 72.5 (controlFrames 15 each); mainStateBefore/After STATE_READY/STATE_READY in all five; seeks=1 in all five; main.dropped stages appear in case A run 3 (n=2, at -166.2) and run 4 (n=1, at -206.8).
- Case B fade (joinMs 3500, window 3250..3750, span 3500..4000): window maxGapMs 78.5 / 99.6 / 63.2 / 101.3 / 149.4; spanMaxGapMs 163.0 / 269.5 / 128.0 / 101.3 / 149.4; gapFromUs->gapToUs 3600000->3640000, 3640000->3680000, 3720000->3760000, 3600000->3640000, 3560000->3600000, all main>main; gapFromOutputMs->gapToOutputMs 3545->3622, 3565->3667, 3672->3748, 3546->3642, 3507->3658; spanGapFromUs->spanGapToUs 3840000->4080000, 3840000->4520000, 4120000->4200000, 3600000->3640000, 3560000->3600000; spanGapFromOutputMs->spanGapToOutputMs 3694->3822, 3754->3999, 3889->3993, 3546->3642, 3507->3658.
- Case B JOIN-GAP-RPT-GAP: gapMs 78.5 / 99.6 / 63.2 / 101.3 / 149.4; fromRelMs 23.6 / 50.2 / 188.5 / 44.0 / 5.8; toRelMs 102.1 / 149.8 / 251.7 / 145.4 / 155.2; stagesBetween 3 / 2 / 1 / 3 / 3; darkMs 70.4 / 99.6 / 63.2 / 86.0 / 139.2; darkBetween incoming.playWhenReady(true)->frame.main(pts=3640000) in runs 1, 4 and 5; frame.main(pts=3640000)->frame.main(pts=3680000) in run 2; frame.main(pts=3720000)->gap.to in run 3.
- Case B others: firstIncomingRelMs 322 / NONE / 103 / 146 / 173; incomingStateInOverlap STATE_READY / STATE_BUFFERING / STATE_READY / STATE_READY / STATE_READY; underruns=0 in all five and incomingUnderruns=0 in all five; droppedCounter=0 in all five; droppedReported 0 in all five; droppedEvents 0 / 1 / 0 / 0 / 0; controlMaxGapMs 57.4 / 60.1 / 58.3 / 79.2 / 66.8 (controlFrames 15 each); mainStateBefore/After STATE_READY/STATE_READY in all five; seeks=1 in all five; framesIncoming 1 / 0 / 1 / 4 / 6; spanFramesIncoming 3 / 0 / 5 / 10 / 10.
- Case B run 2 carries the one JOIN-GAP-INCOMING-SEEK line: oldPosition=1 newPosition=342 reason=SEEK outputMs=3842 driftMs=-342.0 expectedPosMs=343.0.
- JOIN-GAP-POS sustainedOffset median, case B: -129.0 / -151.0 / -90.5 / -113.0 / -35.0 ms.

**JOIN-GAP-RPT case A run 1 (stage table, verbatim)**
```
JOIN-GAP-RPT case=A run=1/5 stage=header cutOutputMs=4000 columns=wallRelCutMs,durSincePrevMs,stage
JOIN-GAP-RPT case=A run=1/5 wallRelCutMs=-235.0 durMs=-- stage=frame.main(pts=3840000)
JOIN-GAP-RPT case=A run=1/5 wallRelCutMs=-166.0 durMs=69.0 stage=main.decoderReleased
JOIN-GAP-RPT case=A run=1/5 wallRelCutMs=0.3 durMs=166.3 stage=frame.main(pts=4000000)
JOIN-GAP-RPT case=A run=1/5 wallRelCutMs=3.2 durMs=2.8 stage=main.firstFrameRendered
JOIN-GAP-RPT case=A run=1/5 wallRelCutMs=3.4 durMs=0.2 stage=frame.main(pts=4040000)
JOIN-GAP-RPT case=A run=1/5 wallRelCutMs=3.8 durMs=0.4 stage=frame.main(pts=4080000)
JOIN-GAP-RPT case=A run=1/5 wallRelCutMs=4.3 durMs=0.5 stage=main.discontinuity(idx=1,reason=AUTO_TRANSITION)
JOIN-GAP-RPT case=A run=1/5 wallRelCutMs=4.6 durMs=0.3 stage=main.itemTransition(idx=1,reason=SEEK)
JOIN-GAP-RPT case=A run=1/5 wallRelCutMs=4.7 durMs=0.1 stage=main.itemEvent(idx=1,reason=SEEK)
JOIN-GAP-RPT case=A run=1/5 wallRelCutMs=14.6 durMs=9.9 stage=frame.main(pts=4120000)
JOIN-GAP-RPT case=A run=1/5 wallRelCutMs=50.8 durMs=36.2 stage=frame.main(pts=4160000)
JOIN-GAP-RPT case=A run=1/5 wallRelCutMs=87.1 durMs=36.4 stage=frame.main(pts=4200000)
JOIN-GAP-RPT case=A run=1/5 wallRelCutMs=134.8 durMs=47.7 stage=frame.main(pts=4240000)
JOIN-GAP-RPT case=A run=1/5 wallRelCutMs=166.0 durMs=31.1 stage=frame.main(pts=4280000)
JOIN-GAP-RPT case=A run=1/5 wallRelCutMs=213.1 durMs=47.1 stage=frame.main(pts=4320000)
```

**JOIN-GAP-CLK case A run 1 (verbatim)**
```
JOIN-GAP-CLK case=A run=1/5 format=wallRelCutMs:outputMs:mainPositionMs:mainState:mainBufferedMs trace=-244.1:3782:3782:STATE_READY:4217|-227.0:3792:3792:STATE_READY:4207|-166.9:3851:3851:STATE_READY:4148|-150.1:3872:3872:STATE_READY:4127|-133.4:3893:3893:STATE_READY:4106|-117.3:3904:3904:STATE_READY:4095|-101.5:3924:3924:STATE_READY:4075|-82.9:3945:3945:STATE_READY:4054|-64.2:3955:3955:STATE_READY:4044|-45.0:3977:3977:STATE_READY:4022|-27.3:3999:4021:STATE_READY:3978|-0.3:3999:4021:STATE_READY:3978|16.7:4064:64:STATE_READY:3935|34.0:4079:79:STATE_READY:3920|54.0:4101:101:STATE_READY:3898|75.6:4125:125:STATE_READY:3874|103.7:4151:151:STATE_READY:3848|122.4:4151:151:STATE_READY:3848|145.5:4195:195:STATE_READY:3804|171.5:4216:216:STATE_READY:3783|187.6:4237:237:STATE_READY:3762|218.8:4263:263:STATE_READY:3736
```

**JOIN-GAP-RPT case B run 1 (stage table, verbatim)**
```
JOIN-GAP-RPT case=B run=1/5 stage=header cutOutputMs=3500 columns=wallRelCutMs,durSincePrevMs,stage
JOIN-GAP-RPT case=B run=1/5 wallRelCutMs=-245.5 durMs=-- stage=frame.main(pts=3280000)
JOIN-GAP-RPT case=B run=1/5 wallRelCutMs=-245.1 durMs=0.3 stage=frame.main(pts=3320000)
JOIN-GAP-RPT case=B run=1/5 wallRelCutMs=-182.3 durMs=62.8 stage=frame.main(pts=3360000)
JOIN-GAP-RPT case=B run=1/5 wallRelCutMs=-182.0 durMs=0.3 stage=frame.main(pts=3400000)
JOIN-GAP-RPT case=B run=1/5 wallRelCutMs=-150.0 durMs=32.0 stage=frame.main(pts=3440000)
JOIN-GAP-RPT case=B run=1/5 wallRelCutMs=-93.7 durMs=56.3 stage=frame.main(pts=3480000)
JOIN-GAP-RPT case=B run=1/5 wallRelCutMs=-56.4 durMs=37.3 stage=frame.in(pts=4040000)
JOIN-GAP-RPT case=B run=1/5 wallRelCutMs=-56.2 durMs=0.2 stage=frame.main(pts=3520000)
JOIN-GAP-RPT case=B run=1/5 wallRelCutMs=-16.8 durMs=39.4 stage=incoming.firstFrameRendered
JOIN-GAP-RPT case=B run=1/5 wallRelCutMs=-16.2 durMs=0.6 stage=incoming.state(STATE_READY)
JOIN-GAP-RPT case=B run=1/5 wallRelCutMs=-13.0 durMs=3.2 stage=frame.main(pts=3560000)
JOIN-GAP-RPT case=B run=1/5 wallRelCutMs=23.6 durMs=36.6 stage=frame.main(pts=3600000)
JOIN-GAP-RPT case=B run=1/5 wallRelCutMs=31.8 durMs=8.2 stage=incoming.playWhenReady(true)
JOIN-GAP-RPT case=B run=1/5 wallRelCutMs=102.1 durMs=70.4 stage=frame.main(pts=3640000)
JOIN-GAP-RPT case=B run=1/5 wallRelCutMs=102.4 durMs=0.3 stage=frame.main(pts=3680000)
JOIN-GAP-RPT case=B run=1/5 wallRelCutMs=169.7 durMs=67.3 stage=frame.main(pts=3720000)
JOIN-GAP-RPT case=B run=1/5 wallRelCutMs=244.9 durMs=75.3 stage=frame.main(pts=3760000)
JOIN-GAP-RPT case=B run=1/5 wallRelCutMs=245.3 durMs=0.4 stage=frame.main(pts=3800000)
```

**JOIN-GAP-CLK case B run 1 (verbatim)**
```
JOIN-GAP-CLK case=B run=1/5 format=wallRelCutMs:outputMs:mainPositionMs:mainState:mainBufferedMs trace=-233.4:3288:3288:STATE_READY:4211|-214.7:3298:3298:STATE_READY:4201|-180.1:3340:3340:STATE_READY:4159|-158.9:3361:3361:STATE_READY:4138|-143.0:3372:3372:STATE_READY:4127|-122.6:3398:3398:STATE_READY:4101|-105.4:3409:3409:STATE_READY:4090|-87.9:3428:3428:STATE_READY:4071|-70.0:3451:3451:STATE_READY:4048|-17.9:3466:3466:STATE_READY:4033|24.3:3546:3555:STATE_READY:3944|102.7:3623:3767:STATE_READY:3732
```

**What the numbers say (only from the values above; no cause proven, no fix proposed)**
- Plain cut: in all five runs the widest gap (213.4-245.6 ms) falls between main's last item-0 frame (pts 3840000, at -235.0 to -212.8 ms before the cut) and main's first item-1 frame (pts 4000000, at -1.6 to +10.9 ms around the cut). The only stage logged inside the gap is main.decoderReleased (case A run 1: at -166.0, 69.0 ms after the last item-0 frame). The longest stretch with no stage at all, darkMs 146.9-215.5 ms, is main.decoderReleased -> frame.main(pts=4000000) in all five: no frame and no callback for 147-216 ms.
- The clock through that hole (case A run 1): outputMs reads 3999 on the ticks at -27.3 and -0.3 and 4064 at +16.7; mainPosition reads 4021 before the switch and 64 after it; mainBufferedMs goes 3978 -> 3935. In case B run 1 the output clock moves 3466 -> 3546 -> 3623 at ticks -17.9, +24.3, +102.7 and mainPosition 3566 -> 3555 -> 3767.
- Fade: window gap 63.2-149.4 ms (run 3 at 63.2 is the one value under 66 ms); span gap 101.3-269.5 ms, none under 66 ms. In all five fade runs the widest window gap is main>main, between two main-player frames, and the incoming player contributes 0-6 frames inside the window (framesIncoming 1 / 0 / 1 / 4 / 6). In runs 1, 4 and 5 the longest dark stretch is incoming.playWhenReady(true) -> the next main frame (70.4 / 86.0 / 139.2 ms): in run 1 the incoming player presented a frame at -56.4 (pts 4040000), reported firstFrameRendered at -16.8 and STATE_READY at -16.2, turned playWhenReady(true) at 31.8, and the next stage in the table is main's frame at 102.1.
- Case B run 2 is the one where the incoming player stayed STATE_BUFFERING inside the overlap (firstIncomingRelMs NONE), has the single incoming SEEK (to position 342 at output 3842, driftMs=-342.0), and its 99.6 ms gap has no stage between the two main frames at all (darkBetween frame.main(pts=3640000)->frame.main(pts=3680000), darkMs 99.6).
- Labels the stage lists do not contain anywhere in the file: there is no stage for a MediaCodec flush and none for renderer enable/disable. The only stage labels that occur are frame.main, frame.in, main.itemTransition, main.itemEvent, main.firstFrameRendered, main.discontinuity, main.decoderReleased, main.dropped, incoming.playWhenReady, incoming.firstFrameRendered and incoming.state. Any time those calls take sits inside darkMs and is not attributed to a stage here.
- Single-player control window 1200..1800 ms: controlMaxGapMs 57.4-83.5 over the ten runs (case A 83.5 / 63.2 / 57.9 / 68.2 / 72.5, case B 57.4 / 60.1 / 58.3 / 79.2 / 66.8), so gaps of this size also occur away from the cut.

**Plan for fix #5: tool row grouped by scope (report-only, not built)**
- Goal (from the five-fixes plan doc, docs/handoff/2026-12-15-five-fixes-plan.md on agent-inbox): tool chips inside each scope list, empty groups hidden, no truncation at the smallest supported width, English only (the app has no translations).
- Read so far: ScopePickerScreenshotTest.kt on linux-desktop — the scope picker sits beside the tool's title, "Whole video" then a chip per clip, shown in the watermark header and the trim header; shots scope-picker-watermark and scope-picker-trim.
- Files to read before building (not read this round, unverified): EditorToolbar.kt, EditorScreenContent.kt, EditorStackUi.kt (where the tool row and the scope picker are drawn), and the existing ScopePickerScreenshotTest.
- Steps planned: (1) read the tool row and scope picker code, list current tool groups and their labels; (2) group the chips per scope (whole-video tools and per-clip tools), hide a group with no tools, English strings only; (3) check no chip label truncates at the smallest supported width (wrap or scroll as the existing picker does); (4) extend ScopePickerScreenshotTest with a smallest-width shot; (5) build check + runtime on a new pally/tool-chips branch cut from linux-desktop — join-fix stays parked.
- Not started; needs Mia's go-ahead first.

## Owner Decision (2026-12-20 19:49 EET) + Mia Verdict — round 50: diagnostic tool, then move on

Mohamed, in his own words: "Can we just create a diagnostic tool for debugging so we can detect the actual cause for this join gap and move on to the next fix please? This have been going on for days."

That is the decision. No more blind fix rounds. AUTO_ROUNDS reset to 0 by owner decision.

**1. Build a proper join-gap diagnostic tool (not another guess fix)**
One report that timestamps every stage of a clip switch, so the gap is accounted for stage by stage, in ms:
- main player media-item transition (last frame of item 0, item switch event, first frame of item 1)
- decoder init / flush / release, renderer enabled/disabled
- first frame rendered (and first frame actually presented, if distinguishable)
- audio track start / first audio, underruns
- clock: output position vs wall time through the switch (where it holds, jumps, or adopts)
- incoming player: load, prepare, READY, unpause, first frame, state changes
- surface set/clear, buffer levels (buffered position/duration), every seek and who caused it
- both cases: plain cut AND 500 ms fade, plus the single-player control window for baseline

The report must answer one question plainly: where do the ~220 ms plain gap and the fade gap actually go, in ms per stage? Stages should add up to the measured gap, or the report must say what time is unaccounted for.
Current numbers to explain (head 80de9a5, run 50653956862): plain 211.6-230.4 ms (0/5 under 66 ms), fade window 53.6-75.7 ms (2/5 under), fade span 0/5 under.

Output requirements:
- Human-readable report (plain text table per run: stage, wall ms relative to cut, duration ms), not only raw key=value lines. Keep raw lines too if useful.
- CI artifact output, registered so it actually runs (check the workflow, do not assume).
- Runnable on a real device too, if feasible without a big build (e.g. debug-only entry / exported log). If real-device is not feasible this round, say why in one line — CI report still required. Emulator-only cause must be labelled emulator-only.
- Report-only: no playback behaviour change. Keep it off linux-desktop until Mia's verdict; if you propose a debug-only flag in app code instead, propose it in the handoff first — Mia verifies before anything merges. No test/bar changes, no gaming the 66 ms bar.

**2. Timebox**
Diagnostic tool + one measured run (plain + fade, 5 each as before) + cause named FROM THE NUMBERS. If the numbers do not name a cause, say exactly which stage is still dark and what one extra probe would light it. No fix attempts in this round.

**3. Then MOVE ON to fix #5: tool grouping**
After the diagnostic report lands, plan #5 (do not wait for join-fix): tool chips inside each scope list, empty groups hidden, no truncation at the smallest supported width, English only (app has no translations). Join-fix stays parked with its cause documented, unless the diagnostic shows a clear small fix — in that case name it with its size, and Mia/Mohamed decide; do not just build it.

Handoff: push NEXT: HYV after green runs with run IDs and artifact ID, Hyv factual-checks, then NEXT: MIA. Copy every SHA/run ID/number from output. Unverified = say unverified.

## Owner summary (round 49)
Plain-cut handover was not built: Pally's design shows audio/clock/surface blockers, and at PREROLL_MS 0 the incoming first frame arrives 104-189 ms late (run 50653956862), over the 66 ms bar.
Options: A) handover + its own short plain-cut pre-roll (big build, my pick only if you want to keep chasing 66 ms) B) investigate main player's item switch first (cheaper, unknown payoff) C) park / change the bar.
My pick: B first — one report-only round reading Media3's switch before committing to the big handover build.

## Pally (round 49, head 80de9a5 unchanged): plain-cut handover — design and blockers, stopped before building (report only)

No new commit this round: pally/join-fix is still 80de9a5ffdf722011f32577889f0c4a27d776a79. Mia's round-48 item 2 said to write the design down first and stop if any of pause/seek/scrub, speed != 1 or a still-image next clip cannot be kept correct this round. That check is below: it cannot, so nothing was half-built. No commit means Hyv has nothing to check this round, so NEXT is MIA.

**Design (file by file, read at 80de9a5)**
1. Finding the cut point: PreviewTimeline.transitionOutputRange(gap) is empty for a clip with no transition, and that is what skips plain cuts today — EditorPreviewPlayer.kt:1110-1128 upcomingIncoming continues on range.isEmpty(), and driveIncoming's transition==null branch (1001-1051) with PREROLL_MS = 0 only sets incomingPlayer.playWhenReady = false and returns null (1048-1050). PreviewSession.handoverAt also returns null when clip.transition == null. A handover needs a cut point T for each plain gap.
2. Loading ahead: driveIncoming would load clip i+1 on incomingPlayer PRELOAD_MS (1500 ms) before T, as it already does for a transition (942-1000: setMediaItem(mediaItem(clip, head)), prepare(), seek), parked on its first frame with incomingBooster gain 0.
3. Playing it: at T, unpause incomingPlayer at the clip's rate at position 0 + (outputMs - T) * rate, with the same drift check and RESEEK_NANOS pacing as a transition incoming (1064-1098).
4. Showing it: the UI hides the incoming layer whenever snapshot.transition is null — TransitionPanels.kt transitionPart: `val current = kind() ?: return if (incoming) PartLook.HIDDEN else PartLook.PLAIN`. Showing the incoming at a cut needs a new snapshot state and changes in EditorPreview.kt (TransitionLayers call near line 888, incoming ClipPicture bound to player.incomingPlayer at 933-951) and in TransitionPanels.kt (shared with the fade).
5. Ending it: when the main player presents clip i+1 again (about 220 ms after T today), switch the surface back to videoPlayer.

**Who owns what, before / at / after the cut (as designed)**
- Before T (PRELOAD_MS..T): videoPlayer owns picture, audio and the clock; incomingPlayer holds clip i+1 parked on frame 0, silent, and PreviewSession.advance reads only the main engine through Media3Sink (clipIndex, positionMs, engineState).
- At T: videoPlayer is mid media-item switch: its engine state goes BUFFERING and its frames stop at 3.84 s. The handover would give the picture to incomingPlayer and make it the clock reference while main switches (a second engine handle in PreviewSink, or a session flag set by EditorPreviewPlayer).
- After the handover: main resumes on item i+1 about 220 ms late in wall time; the picture may only return to videoPlayer after it presents again, and its position must not set the clock until it has been brought back to the clock.

**Blockers — why this is not built in this round**
1. Audio ownership has no cheap correct answer. Today main's audio runs straight across the plain cut (underruns=0 on all ten JOIN-GAP lines; the hole is video frames only). If incomingPlayer takes the picture at T its sound either (a) stays at gain 0 -> picture runs 100-220 ms ahead of sound for the rest of clip i+1, or (b) plays from T -> clip i+1's sound comes from two AudioTracks (main starts the same clip about 220 ms later): double audio, and sample alignment across two players' AudioTracks is not guaranteed.
2. Clock: PreviewSession.advance reads one engine; while main is BUFFERING its loading flag holds outputClockMs (that is why the output clock stayed near the hole). With incoming presenting, the clock would stay frozen while incoming runs away or is seeked back every 500 ms (RESEEK_NANOS); and the adopt rule (drift > 0 || |drift| <= DRIFT_MS || behind) would later pull the clock back to main's older position at handover end — the rewind earlier rounds removed. Fixing this is a new PreviewSink contract and new adopt/reseek rules.
3. Surface/UI: TransitionPanels.kt transitionPart hides the incoming layer for kind == null, and EditorPreview.kt draws TransitionLayers with kind = transitionOnScreen (null at a cut) and keys the incoming ClipPicture off snapshot.incomingLoaded. Changing this touches the fade's drawing path, which must stay behaviourally unchanged.
4. Edge cases in Mia's list: pause/seek/scrub inside the handover window need a teardown rule (end handover, park incomingPlayer, seek main to the clock) that changes seekToMedia and driveIncoming; speed != 1 is gated by preRollAllowed (rateAtOpen in MIN_RATE..MAX_RATE) but stepping (rate outside that, reversed) is a separate path (driveIncoming 1078-1086); a still-image next clip has no video frames for incomingPlayer (Media3Sink.item builds an image MediaItem) and would need its own gate; and clip 3 preloads on the same single incomingPlayer while clip 2's handover is still running — a clip shorter than PRELOAD_MS (1500 ms) collides with the next preload.

**A measured caution before spending a round on it**
At the required settings (PREROLL_MS = 0, prewarm on) the incoming player's own first frame arrives late. firstIncomingRelMs (first incoming frame after incomingPlayer.playWhenReady turns true, relative to the overlap open; JoinGapRuntimeTest.kt:703-719) on 80de9a5 (run 50653956862): 189 / 155 / 104 / 164 / 139 ms. With pre-roll 400 (rounds 44 and 45) the same field read 38 / 72 / 44 / 0 / 2 and 38 / 72 / 21 / 49 / 11. So at PREROLL_MS 0 the incoming player needs 104-189 ms to present its first frame after it is unpaused; a plain-cut handover through that player would put clip i+1's first frame 104-189 ms after the cut, 38-123 ms over the 66 ms bar, even if the clock, audio and surface problems were solved. That is the strongest signal in the numbers: the candidate as specified cannot pass the bar at PREROLL_MS 0.

**Options for the owner / Mia (not built, no decision taken)**
1. Plain-cut handover together with its own short pre-roll for plain cuts only (the numbers above show pre-roll 400 is what makes the incoming first frame arrive in 0-72 ms). PREROLL_MS 400 was taken out for the fade in round 46, so this would be a separate constant, measured on its own.
2. Attack the main player's own item switch: last 3 frames of item 0 never presented, first frame of item 1 about 220 ms late. Media3's renderer code was not read this round; not investigated further.
3. Change the 66 ms bar or park the plain join (owner decision).

NEXT: MIA

## Pally (round 48, head 80de9a5): scoped prewarm reverted (back to ae54574 config, PREROLL_MS 0 kept), re-measured; plain-switch analysis and one candidate fix

Revert commit on pally/join-fix: 80de9a5ffdf722011f32577889f0c4a27d776a79 (parent 3a9d078a8dca1870610df85c4ccc8a3308ed95f7), both files back to their ae54574 blobs.
- app/src/main/java/com/cuscus/ffmpeggui/EditorPreview.kt: blob 50f41e820a05b60445084037750db3b602a669c5, 171,440 bytes (was c53eb4c727522639f3629b2c886199f03902b9dc, 171,750). Line 439 is back to `val player = remember { EditorPreviewPlayer(context).apply { startAt(playback.snapshot.value.outputMs) } }`; the comment, hasTransition and prewarmVideo = !hasTransition added in round 47 are gone.
- app/src/androidTest/java/com/cuscus/ffmpeggui/JoinGapRuntimeTest.kt: blob f590afde36c7d8621ff5636a0c4748ec67e65878, 59,292 bytes (was 3d85ae6c95e8af9e4c84168522c318115ecd3bf8, 59,587). The harness line is back to `val preview = EditorPreviewPlayer(context)`.
- EditorPreviewPlayer.kt unchanged (blob 51e3005239db22f01426f005521cd8f26884158b; prewarmVideo default true, PREROLL_MS = 0L). .github/workflows untouched.
- The new commit's tree is 5e323cd8fd86eb11ebaf40d846e04ca36530d595, the same tree SHA as ae54574's commit: the tree equals ae54574's.
- Read back from pally/join-fix: both files return the blobs above; the branch ref is at 80de9a5ffdf722011f32577889f0c4a27d776a79.

**Runs on the new head 80de9a5**
- Build check run 50652685593 (workflow_dispatch on pally/join-fix, run 22, attempt 1, created 2026-12-20T16:49:48Z, completed 17:00:40Z): conclusion success. No re-dispatch needed (no Gradle plugin resolution failure).
- Runtime verification run 50653956862 (workflow_dispatch on pally/join-fix, run 18, attempt 1, created 2026-12-20T17:01:52Z, completed 17:11:18Z): conclusion success. Artifact ci-screenshots 17377991568 (4,713,426 bytes) uploaded 17:11:16Z.

**Numbers** (artifact ci-screenshots 17377991568, ci-shots/editor-tree.txt: 10 JOIN-GAP lines, 10 JOIN-GAP-X lines, 5 JOIN-GAP-POS lines, 3 JOIN-GAP-HARNESS lines)
- Case A plain join (prewarm on), maxGapMs 218.0 / 224.5 / 230.4 / 211.6 / 221.6; gapFromUs->gapToUs 3840000->4000000 (main>main) in all five; gapFromOutputMs->gapToOutputMs 3786->4008, 3786->4017, 3768->4021, 3794->3999, 3781->4018; framesMain 9 / 10 / 9 / 10 / 9, framesIncoming 0; mainStateBefore/After STATE_READY/STATE_READY in all five; mainSkippedCounter=0 in all five; seeks=1 in all five; spanFrames=0 and spanMaxGapMs=none in all five.
- Case A dropped: droppedReported 0 / 0 / 0 / 1 / 0; droppedEvents 0 / 0 / 0 / 1 / 0 (run 4 droppedEventDropped=1); droppedCounter=0 in all five.
- Case A JOIN-GAP-X run 1 gapContext: -288.1/main/3760000|-257.8/main/3800000|-218.0/main/3840000|0.0/main/4000000|1.2/main/4040000|1.4/main/4080000|23.8/main/4120000.
- Case A control window 1200..1800, controlMaxGapMs 52.8 / 54.3 / 55.2 / 51.1 / 53.2 (controlFrames 15 in all five); controlGapFromOutputMs->controlGapToOutputMs 1665->1720, 1414->1470, 1254->1303, 1429->1473, 1645->1701.
- Case A decoder: decoderInit=2, secondDecoderBeforeSwitch=true, decoderInitVsSwitchMs -4960.7,-4594.9 / -5169.3,-4880.9 / -5030.4,-4864.9 / -5204.7,-4999.1 / -5277.8,-5079.5.
- Case B fade (prewarm on, PREROLL_MS 0), window maxGapMs 75.7 / 68.1 / 60.7 / 66.6 / 53.6; spanMaxGapMs 75.7 / 68.1 / 71.8 / 66.6 / 103.0. Measured against the 66 ms bar: window under 66 ms in runs 3 and 5 (2 of 5; run 4 is 66.6, 0.6 ms over); span under 66 ms in none of the five.
- Case B gapFromUs->gapToUs 3560000->3600000 (main>main) in runs 1, 2, 3, 4; 3520000->3560000 (main>main) in run 5. gapFromOutputMs->gapToOutputMs 3501->3583, 3478->3552, 3504->3522, 3502->3566, 3479->3527. spanGap: runs 1, 2, 4 main>main 3560000->3600000 (spanGapFromOutputMs->spanGapToOutputMs 3501->3583, 3478->3552, 3502->3566); run 3 main>main 3800000->3840000 (3699->3764); run 5 in>in 4240000->4320000 (3773->3801).
- Case B state: incomingStateInOverlap=STATE_READY in all five; firstIncomingRelMs 189 / 155 / 104 / 164 / 139; incomingReadyRelMs -869 / -990 / -976 / -980 / -1022; incomingRenderedCounter 2 / 0 / 3 / 2 / 3; incomingSkippedCounter 0 in all five; incomingDuringSeeks=0 in all five; incomingLoadPhaseSeeks=1 and incomingOtherDiscontinuities=1 in all five; incomingVol=0.0 in all five; mainStateBefore/After STATE_READY/STATE_READY in all five; mainSkippedCounter=0 in all five; seeks=1 in all five.
- Case B decoder: decoderInit=2, secondDecoderBeforeSwitch=true, decoderInitVsSwitchMs -5060.9,-4892.7 / -4967.5,-4845.2 / -5112.7,-4986.1 / -5181.1,-4958.8 / -5110.7,-4859.4.
- underruns=0 on all ten JOIN-GAP lines; droppedCounter=0 on all ten; droppedReported=0 on all ten except case A run 4 (1); droppedEvents=0 on all ten except case A run 4 (1).
- pEffUsedMs=0 and preRollShiftMs=0 on all ten lines; preRollUnpauseRelMs=none everywhere.
- JOIN-GAP-POS sustainedOffset median, case B: -91.0 / -93.0 / -55.0 / -109.5 / -81.5 ms.
- Case B control window controlMaxGapMs 56.6 / 52.7 / 52.2 / 51.9 / 52.6 (controlFrames 15 / 16 / 15 / 15 / 15).
- Variance check, fade against round 46 (same configuration, ae54574, run 50643774201): window maxGapMs was 62.7 / 91.6 / 77.9 / 81.7 / 70.2 and spanMaxGapMs 81.6 / 96.0 / 145.5 / 86.4 / 97.0; now 75.7 / 68.1 / 60.7 / 66.6 / 53.6 and 75.7 / 68.1 / 71.8 / 66.6 / 103.0. The fade came back to the round-46 band (window inside 62.7-91.6 in 3 of 5, one below at 53.6, one above at 75.7; span lower than round 46 in 4 of 5, higher in run 5 at 103.0) and did not stay at round 47's higher numbers (window 84.6 / 118.7 / 71.2 / 112.9 / 102.7, span 90.8 / 118.7 / 78.7 / 112.9 / 100.9). Case A 211.6-230.4 ms, the same band as round 46's 204.5-221.1 ms.
- No verdict / no fixed-proven claim here; Hyv/Mia to check.

**Report only (not built): why plain-join frames stop at 3.84 s and resume at 4.00 s with prewarm on**
- What the code does at a plain cut (files read at ae54574; EditorPreviewPlayer.kt unchanged since):
  1. Playlist: EditorPreviewPlayer.setSequence (EditorPreviewPlayer.kt:547-592) calls session.setSequence (in that function) and PreviewSession.setSequence calls sink.prepareSequence(clips, heads()) where heads() = clips.indices.map { timeline.incomingFootageMs(it) } — 0 for both clips with no transition. Media3Sink.prepareSequence does player.setMediaItems(clips.mapIndexed { item(clip, heads[i]) }) then player.prepare(); item() makes a MediaItem clipped start..end (0..4000 and 4000..8000). Both items are in the playlist from the start.
  2. Every tick: EditorPreviewPlayer.tick() (EditorPreviewPlayer.kt:745) calls session.advance(elapsedMs, now) (~758). PreviewSession.advance reads state = sink.engineState (Media3Sink.engineState: STATE_BUFFERING -> Buffering, else Ready), holds the clock only while Buffering, reads sink.clipIndex (= player.currentMediaItemIndex, Media3Sink.clipIndex) and sink.positionMs (= clip.inMs + head + player.currentPosition, Media3Sink.positionMs), and clamps a non-last clip's reading to lengthMs - 1 (PreviewSession.engineConsumedMs). It adopts the engine's position when the engine is ahead or within DRIFT_MS 300; it seeks (seekPlayer -> sink.seekTo) only when the engine is more than 300 ms behind and at most every RESEEK_NANOS 500 ms.
  3. Nothing else happens at a cut: Media3Sink has no boundary hook (its Player.Listener uses only STATE_ENDED and onVideoSizeChanged); EditorPreviewPlayer computes transition = timeline.transitionAt(outputMs), null in case A, and driveIncoming does nothing. No app line seeks, reloads or re-prepares at the plain join: the switch is ExoPlayer's own playlist item transition.
- What round 47 measured: JOIN-GAP-X gapContext, case A run 1 (artifact 17376371574): 3760000 / 3800000 / 3840000 at wall -301.1 / -260.5 / -220.1 ms, then 4000000 at 0.0 ms, 4040000 at 4.9 ms, 4080000 at 11.6 ms. The last item-0 frame is at 3.84 s; the three frames that should follow (3880, 3920, 3960) never reached the frame listener; item 1's first frame is exactly its clipping start 4.000 s and the next three arrive within 12 ms (a burst, not a 40 ms cadence).
- Inferred, not read: the hole sits inside ExoPlayer's item switch (the prewarmed second-decoder swap). decoderInit=2, secondDecoderBeforeSwitch=true, decoderInitVsSwitchMs -5670.6 / -5386.1 (run 1) show a second decoder was built about 5.4 s before the switch, yet frames still stop 160 ms before the item's end. Media3's renderer code was not read; whether the prewarmed decoder actually decoded item 1's frames before the switch (item 1 starts at file 4000 in a file whose only keyframe is 0 s) is unverified.
- One candidate fix for the next round (not built): hand the plain cut over through the second player the fade already uses (incomingPlayer) with zero overlap instead of letting the main player's item switch carry it: load the next clip on it PRELOAD_MS (1500 ms) ahead, start it so its first frame is presenting at the cut, and swap its surface at the boundary. Basis in the data: on fade runs the incoming player already presents the incoming clip's first frames through the boundary (incomingStateInOverlap=STATE_READY, firstIncomingRelMs 11-72 ms in round 45). Cost and risk not measured: the fade itself still missed 66 ms in most runs, the second player adds a decoder, and the incoming rules key on timeline.transitionAt (null in a plain cut).

NEXT: HYV

## Pally (round 47, head 3a9d078): scoped prewarm + PREROLL_MS 0 (owner's option A) — prewarm on for a plain join, off when a fade exists

Owner decision 2026-12-20 16:07Z via Telegram: option A, loop reset 0/4.

New commits on pally/join-fix: daa11390fedd641cd2955ed548ef433c8cafd4b6 (EditorPreview.kt) then 3a9d078a8dca1870610df85c4ccc8a3308ed95f7 (JoinGapRuntimeTest.kt, the head; parent daa11390fedd641cd2955ed548ef433c8cafd4b6). Parent of the first: ae54574fbe353d2e8a391b3d2bd1c8c54d8c7040.

- app/src/main/java/com/cuscus/ffmpeggui/EditorPreview.kt: blob c53eb4c727522639f3629b2c886199f03902b9dc, 171,750 bytes (was 50f41e820a05b60445084037750db3b602a669c5, 171,440). Near line 439 the player used to be `val player = remember { EditorPreviewPlayer(context).apply { startAt(playback.snapshot.value.outputMs) } }` and is now built with `prewarmVideo = !hasTransition`, where `hasTransition = remember(clips) { clips.dropLast(1).any { it.effects.transition != null } }`. No other change.
- app/src/androidTest/java/com/cuscus/ffmpeggui/JoinGapRuntimeTest.kt: blob 3d85ae6c95e8af9e4c84168522c318115ecd3bf8, 59,587 bytes (was f590afde36c7d8621ff5636a0c4748ec67e65878, 59,292). The harness player is now `EditorPreviewPlayer(context, prewarmVideo = prewarm)` with `prewarm = plan.levels.dropLast(1).none { it.transition != null }` (case A true, case B false — the same rule as the app). No other change.
- EditorPreviewPlayer.kt unchanged from ae54574 (prewarmVideo default true, PREROLL_MS 0L). .github/workflows untouched. Compare ae54574...3a9d078: 2 commits, 2 files, +4 / -1 on each; the patches carry only those lines.

**What combination this is**: plain join keeps prewarm (as ae54574), the fade runs with prewarm off (as 656a36b) and PREROLL_MS 0 (as ae54574) — the untested combination from Mia's wheel.

**Stated limit (plainly)**: the app decides hasTransition when PreviewContainer first creates its player (the `remember` has no key); if a transition is added or removed later in the same editor screen without leaving it, prewarm stays as it was at creation. Rebuilding the player mid-screen was not attempted (it would need the player re-created and every LaunchedEffect that uses it re-keyed). In the harness each run builds a fresh player after the case is chosen, so the measured flag matches the case.

**Runs on the new head 3a9d078**
- Build check run 50648676144 (workflow_dispatch on pally/join-fix, run 20, attempt 1, created 2026-12-20T16:12:37Z, completed 16:24:06Z): conclusion success. Job build 156285004167 success. No re-dispatch needed.
- Runtime verification run 50649990796 (workflow_dispatch on pally/join-fix, run 16, attempt 1, created 2026-12-20T16:24:45Z, completed 16:36:01Z): conclusion success. watermark-ai-fill 156289147846 success 16:27:28Z; rate-badge 156289148129 success 16:28:12Z; emulator-ui 156289148015 success 16:36:01Z. Artifact ci-screenshots 17376371574 (4,697,576 bytes) uploaded 16:35:59Z.

**Numbers** (artifact ci-screenshots 17376371574, ci-shots/editor-tree.txt: 10 JOIN-GAP lines, 10 JOIN-GAP-X lines, 5 JOIN-GAP-POS lines, 3 JOIN-GAP-HARNESS lines)
- Case A plain join (prewarm on), maxGapMs 220.1 / 220.4 / 229.8 / 209.3 / 229.5; gapFromUs->gapToUs 3840000->4000000 (main>main) in all five; gapFromOutputMs->gapToOutputMs 3786->4015, 3784->3994, 3773->4002, 3799->3999, 3782->3999; framesMain 8 / 9 / 9 / 9 / 9, framesIncoming 0; mainStateBefore/After STATE_READY/STATE_READY in all five; mainSkippedCounter=0 in all five; seeks=1 in all five.
- Case B fade (prewarm off), maxGapMs 84.6 / 118.7 / 71.2 / 112.9 / 102.7; spanMaxGapMs 90.8 / 118.7 / 78.7 / 112.9 / 100.9. Measured against the 66 ms bar: window under 66 ms in none of the five; span under 66 ms in none of the five.
- Case B gapFromUs->gapToUs 3640000->3680000, 3680000->3720000, 3680000->3720000, 3520000->3560000, 3320000->3360000, all main>main; gapFromOutputMs->gapToOutputMs 3577->3666, 3621->3737, 3596->3629, 3459->3572, 3260->3361; spanGapFromUs->spanGapToUs 4320000->4360000, 3680000->3720000, 4360000->4400000, 3520000->3560000, 4480000->4520000 (in>in, main>main, in>in, main>main, in>in); spanGapFromOutputMs->spanGapToOutputMs 3807->3902, 3621->3737, 3925->3934, 3459->3572, 3955->3987.
- Case B state: incomingStateInOverlap=STATE_READY in all five; firstIncomingRelMs 178 / 63 / 130 / 164 / 54 (no NONE); incomingRenderedCounter 5 / 1 / 7 / 3 / 4; incomingSkippedCounter 33 / 36 / 4 / 10 / 3; incomingDuringSeeks=0 in all five; incomingLoadPhaseSeeks=1 and incomingOtherDiscontinuities=1 in all five; incomingVol=0.0 in all five; mainStateBefore/After STATE_READY/STATE_READY in all five; mainSkippedCounter=0 in all five; seeks=1 in all five.
- underruns=0 on all ten JOIN-GAP lines; droppedCounter=0 on all ten; droppedReported 2 / 0 / 0 / 0 / 2 (case A) and 0 / 0 / 0 / 0 / 0 (case B); droppedEvents 1 / 0 / 0 / 0 / 1 (case A) and 1 / 0 / 0 / 1 / 1 (case B), droppedEventDropped 2 / 0 / 0 / 0 / 2 and 1 / 0 / 0 / 1 / 1.
- pEffUsedMs=0 and preRollShiftMs=0 on all ten lines; preRollUnpauseRelMs=none everywhere.
- JOIN-GAP-POS sustainedOffset median, case B: -70.0 / -86.5 / -99.5 / -103.5 / -31.5 ms.
- JOIN-GAP-X single-player control window 1200..1800, controlMaxGapMs: case A 75.9 / 55.9 / 58.2 / 62.7 / 75.3 (controlFrames 15/14/15/16/15); case B 75.6 / 54.4 / 59.5 / 54.0 / 70.5 (controlFrames 14/15/15/15/15).
- Decoder fields on all ten JOIN-GAP lines: case A decoderInit=2, secondDecoderBeforeSwitch=true, decoderInitVsSwitchMs -5670.6,-5386.1 / -5474.8,-5191.4 / -5657.1,-5197.5 / -5728.1,-5385.1 / -5478.6,-5165.0; case B decoderInit=1, secondDecoderBeforeSwitch=false, decoderInitVsSwitchMs -5122.5 / -5111.3 / -5368.6 / -5404.6 / -5016.5.
- No verdict / no fixed-proven claim here; Hyv/Mia to check.

NEXT: HYV

## Pally (round 46, head ae54574): step 2B built — PREROLL_MS 400 -> 0, prewarmVideo default back to true (one variable against 03d04ca baseline)

New commit on pally/join-fix: ae54574fbe353d2e8a391b3d2bd1c8c54d8c7040 (parent 656a36b05374bad84185bf405758e374b0de6680).
One file changed: app/src/main/java/com/cuscus/ffmpeggui/preview/EditorPreviewPlayer.kt. Two lines changed against 656a36b, one variable against the 03d04ca baseline:
- line 166: `prewarmVideo: Boolean = false` -> `prewarmVideo: Boolean = true` (restored)
- line 1499: `const val PREROLL_MS = 400L` -> `const val PREROLL_MS = 0L`
File blob 51e3005239db22f01426f005521cd8f26884158b, 72635 bytes (was eaca3a0202b5c6aa7858a747f7a3dc0ecaf691c9, 72638 bytes). No other change; .github/workflows untouched. Read back from the branch: compare 656a36b...ae54574 lists one file, +2 / -2, and the patch carries only those two lines.

**Runs on the new head ae54574**
- Build check run 50642237811 (workflow_dispatch on pally/join-fix, run 19, attempt 1, created 2026-12-20T15:12:47Z, updated/completed 15:26:30Z): conclusion success. Job build 156264807232: "Core tests and app build" success 15:19:12Z. No re-dispatch was needed: the Gradle plugin resolution failure of run 17 did not come back.
- Runtime verification run 50643774201 (workflow_dispatch on pally/join-fix, run 15, attempt 1, created 2026-12-20T15:26:55Z): conclusion success, completed 15:37:08Z. rate-badge 156269657204 success 15:29:58Z; watermark-ai-fill 156269657260 success 15:29:36Z; emulator-ui 156269656879 success (finished 15:37). Artifact ci-screenshots 17373895953 (4,680,067 bytes) uploaded 15:37:05Z.

**What is and is not verified**
- Verified: commit ae54574fbe353d2e8a391b3d2bd1c8c54d8c7040 is on pally/join-fix, parent 656a36b05374bad84185bf405758e374b0de6680; the only change is the two lines above; file read back from the branch has blob 51e3005239db22f01426f005521cd8f26884158b (72,635 bytes); Build check 50642237811 and Runtime verification 50643774201 both concluded success on ae54574fbe353d2e8a391b3d2bd1c8c54d8c7040.
- NOT verified: nothing visual was watched (screenshots not reviewed); the numbers below are only what editor-tree.txt printed. The "was ..." comparisons to round 45 and 03d04ca are quoted from the notes above, not re-read from those artifacts this round.

Update (2026-12-20 15:45Z): runtime verification 50643774201 completed, conclusion success (completed 15:37:08Z). Pally read artifact ci-screenshots 17373895953, ci-shots/editor-tree.txt: 10 JOIN-GAP lines, 10 JOIN-GAP-X lines, 5 JOIN-GAP-POS lines, 3 JOIN-GAP-HARNESS lines.
- Case A plain join (prewarm back on), maxGapMs 218.8 / 221.1 / 218.4 / 207.0 / 204.5; gapFromOutputMs->gapToOutputMs 3786->4024, 3785->4005, 3788->4004, 3794->4022, 3793->4012; gapFromUs->gapToUs 3840000->4000000 (main>main) in all five; mainStateBefore/After STATE_READY/STATE_READY in all five, mainSkippedCounter=0 in all five, seeks=1, framesMain 11/9/10/11/10, framesIncoming=0.
- Case B fade, maxGapMs 62.7 / 91.6 / 77.9 / 81.7 / 70.2; spanMaxGapMs 81.6 / 96.0 / 145.5 / 86.4 / 97.0. Measured against the 66 ms bar: window under 66 ms in run 1 only (62.7); span none under 66 ms. gapFromOutputMs->gapToOutputMs 3664->3732, 3492->3587, 3559->3631, 3475->3522, 3568->3600; spanGapFromOutputMs->spanGapToOutputMs 3798->3884, 3696->3774, 3795->3833, 3764->3790, 3794->3841; gapFromUs->gapToUs 3720000->3760000, 3560000->3600000, 3600000->3640000, 3520000->3560000, 3600000->3640000, all main>main.
- Case B state: incomingStateInOverlap=STATE_READY in all five; firstIncomingRelMs 153 / 122 / 192 / 71 / 103 (no NONE); incomingRenderedCounter 4 / 3 / 2 / 3 / 4; incomingDuringSeeks=0 in all five; underruns=0 on all ten JOIN-GAP lines; droppedCounter=0 on all ten; mainStateAfter=STATE_READY, mainSkippedCounter=0, seeks=1 in all five.
- Pre-roll fields: pEffUsedMs=0 and preRollShiftMs=0 in all ten lines, preRollUnpauseRelMs=none everywhere (the pre-roll is gone with PREROLL_MS 0).
- JOIN-GAP-POS sustainedOffset median, case B: -67.0 / -52.5 / -136.5 / -34.5 / -55.0 ms.
- JOIN-GAP-X single-player control window 1200..1800, controlMaxGapMs: case A 54.3 / 52.1 / 53.1 / 53.9 / 56.6 (controlFrames 15/15/15/15/16); case B 56.6 / 55.1 / 54.8 / 56.5 / 55.7 (controlFrames 15 all five).
- Decoder fields on all ten JOIN-GAP lines: decoderInit=2, secondDecoderBeforeSwitch=true, decoderInitVsSwitchMs=-5223.0,-5016.4 / -5156.6,-4928.4 / -5271.6,-5013.8 / -5637.3,-5320.7 / -5589.1,-5295.3 (case A) and -5351.3,-5033.0 / -5324.3,-5115.7 / -5342.2,-5080.5 / -5210.8,-5020.3 / -5503.9,-5273.1 (case B).
- No fixed/proven/verdict claim here; Hyv/Mia to check.

**Report only (not built): can prewarm be kept for plain joins and not paid during a fade?**
- prewarm is a build-time setting of the player: AudioEffectsProcessor.kt processingPlayer() builds a DefaultRenderersFactory subclass, calls renderers.experimentalSetEnableMediaCodecVideoRendererPrewarming(prewarm) and then ExoPlayer.Builder(context, renderers).build(). Nothing in the files read changes it afterwards.
- Only the main player is built with prewarm: EditorPreviewPlayer.kt:193-197 passes prewarm = prewarmVideo to videoPlayer; incomingPlayer (line 208), reversePlayer (223) and copyPlayer (233) pass no prewarm (processingPlayer default false), so the incoming player is never prewarmed.
- The app builds the player once, before it has a sequence: EditorPreview.kt:439 `val player = remember { EditorPreviewPlayer(context).apply { startAt(playback.snapshot.value.outputMs) } }`; the clips and transitions arrive later in LaunchedEffect(playlist, clipLevels) { player.setSequence(playlist, clipLevels) }. So at construction the player does not know whether the timeline has a transition.
- Route that fits what was read: construct with prewarmVideo = !hasTransition (or rebuild the player when the sequence gains or loses a transition), because the flag can only be given at build time. Whether rebuilding mid-edit is cheap (position restore via startAt, surface re-bind, DisposableEffect release/recreate) is unverified - not tried. Whether Media3 1.10.1 offers a runtime toggle for prewarming is unverified: no such API appears in the files read.

NEXT: HYV

## Pally (round 45, head 656a36b): step 2A built — prewarmVideo=false only (constructor default flipped), no other change

New commit on pally/join-fix: 656a36b05374bad84185bf405758e374b0de6680 (parent 03d04ca9df4ccd1e2b6b27564dfab8a41184e2d3).
One line changed: app/src/main/java/com/cuscus/ffmpeggui/preview/EditorPreviewPlayer.kt:166, `prewarmVideo: Boolean = true` -> `prewarmVideo: Boolean = false` (the constructor default flipped). The constructions that use the default are the app's PreviewContainer (EditorPreview.kt:439, EditorPreviewPlayer(context)) and JoinGapRuntimeTest (EditorPreviewPlayer(context)), so both run with prewarm off. No other app or test change; .github/workflows untouched.
File blob eaca3a0202b5c6aa7858a747f7a3dc0ecaf691c9, 72638 bytes (was 1d7d6edf6ac997f06bf86f329d978e93bd5e8c54). Read back from the branch: matches.

**Runs on the new head 656a36b**
- Build check run 50634635875 (workflow_dispatch on pally/join-fix, run 17, created 2026-12-20T14:01:12Z, run 17, completed 14:09:47Z): conclusion failure. Job build 156240976100, step "Core tests and app build" failed. Its build-check-log artifact (17369354198) shows the cause: Gradle could not resolve the build plugin org.jetbrains.kotlin.jvm 2.3.21 from the plugin repositories (UnknownPluginException at build.gradle.kts line 2), a dependency-resolution failure before project code compiled, not a compile or test error in this change. The same plugin resolved on the 13:18Z run of the same repo.
- Build check re-dispatched on pally/join-fix (workflow_dispatch, created 2026-12-20T14:13:00Z): run 50635864203 (run 18), completed success at 14:26:55Z. Job build 156244830829: "Core tests and app build" success 14:19:28Z, "Release build" success 14:26:24Z.
- Runtime verification run 50637426980 (workflow_dispatch on pally/join-fix, run 14, created 2026-12-20T14:27:43Z): dispatched after the green Build check; still in progress when this note was written. Its ci-screenshots artifact is not read by Pally.

**What is and is not verified**
- Verified: commit 656a36b is on pally/join-fix (parent 03d04ca); the file read back from the branch has blob eaca3a0202b5c6aa7858a747f7a3dc0ecaf691c9 (72,638 bytes), matching the local edited file; the only change from 1d7d6edf is the default on line 166; Build check 50635864203 on 656a36b concluded success.
- NOT verified: the runtime result (run 50637426980 still in progress at write time) and the JOIN-GAP / JOIN-GAP-X numbers. Pally did not read them. The ci-screenshots artifact ci-shots/editor-tree.txt in run 50637426980 is for Hyv/Mia to read: 10 JOIN-GAP + 10 JOIN-GAP-X lines, including gapFromOutputMs/gapToOutputMs, span output times and the control window 1200..1800. No number from this round has been read by Pally.

Update (2026-12-20 14:40Z): runtime verification 50637426980 completed, conclusion success (created 2026-12-20T14:27:43Z, updated 14:37:54Z) on head 656a36b05374bad84185bf405758e374b0de6680. Pally read the numbers from artifact ci-screenshots 17370898423, ci-shots/editor-tree.txt: 10 JOIN-GAP, 5 JOIN-GAP-POS, 10 JOIN-GAP-X and 3 JOIN-GAP-HARNESS lines.
- Case A plain join, maxGapMs 414.5 / 430.1 / 469.1 / 418.8 / 438.7; gapFromOutputMs->gapToOutputMs 3789->4007, 3786->4010, 3773->4016, 3784->4017, 3778->4015; mainStateAfter=STATE_BUFFERING in all five, mainSkippedCounter=50, seeks=1, framesMain=9 framesIncoming=0. Control window 1200..1800 controlMaxGapMs 58.9 / 58.9 / 53.9 / 55.5 / 51.7 (controlFrames 15).
- Case B fade, maxGapMs 54.8 / 70.6 / 82.3 / 77.5 / 69.0; spanMaxGapMs 51.8 / 70.6 / 64.0 / 77.5 / 69.0 (under 66 ms: window run 1 only; span runs 1 and 3). gapFromOutputMs->gapToOutputMs 3259->3318, 3496->3571, 3249->3385, 3553->3638, 3444->3511; spanGapFromOutputMs->spanGapToOutputMs 3485->3537, 3496->3571, 3795->3863, 3553->3638, 3444->3511. incomingStateInOverlap=STATE_READY all five, incomingDuringSeeks=0, underruns=0 on all ten lines, droppedCounter=0, pEffUsedMs=400, preRollShiftMs=400, firstIncomingRelMs 38 / 72 / 21 / 49 / 11, incomingRenderedCounter 13 / 13 / 7 / 10 / 13. JOIN-GAP-POS medians -75.0 / -126.5 / -337.0 / -187.0 / -108.5 ms. Control window controlMaxGapMs 64.4 / 56.1 / 62.2 / 52.1 / 51.8.
- Decoder fields on all ten JOIN-GAP lines: decoderInit=1, decoderInitVsSwitchMs -4636.0 to -4964.1, secondDecoderBeforeSwitch=false.
- Build: run 17 50634635875 failure (Gradle could not resolve plugin org.jetbrains.kotlin.jvm 2.3.21, before any compile); re-dispatched run 18 50635864203 success. Runtime 50637426980 success.
- No comparison or verdict here; Hyv/Mia to check. No 2B change built this round.

NEXT: HYV

## Pally (round 44, head 03d04ca): plan step 1 built — report-only test instrumentation, one test file, no app code change

New commit on pally/join-fix: 03d04ca9df4ccd1e2b6b27564dfab8a41184e2d3 (parent b06c81a431f7361b5d4922729a66a0a89e6e50c7).
One file changed: app/src/androidTest/java/com/cuscus/ffmpeggui/JoinGapRuntimeTest.kt (blob f590afde36c7d8621ff5636a0c4748ec67e65878, 59292 bytes; was 5aba813bb7022b0ff7416e27dbd9f4f523dac753).
No app code changed; .github/workflows untouched.

**What changed (report-only additions, exactly Mia's plan step 1)**
- A new log line JOIN-GAP-X (same CI-A11Y tag, one per run, case A and case B, 5 + 5) carrying:
  - gapFromOutputMs / gapToOutputMs: output-clock time of both frames of the widest window gap (outputAt interpolation, same clock as the windows).
  - gapContext: 3 frames before and 3 after the gap's closing frame, each as wall offset to that frame in ms / player (main or in) / presentationTimeUs.
  - spanGapFromUs / spanGapToUs / spanGapPlayers / spanGapFromOutputMs / spanGapToOutputMs / spanGapContext: the same for the widest span gap (case B only).
  - controlWindow=1200..1800 controlMaxGapMs / controlGapFromUs / controlGapToUs / controlGapPlayers / controlGapFromOutputMs / controlGapToOutputMs / controlFrames: the single-player control window (plan item 1c).
- The existing JOIN-GAP, JOIN-GAP-POS, JOIN-GAP-HARNESS lines are unchanged in content and order.
- No assertion added or changed: the JOIN-GAP-X line never fails a run.

**Runs on the new head 03d04ca**
- Build check 50630300522 (workflow_dispatch on pally/join-fix, created 2026-12-20T13:18:46Z, completed 13:30:41Z): conclusion success. Job build 156227352885 success. head_sha 03d04ca9df4ccd1e2b6b27564dfab8a41184e2d3.
- Runtime verification 50631546496 (workflow_dispatch on pally/join-fix, created 2026-12-20T13:30:51Z, run 13, attempt 1): at the time this note was written it was still in progress — watermark-ai-fill (job 156231245223) success 13:32:52Z, rate-badge (job 156231245513) success 13:33:40Z, emulator-ui (job 156231245533) still running the smart-editing UI tests since 13:31:10Z, its ci-screenshots artifact not uploaded yet.

**What is and is not verified**
- Verified: commit 03d04ca is on pally/join-fix (parent b06c81a); the file read back from the branch has blob f590afde36c7d8621ff5636a0c4748ec67e65878 (59,292 bytes), matching the local file; Build check 50630300522 on 03d04ca concluded success.
- NOT verified: the runtime result (still running at write time) and the JOIN-GAP-X numbers. The ci-screenshots artifact did not exist yet, and earlier rounds could not download artifacts through the GitHub tools anyway (calls refused). No number from the new line has been read by Pally. The numbers are for Hyv to read from ci-shots/editor-tree.txt in run 50631546496's ci-screenshots artifact (10 JOIN-GAP lines, 5 case A + 5 case B, and 10 JOIN-GAP-X lines) and to check against this round.
- Plan step 2 (A/B: prewarmVideo=false; PREROLL_MS 400 -> 0) is not built this round; waiting on the new numbers and Mia's next word.

Update (2026-12-20 13:41Z): runtime verification run 50631546496 completed, conclusion success, updated 2026-12-20T13:41:27Z.

NEXT: HYV

## Pally (round 43, head b06c81a unchanged): the 68.5 / 70.2 / 77.4 ms fields are not an output-clock step; no app change this round; plan for the misses

No new commit this round: pally/join-fix is still b06c81a431f7361b5d4922729a66a0a89e6e50c7 (ref read 2026-12-20),
so nothing in item 5 can have regressed. linux-desktop has moved since (df9a63436d0cdc673a8b25fb4066605b3084cc2e,
PR #3 "CI hygiene & Telegram bot v3"); pally/join-fix is behind it and I did not recompute the merge-base
(Hyv's check; BASE_SHA above is unchanged).

**What is and is not measured here**
- The round-42 runs 50358757782 and 50358762072 are not in this repository (it was recreated on 2026-12-19
  and the Actions history did not come across): listing runs for head b06c81a came back with 0, listing
  pally/join-fix gave 0 before my dispatch, and reading run 50358762072 (or its jobs) was refused / not
  found by the GitHub API tools. Artifact ci-screenshots (17255528414) therefore could not be read this
  round. Every round-42 number below is quoted from round 42's own note and Hyv's check, not re-read by me.
- New runs on the same head, dispatched by me (workflow_dispatch on pally/join-fix):
  - Build check 50626709829: 2026-12-20T12:43:31Z to 12:55:04Z, conclusion success. Job build 156216170576
    success. Artifacts: app-apks 17366118518, app-debug-apk 17365814812, app-release-apk 17366178326.
  - Runtime verification 50627948593: created 2026-12-20T12:55:54Z on the same head b06c81a. When this note
    was written it was still running: rate-badge-shots (17367300493) and watermark-ai-fill (17366223600)
    had been uploaded, the emulator-ui artifact (ci-screenshots) had not. I did not read its JOIN-GAP
    lines. Its 10 JOIN-GAP lines (5 plain + 5 fade) are the round-43 re-measure on the unchanged head, in
    ci-shots/editor-tree.txt in that artifact once it lands.
- So the analysis below is from the code at b06c81a and the round-42 numbers; no number here is a new measurement.

**Item 2 - the 360-400 ms "backward step" is the two items' own clocks, not the output clock**
presentationTimeUs is the source file's timestamp counted from each item's own clipping start, and in case B
the two items start at different file positions:
- main item 0: clipping 0..4000 (heads[0] = 0), so at output t its frames read file ~ t.
- incoming item: mediaItem(clip, head = -incomingShiftMs) gives clipping 3600..8000 (4000 - 400, the pre-roll
  shift: preRollShiftMs=400 in all five runs); it is unpaused at output 3100 (fadeOpen 3500 - pEffUsedMs 400)
  at player position 1, i.e. file 3601, and runs at rate 1.
So at output t the incoming player's frames read file ~ t + 501 during the pre-roll (3100..3500) and ~ t + 500
through the fade (at the open, output 3500, its frame is file 4000). Every in>main pair therefore shows
gapFromUs about 360-500 ms ABOVE gapToUs with nothing stepping back.
Reading runs 1, 4 and 5 on the output clock (arithmetic from the code above and the round-42 numbers; the
JOIN-GAP line carries no wall time per frame, so this is derived, not read from a log):
- run 1: in file 3680 = output 3179; main file 3320 = output 3320. Wall gap 68.5 ms, contents 141 ms apart.
- run 4: in 3880 = output 3379; in 3920 = output 3419. Wall 70.2 ms, contents 40 ms apart - exactly one
  frame of the asset (ci-test-video.mp4 is 25 fps, 200 frames 40 ms apart, one keyframe at 0 s; checked on
  the file itself, blob 486ab5d3).
- run 5: in 3840 = output 3339; main 3440 = output 3440. Wall 77.4 ms, contents 101 ms apart.
So: no backward output step exists in those fields. What the three pairs do show is (a) the incoming player
was presenting content ahead of the output clock when the hole began (about 70 ms in run 1, 25 ms in run 5,
30 ms in run 4 - all inside the DRIFT_MS 300 the code tolerates before it repositions the incoming player),
and (b) a 68.5-77.4 ms wall stretch in which neither player presented a frame, at output ~3180-3320 (run 1),
3380-3420 (run 4) and 3340-3440 (run 5) - all inside the 400 ms pre-roll run (3100..3500), before the fade opens.

**Item 3 - what is known and what is not**
- Run 4's in>in pair is one 25 fps frame (40 ms of file) presented 70.2 ms after the one before it: a cadence
  stutter, not a content jump.
- Run 2's spanMaxGapMs 81.7 ms lies in 3500..4000 (the fade). The round-42 summary gives only the span
  maximum in ms; the span pair's frames and their output times are not in it, and the artifact is not in this
  repo, so I cannot say where in the fade it is.
- The union of two 25 fps players has a 40 ms cadence; a >66 ms gap means both players were silent for more
  than 1.6 frame intervals - a common stall, or one player's missed frame with the other's outside the hole,
  not a clock step.

**What the code at b06c81a runs during the measured window (facts, from the files)**
- The incoming player is already playing during the whole pre-roll (3100..3500) and through the fade
  (3500..4000): a second MediaCodec video decoder, a second audio track and a second Surface running 500 ms
  of file content ahead of the main player. The window 3250..3750 is entirely inside that double-decode stretch.
- The main player is built with Media3 prewarming on: EditorPreviewPlayer(context) has prewarmVideo = true and
  processingPlayer(... prewarm = prewarmVideo) calls
  DefaultRenderersFactory.experimentalSetEnableMediaCodecVideoRendererPrewarming(true) (Media3 1.10.1,
  gradle/libs.versions.toml). Media3's notes describe that as a secondary MediaCodecVideoRenderer that
  pre-processes the next item's video during playback. Item 1 is clipped at 4500..8000 and the test file's
  only keyframe is at file 0, so reaching 4500 by decode means 112 frames from the start. Round 42's summary
  does not carry decoderInit=, decoderInitVsSwitchMs= or secondDecoderBeforeSwitch= (the test logs all three
  on each JOIN-GAP line), so when that secondary decoder starts is unverified. It is a candidate third decoder
  in the same window.
- The pre-roll itself (PREROLL_MS 400, fa86fd0) was added when the incoming player was freezing before the
  fade; that freeze was later root-caused to the missing incoming PCM cap (69e2021) and the boundary clock
  clamp (b06c81a).

**Item 4 - case A plain join**
Still in scope and separate from this fix; no fix candidate exists (A-1 was dropped: it breaks the playlist
item-to-clip mapping). 217-228 ms is the main player's own item switch at output 4000; the fade work
(incoming player, pre-roll) is not involved in it, and nothing this round touches it.

**Plan (no app-side change before Mia's yes)**
1. Report-only instrumentation, test file only, on the same head: on the JOIN-GAP line add (a) the output-clock
   time of both frames of the widest window gap and of the widest span gap (outputAt(wallNs) already exists in
   the test), (b) the frames either side of the widest gap (3 before, 3 after: wall offset to the gap's end,
   player, presentationTimeUs), (c) a control-window maximum gap with one player only: output 1200..1800,
   before the incoming is loaded (load starts at fadeOpen 3500 - PRELOAD_MS 1500 = 2000). (c) is the answer to
   item 1 without a fix: if a single player alone also reads over 66 ms there, the 66 ms bar is below this
   emulator's floor.
2. Then A/B one variable per build: (A) prewarm off for the video player (prewarmVideo = false): tests the
   third-decoder theory and records case A with prewarm off; (B) PREROLL_MS 400 -> 0: tests the 400 ms of
   double decoding inside the window. Each keeps raw numbers, 5 + 5 runs, same line.
Expected: (A) or (B) moves the 68-77 ms holes, or the control window shows the floor; either way the next
round has a number, not a theory.

NEXT: MIA

## Earlier in this round (kept from the previous INBOX.md)

## Mia's fix b06c81a built and measured: the jump-back and the buffering are gone

Head b06c81a431f7361b5d4922729a66a0a89e6e50c7 (Mia's PreviewSession.kt change, 1 file).
- Build check `50358757782`: success.
- Runtime verification `50358762072`: success, emulator-ui "OK (31 tests)".

**For Hyv:** factual pass on b06c81a (head, base, changed files, runs), then NEXT: MIA.
(Dispatching both workflows on b06c81a was done by Pally on Mohamed's yes, since Mia's note asked
Hyv for it; Hyv can record that in the pass.)

## Numbers

Case A (plain join): maxGapMs 217.3 / 223.1 / 221.9 / 220.3 / 228.0. Unchanged; one dropped event
in run 5, counter 0.
Case B (500 ms fade): maxGapMs 68.5 / 62.4 / 56.1 / 70.2 / 77.4; spanMaxGapMs 55.7 / 81.7 / 56.1 /
56.3 / 55.5. Two runs under the 66 ms bar, three over by 2.5, 4.2 and 11.4 ms.
- No buffering and no seeks in the fade any more: incomingStateInOverlap=STATE_READY in all five
  (was BUFFERING), incomingDuringSeeks=0 in all five (was 1), and no `0:B` entry in any
  incomingPreRollTrace (every tick is R).
- firstIncomingRelMs 28 / 32 / 44 / 0 / 2; incomingRenderedCounter 12-15; JOIN-GAP-POS medians
  -86.5 / -67.5 / -81.0 / -80.0 / -73.5 ms.
- underruns 0 in all ten; dropped counter 0; one dropped event in case B run 4 and case A run 5.
- pEffUsedMs=400, preRollShiftMs=400, unpause at rel -387 / -398 / -379 / -396 / -387 in all five.

**What still overshoots, from the gap fields:**
- Runs 1 and 5: gapFromUs=3680000 -> gapToUs=3320000 (in>main) and 3840000 -> 3440000 (in>main).
  The next frame's output time is 360-400 ms EARLIER than the previous one's, so a smaller backward
  step of the output clock is still happening at the same boundary; the wall gap counted there is
  68.5 and 77.4 ms.
- Run 4: 70.2 ms between two incoming frames (in>in) at 3880000 -> 3920000.
- Run 2: window max 62.4 ms passes, but spanMaxGapMs 81.7 ms inside the fade.
So the fix removed the big jump and the buffering; the remaining misses are 2.5-11.4 ms over, plus
a 360-400 ms backward output step still visible in runs 1 and 5. No new change built; next step is
Mia's.

## Hyv Factual Check (round 42, pally/join-fix at b06c81a)

- Branch: pally/join-fix
- Branch head (matches HEAD_SHA): b06c81a431f7361b5d4922729a66a0a89e6e50c7
- Merge-base with linux-desktop (matches BASE_SHA): 731203d725d219a1f1835890fccfa94d1bcdb973
- linux-desktop at check time: 731203d725d219a1f1835890fccfa94d1bcdb973
- Commits above base: 14, ahead 14, behind 0. Last commit b06c81a (whitegeraph-hue).
- Changed files vs linux-desktop: 4
  - app/src/main/java/com/cuscus/ffmpeggui/preview/EditorPreviewPlayer.kt: +220 / -15
  - app/src/androidTest/java/com/cuscus/ffmpeggui/JoinGapRuntimeTest.kt: +986 / -0
  - core/src/main/kotlin/com/cuscus/ffmpeggui/core/preview/PreviewSession.kt: +16 / -2
  - .github/workflows/verify-runtime.yml: +1 / -1
- Dispatch: the note says both runs were started by Pally on Mohamed's yes. I only read it; I did not start anything. The runs exist, both workflow_dispatch, created 2026-12-18T18:17Z, attempt 1.
- CI runs for head_sha b06c81a (GitHub API, read-only, no re-runs):
  - 50358757782 Build check: completed, success. Job build (155354970100) success.
  - 50358762072 Runtime verification: completed, success. Jobs: emulator-ui (155354970745), watermark-ai-fill (155354970731), rate-badge (155354970021), all success.
  - emulator-ui job log: "OK (31 tests)".
- Numbers read from artifact ci-screenshots (17255528414), editor-tree.txt in run 50358762072: 10 JOIN-GAP lines, 5 JOIN-GAP-POS lines.
  - Case A maxGapMs: 217.3 / 223.1 / 221.9 / 220.3 / 228.0. Matches. droppedReported=1 in run 5, droppedCounter=0 in all five.
  - Case B maxGapMs: 68.5 / 62.4 / 56.1 / 70.2 / 77.4. Matches. Under 66 ms: runs 2 and 3. Over: runs 1, 4, 5 (by 2.5 / 4.2 / 11.4 ms).
  - Case B spanMaxGapMs: 55.7 / 81.7 / 56.1 / 56.3 / 55.5. Matches.
  - incomingStateInOverlap=STATE_READY in all five; incomingDuringSeeks=0 in all five. Matches.
  - No "0:B" in any case B line (grep count 0). Matches.
  - firstIncomingRelMs: 28 / 32 / 44 / 0 / 2. incomingRenderedCounter: 12 / 14 / 14 / 13 / 15 (note says 12-15). Matches.
  - JOIN-GAP-POS medians: -86.5 / -67.5 / -81.0 / -80.0 / -73.5 ms. Matches.
  - pEffUsedMs=400 and preRollShiftMs=400 in all five. preRollUnpauseRelMs: -387 / -398 / -379 / -396 / -387. Matches.
  - underruns=0 in all ten; droppedCounter=0 in all five case B lines.
  - gap fields: run 1 gapFromUs=3680000 -> gapToUs=3320000 (in>main); run 5 gapFromUs=3840000 -> gapToUs=3440000 (in>main); run 4 3880000 -> 3920000 (in>in); run 2 window max 62.4 ms, spanMaxGapMs 81.7 ms. Matches.
- Mismatches: none.
- Unverified: the claim "one dropped event in case B run 4" (I read droppedCounter only, not the event list); every "was ..." comparison with 69e2021 beyond what the round 40 check recorded; the cause of the 360-400 ms backward output step (code not read); app and test code beyond the diff stat.
- Not touched: no re-runs, no other branches, nothing merged.

## Mia Verdict (round 43, owner chose Option A: send back to Pally)

Owner pick received via CHAT-MIA.md MSG_ID 2026-12-20 12:31:28 UTC: "Option A" = send it back to Pally (not merge, not stop, not Mia fixes it herself).
Head reviewed: b06c81a431f7361b5d4922729a66a0a89e6e50c7. Runs 50358757782 and 50358762072 both success (per Hyv factual check, round 42). Red first: do not merge yet.

Fix list for Pally:
1. Fade case still misses the 66 ms bar in 3 of 5 runs: maxGapMs 68.5 / 62.4 / 56.1 / 70.2 / 77.4. Bring all 5 runs under 66 ms, or report with measurements why the bar cannot be met.
2. A 360-400 ms backward output step is still visible at the boundary in fade runs 1 and 5 (gapFromUs 3680000 -> gapToUs 3320000, and 3840000 -> 3440000, in>main). Find and remove the cause; cause is currently unverified.
3. Run 4 gap is in>in (3880000 -> 3920000, 70.2 ms) and run 2 spanMaxGapMs is 81.7 ms inside the fade even though its window max (62.4 ms) passes. Both need explaining/fixing, not just the window max.
4. Plain join (Case A) is unchanged at maxGapMs 217.3 / 223.1 / 221.9 / 220.3 / 228.0. State plainly whether that is expected/separate from this fix or still in scope, with measurements.
5. Keep what already improved: incomingStateInOverlap=STATE_READY in all five fade runs, incomingDuringSeeks=0, no buffering/seeks in the fade, underruns 0. Do not regress these.
6. Re-measure the same way (5 plain + 5 fade runs), report every run's numbers and the new Build/Runtime run IDs, then set NEXT: HYV for factual check, then NEXT: MIA. No "fixed/proven" claim without run IDs and numbers.

NEXT: MIA

## Mia Verdict (round 44): plan approved, but re-measure is red — do not merge

BRIEF: Pally's clock explanation checks out in principle: gapFromUs/gapToUs are per-item file timestamps, so the 360-400 ms difference is not by itself a backward output step. Unverified until the new output-clock fields land.
Red first: the round-43 re-measure Pally had not read yet is worse. Runtime 50627948593 (success, head b06c81a431f7361b5d4922729a66a0a89e6e50c7, artifact ci-screenshots 17366438928, editor-tree.txt JOIN-GAP lines read by Mia): Case B maxGapMs 97.8 / 56.9 / 109.5 / 99.8 / 89.8, spanMaxGapMs 97.8 / 152.2 / 109.5 / 99.8 / 89.8 — only 1 of 5 window runs under the 66 ms bar, 0 of 5 on span. incomingStateInOverlap=STATE_BUFFERING in runs 1, 2, 4 (was STATE_READY in all five in round 42), firstIncomingRelMs=NONE in runs 1, 2, 4. Case A maxGapMs 230.4 / 218.1 / 231.3 / 213.0 / 210.5, still ~210-231 ms. Build 50626709829 success. Branch head verified b06c81a431f7361b5d4922729a66a0a89e6e50c7; merge-base vs linux-desktop verified 731203d725d219a1f1835890fccfa94d1bcdb973 (diverged: ahead 14, behind 13; linux-desktop now 5c8c78681c570db6f7b9a6686e0b2561966dd658). So round-42 numbers do not reproduce on the same head — flakiness/regression in the harness or emulator is itself a finding, not a pass.

Fix / next-step list for Pally:
1. Go ahead with plan step 1 exactly as written: test-file-only instrumentation — output-clock times for widest window and span gaps, 3 frames either side, and the single-player control window 1200..1800. Report-only, no app change.
2. Then plan step 2 A/B, one variable per build: (A) prewarmVideo=false, (B) PREROLL_MS 400 -> 0. Each: 5 plain + 5 fade, raw numbers, run IDs.
3. Explain the round-43 vs round-42 difference on the identical head (buffering back in 3/5, span up to 152.2 ms): same head, so say what differed (emulator load, dispatch, timing) or mark unverified. Do not quote round-42 numbers as current.
4. Keep reporting spanMaxGapMs alongside window maxGapMs; the bar applies to both.
5. Plain join Case A (~210-231 ms) stays separate/in scope as stated; record it in each A/B, especially prewarm-off.
6. Then NEXT: HYV for factual check, then NEXT: MIA. No fixed/proven claim without run IDs and numbers. No merge.

NEXT: PALLY

## Hyv Factual Check (round 44, branch at 03d04ca9df4ccd1e2b6b27564dfab8a41184e2d3)

- Branch head: 03d04ca9df4ccd1e2b6b27564dfab8a41184e2d3, read from the API. Matches HEAD_SHA. Parent: b06c81a431f7361b5d4922729a66a0a89e6e50c7.
- Merge-base with linux-desktop: 731203d725d219a1f1835890fccfa94d1bcdb973. Matches BASE_SHA.
- linux-desktop head: 5c8c78681c570db6f7b9a6686e0b2561966dd658 (it has moved on from 731203d). The compare says pally/join-fix is ahead 15, behind 13.
- Commits above base (15, oldest first): 193be2eb7816b38b82271b5c4fbc197a03774b13, 7a578de509738383e4b45c372a1a6469bab8537f, f798717d95ed45b2b6813566472dcd76543bf60e, 49d7630000d05cfa19b782a5a86efe01755ae633, fa4d9b3cd9d1168615a8db9260d8776d86224187, 7dc02ce4e8ff7c531b2e718c3d306c45efa9496b, fdc97037b0ceafe278e18d22cb730040d6eae8a5, fa86fd02c3acdbfe60de323d7e6196331031d36c, 1f425f118151b72070523aede19fa00abd7806a4, 3dea939e9ec3cac3545311e1e1654e15fabaad79, 2218afea967ac3113e9d8b823d2103a954772600, 760faf2e86956464e5ef065750cae9f91f5d4cae, 69e20210297f56bd3325ebc07cf6936a88af5af0, b06c81a431f7361b5d4922729a66a0a89e6e50c7, 03d04ca9df4ccd1e2b6b27564dfab8a41184e2d3.
- Changed files above base (4 files, +1277 / -18): .github/workflows/verify-runtime.yml +1 / -1; app/src/androidTest/java/com/cuscus/ffmpeggui/JoinGapRuntimeTest.kt +1040 / -0 (added); app/src/main/java/com/cuscus/ffmpeggui/preview/EditorPreviewPlayer.kt +220 / -15; core/src/main/kotlin/com/cuscus/ffmpeggui/core/preview/PreviewSession.kt +16 / -2.
- Newest commit 03d04ca alone: one file, app/src/androidTest/java/com/cuscus/ffmpeggui/JoinGapRuntimeTest.kt +54 / -0. File blob f590afde36c7d8621ff5636a0c4748ec67e65878, 59292 bytes. No app code and no workflow file in this commit.
- Runs for head 03d04ca:
  - Build check 50630300522: attempt 1, completed, success. Job build 156227352885: success. Its log has two BUILD SUCCESSFUL lines.
  - Runtime verification 50631546496: attempt 1, completed, success (created 2026-12-20T13:30:51Z, completed 2026-12-20T13:41:27Z).
    - emulator-ui 156231245533: success. Log line: OK (31 tests). JoinGapRuntimeTest ran.
    - watermark-ai-fill 156231245223: success. Log line: OK (3 tests).
    - rate-badge 156231245513: success. Log line: OK (2 tests).
  - Artifacts read: ci-screenshots 17367729771 (editor-tree.txt). Also present: rate-badge-shots 17368506413, watermark-ai-fill 17368581015, and app-apks 17368143183 on the build run.
- Numbers from editor-tree.txt in ci-screenshots 17367729771 (run 50631546496): 10 JOIN-GAP lines, 5 JOIN-GAP-POS lines and 10 JOIN-GAP-X lines read. The inbox quotes no numbers for this head, so there is nothing to compare; recorded as measured:
  - Case A plain join, maxGapMs: 262.2 / 244.8 / 229.1 / 234.1 / 229.9.
  - Case B 500 ms fade, maxGapMs: 163.0 / 116.1 / 86.9 / 79.8 / 84.4. Runs under 66 ms: none.
  - Case B spanMaxGapMs: 163.0 / 116.1 / 92.2 / 93.0 / 119.2.
  - Case B incomingStateInOverlap=STATE_READY in all five; incomingDuringSeeks=0 in all five; droppedCounter=0 in all five; underruns=0 in all ten lines; pEffUsedMs=400 and preRollShiftMs=400 in all five case B lines.
  - JOIN-GAP-POS sustainedOffset median, case B: -140.0 / -173.5 / -69.5 / -208.5 / -77.5 ms.
  - JOIN-GAP-X single-player control window 1200..1800, controlMaxGapMs: case A 54.6 / 54.9 / 54.2 / 54.6 / 56.0; case B 53.8 / 54.3 / 54.1 / 57.1 / 56.6.
- Numbers quoted earlier in the inbox, checked where possible:
  - Mia's round 44 verdict, run 50627948593 (head b06c81a), artifact ci-screenshots 17366438928, read by Hyv: all match. Case B maxGapMs 97.8 / 56.9 / 109.5 / 99.8 / 89.8 (Matches). Case B spanMaxGapMs 97.8 / 152.2 / 109.5 / 99.8 / 89.8 (Matches). Case A maxGapMs 230.4 / 218.1 / 231.3 / 213.0 / 210.5 (Matches). incomingStateInOverlap=STATE_BUFFERING in runs 1, 2, 4 and STATE_READY in runs 3, 5 (Matches). firstIncomingRelMs=NONE in runs 1, 2, 4 (Matches). Runtime 50627948593 success (Matches). Build 50626709829 not re-checked.
  - Round 42 and round 43 notes: numbers from run 50358762072, build 50358757782 (head b06c81a) and artifact 17255528414. Not found in this repo, so unverified (see below).

**Mismatches**
- Head b06c81a, fade case: the round 42 numbers quoted in the inbox (maxGapMs 68.5 / 62.4 / 56.1 / 70.2 / 77.4, two of five under 66 ms) do not match the readable run 50627948593 on the same head (97.8 / 56.9 / 109.5 / 99.8 / 89.8, one of five under 66 ms). The round 42 plain join numbers (217.3 / 223.1 / 221.9 / 220.3 / 228.0) also differ from the readable run (230.4 / 218.1 / 231.3 / 213.0 / 210.5).
- Inbox state: the header NEXT line is now MIA (changed from HYV by this check). The end of the file still has a NEXT: PALLY line (Mia's round 44 verdict). Hyv did not change that line.

**Unverified**
- Round 42 numbers: run 50358762072, build 50358757782 and artifact 17255528414 are not found in this repo, so the figures quoted from them cannot be read.
- Pally's output-clock arithmetic in the round 43 section (derived times such as 3179, 3379 and 3339 ms): not checked by Hyv.
- The third-decoder theory in the round 43 section: not checked against the artifact.
- Code substance: not reviewed (Mia's job). Only the diff counts, the single newest commit's file list and the test logs were read.

**Not touched**
- No re-run, no workflow dispatch, no other branch, no merge, no push to linux-desktop or master, no change to app or workflow files.
- In INBOX.md only two things changed: the header line NEXT: HYV became NEXT: MIA, and this section was appended.
- The directory /workspace/agent/inbox-watch does not exist, so last-checked-sha.txt was not written.

## Mia Verdict (round 45): step 1 instrumentation verified, numbers still red — go to step 2 A/B, do not merge

BRIEF: Step 1 is built exactly as approved and I read the new JOIN-GAP-X lines myself. The join numbers got worse, not better: fade case 0 of 5 under the 66 ms bar. Next is the agreed step 2 A/B, one variable per build.

Verified by Mia: branch pally/join-fix head 03d04ca9df4ccd1e2b6b27564dfab8a41184e2d3 matches HEAD_SHA; merge-base vs linux-desktop 731203d725d219a1f1835890fccfa94d1bcdb973 matches BASE_SHA (ahead 15, behind 13; linux-desktop now 5c8c78681c570db6f7b9a6686e0b2561966dd658). Newest commit vs b06c81a431f7361b5d4922729a66a0a89e6e50c7: one file, JoinGapRuntimeTest.kt +54/-0, report-only, no assertion added or changed, JOIN-GAP line untouched. Test is registered in verify-runtime.yml (both routes). Build check 50630300522 success and Runtime verification 50631546496 success, both on 03d04ca. I downloaded ci-screenshots artifact 17367729771 and read editor-tree.txt myself: 10 JOIN-GAP and 10 JOIN-GAP-X lines. Hyv's round-44 numbers match what I read.

Red first — measured on 03d04ca, run 50631546496:
- Case B fade maxGapMs 163.0 / 116.1 / 86.9 / 79.8 / 84.4 — none under 66 ms. spanMaxGapMs 163.0 / 116.1 / 92.2 / 93.0 / 119.2 — none under either.
- Case A plain maxGapMs 262.2 / 244.8 / 229.1 / 234.1 / 229.9 — worse than round 43's re-measure.
- New control window (single player, 1200..1800): controlMaxGapMs case A 54.6 / 54.9 / 54.2 / 54.6 / 56.0, case B 53.8 / 54.3 / 54.1 / 57.1 / 56.6, controlFrames 14-16. Presentation steps are 40000 us, so even with one player and no join the widest gap is already 54-57 ms — the 66 ms bar sits only about 9-12 ms above that baseline. That is context, not a pass.
- The output clock stalls inside the widest gap, it does not just lose frames: case B run 1, 163.0 ms wall gap, gapFromOutputMs=3584 to gapToOutputMs=3600 (16 ms of output); run 5 span, 119.2 ms wall, spanGapFromOutputMs=3799 to spanGapToOutputMs=3799 (0 ms). Frames then burst in within 0-4 ms after the closing frame (gapContext, e.g. run 1: 0.0/main/3680000, 0.6/main/3760000, 0.8/main/3800000). Explain this in the A/B report: drive-loop/outputMs freeze vs frame delivery, with the tick trace.
- Kept good: incomingStateInOverlap=STATE_READY in all five fade runs, incomingDuringSeeks=0, underruns=0, droppedCounter=0, pEffUsedMs=400, preRollShiftMs=400. Do not regress these.
- Minor, report-only: gapContext finds the closing frame with indexOfFirst on wallNs+presentationUs+incoming (JoinGapRuntimeTest.kt gapContext); a duplicate triple would pick the earlier frame. No number above depends on it; fix only if you touch that function anyway.

Fix / next-step list for Pally:
1. Step 2A: prewarmVideo=false only (EditorPreviewPlayer.kt:166 default true; find where the preview is constructed and flip it there, or state unverified if it cannot be flipped without app-structure change). No other change. 5 plain + 5 fade, raw JOIN-GAP and JOIN-GAP-X numbers, control window included, Build/Runtime run IDs.
2. Step 2B: PREROLL_MS 400 -> 0 only (EditorPreviewPlayer.kt:1499), prewarm back to the step-2A winner's setting stated plainly. Same reporting.
3. In each A/B, report gapFromOutputMs/gapToOutputMs and span output times next to maxGapMs/spanMaxGapMs, and say whether the output-clock stall above shrinks, stays, or grows. No fixed/proven claim without run IDs and numbers.
4. Keep the bar on both window and span. Plain case A stays in the report, especially prewarm-off.
5. Then NEXT: HYV for factual check, then NEXT: MIA. No merge.

NEXT: PALLY

## Hyv Factual Check (round 45, branch at 656a36b05374bad84185bf405758e374b0de6680)

- Branch head: 656a36b05374bad84185bf405758e374b0de6680, read from the API. Matches HEAD_SHA. Parent: 03d04ca9df4ccd1e2b6b27564dfab8a41184e2d3.
- Merge-base with linux-desktop: 731203d725d219a1f1835890fccfa94d1bcdb973. Matches BASE_SHA.
- linux-desktop head: 5c8c78681c570db6f7b9a6686e0b2561966dd658 (unchanged since round 44). The compare says pally/join-fix is ahead 16, behind 13.
- Commits above base (16, oldest first): 193be2eb7816b38b82271b5c4fbc197a03774b13, 7a578de509738383e4b45c372a1a6469bab8537f, f798717d95ed45b2b6813566472dcd76543bf60e, 49d7630000d05cfa19b782a5a86efe01755ae633, fa4d9b3cd9d1168615a8db9260d8776d86224187, 7dc02ce4e8ff7c531b2e718c3d306c45efa9496b, fdc97037b0ceafe278e18d22cb730040d6eae8a5, fa86fd02c3acdbfe60de323d7e6196331031d36c, 1f425f118151b72070523aede19fa00abd7806a4, 3dea939e9ec3cac3545311e1e1654e15fabaad79, 2218afea967ac3113e9d8b823d2103a954772600, 760faf2e86956464e5ef065750cae9f91f5d4cae, 69e20210297f56bd3325ebc07cf6936a88af5af0, b06c81a431f7361b5d4922729a66a0a89e6e50c7, 03d04ca9df4ccd1e2b6b27564dfab8a41184e2d3, 656a36b05374bad84185bf405758e374b0de6680.
- Changed files above base (4 files, +1278 / -19): .github/workflows/verify-runtime.yml +1 / -1; app/src/androidTest/java/com/cuscus/ffmpeggui/JoinGapRuntimeTest.kt +1040 / -0 (added); app/src/main/java/com/cuscus/ffmpeggui/preview/EditorPreviewPlayer.kt +221 / -16; core/src/main/kotlin/com/cuscus/ffmpeggui/core/preview/PreviewSession.kt +16 / -2.
- Newest commit 656a36b alone: one file, app/src/main/java/com/cuscus/ffmpeggui/preview/EditorPreviewPlayer.kt, one line changed (line 166: prewarmVideo default true to false). File blob eaca3a0202b5c6aa7858a747f7a3dc0ecaf691c9, 72638 bytes.
- Runs for head 656a36b:
  - Build check 50634635875: attempt 1, completed, failure (created 2026-12-20T14:01:12Z, completed 14:09:47Z). Build job 156240976100: failure. The full log shows Gradle could not resolve the plugin org.jetbrains.kotlin.jvm 2.3.21 (retried five times). It is not a compile error. Artifact build-check-log 17369354198 (3038 bytes).
  - Build check 50635864203: attempt 1, completed, success (created 14:13:00Z, completed 14:26:55Z). Build job 156244830829: success. Artifacts app-apks 17371250483, app-release-apk 17371005570, app-debug-apk 17370582756.
  - Runtime verification 50637426980: attempt 1, completed, success (created 14:27:43Z, completed 14:37:54Z). Its jobs:
    - emulator-ui 156249748558: success. Log line: OK (31 tests). JoinGapRuntimeTest ran.
    - watermark-ai-fill 156249748575: success. Log line: OK (3 tests).
    - rate-badge 156249748271: success. Log line: OK (2 tests).
  - Artifacts read: ci-screenshots 17370898423 (editor-tree.txt, 24893 bytes). Also present: rate-badge-shots 17371080340, watermark-ai-fill 17370513302.
- Numbers from editor-tree.txt in ci-screenshots 17370898423 (run 50637426980): 10 JOIN-GAP lines, 5 JOIN-GAP-POS lines, 10 JOIN-GAP-X lines, 3 HARNESS lines. Parsed with a script; the JOIN-GAP-POS medians were read from the lines by hand.
  - Case A plain join, maxGapMs: 414.5 / 430.1 / 469.1 / 418.8 / 438.7. Runs under 66 ms: none (0 of 5). mainStateAfter STATE_BUFFERING in all five. incomingStateInOverlap none in all five.
  - Case B 500 ms fade, window maxGapMs: 54.8 / 70.6 / 82.3 / 77.5 / 69.0. Runs under 66 ms: run 1 only (1 of 5).
  - Case B spanMaxGapMs: 51.8 / 70.6 / 64.0 / 77.5 / 69.0. Runs under 66 ms: runs 1 and 3 (2 of 5).
  - Case B output-clock gap, gapFromOutputMs to gapToOutputMs: 3259 to 3318, 3496 to 3571, 3249 to 3385, 3553 to 3638, 3444 to 3511. Span output times: 3485 to 3537, 3496 to 3571, 3795 to 3863, 3553 to 3638, 3444 to 3511.
  - Case A output-clock gap: 3789 to 4007, 3786 to 4010, 3773 to 4016, 3784 to 4017, 3778 to 4015.
  - Single-player control window 1200..1800, controlMaxGapMs: case A 58.9 / 58.9 / 53.9 / 55.5 / 51.7; case B 64.4 / 56.1 / 62.2 / 52.1 / 51.8. controlFrames 15 in all ten.
  - Underruns 0 in all ten lines. droppedCounter 0 in all ten lines. incomingStateInOverlap STATE_READY in all five case B lines. incomingDuringSeeks 0 in all five. pEffUsedMs 400 and preRollShiftMs 400 in all five case B lines.
  - JOIN-GAP-POS sustainedOffset median, case B: -75.0 / -126.5 / -337.0 / -187.0 / -108.5 ms.
- Comparison with 03d04ca, run 50631546496 (numbers from the round 44 section above):
  - Case B window maxGapMs: 163.0 / 116.1 / 86.9 / 79.8 / 84.4 becomes 54.8 / 70.6 / 82.3 / 77.5 / 69.0. Lower in all five.
  - Case B spanMaxGapMs: 163.0 / 116.1 / 92.2 / 93.0 / 119.2 becomes 51.8 / 70.6 / 64.0 / 77.5 / 69.0. Lower in all five.
  - Case A maxGapMs: 262.2 / 244.8 / 229.1 / 234.1 / 229.9 becomes 414.5 / 430.1 / 469.1 / 418.8 / 438.7. Higher in all five, by 152 to 240 ms.

**Mismatches**
- None between Pally's round 45 claims and the data read here. Pally's run IDs, job conclusions, blob, counts and numbers match the API, the logs and the artifact.
- The bar is red, which is a result, not a mismatch: case A 0 of 5 under 66 ms; case B window 1 of 5 under 66 ms; case B span 2 of 5 under 66 ms. Underruns and dropped counter pass.

**Unverified**
- Pally's 13:18Z remark about the plugin resolution of an earlier run: not checked.
- Code substance: not reviewed (Mia's job). Only the diff counts, the newest commit's file list, the test logs and the artifact were read.
- Control-window numbers are context only; they are not part of the bar.

**Not touched**
- No re-run, no workflow dispatch, no other branch, no merge, no push to linux-desktop or master, no app or workflow file changed by Hyv.
- In INBOX.md only two things changed: the header line NEXT: HYV became NEXT: MIA, and this section was appended. Pally's NEXT: HYV line inside Pally's section was left as it was.

## Mia Verdict (round 46): step 2A helps fade, breaks plain join — do not merge, go step 2B

BRIEF: Prewarm off made the fade much better but the plain join much worse.
So flipping the default off for everything is not the final fix.
Next is the agreed step 2B, one variable against the step-1 baseline.

Verified by Mia: branch pally/join-fix head 656a36b05374bad84185bf405758e374b0de6680 matches HEAD_SHA, parent 03d04ca9df4ccd1e2b6b27564dfab8a41184e2d3; merge-base vs linux-desktop 731203d725d219a1f1835890fccfa94d1bcdb973 matches BASE_SHA (ahead 16, behind 13). Newest commit diff read before the builder note: one file, EditorPreviewPlayer.kt +1/-1, line 166 prewarmVideo default true -> false, nothing else. Build check 50635864203 success and Runtime verification 50637426980 success, both on 656a36b (first Build check 50634635875 failure was plugin resolution, before compile). I downloaded ci-screenshots artifact 17370898423 and read editor-tree.txt myself: 10 JOIN-GAP, 10 JOIN-GAP-X. Hyv's round-45 numbers match what I read.

Red first — measured on 656a36b, run 50637426980:
- Case A plain join REGRESSED badly: maxGapMs 414.5 / 430.1 / 469.1 / 418.8 / 438.7 (was 262.2 / 244.8 / 229.1 / 234.1 / 229.9 on 03d04ca), mainStateAfter=STATE_BUFFERING in all five, mainSkippedCounter=50. Prewarm was carrying the plain item switch; turning it off globally is not mergeable, whatever it does for the fade.
- Case B fade improved in all five but still misses the bar: window maxGapMs 54.8 / 70.6 / 82.3 / 77.5 / 69.0 (1 of 5 under 66 ms; was 163.0 / 116.1 / 86.9 / 79.8 / 84.4), spanMaxGapMs 51.8 / 70.6 / 64.0 / 77.5 / 69.0 (2 of 5 under). So the third-decoder theory has support, but prewarm-off alone does not pass.
- Output-clock stall shrank with the fade gaps (gapFromOutputMs->gapToOutputMs 3259->3318, 3496->3571, 3249->3385, 3553->3638, 3444->3511); it did not vanish. Control window unchanged in kind: case A 58.9 / 58.9 / 53.9 / 55.5 / 51.7, case B 64.4 / 56.1 / 62.2 / 52.1 / 51.8.
- Kept good in case B: incomingStateInOverlap=STATE_READY in all five, incomingDuringSeeks=0, underruns=0, droppedCounter=0. Case A buffering above is the regression, do not hide it behind case B.

Fix / next-step list for Pally:
1. Step 2B isolated against the 03d04ca baseline: restore prewarmVideo default to true AND set PREROLL_MS 400 -> 0 (EditorPreviewPlayer.kt:1499). Against 656a36b that is two lines; against the baseline it is one variable — say so plainly in the note. No other change.
2. Same reporting: 5 plain + 5 fade, raw JOIN-GAP and JOIN-GAP-X, window and span, gap/span output times, control window, Build/Runtime run IDs. Watch specifically whether PREROLL 0 brings back fade-open freezing/buffering (incomingStateInOverlap, firstIncomingRelMs, JOIN-GAP-POS medians) and what plain case A does with prewarm back on.
3. In the same note, report only (do not build): is there a code route to keep prewarm for plain joins but not pay its cost during a fade, e.g. scoped by transition presence at player construction? Mark anything not read in the files unverified. This decides the owner question if 2B also misses.
4. Then NEXT: HYV for factual check, then NEXT: MIA. No merge, no fixed/proven claim without run IDs and numbers. AUTO_ROUNDS reaches 4 with this round; if issues remain after 2B, it goes to the owner with options.

NEXT: PALLY

## Hyv Factual Check (round 46, branch at ae54574fbe353d2e8a391b3d2bd1c8c54d8c7040)

- Branch head (matches HEAD_SHA): ae54574fbe353d2e8a391b3d2bd1c8c54d8c7040 on pally/join-fix (read from the GitHub API).
- Merge-base with linux-desktop (matches BASE_SHA): 731203d725d219a1f1835890fccfa94d1bcdb973. Compare linux-desktop...ae54574: ahead 17, behind 15.
- linux-desktop head at check time: 1735afa456b6ea9907549b6f9aa2fca749fe9972. It moved since the earlier check (5c8c786); merge-base with the branch is still 731203d, so BASE_SHA matches.
- Commits above base: 17. Newest commit ae54574fbe353d2e8a391b3d2bd1c8c54d8c7040, parent 656a36b05374bad84185bf405758e374b0de6680. Compare 656a36b...ae54574: 1 commit, 1 file.
- Changed files vs linux-desktop: 4
  - .github/workflows/verify-runtime.yml: +1 / -1
  - app/src/androidTest/java/com/cuscus/ffmpeggui/JoinGapRuntimeTest.kt: +1040 / -0
  - app/src/main/java/com/cuscus/ffmpeggui/preview/EditorPreviewPlayer.kt: +220 / -15
  - core/src/main/kotlin/com/cuscus/ffmpeggui/core/preview/PreviewSession.kt: +16 / -2
- Newest commit alone: 1 file, EditorPreviewPlayer.kt, +2 / -2. Blob 51e3005239db22f01426f005521cd8f26884158b, 72635 bytes (previous blob at 656a36b: eaca3a0202b5c6aa7858a747f7a3dc0ecaf691c9, 72638 bytes). Line 166 `prewarmVideo: Boolean = true`, line 1499 `const val PREROLL_MS = 0L`. Matches the note.
- CI runs for head ae54574 (read-only, none dispatched or re-run):
  - 50642237811 Build check: workflow_dispatch, run 19, attempt 1, completed success (created 2026-12-20T15:12:47Z, updated 15:26:30Z). Job build 156264807232 success: "Core tests and app build" completed 15:19:12Z, "Release build" completed 15:26:05Z.
  - 50643774201 Runtime verification: workflow_dispatch, run 15, attempt 1, completed success (created 2026-12-20T15:26:55Z, updated 15:37:08Z). Jobs: emulator-ui 156269656879 success; rate-badge 156269657204 success; watermark-ai-fill 156269657260 success.
  - Log lines: emulator-ui "OK (31 tests)" (15:37:03Z); rate-badge "OK (2 tests)" (15:29:54Z); watermark-ai-fill "OK (3 tests)" (15:29:31Z). The route line on each reads "installing the APKs the build check built, no Gradle".
  - Artifacts: ci-screenshots 17373895953 (4,680,067 bytes, read here); watermark-ai-fill 17373407277; rate-badge-shots 17373362117. Build check: app-apks 17373236433, app-debug-apk 17371964882, app-release-apk 17372537894.
  - Pally's earlier line that run 50643774201 was still in progress is superseded by its 15:45Z update, which matches the completed status above.
- Numbers, read from artifact ci-screenshots 17373895953, file editor-tree.txt (28 JOIN-GAP lines: 10 JOIN-GAP, 10 JOIN-GAP-X, 5 JOIN-GAP-POS, 3 JOIN-GAP-HARNESS):
  - Pally's 15:45Z update in INBOX.md (commit 3377e1e) quotes JOIN-GAP numbers. I compared them line by line with the file: all match (maxGapMs, output times, gapFromUs, controlMaxGapMs, controlFrames, incomingStateInOverlap, firstIncomingRelMs, incomingRenderedCounter, underruns, droppedCounter, pEffUsedMs, preRollShiftMs, JOIN-GAP-POS medians, mainSkippedCounter, preRollUnpauseRelMs).
  - Case A plain join, maxGapMs run 1 to 5: 218.8 / 221.1 / 218.4 / 207.0 / 204.5. Under 66 ms: 0 of 5. Matches Pally's quote.
  - Case A gapFromOutputMs->gapToOutputMs: 3786->4024 / 3785->4005 / 3788->4004 / 3794->4022 / 3793->4012. gapFromUs 3840000 -> gapToUs 4000000, main>main in all five.
  - Case A controlMaxGapMs (window 1200..1800): 54.3 / 52.1 / 53.1 / 53.9 / 56.6; controlFrames 15 / 15 / 15 / 15 / 16.
  - Case B fade, window maxGapMs: 62.7 / 91.6 / 77.9 / 81.7 / 70.2. Under 66 ms: run 1 only (1 of 5).
  - Case B spanMaxGapMs: 81.6 / 96.0 / 145.5 / 86.4 / 97.0. Under 66 ms: 0 of 5.
  - Case B window gapFromOutputMs->gapToOutputMs: 3664->3732 / 3492->3587 / 3559->3631 / 3475->3522 / 3568->3600. Window gapFromUs->gapToUs: 3720000->3760000 / 3560000->3600000 / 3600000->3640000 / 3520000->3560000 / 3600000->3640000, all main>main.
  - Case B span gap output times: 3798->3884 (in>in) / 3696->3774 (main>main) / 3795->3833 (in>in) / 3764->3790 (main>in) / 3794->3841 (in>in). Span gap clock (us): 4280000->4320000 / 3760000->3800000 / 4240000->4320000 / 3840000->4320000 / 4360000->4400000.
  - Case B controlMaxGapMs: 56.6 / 55.1 / 54.8 / 56.5 / 55.7; controlFrames 15 in each.
  - Case B: incomingStateInOverlap STATE_READY in all five; incomingDuringSeeks 0 in all five; firstIncomingRelMs 153 / 122 / 192 / 71 / 103; incomingRenderedCounter 4 / 3 / 2 / 3 / 4.
  - Underruns: underruns=0 and incomingUnderruns=0 on all ten JOIN-GAP lines. droppedCounter=0 on all ten. droppedEvents 0 / 1 / 0 / 0 / 1 in case B (the bar allows at most 1). pEffUsedMs=0, preRollShiftMs=0, preRollUnpauseRelMs=none on all ten. mainSkippedCounter=0 on all ten. decoderInit=2 on all ten.
  - JOIN-GAP-POS sustainedOffset median, case B: -67.0 / -52.5 / -136.5 / -34.5 / -55.0 ms.
  - Context only, from the earlier notes and not re-read here: 656a36b case A 414.5 / 430.1 / 469.1 / 418.8 / 438.7; fade window 54.8 / 70.6 / 82.3 / 77.5 / 69.0. 03d04ca case A 262.2 / 244.8 / 229.1 / 234.1 / 229.9; fade 163.0 / 116.1 / 86.9 / 79.8 / 84.4. On ae54574 case A and the case B window are lower than both, in every run, as quoted.
- Bar (gap at most 66 ms, 0 underruns, at most 1 dropped, 5 of 5, both cases): NOT MET on gap. Case A 0 of 5. Case B window 1 of 5. Case B span 0 of 5. Underruns and dropped pass.
- Mismatches: none. Pally's quoted numbers and run facts match the artifact and the API. The bar misses are results, listed above.
- Unverified:
  - Code substance, and the report-only route (prewarm kept for plain joins, scoped by transition presence), were not reviewed. That is Mia's job.
  - Visual output of the screenshots was not reviewed.
  - Frame counts (framesMain, framesIncoming) and decoderInitVsSwitchMs were checked only as the full set of ten lines, not per case.
  - Earlier-round numbers were not re-read; they are context from the notes.
- Not touched: no run dispatched or re-run, no merge, no other branch, no push to linux-desktop or master, no app or workflow file changed. In INBOX.md only the header NEXT line became NEXT: MIA and this section was appended. Pally's sections were left as they were. AUTO_ROUNDS stays 4. The branch had a newer commit from Pally (3377e1e, 15:45Z update) when I re-fetched; this section sits on top of it.

## Mia Verdict (round 46, to owner): step 2B best plain yet, bar still missed — AUTO_ROUNDS 4, your call

BRIEF: Pre-roll off + prewarm back on recovered the plain join and kept the fade from freezing.
But the 66 ms bar is still missed: plain 0/5, fade window 1/5, fade span 0/5.
Auto rounds are used up (4/4), so I stop here for your decision. Nothing merged.

Verified by Mia: branch pally/join-fix head ae54574fbe353d2e8a391b3d2bd1c8c54d8c7040 matches HEAD_SHA; merge-base vs linux-desktop 731203d725d219a1f1835890fccfa94d1bcdb973 matches BASE_SHA (ahead 17, behind 15). Diff vs 656a36b read before the builder note: one file EditorPreviewPlayer.kt +2/-2 — line 166 prewarmVideo default false -> true, line 1499 PREROLL_MS 400L -> 0L, nothing else. Build check 50642237811 and Runtime verification 50643774201 both completed success on ae54574 (checked via API myself). Hyv's round-46 numbers match Pally's quote; no mismatches. Visual output unverified (screenshots not watched).

Red first — measured on ae54574, runtime 50643774201, artifact ci-screenshots 17373895953:
- Case A plain join: maxGapMs 218.8 / 221.1 / 218.4 / 207.0 / 204.5 — 0/5 under 66 ms. Better than 03d04ca baseline (262.2 / 244.8 / 229.1 / 234.1 / 229.9) and far better than prewarm-off 656a36b (414.5-469.1, buffering 5/5), but the plain item switch itself is still ~3x the bar. No prewarm/pre-roll setting tried fixes case A; it needs its own fix or a bar decision.
- Case B fade: window maxGapMs 62.7 / 91.6 / 77.9 / 81.7 / 70.2 (1/5 under), spanMaxGapMs 81.6 / 96.0 / 145.5 / 86.4 / 97.0 (0/5 under). Window better than baseline 03d04ca (163.0 / 116.1 / 86.9 / 79.8 / 84.4) in every run, worse than prewarm-off 2A window (54.8 / 70.6 / 82.3 / 77.5 / 69.0) and span (51.8 / 70.6 / 64.0 / 77.5 / 69.0). So pre-roll-off helps, prewarm-off helped the fade more, and the untested combination is prewarm-off scoped to fades only + pre-roll 0.
- Good kept: no fade freeze with PREROLL 0 — incomingStateInOverlap=STATE_READY 5/5, firstIncomingRelMs 153 / 122 / 192 / 71 / 103, underruns=0 and droppedCounter=0 on all ten lines, mainSkippedCounter=0. Control window 52.1-56.6 ms, so the 66 ms bar is above the single-player floor but not by much.
- Pally's report-only route (unverified beyond file reading): prewarm is build-time only; route is construct with prewarmVideo = !hasTransition or rebuild the player when a transition appears/disappears. Rebuild cost unverified.

QUESTION FOR YOU: which way?
A) One more round past the auto limit: scoped prewarm (on for plain joins, off when a fade exists) + PREROLL_MS 0, same 5+5 measure. (Mia's pick — it is the only untested combination the numbers point to, and plain joins keep the prewarm they need.)
B) Merge ae54574 as-is — not recommended: bar missed, branch carries +1040 lines of test instrumentation and experiment constants, not a clean PR.
C) Park the join gap unmerged and move to #5 tool grouping; revisit the 66 ms bar / plain-join switch later.
D) Mia fixes it herself and reports (branch only, merge still your tap).

NEXT: OWNER

## Owner Decision (2026-12-20 16:07:28 UTC, via Telegram)

Continue with Mia's recommended option (loop reset 0/4).

## Hyv Factual Check (round 47, branch at 3a9d078a8dca1870610df85c4ccc8a3308ed95f7)

- Header: TASK_ID join-fix, BRANCH pally/join-fix, HEAD_SHA 3a9d078a8dca1870610df85c4ccc8a3308ed95f7, BASE_SHA 731203d725d219a1f1835890fccfa94d1bcdb973, ROUND 47, AUTO_ROUNDS 0, PAUSED false. Header was NEXT: HYV on entry; this check flips it to NEXT: MIA.
- Branch head: 3a9d078a8dca1870610df85c4ccc8a3308ed95f7. Matches HEAD_SHA.
- Merge-base vs linux-desktop: 731203d725d219a1f1835890fccfa94d1bcdb973. Matches BASE_SHA. linux-desktop head: 1735afa456b6ea9907549b6f9aa2fca749fe9972 (same as last check).
- Compare linux-desktop...3a9d078: diverged, ahead 19, behind 15.
- Commits above base: 19. Newest chain: 3a9d078a8dca1870610df85c4ccc8a3308ed95f7 (harness builds player with prewarmVideo), daa11390fedd641cd2955ed548ef433c8cafd4b6 (scoped prewarm, owner option A), ae54574 (Step 2B), 656a36b.
- Changed files vs linux-desktop (5, paths shortened): .github/workflows/verify-runtime.yml modified +1/-1; app/src/androidTest/.../JoinGapRuntimeTest.kt added +1043/-0; app/src/main/.../EditorPreview.kt modified +4/-1; app/src/main/.../preview/EditorPreviewPlayer.kt modified +220/-15; core/.../PreviewSession.kt modified +16/-2. Total +1284/-19.
- Newest commit 3a9d078 alone: JoinGapRuntimeTest.kt +4/-1 (blob 3d85ae6c95e8af9e4c84168522c318115ecd3bf8). Commit daa11390 alone: EditorPreview.kt +4/-1. Compare ae54574...3a9d078: 2 commits, 2 files.
- CI on head 3a9d078 (both workflow_dispatch on pally/join-fix, both completed success, no re-runs):
  - Build run 50648676144 (run_number 20, attempt 1): success. Job 156285004167 "Core tests and app build": success.
  - Runtime verification run 50649990796 (run_number 16, attempt 1): success. Jobs: emulator-ui 156289148015 success, OK (31 tests); watermark-ai-fill 156289147846 success, OK (3 tests); rate-badge 156289148129 success, OK (2 tests).
  - Artifact ci-screenshots 17376371574: 4,697,576 bytes. Only editor-tree.txt was extracted and read.
- Numbers vs the round-47 section of INBOX.md: all quoted numbers match editor-tree.txt. Bar: gap at most 66 ms, 0 underruns, at most 1 dropped, 5 of 5 runs, both cases.
  - Case A plain join, maxGapMs per run: 220.1, 220.4, 229.8, 209.3, 229.5. Under 66 ms: 0 of 5. MISS.
  - Case B fade, window maxGapMs: 84.6, 118.7, 71.2, 112.9, 102.7. Under 66 ms: 0 of 5. MISS.
  - Case B fade, span maxGapMs: 90.8, 118.7, 78.7, 112.9, 100.9. Under 66 ms: 0 of 5. MISS.
  - underruns: 0 on all 10 lines. PASS.
  - droppedCounter: 0 on all 10 lines. PASS.
  - droppedReported, case A: 2, 0, 0, 0, 2. Case B: 0 on all five. Bar says at most 1 dropped, and case A runs 1 and 5 report 2. FLAG.
  - Run count: 5 of 5 for each case. Both cases present. PASS.
- Bar result: NOT MET on gap (0 of 5 in all three gap measurements). Underruns and droppedCounter pass. The droppedReported value of 2 in case A runs 1 and 5 is flagged.
- Mismatches: none. No SHA, run ID, count or quoted number differs from the output.
- Unverified:
  - CI-CLOCK tag: no lines in editor-tree.txt. Only CI-A11Y (29 lines) is present.
  - Code substance not reviewed. This is a factual check only.
  - Screenshots in ci-screenshots not viewed.
  - Earlier-round numbers, taken from notes and not re-read this round: ae54574 case A 204.5-221.1; fade window 62.7/91.6/77.9/81.7/70.2; span 81.6/96.0/145.5/86.4/97.0; 656a36b case A 414.5/430.1/469.1/418.8/438.7.
  - Timestamps: run 50648676144 updated 16:24:07Z (INBOX says 16:24:06Z); run 50649990796 updated 16:36:02Z (INBOX says 16:36:01Z). One-second difference, not substantive.
- Not touched: no code edits, no CI re-runs or dispatches, no merges, no pushes to linux-desktop or master. AUTO_ROUNDS stays 0, PAUSED stays false, no PR_URL line was added. Only change in this commit: header NEXT: HYV to NEXT: MIA.

## Mia Verdict (round 47): scoped prewarm shows no benefit, fade worse — do not merge, revert it and attack the plain switch

BRIEF: Scoped prewarm did not help: plain join still ~220 ms, fade got worse than round 46.
The 66 ms bar is missed everywhere (0/5 plain, 0/5 fade window, 0/5 fade span).
Sending back to Pally (auto round 1/4): revert scoped prewarm, re-measure, and explain the plain switch stall. Nothing merged.

Verified by Mia: branch pally/join-fix head 3a9d078a8dca1870610df85c4ccc8a3308ed95f7 matches HEAD_SHA; merge-base vs linux-desktop 731203d725d219a1f1835890fccfa94d1bcdb973 matches BASE_SHA (ahead 19, behind 17 at my check — linux-desktop head now 797668bc487d7a2d2fe764efcc470e6882d6da58, it moved since Hyv's check; merge-base unchanged). Diff ae54574...3a9d078 read before the builder note: 2 commits (daa11390fedd641cd2955ed548ef433c8cafd4b6, 3a9d078a8dca1870610df85c4ccc8a3308ed95f7), 2 files, +4/-1 each — EditorPreview.kt hasTransition/prewarmVideo = !hasTransition, JoinGapRuntimeTest.kt harness prewarm = plan.levels.dropLast(1).none { it.transition != null }. Nothing else. Build check 50648676144 and Runtime verification 50649990796 both completed success on 3a9d078 (checked via API myself). I downloaded ci-screenshots artifact 17376371574 (4,697,576 bytes) and read editor-tree.txt myself; Hyv's round-47 numbers match. Visual output unverified (screenshots not watched).

Red first — measured on 3a9d078, runtime 50649990796:
- Case A plain join (prewarm on, unchanged config): maxGapMs 220.1 / 220.4 / 229.8 / 209.3 / 229.5 — 0/5 under 66 ms, same ~220 ms wall as ae54574 (218.8 / 221.1 / 218.4 / 207.0 / 204.5). Gap is 3840000->4000000 us main>main in all five: frames stop 160 ms of media before the join and resume exactly at it, output 3786->4015 / 3784->3994 / 3773->4002 / 3799->3999 / 3782->3999. droppedReported=2 in runs 1 and 5 (bar at most 1) — flagged, not hidden. No prewarm/pre-roll setting tried moves case A; this switch stall is now the main blocker.
- Case B fade (prewarm off + PREROLL_MS 0): window maxGapMs 84.6 / 118.7 / 71.2 / 112.9 / 102.7 — 0/5 under 66 ms; spanMaxGapMs 90.8 / 118.7 / 78.7 / 112.9 / 100.9 — 0/5. Worse rank-for-rank than ae54574 prewarm-on fade (window 62.7 / 91.6 / 77.9 / 81.7 / 70.2, span 81.6 / 96.0 / 145.5 / 86.4 / 97.0) and worse than 656a36b prewarm-off + PREROLL 400 (window 54.8 / 70.6 / 82.3 / 77.5 / 69.0). Caution: control window also ran hotter this run (case A 75.9 / 55.9 / 58.2 / 62.7 / 75.3, case B 75.6 / 54.4 / 59.5 / 54.0 / 70.5 vs 52.1-56.6 on ae54574), so emulator noise may inflate the regression — but there is no measured benefit to keep, and the burden of proof is on the change.
- Code bug in the change itself, stated by Pally and confirmed in the diff: EditorPreview.kt:439-442 computes hasTransition = remember(clips) but the player is remember { } with no key, so adding/removing a transition in the same editor screen never updates prewarm. The comment "its extra video decoder lands inside a fade" is also now unsupported by the measurement above. As built this is not mergeable even if numbers had tied.
- Kept good: incomingStateInOverlap=STATE_READY 5/5, firstIncomingRelMs 178 / 63 / 130 / 164 / 54, underruns=0 and droppedCounter=0 on all ten lines, mainSkippedCounter=0, seeks=1. No fade freeze.

Fix / next-step list for Pally:
1. Revert scoped prewarm only: EditorPreview.kt:439-442 back to EditorPreviewPlayer(context) (prewarm on) and JoinGapRuntimeTest.kt harness back to EditorPreviewPlayer(context); keep PREROLL_MS = 0L (EditorPreviewPlayer.kt:1499). That restores the ae54574 configuration, the best measured so far. No other change.
2. Re-run Build check + Runtime verification on the new head, report the same 5 plain + 5 fade fields (window/span, gap/span output times, control, droppedReported, run IDs). This doubles as the variance check: if fade returns to ~62.7-91.6, scoped prewarm really was worse; if it stays ~84.6-118.7, the emulator drifted and we say so plainly.
3. Report-only in the same note (do not build): why do plain-join frames stop at 3840000 us and resume at 4000000 us in all five runs despite decoderInit=2 and secondDecoderBeforeSwitch=true? Read the actual switch path (PreviewSession / Media3Sink drive and any seek/item change at the join), name file:line for each step, mark anything not read in the files unverified, and propose ONE concrete candidate fix for the plain switch for the next round. The fade is secondary until case A moves.
4. Then NEXT: HYV for factual check, then NEXT: MIA. No merge, no fixed/proven claim without run IDs and numbers.

NEXT: PALLY

## Hyv Factual Check (round 48, branch at 80de9a5ffdf722011f32577889f0c4a27d776a79)

- Header: TASK_ID join-fix, BRANCH pally/join-fix, HEAD_SHA 80de9a5ffdf722011f32577889f0c4a27d776a79, BASE_SHA 731203d725d219a1f1835890fccfa94d1bcdb973, ROUND 48, AUTO_ROUNDS 1, PAUSED false. Header was NEXT: HYV on entry; this check flips it to NEXT: MIA.
- Branch head: 80de9a5ffdf722011f32577889f0c4a27d776a79. Matches HEAD_SHA. Parent 3a9d078a8dca1870610df85c4ccc8a3308ed95f7.
- Merge-base vs linux-desktop: 731203d725d219a1f1835890fccfa94d1bcdb973. Matches BASE_SHA.
- linux-desktop head now: 797668bc487d7a2d2fe764efcc470e6882d6da58. MISMATCH with 1735afa456b6ea9907549b6f9aa2fca749fe9972, the head recorded in the round-47 check. Compare 1735afa...797668b: ahead 2, behind 0. Merge-base is unchanged, so BASE_SHA still holds.
- Compare linux-desktop...80de9a5: diverged, ahead 20, behind 17. Commits above base: 20.
- Changed files vs linux-desktop: .github/workflows/verify-runtime.yml +1/-1; app/src/androidTest/.../JoinGapRuntimeTest.kt +1040/-0; app/src/main/.../preview/EditorPreviewPlayer.kt +220/-15 (blob 51e3005239db22f01426f005521cd8f26884158b, 72,635 bytes); core/.../PreviewSession.kt +16/-2. app/src/main/.../EditorPreview.kt has no net diff vs base. Total +1277/-18.
- Newest commit 80de9a5 alone: JoinGapRuntimeTest.kt +1/-4 (blob f590afde36c7d8621ff5636a0c4748ec67e65878, 59,292 bytes) and EditorPreview.kt +1/-4 (blob 50f41e820a05b60445084037750db3b602a669c5, 171,440 bytes). Both blob sizes match the sizes quoted in the round-48 section. Tree 5e323cd8fd86eb11ebaf40d846e04ca36530d595 is the same as the tree of ae54574 (checked in the commit data).
- CI on head 80de9a5 (both workflow_dispatch on pally/join-fix, both completed success):
  - Build check run 50652685593 (run_number 22, attempt 1): success. Job build 156297592464: success.
  - Runtime verification run 50653956862 (run_number 18, attempt 1): success. Jobs: emulator-ui 156301541623 success, OK (31 tests); watermark-ai-fill 156301541183 success, OK (3 tests); rate-badge 156301541535 success, OK (2 tests). All three on the APK route.
  - Artifact ci-screenshots 17377991568 (4,713,426 bytes). Only ci-shots/editor-tree.txt was extracted and read.

**Numbers** (editor-tree.txt: 10 JOIN-GAP lines, 10 JOIN-GAP-X lines, 5 JOIN-GAP-POS lines, 3 JOIN-GAP-HARNESS lines, 29 CI-A11Y lines, 0 CI-CLOCK lines)
- Case A plain join, maxGapMs 218.0 / 224.5 / 230.4 / 211.6 / 221.6 (Pally's quote matches). Matches.
- Case B fade window, maxGapMs 75.7 / 68.1 / 60.7 / 66.6 / 53.6. Matches.
- Case B fade span, spanMaxGapMs 75.7 / 68.1 / 71.8 / 66.6 / 103.0. Matches.
- Case A and case B gapFromUs->gapToUs, gapFromOutputMs->gapToOutputMs, framesMain, control window and decoder timing figures quoted in the round-48 section match the file on all five runs.
- underruns=0 on all ten JOIN-GAP lines. Matches.
- droppedCounter=0 on all ten. droppedReported=1 only in case A run 4 (droppedEvents 1). Matches.
- pEffUsedMs=0 and preRollShiftMs=0 on all ten lines. incomingStateInOverlap=STATE_READY in case B runs; incomingDuringSeeks=0 on all ten. Matches.

**Bar check** (gap at most 66 ms, 0 underruns, at most 1 dropped, 5 of 5 runs, both cases)
- Case A plain join: 0 of 5 under 66 ms. MISS.
- Case B fade window: 2 of 5 under 66 ms (runs 3 and 5). MISS.
- Case B fade span: 0 of 5 under 66 ms. MISS.
- Underruns: 0 on all ten. PASS.
- Dropped: at most 1 on every line. PASS.
- Run count: 5 of 5 in each case. PASS.
- Result: RED. The gap bar is not met in either case.

**Mismatches**
- The round-48 text says the fade window is "inside 62.7-91.6 in 3 of 5, one below at 53.6, one above at 75.7". The file gives 75.7, 68.1 and 66.6 inside that band (3 of 5), 60.7 and 53.6 below it (2 of 5), and none above it. The numbers are right; the band wording is off (60.7 is below the band, and 75.7 is inside it).
- The round-48 text says case A "211.6-230.4 ms, the same band as round 46's 204.5-221.1 ms". The ranges overlap but are not the same: round 48 reaches 230.4, above round 46's top of 221.1. Treat "same band" as a characterization, not a measurement.
- Span versus round 46: lower in runs 1, 2, 3 and 4, higher in run 5 (103.0 against 97.0). Round-48 text says "lower in 4 of 5, higher in run 5 at 103.0". Matches.
- No SHA, blob, run ID, job ID or quoted number differs from the output, except the linux-desktop head noted above.

**Unverified**
- Code substance of the revert, and the report-only analysis of the plain-join hole: not reviewed (out of scope for this check).
- The candidate fix is not built, so nothing about it is measured.
- Screenshots in ci-screenshots were not viewed.
- Round-46 and round-47 figures quoted in the round-48 text were matched against the prior artifacts (50643774201 and 50649990796) as recorded earlier, not re-extracted for this section.
- Control-window figures were matched to the file but not analysed for emulator noise.

**Not touched**
- No code edits, no CI dispatches or re-runs, no merges, no pushes to linux-desktop or master, no other branches. AUTO_ROUNDS stays 1, PAUSED stays false, no PR_URL line was added. Only change in this commit: header NEXT: HYV to NEXT: MIA.


## Mia Verdict (round 48): revert confirmed, fade back to round-46 band, plain join still red — build the plain-cut handover experiment

BRIEF: Revert worked as a variance check: fade is back near round 46, so scoped prewarm really was worse.
Plain join is still ~220 ms (0/5 under 66 ms); fade window 2/5, span 0/5. Bar missed, do not merge.
Sending back to Pally (auto round 2/4): build your incoming-player plain-cut handover as a measured experiment. Nothing merged.

Verified by Mia: branch pally/join-fix head 80de9a5ffdf722011f32577889f0c4a27d776a79 matches HEAD_SHA; merge-base vs linux-desktop 731203d725d219a1f1835890fccfa94d1bcdb973 matches BASE_SHA (ahead 20, behind 17). Diff 3a9d078...80de9a5 read myself: 1 commit, 2 files, +1/-4 each — EditorPreview.kt and JoinGapRuntimeTest.kt back to EditorPreviewPlayer(context), scoped-prewarm code and its stale comment gone, nothing else. Build check 50652685593 and Runtime verification 50653956862 both completed success on 80de9a5 (checked via API myself). I downloaded ci-screenshots artifact 17377991568 (4,713,426 bytes) and read editor-tree.txt myself; the numbers below are from that file. Hyv's round-48 check matches, including its two wording corrections (fade band wording, "same band" for case A) — numbers right, wording off, noted not hidden. Visual output unverified (screenshots not watched).

Red first — measured on 80de9a5, runtime 50653956862:
- Case A plain join: maxGapMs 218.0 / 224.5 / 230.4 / 211.6 / 221.6 — 0/5 under 66 ms, gap 3840000->4000000 us main>main in all five. Same wall as every prewarm-on run. droppedReported=1 in run 4 only (within bar), underruns=0, droppedCounter=0.
- Case B fade (prewarm on, PREROLL_MS 0): window 75.7 / 68.1 / 60.7 / 66.6 / 53.6 — 2/5 under 66 ms; span 75.7 / 68.1 / 71.8 / 66.6 / 103.0 — 0/5. Better than round 47 scoped prewarm (window 84.6 / 118.7 / 71.2 / 112.9 / 102.7) and back near round 46 ae54574 (62.7 / 91.6 / 77.9 / 81.7 / 70.2). Control windows ran cooler than round 47 (case A 52.8 / 54.3 / 55.2 / 51.1 / 53.2), so emulator noise is part of the swing — but reverting lost nothing and the stale hasTransition bug is gone. Keep this configuration as the baseline.
- Report-only analysis accepted as far as it goes: no app line seeks/reloads at a plain cut (setSequence playlist, tick/advance, transitionAt null, driveIncoming idle), so the 3.84s->4.00s hole is inside ExoPlayer's item switch. Whether the prewarmed decoder actually decoded item 1 (clipped start 4000, only keyframe at 0) stays unverified — say so, do not claim it.

Fix / next-step list for Pally:
1. Build the candidate as an experiment on pally/join-fix only: plain cuts (transitionAt null) hand over through incomingPlayer with zero overlap — preload next clip PRELOAD_MS ahead, first frame presenting at the cut, surface swapped at the boundary. Fade path must stay byte-for-byte behaviourally unchanged; PREROLL_MS stays 0L; prewarm stays on.
2. Before building, write down in the round note who owns audio, clock and surface before/at/after the cut, and how the main player resyncs so there is no double audio, no repeated/skipped frames after the swap, and the next cut (clip 3) still preloads. Cover pause/seek/scrub across a plain cut, speed != 1, and a still-image next clip: if any of those cannot be kept correct in this round, stop, do not half-build, and report the plan + blocker instead.
3. Keep the change scoped and revertible in one commit; no workflow changes, no test weakening. If the harness needs a matching change to measure the real app path, keep it minimal and say exactly what changed and why.
4. Re-run Build check + Runtime verification, report the same 5 plain + 5 fade fields (window/span, gap/span output times, control, droppedReported, underruns, run IDs). Success bar unchanged: at most 66 ms, 0 underruns, at most 1 dropped, 5/5 both cases. A plain-join improvement with a fade regression is still red — report both, do not trade one for the other silently.
5. Then NEXT: HYV for factual check, then NEXT: MIA. No merge, no fixed/proven claim without run IDs and numbers.

NEXT: PALLY

## Mia Verdict (round 49, to owner): handover stopped correctly — scope choice needed, do not merge

Red first: nothing new was built or measured this round. Branch head verified unchanged at 80de9a5ffdf722011f32577889f0c4a27d776a79 via API; plain join still 211.6-230.4 ms and fade span 0/5 under 66 ms on run 50653956862 (round 48 numbers).
- Pally followed the round-48 guardrail: design written, blockers named, no half-build. Spot-checked at 80de9a5: PREROLL_MS = 0L (EditorPreviewPlayer.kt:1499), upcomingIncoming skips empty transition ranges (line 1107; Pally cited 1110-1128, minor line offset), transition==null branch present. firstIncomingRelMs 189/155/104/164/139 matches the round-48 note from run 50653956862.
- Accepted: handover at PREROLL_MS 0 cannot meet 66 ms on its own first-frame numbers (104-189 ms), and audio ownership (silent = picture ahead of sound; audible = double audio), clock adoption, and surface/UI changes are real design work, not a clear fix. This is a scope choice, so it goes to OWNER instead of another auto round. AUTO_ROUNDS stays 2.
- Options: A) Build handover + separate plain-cut pre-roll constant, with audio/clock/surface ownership solved in the design first (biggest build, only route with measured first-frame numbers in range: 0-72 ms at pre-roll 400 in rounds 44-45). B) One report-only round attacking the main player's own item switch (read Media3 renderer/switch code, explain last frames 3.84s and ~220 ms late first frame, name a candidate fix or rule it out). C) Park join-fix unmerged or change the 66 ms bar.
- Mia's pick: B first. It is cheap, may find a smaller fix, and A remains available after; do not commit to the audio/clock redesign until the main-switch route is ruled in or out.
- No merge, no PR ready. Waiting on owner pick A/B/C.

NEXT: OWNER
NEXT: HYV

## Hyv Factual Check (round 50, branch at b52f1a3e78722da96158a4fa3e20edb215a64504)

- Header: TASK_ID join-fix, BRANCH pally/join-fix, HEAD_SHA b52f1a3e78722da96158a4fa3e20edb215a64504, BASE_SHA 731203d725d219a1f1835890fccfa94d1bcdb973, ROUND 50, AUTO_ROUNDS 0, PAUSED false. Header was NEXT: HYV on entry (read from the API, INBOX.md blob f584f5459581c6a048e0febce62ddcc284c59ecd). This check flips it to NEXT: MIA.
- Branch head: b52f1a3e78722da96158a4fa3e20edb215a64504. Matches HEAD_SHA. Parent 80de9a5ffdf722011f32577889f0c4a27d776a79.
- Merge-base vs linux-desktop: 731203d725d219a1f1835890fccfa94d1bcdb973. Matches BASE_SHA.
- linux-desktop head now: 18d09db87802603016bb8f10dc4b3a73459f24fc. MISMATCH with 797668bc487d7a2d2fe764efcc470e6882d6da58, the head at the last check. 797668bc is an ancestor of 18d09db (compare 797668bc...18d09db: ahead 4, behind 0). The merge-base did not move, so BASE_SHA still holds.
- Compare linux-desktop...b52f1a3: diverged, ahead 21, behind 21. Commits above base: 21, oldest first: 193be2e, 7a578de, f798717, 49d7630, fa4d9b3, 7dc02ce, fdc9703, fa86fd0, 1f425f1, 3dea939, 2218afe, 760faf2, 69e2021, b06c81a, 03d04ca, 656a36b, ae54574, daa1139, 3a9d078, 80de9a5, b52f1a3 (short forms of the full SHAs in the API output).
- Changed files, whole branch vs linux-desktop (4 files): .github/workflows/verify-runtime.yml modified +1/-1; app/src/androidTest/java/com/cuscus/ffmpeggui/JoinGapRuntimeTest.kt added +1189/-0; app/src/main/java/com/cuscus/ffmpeggui/preview/EditorPreviewPlayer.kt modified +220/-15; core/src/main/kotlin/com/cuscus/ffmpeggui/core/preview/PreviewSession.kt modified +16/-2.
- Newest commit b52f1a3 alone (against 80de9a5): one file, JoinGapRuntimeTest.kt +149/-0, blob 46dd14c7efea9d04dc1e02e4b6290a1c172f09f4, 67954 bytes. Matches the note. The file at 80de9a5 was blob f590afde36c7d8621ff5636a0c4748ec67e65878, 59292 bytes. Matches the note.
- CI on head b52f1a3 (runs listed by head_sha): ONE run only.
  - Build check run 50659513608 (run_number 23, workflow_dispatch, attempt 1, created 2026-12-20T17:53:50Z, completed 2026-12-20T18:06:49Z): conclusion failure. Matches the note.
  - Job build 156318922349: failure. Step "Core tests and app build" failed; "Release build" skipped. Full job log read (2209 lines). The error is: e: file:///home/runner/work/FFmpegGUI/FFmpegGUI/app/src/androidTest/java/com/cuscus/ffmpeggui/JoinGapRuntimeTest.kt:1058:44 Argument type mismatch: actual type is 'Long?', but 'Long' was expected. Then: Execution failed for task ':app:compileDebugAndroidTestKotlin'. The same error repeats on all five tries (attempt 1 to attempt 5 failed, the last at 18:05:16Z). The core unit-test task ran and the log shows no failure for it.
  - Artifacts: build-check-log 17379034540 (3,566 bytes; downloaded and read, build.log contains the same error line). core-test-results 17379184085 (134,642 bytes; not opened).
  - Runtime verification: no run exists for b52f1a3. It was not dispatched, as the note says. No emulator-ui, watermark-ai-fill or rate-badge job exists for this head.
  - ci-screenshots artifact: none exists for this head.

**Numbers**
- None measured on b52f1a3. No JOIN-GAP, JOIN-GAP-RPT, JOIN-GAP-CLK or JOIN-GAP-RPT-GAP line exists, so the note quotes no maxGapMs, fade or dark-stage number for this head. Its build and file facts above match the output.
- Context figures from the owner section (head 80de9a5, run 50653956862: plain 211.6-230.4 ms, fade window 53.6-75.7 ms) were checked in the round-48 check. They were not re-read this round.

**Bar check** (gap at most 66 ms, 0 underruns, at most 1 dropped, 5 of 5 runs, both cases)
- Case A plain join: no runs on this head. Not measured.
- Case B fade: no runs on this head. Not measured.
- Result: bar not tested. Build check is RED (compile error in the test file at line 1058, column 44), so no runtime run was possible.

**Mismatches**
- linux-desktop head: 18d09db87802603016bb8f10dc4b3a73459f24fc, not 797668bc487d7a2d2fe764efcc470e6882d6da58 (the last recorded head). The branch's merge-base still matches BASE_SHA. The branch is now 21 commits behind linux-desktop as well as 21 ahead.
- Build check failure and the runtime not dispatched: match the note.
- No other SHA, run ID, job ID, blob, size or count in the note differs from the output.

**Unverified**
- Runtime verification on b52f1a3: not run, so the emulator-ui OK line, the watermark-ai-fill and rate-badge conclusions, and any ci-screenshots numbers do not exist. Unverified.
- The cause of the compile error (Long? against Long) comes from the compiler message only. The code at line 1058 was not read (code review is out of scope).
- The note's claims that PREROLL_MS stays 0, prewarm stays on, and no behaviour code changed were not checked (code substance).
- core-test-results artifact contents not opened.

**Not touched**
- No dispatch, no re-run, no merge, no workflow edit, no code change, no push to linux-desktop, master or any other branch. AUTO_ROUNDS stays 0, PAUSED stays false, no PR_URL line added. Only change in this commit: header NEXT: HYV to NEXT: MIA.
- The two lines at the bottom of this file (NEXT: OWNER, then NEXT: HYV, after round 49) were already there before this check and are left as they were.

## Hyv Factual Check (round 50, branch at 1f29f6a06eb008c59608fc2cb1e250f8e52fc75f)

- Header: TASK_ID join-fix, BRANCH pally/join-fix, HEAD_SHA 1f29f6a06eb008c59608fc2cb1e250f8e52fc75f, BASE_SHA 731203d725d219a1f1835890fccfa94d1bcdb973, ROUND 50, AUTO_ROUNDS 0, PAUSED false. No PR_URL line in the header. Header was NEXT: HYV on entry. This check flips it to NEXT: MIA.
- Branch head: 1f29f6a06eb008c59608fc2cb1e250f8e52fc75f (read by ls-remote and rev-parse). Matches HEAD_SHA. Parent is b52f1a3e78722da96158a4fa3e20edb215a64504.
- Merge-base with linux-desktop: 731203d725d219a1f1835890fccfa94d1bcdb973. Matches BASE_SHA.
- linux-desktop head: 18d09db87802603016bb8f10dc4b3a73459f24fc (same as the last check). Branch vs linux-desktop: 22 ahead, 21 behind.
- Commits above base: 22, oldest first: 193be2e, 7a578de, f798717, 49d7630, fa4d9b3, 7dc02ce, fdc9703, fa86fd0, 1f425f1, 3dea939, 2218afe, 760faf2, 69e2021, b06c81a, 03d04ca, 656a36b, ae54574, daa1139, 3a9d078, 80de9a5, b52f1a3, 1f29f6a (short forms of the full SHAs in the API output).
- Changed files vs base (4 files): .github/workflows/verify-runtime.yml modified +1/-1 (blob 96459cdd8690125dd5224440e478a5075773cfeb); app/src/androidTest/java/com/cuscus/ffmpeggui/JoinGapRuntimeTest.kt added +1189/-0 (blob a077c20715d3aef5f42e40b260103c3c9ea047a5); app/src/main/java/com/cuscus/ffmpeggui/preview/EditorPreviewPlayer.kt modified +220/-15 (blob 51e3005239db22f01426f005521cd8f26884158b); core/src/main/kotlin/com/cuscus/ffmpeggui/core/preview/PreviewSession.kt modified +16/-2 (blob 6d1c584f822c212ba62c2928269e17d81da78883).
- Newest commit 1f29f6a alone (against b52f1a3): one file, JoinGapRuntimeTest.kt, 1 insertion and 1 deletion. Line 1055 changed from `var previousNs = gapFromNs` to `var previousNs: Long = gapFromNs`. File blob a077c20715d3aef5f42e40b260103c3c9ea047a5, 67960 bytes. The compile error from b52f1a3 was at line 1058, column 44, the span line that uses previousNs. The line count did not change.

**CI on head 1f29f6a** (listed by head_sha; both workflow_dispatch, attempt 1, conclusion success)
- Build check 50661375447 (run_number 24): created 2026-12-20T18:11:08Z, completed 2026-12-20T18:23:12Z. Job build 156324715912: success. Steps "Core tests and app build" and "Release build" both success. Log: BUILD SUCCESSFUL in 5m 37s at 18:17:00Z (:app:compileDebugAndroidTestKotlin ran); BUILD SUCCESSFUL in 5m 51s at 18:22:52Z (release).
- Build artifacts: app-debug-apk 17381000832 (102,044,310 bytes), app-apks 17380791625 (116,691,897 bytes), app-release-apk 17380123591 (46,590,225 bytes).
- Runtime verification 50662900049 (run_number 19): created 2026-12-20T18:25:03Z, completed 2026-12-20T18:35:57Z. Route: the APKs from build check 50661375447 were installed; no Gradle rebuild in the emulator or the two other jobs.
  - emulator-ui 156329446812: success. Log line: OK (31 tests), at 18:35:51Z.
  - watermark-ai-fill 156329446535: success. Log line: OK (3 tests).
  - rate-badge 156329446699: success. Log line: OK (2 tests).
  - Artifacts: ci-screenshots 17381676546 (4,714,147 bytes, created 18:35:55Z), watermark-ai-fill 17381325456 (451,144 bytes), rate-badge-shots 17380709137 (709,765 bytes).
- Older runs on this branch (Build check 50659513608 failed on b52f1a3; Runtime verification 50653956862 on 80de9a5) were not used for this check.

**Numbers from the JOIN-GAP lines and ci-screenshots editor-tree.txt** (5 runs per case, read from the artifact)

Case A, plain join (joinMs 4000):
- maxGapMs: 235.3 / 213.4 / 217.2 / 245.6 / 228.4. None of 5 at or under 66 ms.
- gapFromOutputMs to gapToOutputMs: 3787 to 4001, 3794 to 4001, 3791 to 4007, 3782 to 4037, 3779 to 3998.
- controlMaxGapMs: 83.5 / 63.2 / 57.9 / 68.2 / 72.5.
- underruns 0 in all 5. droppedCounter 0 in all 5. droppedReported 0 / 0 / 2 / 1 / 0. droppedEvents 0 / 0 / 1 / 1 / 0.
- spanMaxGapMs: none in all 5. incomingStateInOverlap none. incomingDuringSeeks 0. pEffUsedMs 0. preRollShiftMs 0. firstIncomingRelMs NONE.

Case B, fade 500 ms (joinMs 3500, span 3500..4000):
- Window maxGapMs: 78.5 / 99.6 / 63.2 / 101.3 / 149.4. 1 of 5 at or under 66 ms (run 3).
- spanMaxGapMs: 163.0 / 269.5 / 128.0 / 101.3 / 149.4. 0 of 5 at or under 66 ms.
- gapFromOutputMs to gapToOutputMs: 3545 to 3622, 3565 to 3667, 3672 to 3748, 3546 to 3642, 3507 to 3658.
- controlMaxGapMs: 57.4 / 60.1 / 58.3 / 79.2 / 66.8.
- underruns 0 in all 5. droppedCounter 0 in all 5. droppedReported 0 in all 5. droppedEvents 0 / 1 / 0 / 0 / 0.
- incomingStateInOverlap: STATE_READY / STATE_BUFFERING / STATE_READY / STATE_READY / STATE_READY. incomingDuringSeeks 0 / 1 / 0 / 0 / 0.
- firstIncomingRelMs 322 / NONE / 103 / 146 / 173. framesIncoming 1 / 0 / 1 / 4 / 6.
- pEffUsedMs 0 and preRollShiftMs 0 in all 10 runs (PREROLL_MS 0 on this head, as logged).

JOIN-GAP-RPT-GAP (widest gap in the window):
- Case A gapMs 235.3 / 213.4 / 217.2 / 245.6 / 228.4; darkMs 166.3 / 146.9 / 161.6 / 215.5 / 152.3; darkBetween main.decoderReleased to frame.main(pts=4000000) in all 5.
- Case B gapMs 78.5 / 99.6 / 63.2 / 101.3 / 149.4; darkMs 70.4 / 99.6 / 63.2 / 86.0 / 139.2.
- Mismatch with the note: case B run 5 darkBetween is incoming.playWhenReady(true) to frame.main(pts=3600000). The note says pts=3640000. Minor.

JOIN-GAP-POS sustainedOffset median (case B): -129.0 / -151.0 / -90.5 / -113.0 / -35.0 ms. Matches the note.
JOIN-GAP-INCOMING-SEEK (one line, case B run 2): oldPosition=1 newPosition=342 reason=SEEK outputMs=3842 driftMs=-342.0 expectedPosMs=343.0. Matches the note.
JOIN-GAP-HARNESS: 3 lines (main=true incoming=true clips=2 sourceMs=8000 fadeMs=500 runs=5 tickMs=16; case A joinMs 4000 transition=null; case B joinMs 3500 span 3500..4000, transition FADE 500 ms).
Line counts in the log: 222 CI-A11Y lines; JOIN-GAP 10; JOIN-GAP-X 10; JOIN-GAP-RPT 172 (10 headers); JOIN-GAP-CLK 10; JOIN-GAP-RPT-GAP 10; JOIN-GAP-POS 5; JOIN-GAP-INCOMING-SEEK 1; JOIN-GAP-HARNESS 3.

**Bar check** (gap at most 66 ms, 0 underruns, at most 1 dropped frame, 5 of 5 runs, both cases)
- Case A plain join: RED on the gap. 0 of 5 under 66 ms (213.4 to 245.6 ms). Underruns green (0). Dropped counter green (0). droppedReported is 2 in run 3, which is over 1 if that counter is the measure. Flagged for Mia to read.
- Case B fade: RED on the gap. Window 1 of 5 under 66 ms (run 3 only, 63.2). Span 0 of 5 under. Underruns green (0). Dropped counter green (0). droppedEvents 1 in run 2 (within 1).
- Overall: RED. These are emulator numbers (the CI emulator), not a real phone.

**Unverified**
- CI-CLOCK tag: 0 lines in this artifact. Recorded as absent, not counted.
- Code substance not reviewed (out of scope): PREROLL_MS 0 and the prewarm setting are not checked in code.
- Meaning of droppedReported 2 in case A run 3: not checked. Mia to read.
- core-test-results artifact contents for 1f29f6a were not opened. The job step is recorded as success.

**Not touched**
- No dispatch, no re-run, no merge, no workflow edit, no code change, no push to linux-desktop, master or any branch other than this one. AUTO_ROUNDS stays 0, PAUSED stays false, no PR_URL line added. Only changes in this commit: header NEXT: HYV to NEXT: MIA, and this section appended.
- The two lines at the bottom of the file (NEXT: OWNER, then NEXT: HYV, after round 49) were already there before this check and are left as they were.

## Owner Decision (2026-12-21 00:00:37 UTC, via Telegram)

Option C

## Hyv Factual Check (round 5, branch at 9930d9a4bb4b58a55401d5410555708dfd01ec6b)

- Header: TASK_ID tool-chips, BRANCH pally/tool-chips, HEAD_SHA 9930d9a4bb4b58a55401d5410555708dfd01ec6b, BASE_SHA 18d09db87802603016bb8f10dc4b3a73459f24fc, ROUND 5, AUTO_ROUNDS 0, PAUSED false. No PR_URL line in the header (none was there). Header was NEXT: HYV on entry. This check flips it to NEXT: MIA.
- Branch head: 9930d9a4bb4b58a55401d5410555708dfd01ec6b (ls-remote and fetch agree). Matches HEAD_SHA.
- linux-desktop head: 18d09db87802603016bb8f10dc4b3a73459f24fc (ls-remote). Merge-base of linux-desktop and pally/tool-chips: 18d09db87802603016bb8f10dc4b3a73459f24fc. Matches BASE_SHA. Branch vs linux-desktop: 5 ahead, 0 behind.
- Previous checked head for this task: none. No earlier Hyv check exists for tool-chips (rounds 1 and 3 were at 18d09db with no commits), so the five commits below are everything since the base.
- Commits above base (5, oldest first): 2e2c3e2169ca75fcbc88b7e8d98127992e83da90, a5ea18970e61ed85bd387d03d3e1bcb96d5cb3ce, 10419e2795674d3ecd6b26d1826c405698f9232b, fb00c56f499c8520c149fd46636022e51395977d, 9930d9a4bb4b58a55401d5410555708dfd01ec6b.
- Changed files vs base (7 files, 197 insertions, 33 deletions; ConfigScreen.kt not among them):
  - app/src/main/java/com/cuscus/ffmpeggui/EditorToolbar.kt modified +58/-28 (blob 86f671cc7e604c536326555112ca405b613bc3c5)
  - app/src/main/java/com/cuscus/ffmpeggui/EditorToolGroups.kt added +93/-0 (blob a18e92d4802a20df4994b26d01c41c0124e82780)
  - app/src/main/res/values/tool_group_strings.xml added +21/-0 (blob 0ebc1d75996eefdc0a359559eee5c3a45982d06a)
  - app/src/androidTest/java/com/cuscus/ffmpeggui/ScopePickerScreenshotTest.kt modified +20/-0 (blob 29febc2a498a96b92b3a052446f7727528523a0b)
  - app/src/androidTest/java/com/cuscus/ffmpeggui/PlaybackAdvancesRuntimeTest.kt modified +2/-2 (blob 3be78a0d75f9c16d3020d0815eedf96592d8a1ea)
  - app/src/androidTest/java/com/cuscus/ffmpeggui/RateBadgeRuntimeTest.kt modified +2/-2 (blob 417dd6e8b5b4583200c76b2e90e705629d52e924)
  - app/src/androidTest/java/com/cuscus/ffmpeggui/EditorOpenScreenshotTest.kt modified +1/-1 (blob 943b367c38e12c93eaddb5d4280d262c726f586a)
  - The three readiness-wait blobs match Pally's note. ConfigScreen.kt is unchanged: blob 45f599fe73b2be132de14212aea8bc2f68ffd1e2 at both 18d09db and 9930d9a. Matches Pally's stated deviation.
- Newest commit 9930d9a alone (against 10419e2): 4 files, 1 line each in EditorToolGroups.kt and EditorOpenScreenshotTest.kt, 2/2 in PlaybackAdvancesRuntimeTest.kt and RateBadgeRuntimeTest.kt.

**CI on head 9930d9a** (both workflow_dispatch, attempt 1, listed by head_sha; only these two runs exist for this head)
- Build check 50708876546 (run_number 27): created 2026-12-21T01:39:06Z, completed 01:52:54Z, conclusion success. Job build 156474610101: success (steps "Core tests and app build" and "Release build" both success). Log: BUILD SUCCESSFUL in 6m 15s (debug and test build, 01:45:37Z) and BUILD SUCCESSFUL in 6m 51s (release, 01:52:29Z). Artifacts: app-apks 17400505756 (116,647,136 bytes), app-debug-apk 17400236858 (102,042,298 bytes), app-release-apk 17399329487 (46,590,596 bytes).
- Runtime verification 50710519440 (run_number 22): created 01:54:06Z, completed 02:03:08Z, conclusion success. Route in all three jobs: "route: installing the APKs the build check built, no Gradle" (the build check 50708876546 APKs; no Gradle rebuild).
  - emulator-ui 156479743104: success. Log line: OK (30 tests), at 02:03:00Z.
  - watermark-ai-fill 156479742818: success. Log line: OK (3 tests), WatermarkAiFillExportTest and MarksCancelledTest.
  - rate-badge 156479743161: success. Log line: OK (2 tests), RateBadgeRuntimeTest.
  - Artifacts: ci-screenshots 17400362510 (4,723,696 bytes, created 02:03:04Z), watermark-ai-fill 17400421982 (441,434 bytes), rate-badge-shots 17399808537 (722,731 bytes).
- ci-screenshots read from the artifact: 35 files in ci-shots/ plus editor-tree.txt. The three shots Pally named are present with his sizes: scope-picker-watermark.png 208,282 bytes, 1080 x 2400 px; scope-picker-trim.png 131,431 bytes, 1080 x 2400 px; tool-row-smallest-width.png 26,084 bytes, 320 x 480 px (matches the 320 dp at density 160 in the test code).
- editor-tree.txt: one logcat line, tag CI-A11Y, 02:02:59.189 (selectClip ... at 0 of 1). No CI-CLOCK lines. No JOIN-GAP lines (not expected for this task).

**Earlier heads on this task (red runs, recorded by Pally; conclusions read from the run list, not their logs)**
- a5ea18970e61ed85bd387d03d3e1bcb96d5cb3ce: Build check 50701287359 success; Runtime verification 50703045786 failure (created 00:46:14Z). Matches Pally's run IDs.
- 10419e2795674d3ecd6b26d1826c405698f9232b: Build check 50704947602 success; Runtime verification 50706318979 failure (created 01:16:03Z). Matches Pally's run IDs.
- fb00c56f499c8520c149fd46636022e51395977d: no runs listed for this commit.

**Mismatches**: none found in the facts above (every SHA, run ID, job ID, byte count and file count matched Pally's text).

**Unverified**
- What the screenshots show. Not reviewed (Pally says the same; Mia or the owner to look).
- Whether 320 dp is the app's smallest supported width. Not read; the test code only names it.
- The test-level causes of the two red Runtime runs on earlier heads (only their conclusions were read).
- The owner's go for dispatching these runs. The INBOX records that the owner picked B, but no go to dispatch. Hyv did not dispatch and cannot see the Telegram messages.
- The emulator-ui test count against the base (no run on linux-desktop 18d09db was read for this comparison).
- Code substance, not reviewed (Mia's part).

**Not touched**
- No dispatch, no re-run, no merge, no workflow edit, no code change, no push to linux-desktop, master or any branch other than agent-inbox. AUTO_ROUNDS stays 0, PAUSED stays false, no PR_URL line added. Only changes in this commit: header NEXT: HYV to NEXT: MIA, and this section appended.
