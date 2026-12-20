#!/usr/bin/env python3
"""Daytime Silent-Stall Watchdog for FFmpegGUI agent-inbox (v6).

- Checks INBOX.md (active NEXT: PALLY|HYV|MIA, not PAUSED) and CHAT-MIA.md (WAITING_FOR_MIA).
- Completely silent (0 Telegram messages, 0 git commits) when everything is healthy or already alerted.
- Fires ONE clean HTML alert with 1-tap recovery buttons when either file sits untouched >= threshold_minutes.
- Records alerted commit SHAs in .github/state/stall-alerted.json via GitHub Contents API only when alerting.
"""

from __future__ import annotations

import argparse
import base64
import html
import json
import os
import re
import subprocess
import sys
import time
import urllib.error
import urllib.request
from pathlib import Path

SYS_TAG = "⚙️ #SYSTEM"
DEFAULT_REPO = "whitegeraph/FFmpegGUI"
STATE_PATH = ".github/state/stall-alerted.json"


def esc(s: str) -> str:
    return html.escape(s or "", quote=False)


def parse_headers(text: str) -> dict[str, str]:
    fields: dict[str, str] = {}
    for raw in text.splitlines():
        s = raw.strip()
        if not s:
            if fields:
                break
            continue
        if s.startswith("#"):
            break
        m = re.match(r"^([A-Z_]+)\s*:\s*(.*)$", s)
        if m:
            fields[m.group(1).upper()] = m.group(2).strip().strip("`").strip()
        elif fields:
            break
    return fields


def git_last_commit(path: str) -> tuple[str, int] | None:
    proc = subprocess.run(
        ["git", "log", "-1", "--format=%H %ct", "--", path],
        capture_output=True,
        text=True,
        check=False,
    )
    if proc.returncode != 0 or not proc.stdout.strip():
        return None
    parts = proc.stdout.strip().split()
    if len(parts) != 2:
        return None
    return parts[0], int(parts[1])


def format_age(minutes: int) -> str:
    if minutes < 60:
        return f"{minutes}m"
    h, m = divmod(minutes, 60)
    return f"{h}h {m}m" if m else f"{h}h"


def tg_send_html(text: str, reply_markup: dict | None = None) -> None:
    token = os.environ.get("TG_ALERT_BOT_TOKEN", "").strip()
    cid = os.environ.get("TG_OWNER_CHAT_ID", "").strip()
    if not token or not cid:
        raise RuntimeError("Missing TG_ALERT_BOT_TOKEN or TG_OWNER_CHAT_ID")
    payload: dict = {
        "chat_id": cid,
        "text": text[:4000],
        "parse_mode": "HTML",
        "disable_web_page_preview": True,
    }
    if reply_markup:
        payload["reply_markup"] = reply_markup
    req = urllib.request.Request(
        f"https://api.telegram.org/bot{token}/sendMessage",
        data=json.dumps(payload).encode("utf-8"),
        headers={"Content-Type": "application/json"},
        method="POST",
    )
    with urllib.request.urlopen(req, timeout=20) as resp:
        body = json.loads(resp.read().decode("utf-8"))
        if not body.get("ok"):
            raise RuntimeError(f"Telegram Bot API error: {body}")


def save_state_via_api(state: dict, *, repo: str | None = None, token: str | None = None, branch: str = "agent-inbox") -> tuple[bool, str]:
    gh_token = (token or os.environ.get("GITHUB_TOKEN", "")).strip()
    gh_repo = (repo or os.environ.get("GITHUB_REPOSITORY", DEFAULT_REPO)).strip()
    if not gh_token:
        return False, "Missing GITHUB_TOKEN"
    headers = {
        "Authorization": f"Bearer {gh_token}",
        "Accept": "application/vnd.github+json",
        "User-Agent": "FFmpegGUI-Stall-Watchdog-v6",
        "X-GitHub-Api-Version": "2022-11-28",
    }
    url = f"https://api.github.com/repos/{gh_repo}/contents/{STATE_PATH}"
    existing_sha = None
    try:
        with urllib.request.urlopen(urllib.request.Request(f"{url}?ref={branch}", headers=headers), timeout=20) as r:
            existing_sha = json.loads(r.read().decode("utf-8")).get("sha")
    except urllib.error.HTTPError as e:
        if e.code != 404:
            return False, f"GET state failed (HTTP {e.code})"

    content = json.dumps(state, indent=2, sort_keys=True) + "\n"
    payload: dict = {
        "message": "Record stall-watchdog alerted SHA",
        "content": base64.b64encode(content.encode("utf-8")).decode("ascii"),
        "branch": branch,
    }
    if existing_sha:
        payload["sha"] = existing_sha

    try:
        req = urllib.request.Request(
            url,
            data=json.dumps(payload).encode("utf-8"),
            headers={**headers, "Content-Type": "application/json"},
            method="PUT",
        )
        with urllib.request.urlopen(req, timeout=20):
            return True, "Saved state"
    except urllib.error.HTTPError as e:
        return False, f"PUT state failed (HTTP {e.code})"


def evaluate_stalls(
    *,
    inbox_text: str | None,
    inbox_commit: tuple[str, int] | None,
    mia_text: str | None,
    mia_commit: tuple[str, int] | None,
    state: dict[str, str],
    now_ts: int,
    threshold_minutes: int = 45,
) -> tuple[list[tuple[str, dict]], dict[str, str]]:
    alerts: list[tuple[str, dict]] = []
    new_state = dict(state)

    # 1. Check INBOX.md
    if inbox_text and inbox_commit:
        hdr = parse_headers(inbox_text)
        nxt = hdr.get("NEXT", "NONE").upper()
        paused = hdr.get("PAUSED", "false").lower() == "true"
        sha, ts = inbox_commit
        age_min = max(0, (now_ts - ts) // 60)
        if not paused and nxt in ("PALLY", "HYV", "MIA") and age_min >= threshold_minutes:
            if state.get("inbox_sha") != sha:
                task_id = hdr.get("TASK_ID", "unknown")
                rnd = hdr.get("ROUND", "0")
                badge = "🟣 #PALLY" if nxt == "PALLY" else "🔵 #HYV" if nxt == "HYV" else "🟡 #MIA"
                hint = (
                    "Mia's watcher may have paused or missed a poll."
                    if nxt == "MIA"
                    else f"{badge} may have stalled or hit an approval card."
                )
                msg = (
                    f"<b>{esc(SYS_TAG)} — ⏰ Handoff Stalled ({esc(format_age(age_min))})</b>\n"
                    f"Task: <code>{esc(task_id)}</code> · Waiting on: <b>{badge}</b> · Round {esc(rnd)}\n"
                    f"<i>{esc(hint)}</i>"
                )
                rows = []
                if nxt in ("PALLY", "HYV"):
                    rows.append(
                        [
                            {"text": f"🔔 Wake {'Pally' if nxt == 'PALLY' else 'Hyv'}", "callback_data": f"wake:{nxt}"},
                            {"text": "💬 Check Reply", "callback_data": f"cr:{nxt}"},
                        ]
                    )
                rows.append(
                    [
                        {"text": "📄 Full Inbox", "callback_data": "act:inbox"},
                        {"text": "⏸ Pause Loop", "callback_data": "act:pause"},
                    ]
                )
                alerts.append((msg, {"inline_keyboard": rows}))
                new_state["inbox_sha"] = sha

    # 2. Check CHAT-MIA.md
    if mia_text and mia_commit:
        hdr = parse_headers(mia_text)
        status = hdr.get("STATUS", "").upper()
        sha, ts = mia_commit
        age_min = max(0, (now_ts - ts) // 60)
        if status == "WAITING_FOR_MIA" and age_min >= threshold_minutes:
            if state.get("mia_sha") != sha:
                msg_id = hdr.get("MSG_ID", "unknown")
                msg = (
                    f"<b>{esc(SYS_TAG)} — ⏰ Mia Chat Waiting ({esc(format_age(age_min))})</b>\n"
                    f"<code>CHAT-MIA.md</code> is still waiting on <b>🟡 #MIA</b> (sent <code>{esc(msg_id)}</code>).\n"
                    f"<i>Her scheduled watcher may have paused.</i>"
                )
                markup = {
                    "inline_keyboard": [[{"text": "📄 View CHAT-MIA.md", "callback_data": "r:a:CHAT-MIA.md"}]]
                }
                alerts.append((msg, markup))
                new_state["mia_sha"] = sha

    return alerts, new_state


def main() -> int:
    parser = argparse.ArgumentParser(description="Silent-stall watchdog for agent-inbox.")
    parser.add_argument("--threshold-minutes", type=int, default=45)
    parser.add_argument("--dry-run", action="store_true")
    args = parser.parse_args()

    inbox_p = Path("INBOX.md")
    mia_p = Path("CHAT-MIA.md")
    state_p = Path(STATE_PATH)

    state: dict[str, str] = {}
    if state_p.exists():
        try:
            state = json.loads(state_p.read_text(encoding="utf-8"))
        except Exception:
            state = {}

    alerts, new_state = evaluate_stalls(
        inbox_text=inbox_p.read_text(encoding="utf-8") if inbox_p.exists() else None,
        inbox_commit=git_last_commit("INBOX.md"),
        mia_text=mia_p.read_text(encoding="utf-8") if mia_p.exists() else None,
        mia_commit=git_last_commit("CHAT-MIA.md"),
        state=state,
        now_ts=int(time.time()),
        threshold_minutes=args.threshold_minutes,
    )

    if not alerts:
        print("All healthy (or already alerted for current SHAs) — staying silent.")
        return 0

    for text, markup in alerts:
        if args.dry_run:
            print(f"[DRY RUN] Would alert:\n{text}")
        else:
            tg_send_html(text, markup)

    if not args.dry_run and new_state != state:
        ok, detail = save_state_via_api(new_state)
        print(f"Sent {len(alerts)} stall alert(s); state update: {ok} ({detail})")
    else:
        print(f"Processed {len(alerts)} stall alert(s) (dry_run={args.dry_run}).")
    return 0


if __name__ == "__main__":
    sys.exit(main())
