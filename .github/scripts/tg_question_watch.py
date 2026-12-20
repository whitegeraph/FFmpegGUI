#!/usr/bin/env python3
"""5-minute background watcher for delayed QUESTION FOR YOU & late direct replies from Pally & Hyv (v8).

- Runs strictly from protected branch `linux-desktop` inside environment `bot-prod`, triggered
  reliably every 5 minutes by Cloudflare Worker Cron (`workflow_dispatch` on `ref: linux-desktop`).
- Uses repository-wide concurrency group `tg-spare-session-lock` so two runners never share
  `TG_STRING_SESSION` simultaneously.
- Reads/writes `.github/state/tg-seen.json` on branch `agent-inbox` directly via GitHub Contents API
  (no checkout of `agent-inbox` needed!).
- Forwards:
  1) Any unseen message containing `QUESTION FOR YOU:` != `none` (or approval prompt), with
     1-tap A/B/C/D answer buttons if structured choices are detected.
  2) Any late reply (including photos/docs) to a direct `@pally` / `@hyv` chat that timed out
     earlier (`PENDING` entry within 60 minutes), even if it does not contain `QUESTION FOR YOU:`.
"""

from __future__ import annotations

import argparse
import asyncio
import base64
import json
import os
import sys
import tempfile
import time
import urllib.error
import urllib.request
from datetime import datetime, timezone
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import agent_chat as chat
import inbox_dispatch as disp

DEFAULT_REPO = "whitegeraph/FFmpegGUI"
SEEN_STATE_PATH = ".github/state/tg-seen.json"
ACTORS = ("PALLY", "HYV")
PENDING_TTL_SECONDS = 3600


def parse_state_payload(raw_obj: dict | None) -> tuple[dict[str, int], dict[str, int]]:
    """Parse {"PALLY": 94, "HYV": 112, "PENDING": {"PALLY": 1797789000}} safely."""
    cursors: dict[str, int] = {}
    pending: dict[str, int] = {}
    if not isinstance(raw_obj, dict):
        return cursors, pending
    for k in ACTORS:
        if k in raw_obj:
            try:
                cursors[k] = int(raw_obj[k])
            except (TypeError, ValueError):
                pass
    raw_pending = raw_obj.get("PENDING")
    if isinstance(raw_pending, dict):
        for k, v in raw_pending.items():
            ku = str(k).upper()
            if ku in ACTORS:
                try:
                    pending[ku] = int(v)
                except (TypeError, ValueError):
                    pass
    return cursors, pending


def serialize_state_payload(cursors: dict[str, int], pending: dict[str, int]) -> dict:
    out: dict = {k: int(v) for k, v in sorted(cursors.items()) if k in ACTORS}
    clean_pending = {k: int(v) for k, v in sorted(pending.items()) if k in ACTORS and int(v) > 0}
    if clean_pending:
        out["PENDING"] = clean_pending
    return out


def load_seen_state_via_api(
    *,
    repo: str | None = None,
    token: str | None = None,
    branch: str = "agent-inbox",
) -> tuple[dict[str, int], dict[str, int], str | None]:
    gh_token = (token or os.environ.get("GITHUB_TOKEN", "")).strip()
    gh_repo = (repo or os.environ.get("GITHUB_REPOSITORY", DEFAULT_REPO)).strip()
    if not gh_token:
        return {}, {}, None
    headers = {
        "Authorization": f"Bearer {gh_token}",
        "Accept": "application/vnd.github+json",
        "User-Agent": "FFmpegGUI-TG-Cursor-v8",
        "X-GitHub-Api-Version": "2022-11-28",
    }
    url = f"https://api.github.com/repos/{gh_repo}/contents/{SEEN_STATE_PATH}?ref={branch}"
    try:
        with urllib.request.urlopen(urllib.request.Request(url, headers=headers), timeout=20) as r:
            info = json.loads(r.read().decode("utf-8"))
            sha = info.get("sha")
            raw = json.loads(base64.b64decode(info["content"]).decode("utf-8")) if info.get("content") else {}
            cursors, pending = parse_state_payload(raw)
            return cursors, pending, sha
    except urllib.error.HTTPError as e:
        if e.code == 404:
            return {}, {}, None
        raise
    except Exception:
        return {}, {}, None


def update_seen_state_via_api(
    cursor_updates: dict[str, int] | None = None,
    *,
    pending_set: dict[str, int] | None = None,
    pending_clear: list[str] | None = None,
    repo: str | None = None,
    token: str | None = None,
    branch: str = "agent-inbox",
    now_ts: int | None = None,
) -> tuple[bool, str]:
    """Merge cursor updates and pending direct-chat flags; commit only if changed."""
    gh_token = (token or os.environ.get("GITHUB_TOKEN", "")).strip()
    gh_repo = (repo or os.environ.get("GITHUB_REPOSITORY", DEFAULT_REPO)).strip()
    if not gh_token:
        return False, "No token"
    if not cursor_updates and not pending_set and not pending_clear:
        return True, "No updates"

    now_i = int(time.time()) if now_ts is None else int(now_ts)
    cursors, pending, existing_sha = load_seen_state_via_api(repo=gh_repo, token=gh_token, branch=branch)
    before = serialize_state_payload(cursors, pending)

    # Prune stale pending entries older than TTL
    pending = {k: ts for k, ts in pending.items() if now_i - ts <= PENDING_TTL_SECONDS}

    if cursor_updates:
        for actor, msg_id in cursor_updates.items():
            k = actor.upper()
            if k in ACTORS and int(msg_id) > cursors.get(k, 0):
                cursors[k] = int(msg_id)
    if pending_set:
        for actor, ts in pending_set.items():
            k = actor.upper()
            if k in ACTORS and int(ts) > 0:
                pending[k] = int(ts)
    if pending_clear:
        for actor in pending_clear:
            pending.pop(actor.upper(), None)

    after = serialize_state_payload(cursors, pending)
    if after == before:
        return True, "Already up to date"

    headers = {
        "Authorization": f"Bearer {gh_token}",
        "Accept": "application/vnd.github+json",
        "User-Agent": "FFmpegGUI-TG-Cursor-v8",
        "X-GitHub-Api-Version": "2022-11-28",
        "Content-Type": "application/json",
    }
    url = f"https://api.github.com/repos/{gh_repo}/contents/{SEEN_STATE_PATH}"
    content = json.dumps(after, indent=2, sort_keys=True) + "\n"
    payload: dict = {
        "message": "Update Telegram seen-message cursor",
        "content": base64.b64encode(content.encode("utf-8")).decode("ascii"),
        "branch": branch,
    }
    if existing_sha:
        payload["sha"] = existing_sha
    try:
        req = urllib.request.Request(url, data=json.dumps(payload).encode("utf-8"), headers=headers, method="PUT")
        with urllib.request.urlopen(req, timeout=20):
            return True, f"Updated cursor {after}"
    except urllib.error.HTTPError as e:
        return False, f"PUT state failed (HTTP {e.code})"


def process_actor_messages(
    actor: str,
    incoming: list[tuple[int, str, float]],
    last_seen_id: int | None,
    now_ts: float,
    *,
    is_pending_direct: bool = False,
    replay_latest: bool = False,
) -> tuple[list[str], dict | None, int | None, bool]:
    """Evaluate incoming (msg_id, text, unix_ts) messages for one actor.
    Returns (html_chunks_to_send, reply_markup, new_cursor_id_or_None, should_clear_pending).
    """
    if not incoming:
        return [], None, None, False

    incoming_sorted = sorted(incoming, key=lambda x: x[0])
    newest_id = incoming_sorted[-1][0]

    # Bootstrap on very first run without spamming old history (unless --replay-latest)
    if last_seen_id is None and not replay_latest:
        return [], None, newest_id, False

    unseen = [m for m in incoming_sorted if last_seen_id is None or m[0] > last_seen_id]
    if not unseen:
        return [], None, None, False

    # Check per-message first so a real question after an earlier routine message forwards cleanly by itself
    question_msgs = [m for m in unseen if disp.classify_agent_reply(m[1]) == "question"]
    combined = "\n\n".join(txt.strip() for _, txt, _ in unseen if txt and txt.strip())
    newest_ts = unseen[-1][2]
    ts_str = datetime.fromtimestamp(newest_ts, tz=timezone.utc).strftime("%H:%M UTC") if newest_ts else ""
    verdict = "question" if question_msgs else disp.classify_agent_reply(combined)

    if verdict == "question":
        q_body = "\n\n".join(txt.strip() for _, txt, _ in (question_msgs or unseen) if txt and txt.strip())
        q_ts = (question_msgs[-1][2] if question_msgs else newest_ts)
        q_ts_str = datetime.fromtimestamp(q_ts, tz=timezone.utc).strftime("%H:%M UTC") if q_ts else ts_str
        return (
            disp.render_question_html(actor, q_body, q_ts_str),
            disp.build_question_markup(actor, q_body),
            newest_id,
            is_pending_direct,
        )

    if is_pending_direct and combined:
        tag = disp.AGENT_TAGS.get(actor, disp.SYS_TAG)
        sub = f"Late reply · {ts_str}" if ts_str else "Late reply"
        return (
            chat.render_folded_html(tag, combined, subtitle=sub),
            disp.build_question_markup(actor, combined) if disp.extract_option_choices(combined.splitlines()) else None,
            newest_id,
            True,
        )

    if verdict == "routine_done":
        return [], None, newest_id, False

    # Interim bubble during background wake: wait >= 4 min before advancing cursor
    if now_ts - newest_ts >= 240:
        return [], None, newest_id, False
    return [], None, None, False


async def run_watch(dry_run: bool = False, replay_latest: bool = False) -> int:
    from telethon import TelegramClient
    from telethon.sessions import StringSession

    api_id = int(os.environ["TG_API_ID"].strip())
    api_hash = os.environ["TG_API_HASH"].strip()
    session_str = os.environ["TG_STRING_SESSION"].strip()

    seen, pending_map, _ = load_seen_state_via_api()
    now_ts = time.time()
    cursor_updates: dict[str, int] = {}
    pending_clear: list[str] = []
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
            pend_ts = pending_map.get(actor, 0)
            is_pending = pend_ts > 0 and (now_ts - pend_ts) <= PENDING_TTL_SECONDS

            if last_id is not None:
                msgs = await client.get_messages(handle, min_id=last_id, limit=10)
            else:
                msgs = await client.get_messages(handle, limit=5)

            raw_incoming = [m for m in reversed(msgs) if not m.out]
            incoming_tuples = [
                (m.id, (getattr(m, "raw_text", None) or m.text or "").strip(), m.date.timestamp() if m.date else now_ts)
                for m in raw_incoming
                if (getattr(m, "raw_text", None) or m.text or "").strip()
            ]
            media_only = [m for m in raw_incoming if (getattr(m, "photo", None) or getattr(m, "document", None))]

            chunks, markup, new_cursor, clear_pend = process_actor_messages(
                actor,
                incoming_tuples,
                last_id,
                now_ts,
                is_pending_direct=is_pending,
                replay_latest=replay_latest,
            )

            # Also catch media-only late direct replies
            if not chunks and is_pending and media_only and last_id is not None:
                new_cursor = max(new_cursor or 0, media_only[-1].id)
                clear_pend = True

            print(f"{actor}: last_id={last_id} unseen={len(incoming_tuples)} pending={is_pending} -> forward={len(chunks)} new_cursor={new_cursor}")
            if chunks:
                forwarded_count += 1
                if dry_run:
                    print(f"[DRY RUN] Would forward {actor} message:\n{chunks[0][:300]}")
                else:
                    for idx, ch in enumerate(chunks):
                        disp.send_botfather_alert(ch, markup if idx == len(chunks) - 1 else None, silent=False)

            if is_pending and media_only and not dry_run and last_id is not None:
                tag = disp.AGENT_TAGS.get(actor, disp.SYS_TAG)
                with tempfile.TemporaryDirectory() as td:
                    for m in media_only:
                        try:
                            dl = await client.download_media(m, file=td)
                            if dl and Path(dl).is_file():
                                mts = m.date.strftime("%H:%M UTC") if getattr(m, "date", None) else ""
                                cap = f"<b>{disp.esc(tag)}</b>" + (f" · <i>{disp.esc(mts)}</i>" if mts else "")
                                chat.tg_send_media(Path(dl), is_photo=bool(getattr(m, "photo", None)), caption_html=cap)
                        except Exception as exc:
                            print(f"Media forward warning ({actor}): {exc}", file=sys.stderr)

            if new_cursor is not None and (last_id is None or new_cursor > last_id):
                cursor_updates[actor] = new_cursor
            if clear_pend:
                pending_clear.append(actor)
    finally:
        await client.disconnect()

    if (cursor_updates or pending_clear) and not dry_run:
        ok, detail = update_seen_state_via_api(cursor_updates=cursor_updates, pending_clear=pending_clear)
        print(f"Forwarded {forwarded_count} message(s); cursor update: {ok} ({detail})")
    else:
        print(f"Checked Pally & Hyv — forwarded {forwarded_count} message(s), no cursor changes needed.")
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description="5-minute delayed QUESTION FOR YOU & late direct-reply watcher (v8).")
    parser.add_argument("--dry-run", action="store_true")
    parser.add_argument("--replay-latest", action="store_true", help="Check latest message even when bootstrapping cursor")
    args = parser.parse_args()
    return asyncio.run(run_watch(dry_run=args.dry_run, replay_latest=args.replay_latest))


if __name__ == "__main__":
    sys.exit(main())
