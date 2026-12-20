# FFmpegGUI Team Workflow & Automation Rules

- **Repo:** `https://github.com/whitegeraph/FFmpegGUI` (default branch: `linux-desktop`)
- **Owner:** Mohamed (`whitegeraph`) — non-programmer, ADHD. Every message starts with a 3-line `BRIEF`, then `QUESTION FOR YOU:` (or `none`), then short plain-English details. Text only, English only.
- **Collaborator account:** `deondevin9218-maker` (write access to feature branches & `agent-inbox`; blocked by GitHub Hard PR Lock from pushing directly to `linux-desktop` or `master`).

## Roles
1. **Pally (`@PallyAI_bot`) — Planner + Lead Builder:** Plans with plain-English options (what it does, benefit, cost, pick), builds on `pally/*` branches cut from `linux-desktop`, opens Pull Requests targeting `linux-desktop`, updates `INBOX.md` (`NEXT: HYV`).
2. **Hyv (`@usehyvbot`) — Mechanical + CI/Workflows + Factual Checker:** Verifies SHAs, merge-base against `linux-desktop`, full CI logs (not just annotations), test counts, and artifacts; handles workflow/YAML fixes; appends `## Hyv Factual Check` to `INBOX.md` and flips `NEXT: HYV` → `NEXT: MIA`.
3. **Mia (Muse AI) — Verifier + Context Keeper:** Watches `INBOX.md` for `NEXT: MIA`, reads the diff against `linux-desktop` + Hyv's factual check, keeps `CONSTRAINTS.md` and `docs/` accurate, and either sends small bug/test fixes straight back to Pally (`NEXT: PALLY`, incrementing `AUTO_ROUNDS`) OR hands off to Mohamed (`NEXT: OWNER` with a 3-line summary and direct PR link).

## Automatic Relay (`agent-inbox` / `INBOX.md`)
- Branch `agent-inbox` holds `INBOX.md` plus `.github/workflows/agent-inbox-trigger.yml`.
- **Pally and Hyv do NOT need polling timers** — GitHub Actions wakes `@PallyAI_bot` (`NEXT: PALLY`) and `@usehyvbot` (`NEXT: HYV`) via the spare Telegram account within seconds of each push to `agent-inbox`.
- **Mia keeps her `INBOX.md` watcher** pointing at `https://api.github.com/repos/whitegeraph/FFmpegGUI/contents/INBOX.md?ref=agent-inbox` (decoding base64 or sending `Accept: application/vnd.github.raw`), acting only on `NEXT: MIA` with a new `HEAD_SHA`/`ROUND`.
- **Hard PR Lock:** Never push directly to `linux-desktop` or `master`. Open a Pull Request into `linux-desktop`, include `PR_URL:` in `INBOX.md`, and Mohamed merges with one tap.
- **4-round auto-fix limit:**
  - Start every new task (or reset after an owner decision) with `AUTO_ROUNDS: 0`.
  - When Mia finds clear code/test/comment bugs (not big UX/scope decisions), she pushes `NEXT: PALLY`, increments `ROUND` and `AUTO_ROUNDS` by 1, using her shell git token (zero approval popups).
  - If `AUTO_ROUNDS` reaches 4 and issues remain — OR for any big UX/scope choice or final merge approval — Mia sets `NEXT: OWNER` (with `PR_URL:` when ready to merge). GitHub Actions sends Mohamed a BotFather Telegram alert and enforces a hard 4-round circuit breaker independently.

## Required `INBOX.md` Header Format
```
TASK_ID: <short-slug>
BRANCH: <feature-branch>
HEAD_SHA: <full-40-char-sha>
BASE_SHA: <linux-desktop-base-sha>
NEXT: PALLY | HYV | MIA | OWNER | NONE
ROUND: <integer>
AUTO_ROUNDS: <0..4>
PR_URL: <optional-pr-url>
```

## Automatic Off-GitHub Backup
- `.github/workflows/backup-gitlab.yml` runs on every push and nightly (02:00 UTC) across `whitegeraph/FFmpegGUI`, `whitegeraph/labs`, and `whitegeraph/yt-channels`, mirroring all branches and tags append-safely (no `--prune`) to private GitLab repositories.
