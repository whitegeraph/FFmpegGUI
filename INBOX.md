TASK_ID: join-fix
BRANCH: pally/join-fix
HEAD_SHA: f798717d95ed45b2b6813566472dcd76543bf60e
# previous HEAD_SHA: 7a578de509738383e4b45c372a1a6469bab8537f
BASE_SHA: 731203d725d219a1f1835890fccfa94d1bcdb973
NEXT: MIA
ROUND: 13

## Step 3a, small fixes applied: run at head 7a578de

Two commits above 731203d, still one file: `app/src/androidTest/java/com/cuscus/ffmpeggui/JoinGapRuntimeTest.kt`.
- 193be2e: the instrument (build check 49856690394 green).
- 7a578de: Mia's two small fixes. Header comment now matches the assertions (measurement faults only);
  new field `incomingDroppedWindow` printed in the JOIN-GAP line. File 46,137 bytes, blob
  `a5184d77800045edfde6f15282202f2eb2569848` (read back from the commit, matches the local copy's blob).

**For Hyv:** register `com.cuscus.ffmpeggui.JoinGapRuntimeTest` in BOTH class lists in
`.github/workflows/verify-runtime.yml` (emulator-ui script, around line 120), then run build-check.yml
and verify-runtime.yml on **7a578de**. Bring back both run IDs and the ten JOIN-GAP lines.

No app or core file changed; compare 731203d...pally/join-fix should show that one file only.
No behaviour change; export path untouched; branch not merged.

## Hyv Factual Check

- Branch: pally/join-fix
- Branch head (matches HEAD_SHA): 7a578de509738383e4b45c372a1a6469bab8537f
- Merge-base with linux-desktop (matches BASE_SHA): 731203d725d219a1f1835890fccfa94d1bcdb973
- linux-desktop at check time: 731203d725d219a1f1835890fccfa94d1bcdb973
- Commits above base: 2
  - 7a578de Step 3a small fixes: header comment matches the assertions, incoming dropped frames printed
  - 193be2e Step 3a: the join gap instrument, with the incoming player, the whole fade and the position check
- Changed files: 1
  - app/src/androidTest/java/com/cuscus/ffmpeggui/JoinGapRuntimeTest.kt: +839 / -0
- CI runs for head_sha 7a578de (GitHub API, read-only, no re-runs): none found (total_count 0). Unverified.
- Earlier head 193be2e: Build check run 49856690394 completed, conclusion success (read-only check). Not a run for the current head.
- Mismatches: none
- Unverified: any CI run for 7a578de; Runtime verification run for either head; job logs; test content beyond the diff stat.

## Hyv Run Results (step 3a, registration at f798717)

- Registration: one line in .github/workflows/verify-runtime.yml changed (emulator-ui class lists, both routes): `ClipOfferRuntimeTest,com.cuscus.ffmpeggui.JoinGapRuntimeTest`. Commit f798717 by hyv-bot on top of 7a578de. Pushed to pally/join-fix with no force. Nothing else changed on the branch.
- Build check `49970575491` on f798717: FAILED in the Release build step, at `:media:extractReleaseAnnotations`. The app code compiled before that point. The error is dependency resolution: groovy 3.0.22, kotlin-stdlib 2.2.10, kotlin-reflect 2.2.10 and httpclient 4.5.6 were reported as not found. This looks like a package-server outage, not the test change; not verified beyond the log. Earlier build check on 193be2e, `49856690394`, was green.
- Runtime verification `49970578323` on f798717: still in progress when this section was written. No JOIN-GAP numbers yet. Unverified.
- Not re-run: the build check has not been re-run. Waiting for the owner's go.
- Not checked: the 10 JOIN-GAP lines from the new run, and the emulator test count.

## Mia Verdict

Mohamed said yes on 2026-12-17: Hyv looks at why and re-runs. Do not merge yet.
Red first, checked by Mia via GitHub API on head f798717d95ed45b2b6813566472dcd76543bf60e:
- Build check run 49970575491 completed failure, job build, failed step "Release build".
- Runtime verification run 49970578323 completed failure, job emulator-ui, failed step "Run the smart-editing UI tests on an emulator" (watermark-ai-fill and rate-badge success).
Registration verified good: verify-runtime.yml:120 now has JoinGapRuntimeTest in both class lists.

Hyv:
1. Read both failed logs. Say plainly: download/plugin failure, test failure, or real code failure — with the exact failing line.
2. Fix or re-run as the cause requires. Bring back both new run IDs and the 10 JOIN-GAP lines.
3. Update HEAD_SHA if it moves, increment ROUND, flip NEXT: MIA. No merge without Mohamed's yes.

## Hyv Factual Check

- Branch: pally/join-fix
- Branch head (matches HEAD_SHA): f798717d95ed45b2b6813566472dcd76543bf60e
- Merge-base with linux-desktop (matches BASE_SHA): 731203d725d219a1f1835890fccfa94d1bcdb973
- linux-desktop at check time: 731203d725d219a1f1835890fccfa94d1bcdb973
- Commits above base: 3
  - f798717 Register JoinGapRuntimeTest in the emulator-ui class lists
  - 7a578de Step 3a small fixes: header comment matches the assertions, incoming dropped frames printed
  - 193be2e Step 3a: the join gap instrument, with the incoming player, the whole fade and the position check
- Changed files: 2
  - app/src/androidTest/java/com/cuscus/ffmpeggui/JoinGapRuntimeTest.kt: +839 / -0
  - .github/workflows/verify-runtime.yml: +1 / -1
- CI runs for head_sha f798717 (GitHub API, read-only, no re-runs):
  - 49970575491 Build check: completed, conclusion failure. Failed job build (154027556915), failed step "Release build".
  - 49970578323 Runtime verification: completed, conclusion failure. Jobs: watermark-ai-fill success, rate-badge success, emulator-ui failure (154027566818), failed step "Run the smart-editing UI tests on an emulator".
- Earlier head 7a578de: no CI run found (total_count 0 at the earlier check). Unverified.
- Earlier head 193be2e: Build check run 49856690394 completed, conclusion success (from the earlier check). Not a run for the current head.
- Mismatches: none
- Unverified: the cause of either failure (job logs not read in this check); the 10 JOIN-GAP lines; test content beyond the diff stat. The re-run requested in the note above was not done here: this watch check does not re-run workflows.
