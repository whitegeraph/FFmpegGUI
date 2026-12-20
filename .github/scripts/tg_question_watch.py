#!/usr/bin/env python3
"""5-minute background watcher for delayed QUESTION FOR YOU messages from Pally & Hyv.

- Runs under repository-wide concurrency group `tg-spare-session-lock` so two runners never share
  TG_STRING_SESSION simultaneously.
- Tracks highest processed incoming Telegram message ID per agent in `.github/state/tg-seen.json`
  on branch `agent-inbox` (0 commits and 0 Telegram pings when idle or on `QUESTION FOR YOU: none`).
- Immediately forwards any unseen message containing `QUESTION FOR YOU:` != `none` (or approval prompt)
  in clean folded HTML (`🟣 #PALLY` / `🔵 #HYV`) so Mohamed can swipe-reply right back.
"""

from __future__ import annotations

import argparse
import asyncio
import base64
import json
import os
import sys
import time
import urllib.error
import urllib.request
from datetime import datetime, timezone
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import inbox_dispatch as disp

DEFAULT_REPO = "whitegeraph/FFmpegGUI"
SEEN_STATE_PATH = ".github/state/tg-seen.json"
ACTORS = ("PALLY", "HYV")


def load_seen_state_local(path: Path = Path(SEEN_STATE_PATH)) -> dict[str, int]:
    if not path.exists():
        return {}
    try:
        raw = json.loads(path.read_text(encoding="utf-8"))
        return {k.upper(): int(v) for k, v in raw.items() if k.upper() in ACTORS}
    except Exception:
        return {}


def update_seen_state_via_api(
    updates: dict[str, int],
    *,
    repo: str | None = None,
    token: str | None = None,
    branch: str = "agent-inbox",
) -> tuple[bool, str]:
    """Merge max(existing, new) per actor and commit .github/state/tg-seen.json only if changed."""
    gh_token = (token or os.environ.get("GITHUB_TOKEN", "")).strip()
    gh_repo = (repo or os.environ.get("GITHUB_REPOSITORY", DEFAULT_REPO)).strip()
    if not gh_token or not updates:
        return False, "No token or empty updates"

    headers = {
        "Authorization": f"Bearer {gh_token}",
        "Accept": "application/vnd.github+json",
        "User-Agent": "FFmpegGUI-TG-Cursor-v1",
        "X-GitHub-Api-Version": "2022-11-28",
    }
    url = f"https://api.github.com/repos/{gh_repo}/contents/{SEEN_STATE_PATH}"
    existing_sha: str | None = None
    merged: dict[str, int] = {}
    try:
        with urllib.request.urlopen(urllib.request.Request(f"{url}?ref={branch}", headers=headers), timeout=20) as r:
            info = json.loads(r.read().decode("utf-8"))
            existing_sha = info.get("sha")
            if info.get("content"):
                raw = json.loads(base64.b64decode(info["content"]).decode("utf-8"))
                merged = {k.upper(): int(v) for k, v in raw.items() if k.upper() in ACTORS}
    except urllib.error.HTTPError as e:
        if e.code != 404:
            return False, f"GET state failed (HTTP {e.code})"
    except Exception:
        pass

    changed = False
    for actor, msg_id in updates.items():
        k = actor.upper()
        if k in ACTORS and int(msg_id) > merged.get(k, 0):
            merged[k] = int(msg_id)
            changed = True
    if not changed:
        return True, "Already up to date"

    content = json.dumps(merged, indent=2, sort_keys=True) + "\n"
    payload: dict = {
        "message": "Update Telegram seen-message cursor",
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
            return True, f"Updated cursor {merged}"
    except urllib.error.HTTPError as e:
        return False, f"PUT state failed (HTTP {e.code})"


def process_actor_messages(
    actor: str,
    incoming: list[tuple[int, str, float]],
    last_seen_id: int | None,
    now_ts: float,
    *,
    replay_latest: bool = False,
) -> tuple[list[str], int | None]:
    """Evaluate incoming (msg_id, text, unix_ts) messages for one actor.
    Returns (html_chunks_to_send, new_cursor_id_or_None).
    """
    if not incoming:
        return [], None

    incoming_sorted = sorted(incoming, key=lambda x: x[0])
    newest_id = incoming_sorted[-1][0]

    # Bootstrap on very first run without spamming old history (unless --replay-latest)
    if last_seen_id is None and not replay_latest:
        return [], newest_id

    unseen = [m for m in incoming_sorted if last_seen_id is None or m[0] > last_seen_id]
    if not unseen:
        return [], None

    combined = "\n\n".join(txt.strip() for _, txt, _ in unseen if txt and txt.strip())
    newest_ts = unseen[-1][2]
    ts_str = datetime.fromtimestamp(newest_ts, tz=timezone.utc).strftime("%H:%M UTC") if newest_ts else ""
    verdict = disp.classify_agent_reply(combined)

    if verdict == "question":
        return disp.render_question_html(actor, combined, ts_str), newest_id
    if verdict == "routine_done":
        return [], newest_id

    # Interim bubble: wait at least 4 min before advancing cursor so follow-up question isn't missed
    if now_ts - newest_ts >= 240:
        return [], newest_id
    return [], None


async def run_watch(dry_run: bool = False, replay_latest: bool = False) -> int:
    from telethon import TelegramClient
    from telethon.sessions import StringSession

    api_id = int(os.environ["TG_API_ID"].strip())
    api_hash = os.environ["TG_API_HASH"].strip()
    session_str = os.environ["TG_STRING_SESSION"].strip()

    seen = load_seen_state_local()
    now_ts = time.time()
    cursor_updates: dict[str, int] = {}
    forwarded_count = 0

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
            raise RuntimeError("Spare Telegram session is not authorized")

        for actor in ACTORS:
            handle = disp.BOT_TARGETS[actor]
            last_id = seen.get(actor)
            if last_id is not None:
                msgs = await client.get_messages(handle, min_id=last_id, limit=10)
            else:
                msgs = await client.get_messages(handle, limit=5)
            incoming = [
                (m.id, (m.text or "").strip(), m.date.timestamp() if m.date else now_ts)
                for m in msgs
                if not m.out and (m.text or "").strip()
            ]
            chunks, new_cursor = process_actor_messages(actor, incoming, last_id, now_ts, replay_latest=replay_latest)
            if chunks:
                forwarded_count += 1
                if dry_run:
                    print(f"[DRY RUN] Would forward {actor} question:\n{chunks[0][:300]}")
                else:
                    for ch in chunks:
                        disp.send_botfather_alert(ch, None)
            if new_cursor is not None and (last_id is None or new_cursor > last_id):
                cursor_updates[actor] = new_cursor
    finally:
        await client.disconnect()

    if cursor_updates and not dry_run:
        ok, detail = update_seen_state_via_api(cursor_updates)
        print(f"Forwarded {forwarded_count} question(s); cursor update: {ok} ({detail})")
    else:
        print(f"Checked Pally & Hyv — forwarded {forwarded_count} question(s), no cursor changes needed.")
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description="5-minute delayed QUESTION FOR YOU watcher for Pally & Hyv.")
    parser.add_argument("--dry-run", action="store_true")
    parser.add_argument("--replay-latest", action="store_true", help="Check latest message even when bootstrapping cursor")
    args = parser.parse_args()
    return asyncio.run(run_watch(dry_run=args.dry_run, replay_latest=args.replay_latest))


if __name__ == "__main__":
    sys.exit(main())
