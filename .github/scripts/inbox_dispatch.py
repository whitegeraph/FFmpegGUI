#!/usr/bin/env python3
"""Dispatch agent-inbox handoffs from GitHub Actions to Telegram.

Reads INBOX.md on branch `agent-inbox` and:
- Wakes @PallyAI_bot on NEXT: PALLY (via spare Telegram account / Telethon).
- Wakes @usehyvbot on NEXT: HYV (via spare Telegram account / Telethon).
- Logs no-op on NEXT: MIA (Mia polls INBOX.md) and NEXT: NONE.
- Sends owner notification via BotFather alert bot on NEXT: OWNER, circuit-breaker trip, or error.
"""

from __future__ import annotations

import argparse
import asyncio
import json
import os
import re
import subprocess
import sys
import urllib.error
import urllib.parse
import urllib.request
from dataclasses import dataclass
from pathlib import Path

HEADER_RE = re.compile(r"^([A-Z_]+)\s*:\s*(.*)$")
BOT_TARGETS = {
    "PALLY": "@PallyAI_bot",
    "HYV": "@usehyvbot",
}
DEFAULT_REPO = "whitegeraph/FFmpegGUI"


@dataclass(frozen=True)
class InboxHeader:
    task_id: str = "unknown"
    branch: str = "unknown"
    head_sha: str = "unknown"
    base_sha: str = "unknown"
    next_actor: str = "NONE"
    round_num: str = "0"
    auto_rounds: int = 0
    pr_url: str = ""
    summary_lines: tuple[str, ...] = ()

    def dedupe_key(self) -> tuple[str, str, str, str]:
        return (self.task_id, self.next_actor, self.head_sha, self.round_num)


def _clean_val(raw: str) -> str:
    return raw.strip().strip("`").strip()


def parse_inbox(text: str) -> InboxHeader:
    fields: dict[str, str] = {}
    lines = text.splitlines()
    body_start = 0
    for idx, raw in enumerate(lines):
        stripped = raw.strip()
        if not stripped:
            if fields:
                body_start = idx + 1
                break
            continue
        if stripped.startswith("#"):
            body_start = idx
            break
        m = HEADER_RE.match(stripped)
        if m:
            fields[m.group(1).upper()] = _clean_val(m.group(2))
            body_start = idx + 1
        elif fields:
            body_start = idx
            break

    summary: list[str] = []
    for raw in lines[body_start:]:
        s = raw.strip()
        if not s or s.startswith("#") or s == "---":
            continue
        summary.append(s)
        if len(summary) >= 3:
            break

    auto_raw = fields.get("AUTO_ROUNDS", "0")
    try:
        auto_rounds = int(re.match(r"^\d+", auto_raw).group(0)) if re.match(r"^\d+", auto_raw) else 0
    except ValueError:
        auto_rounds = 0

    return InboxHeader(
        task_id=fields.get("TASK_ID", "unknown"),
        branch=fields.get("BRANCH", "unknown"),
        head_sha=fields.get("HEAD_SHA", "unknown"),
        base_sha=fields.get("BASE_SHA", "unknown"),
        next_actor=fields.get("NEXT", "NONE").upper(),
        round_num=fields.get("ROUND", "0"),
        auto_rounds=auto_rounds,
        pr_url=fields.get("PR_URL", ""),
        summary_lines=tuple(summary),
    )


def git_show_inbox(ref: str, inbox_path: str = "INBOX.md") -> str | None:
    proc = subprocess.run(
        ["git", "show", f"{ref}:{inbox_path}"],
        capture_output=True,
        text=True,
        check=False,
    )
    if proc.returncode != 0:
        return None
    return proc.stdout


def count_consecutive_pally_rounds(task_id: str, inbox_path: str = "INBOX.md", limit: int = 25) -> int:
    """Count distinct ROUND values with NEXT: PALLY for `task_id` since last OWNER/NONE/other task."""
    proc = subprocess.run(
        ["git", "rev-list", f"--max-count={limit}", "HEAD"],
        capture_output=True,
        text=True,
        check=False,
    )
    if proc.returncode != 0:
        return 0

    seen_pally_rounds: set[tuple[str, str]] = set()
    for sha in proc.stdout.splitlines():
        sha = sha.strip()
        if not sha:
            continue
        content = git_show_inbox(sha, inbox_path)
        if content is None:
            continue
        hdr = parse_inbox(content)
        if hdr.task_id != task_id:
            break
        if hdr.next_actor in ("OWNER", "NONE"):
            break
        if hdr.next_actor == "PALLY":
            seen_pally_rounds.add((hdr.round_num, hdr.head_sha))
    return len(seen_pally_rounds)


def check_circuit_breaker(
    hdr: InboxHeader,
    max_auto_rounds: int,
    consecutive_pally_count: int,
) -> tuple[bool, str]:
    if hdr.next_actor not in BOT_TARGETS:
        return False, ""
    if hdr.auto_rounds > max_auto_rounds:
        return True, f"AUTO_ROUNDS={hdr.auto_rounds} exceeds limit ({max_auto_rounds})"
    if consecutive_pally_count > max_auto_rounds:
        return (
            True,
            f"git history shows {consecutive_pally_count} consecutive NEXT: PALLY rounds for {hdr.task_id} (limit {max_auto_rounds})",
        )
    return False, ""


def build_agent_wake_message(hdr: InboxHeader, repo: str, max_auto_rounds: int) -> str:
    short_sha = hdr.head_sha[:7] if hdr.head_sha != "unknown" else "unknown"
    return (
        f"INBOX.md updated on {repo} (branch agent-inbox) — NEXT: {hdr.next_actor}\n"
        f"Task: {hdr.task_id} | Branch: {hdr.branch} | Head: {short_sha} | Round: {hdr.round_num} | Auto-rounds: {hdr.auto_rounds}/{max_auto_rounds}\n"
        f"Please read INBOX.md on branch agent-inbox in https://github.com/{repo} and take your turn."
    )


def build_owner_alert_message(hdr: InboxHeader, repo: str, reason: str | None = None) -> str:
    short_sha = hdr.head_sha[:7] if hdr.head_sha != "unknown" else "unknown"
    inbox_url = f"https://github.com/{repo}/blob/agent-inbox/INBOX.md"
    if reason:
        header = f"🛑 Safety stop on {repo}\nReason: {reason}"
    else:
        header = f"🔔 Your turn on {repo} (NEXT: OWNER)"
    parts = [
        header,
        f"Task: {hdr.task_id} | Branch: {hdr.branch} | Head: {short_sha} | Round: {hdr.round_num}",
    ]
    if hdr.pr_url:
        parts.append(f"PR: {hdr.pr_url}")
    if hdr.summary_lines:
        parts.append("Summary:\n" + "\n".join(f"- {line[:180]}" for line in hdr.summary_lines))
    parts.append(f"Inbox: {inbox_url}")
    return "\n".join(parts)


def send_botfather_alert(text: str, bot_token: str | None = None, chat_id: str | None = None) -> None:
    token = bot_token if bot_token is not None else os.environ.get("TG_ALERT_BOT_TOKEN", "").strip()
    cid = chat_id if chat_id is not None else os.environ.get("TG_OWNER_CHAT_ID", "").strip()
    if not token or not cid:
        raise RuntimeError("Missing TG_ALERT_BOT_TOKEN or TG_OWNER_CHAT_ID")
    url = f"https://api.telegram.org/bot{token}/sendMessage"
    payload = json.dumps(
        {
            "chat_id": cid,
            "text": text[:4000],
            "disable_web_page_preview": True,
        }
    ).encode("utf-8")
    req = urllib.request.Request(
        url,
        data=payload,
        headers={"Content-Type": "application/json"},
        method="POST",
    )
    with urllib.request.urlopen(req, timeout=20) as resp:
        body = json.loads(resp.read().decode("utf-8"))
        if not body.get("ok"):
            raise RuntimeError(f"Telegram Bot API error: {body}")


async def _telethon_send_async(target: str, text: str, api_id: int, api_hash: str, session_str: str) -> None:
    from telethon import TelegramClient
    from telethon.sessions import StringSession

    client = TelegramClient(
        StringSession(session_str),
        api_id,
        api_hash,
        auto_reconnect=False,
        connection_retries=3,
    )
    await client.connect()
    try:
        if not await client.is_user_authorized():
            raise RuntimeError("Spare Telegram session is not authorized (revoked or expired)")
        await client.send_message(target, text)
    finally:
        await client.disconnect()


def send_spare_telegram_message(target: str, text: str) -> None:
    api_id_raw = os.environ.get("TG_API_ID", "").strip()
    api_hash = os.environ.get("TG_API_HASH", "").strip()
    session_str = os.environ.get("TG_STRING_SESSION", "").strip()
    if not api_id_raw or not api_hash or not session_str:
        raise RuntimeError("Missing TG_API_ID, TG_API_HASH, or TG_STRING_SESSION")
    asyncio.run(_telethon_send_async(target, text, int(api_id_raw), api_hash, session_str))


def dispatch(
    inbox_text: str,
    prev_inbox_text: str | None,
    consecutive_pally_count: int,
    *,
    repo: str = DEFAULT_REPO,
    max_auto_rounds: int = 4,
    dry_run: bool = False,
    force: bool = False,
    test_alert: bool = False,
    telethon_sender=send_spare_telegram_message,
    alert_sender=send_botfather_alert,
) -> tuple[int, str]:
    if test_alert:
        msg = f"✅ Test alert from {repo} GitHub Actions — your owner alert bot is connected."
        if dry_run:
            return 0, f"[DRY RUN] Would send test alert: {msg}"
        alert_sender(msg)
        return 0, "Sent live test alert via BotFather alert bot."

    hdr = parse_inbox(inbox_text)

    if not force and prev_inbox_text is not None:
        prev_hdr = parse_inbox(prev_inbox_text)
        if hdr.dedupe_key() == prev_hdr.dedupe_key():
            return 0, f"Skipped duplicate dispatch for {hdr.dedupe_key()}."

    tripped, reason = check_circuit_breaker(hdr, max_auto_rounds, consecutive_pally_count)
    if tripped:
        alert_msg = build_owner_alert_message(hdr, repo, reason=reason)
        if dry_run:
            return 0, f"[DRY RUN] Circuit breaker tripped ({reason}). Would alert owner."
        alert_sender(alert_msg)
        return 0, f"Circuit breaker tripped ({reason}); alerted owner."

    if hdr.next_actor in BOT_TARGETS:
        target = BOT_TARGETS[hdr.next_actor]
        wake_msg = build_agent_wake_message(hdr, repo, max_auto_rounds)
        if dry_run:
            return 0, f"[DRY RUN] Would wake {target}: {wake_msg}"
        try:
            telethon_sender(target, wake_msg)
            return 0, f"Woke {target} for task={hdr.task_id} round={hdr.round_num}."
        except Exception as exc:
            err_msg = (
                f"⚠️ Auto-wake to {target} failed on {repo} ({type(exc).__name__}: {exc}).\n"
                f"Task: {hdr.task_id} | Round: {hdr.round_num}\n"
                f"Tap {target} once and send 'check INBOX.md'."
            )
            try:
                alert_sender(err_msg)
            except Exception as alert_exc:
                return 1, f"Telethon failed ({exc}) AND alert fallback failed ({alert_exc})."
            return 1, f"Telethon failed ({exc}); sent owner fallback alert."

    if hdr.next_actor == "MIA":
        return 0, f"NEXT: MIA (task={hdr.task_id}, round={hdr.round_num}) — handled by Mia's watcher."

    if hdr.next_actor == "OWNER":
        alert_msg = build_owner_alert_message(hdr, repo)
        if dry_run:
            return 0, f"[DRY RUN] Would send owner alert:\n{alert_msg}"
        alert_sender(alert_msg)
        return 0, f"Alerted owner for task={hdr.task_id} round={hdr.round_num}."

    if hdr.next_actor == "NONE":
        return 0, f"NEXT: NONE (task={hdr.task_id}) — idle."

    unknown_msg = f"⚠️ Unknown NEXT value in {repo} INBOX.md: '{hdr.next_actor}' (task={hdr.task_id})."
    if dry_run:
        return 0, f"[DRY RUN] {unknown_msg}"
    alert_sender(unknown_msg)
    return 0, unknown_msg


def main() -> int:
    parser = argparse.ArgumentParser(description="Dispatch agent-inbox updates to Telegram.")
    parser.add_argument("--inbox", default="INBOX.md", help="Path to INBOX.md")
    parser.add_argument("--repo", default=os.environ.get("GITHUB_REPOSITORY", DEFAULT_REPO))
    parser.add_argument("--max-auto-rounds", type=int, default=4)
    parser.add_argument("--dry-run", action="store_true")
    parser.add_argument("--force", action="store_true")
    parser.add_argument("--test-alert", action="store_true")
    args = parser.parse_args()

    inbox_path = Path(args.inbox)
    if args.test_alert:
        code, msg = dispatch("", None, 0, repo=args.repo, dry_run=args.dry_run, test_alert=True)
        print(msg)
        return code

    if not inbox_path.exists():
        print(f"INBOX file not found: {inbox_path}", file=sys.stderr)
        return 1

    inbox_text = inbox_path.read_text(encoding="utf-8")
    prev_text = git_show_inbox("HEAD~1", args.inbox)
    hdr = parse_inbox(inbox_text)
    consecutive_pally = count_consecutive_pally_rounds(hdr.task_id, args.inbox)

    code, msg = dispatch(
        inbox_text,
        prev_text,
        consecutive_pally,
        repo=args.repo,
        max_auto_rounds=args.max_auto_rounds,
        dry_run=args.dry_run,
        force=args.force,
    )
    print(msg)
    return code


if __name__ == "__main__":
    sys.exit(main())
