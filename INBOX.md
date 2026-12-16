TASK_ID: join-fix
BRANCH: pally/join-fix
HEAD_SHA: 7a578de509738383e4b45c372a1a6469bab8537f
BASE_SHA: 731203d725d219a1f1835890fccfa94d1bcdb973
NEXT: HYV
ROUND: 12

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
