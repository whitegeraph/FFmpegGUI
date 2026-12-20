#!/usr/bin/env python3
"""Direct chat, voice-note, reply relay, & Team Huddle — v5 Clean HTML Edition.

- Formats every agent reply in clean Telegram HTML (<b>🟣 #PALLY</b>, <b>🔵 #HYV</b>, <b>🟡 #MIA</b>)
- Automatically folds long 'Details' sections (or long messages > 6 lines) into <blockquote expandable>
- Whisper-clean agent bubbles: zero clutter buttons under normal replies (buttons only on timeout!)
- Team Huddle (`discuss` mode): controlled 3-turn debate (Pally -> Hyv -> Pally wrap-up),
  streamed live to Telegram, then appended/queued cleanly into CHAT-MIA.md for Mia.
"""

from __future__ import annotations

import argparse
import asyncio
import base64
import html
import json
import os
import re
import sys
import tempfile
import time
import urllib.error
import urllib.request
from datetime import datetime, timezone
from pathlib import Path

BOT_MAP = {
    "PALLY": ("@PallyAI_bot", "🟣 #PALLY"),
    "HYV": ("@usehyvbot", "🔵 #HYV"),
}
MIA_TAG = "🟡 #MIA"
SYS_TAG = "⚙️ #SYSTEM"
DEFAULT_REPO = "whitegeraph/FFmpegGUI"

DETAILS_SPLIT_RE = re.compile(r"\n+(?=(?:#+\s*)?details\b[:.\s]*)", re.I)


def esc(s: str) -> str:
    return html.escape(s or "", quote=False)


def trim_for_relay(text: str, max_chars: int = 2400) -> str:
    clean = (text or "").strip()
    if len(clean) <= max_chars:
        return clean
    return clean[: max_chars - 16].rstrip() + "\n…[truncated]"


def split_brief_and_details(body: str) -> tuple[str, str]:
    """Split an agent message into visible brief + collapsible details."""
    clean = (body or "").strip()
    if not clean:
        return "", ""

    m = DETAILS_SPLIT_RE.search(clean)
    if m:
        head = clean[: m.start()].strip()
        tail = clean[m.start() :].strip()
        if head and tail:
            return head, tail

    lines = clean.splitlines()
    if len(lines) <= 6 and len(clean) <= 480:
        return clean, ""

    # Show first 4 non-empty lines visibly and fold the rest cleanly
    visible: list[str] = []
    non_empty = 0
    cut_idx = len(lines)
    for idx, line in enumerate(lines):
        visible.append(line)
        if line.strip():
            non_empty += 1
        if non_empty >= 4:
            cut_idx = idx + 1
            break
    head = "\n".join(visible).strip()
    tail = "\n".join(lines[cut_idx:]).strip()
    return head, tail


def render_folded_html(tag: str, body: str, subtitle: str = "") -> list[str]:
    """Build one or more Telegram-safe HTML messages (<= 3900 chars) with balanced <blockquote expandable>."""
    header = f"<b>{esc(tag)}</b>" + (f" · <i>{esc(subtitle)}</i>" if subtitle else "")
    head, tail = split_brief_and_details(body)
    head_html = esc(head)

    if not tail:
        full = f"{header}\n{head_html}"
        if len(full) <= 3900:
            return [full]
        return _chunk_plain_html(header, body)

    first_budget = 3850 - len(header) - len(head_html) - len("\n\n<blockquote expandable></blockquote>")
    if first_budget < 200:
        out = _chunk_plain_html(header, head)
        out.extend(_chunk_blockquote_html(f"<b>{esc(tag)}</b> <i>(details)</i>", tail))
        return out

    tail_chunks = _split_escaped_text(tail, max_escaped_len=first_budget, subsequent_len=3600)
    messages = [f"{header}\n{head_html}\n<blockquote expandable>{tail_chunks[0]}</blockquote>"]
    for part in tail_chunks[1:]:
        messages.append(f"<b>{esc(tag)}</b> <i>(cont.)</i>\n<blockquote expandable>{part}</blockquote>")
    return messages


def _split_escaped_text(raw: str, max_escaped_len: int, subsequent_len: int) -> list[str]:
    out: list[str] = []
    rem = raw
    limit = max(200, max_escaped_len)
    while rem:
        if len(esc(rem)) <= limit:
            out.append(esc(rem))
            break
        lo, hi = 1, min(len(rem), limit)
        while lo < hi:
            mid = (lo + hi + 1) // 2
            if len(esc(rem[:mid])) <= limit:
                lo = mid
            else:
                hi = mid - 1
        cut = rem.rfind("\n", 0, lo)
        if cut < lo // 2:
            cut = lo
        out.append(esc(rem[:cut]))
        rem = rem[cut:].lstrip("\n")
        limit = max(200, subsequent_len)
    return out


def _chunk_plain_html(header: str, raw: str) -> list[str]:
    parts = _split_escaped_text(raw, 3700 - len(header), 3700 - len(header))
    return [f"{header}\n{p}" for p in parts]


def _chunk_blockquote_html(header: str, raw: str) -> list[str]:
    parts = _split_escaped_text(raw, 3600 - len(header), 3600 - len(header))
    return [f"{header}\n<blockquote expandable>{p}</blockquote>" for p in parts]


def tg_send_html(
    html_messages: list[str],
    reply_markup: dict | None = None,
    bot_token: str | None = None,
    chat_id: str | None = None,
) -> None:
    token = (bot_token or os.environ.get("TG_ALERT_BOT_TOKEN", "")).strip()
    cid = (chat_id or os.environ.get("TG_OWNER_CHAT_ID", "")).strip()
    if not token or not cid:
        raise RuntimeError("Missing TG_ALERT_BOT_TOKEN or TG_OWNER_CHAT_ID")

    for idx, chunk in enumerate(html_messages):
        payload: dict = {
            "chat_id": cid,
            "text": chunk,
            "parse_mode": "HTML",
            "disable_web_page_preview": True,
        }
        if reply_markup and idx == len(html_messages) - 1:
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


def download_telegram_voice(file_id: str, dest_dir: Path, bot_token: str | None = None) -> Path:
    token = (bot_token or os.environ.get("TG_ALERT_BOT_TOKEN", "")).strip()
    if not token:
        raise RuntimeError("Missing TG_ALERT_BOT_TOKEN")
    req = urllib.request.Request(
        f"https://api.telegram.org/bot{token}/getFile",
        data=json.dumps({"file_id": file_id}).encode("utf-8"),
        headers={"Content-Type": "application/json"},
        method="POST",
    )
    with urllib.request.urlopen(req, timeout=20) as resp:
        info = json.loads(resp.read().decode("utf-8"))
    if not info.get("ok") or not info.get("result", {}).get("file_path"):
        raise RuntimeError(f"Telegram getFile failed: {info}")
    remote_path = info["result"]["file_path"]
    out_path = dest_dir / (Path(remote_path).name or "voice.ogg")
    with urllib.request.urlopen(f"https://api.telegram.org/file/bot{token}/{remote_path}", timeout=30) as dl:
        out_path.write_bytes(dl.read())
    return out_path


def parse_mia_chat(text: str) -> dict[str, str]:
    headers: dict[str, str] = {}
    lines = text.splitlines()
    body_start = 0
    for idx, line in enumerate(lines):
        s = line.strip()
        if not s:
            if headers:
                body_start = idx + 1
                break
            continue
        if s.startswith("#"):
            body_start = idx
            break
        m = re.match(r"^([A-Z_]+)\s*:\s*(.*)$", s)
        if m:
            headers[m.group(1).upper()] = m.group(2).strip().strip("`").strip()
            body_start = idx + 1
        elif headers:
            body_start = idx
            break
    headers["BODY"] = "\n".join(lines[body_start:]).strip()
    return headers


def build_mia_huddle_doc(
    existing_text: str | None,
    topic: str,
    pally_1: str,
    hyv_2: str | None,
    pally_3: str | None,
    msg_id: str,
) -> str:
    """Build CHAT-MIA.md for Mia after a huddle, preserving any unread WAITING_FOR_MIA item."""
    prior_section = ""
    if existing_text:
        parsed = parse_mia_chat(existing_text)
        if parsed.get("STATUS", "").upper() == "WAITING_FOR_MIA" and parsed.get("BODY"):
            prior_body = re.sub(
                r"\n*Mia:\s*replace STATUS with REPLIED_BY_MIA.*$",
                "",
                parsed["BODY"],
                flags=re.S | re.I,
            ).strip()
            if prior_body:
                prior_section = f"{prior_body}\n\n---\n\n"

    parts = [
        f"## Team Huddle ({msg_id})",
        f"**Topic from Mohamed:** {topic.strip()}",
        "",
        "### Pally (Proposal)",
        trim_for_relay(pally_1, 1800),
    ]
    if hyv_2:
        parts.extend(["", "### Hyv (Review & Pushback)", trim_for_relay(hyv_2, 1800)])
    if pally_3:
        parts.extend(["", "### Pally (Final Wrap-Up)", trim_for_relay(pally_3, 1800)])

    parts.extend(
        [
            "",
            "Mia: review both sides, note anything they missed or got wrong (3-line BRIEF first), "
            "replace STATUS with REPLIED_BY_MIA, and push CHAT-MIA.md to agent-inbox.",
        ]
    )

    return (
        f"STATUS: WAITING_FOR_MIA\n"
        f"MSG_ID: {msg_id}\n"
        f"FROM: TEAM_HUDDLE\n\n"
        f"{prior_section}"
        + "\n".join(parts)
        + "\n"
    )


def publish_mia_huddle_via_api(
    topic: str,
    pally_1: str,
    hyv_2: str | None,
    pally_3: str | None,
    *,
    repo: str | None = None,
    token: str | None = None,
    branch: str = "agent-inbox",
    path: str = "CHAT-MIA.md",
) -> tuple[bool, str]:
    gh_token = (token or os.environ.get("GITHUB_TOKEN", "")).strip()
    gh_repo = (repo or os.environ.get("GITHUB_REPOSITORY", DEFAULT_REPO)).strip()
    if not gh_token:
        return False, "Missing GITHUB_TOKEN"

    headers = {
        "Authorization": f"Bearer {gh_token}",
        "Accept": "application/vnd.github+json",
        "User-Agent": "FFmpegGUI-Agent-Huddle-v5",
        "X-GitHub-Api-Version": "2022-11-28",
    }
    base_url = f"https://api.github.com/repos/{gh_repo}/contents/{path}"

    existing_sha: str | None = None
    existing_text: str | None = None
    get_req = urllib.request.Request(f"{base_url}?ref={branch}", headers=headers, method="GET")
    try:
        with urllib.request.urlopen(get_req, timeout=20) as resp:
            info = json.loads(resp.read().decode("utf-8"))
            existing_sha = info.get("sha")
            if info.get("content"):
                existing_text = base64.b64decode(info["content"]).decode("utf-8", errors="replace")
    except urllib.error.HTTPError as e:
        if e.code != 404:
            return False, f"GitHub GET {path} failed (HTTP {e.code})"

    msg_id = datetime.now(timezone.utc).strftime("%Y-%m-%d %H:%M:%S UTC")
    new_doc = build_mia_huddle_doc(existing_text, topic, pally_1, hyv_2, pally_3, msg_id)
    payload: dict = {
        "message": f"Team Huddle recap for Mia ({msg_id})",
        "content": base64.b64encode(new_doc.encode("utf-8")).decode("ascii"),
        "branch": branch,
    }
    if existing_sha:
        payload["sha"] = existing_sha

    put_req = urllib.request.Request(
        base_url,
        data=json.dumps(payload).encode("utf-8"),
        headers={**headers, "Content-Type": "application/json"},
        method="PUT",
    )
    try:
        with urllib.request.urlopen(put_req, timeout=20) as resp:
            body = json.loads(resp.read().decode("utf-8"))
            sha = (body.get("commit", {}) or {}).get("sha", "")[:7]
            return True, f"Updated {path} ({sha})"
    except urllib.error.HTTPError as e:
        return False, f"GitHub PUT {path} failed (HTTP {e.code})"


def handle_mia_chat_file(chat_path: Path, sender=tg_send_html) -> tuple[int, str]:
    if not chat_path.exists():
        return 0, f"{chat_path} not found; skipping."
    parsed = parse_mia_chat(chat_path.read_text(encoding="utf-8"))
    status = parsed.get("STATUS", "").upper()
    if status != "REPLIED_BY_MIA":
        return 0, f"CHAT-MIA.md status is '{status}' (not REPLIED_BY_MIA); skipping."
    body = parsed.get("BODY", "").strip()
    if not body:
        return 0, "CHAT-MIA.md reply body is empty; skipping."

    msgs = render_folded_html(MIA_TAG, body, subtitle=parsed.get("MSG_ID", ""))
    sender(msgs, None)
    return 0, "Forwarded Mia reply to owner."


def format_burst(messages: list[tuple[str, str]]) -> tuple[str, str]:
    last_ts = messages[-1][0] if messages else ""
    combined = "\n\n".join((body or "<media>").strip() for _, body in messages)
    return combined, last_ts


def build_huddle_prompts(topic: str, pally_1: str = "", hyv_2: str = "") -> dict[str, str]:
    clean_topic = trim_for_relay(topic, 1200)
    return {
        "pally_1": (
            f"[Team Huddle — Step 1/3 | Topic from Mohamed]\n\n"
            f"{clean_topic}\n\n"
            f"Give your concrete proposal or answer in plain English (3-line BRIEF first, then short details). "
            f"Do NOT edit files or push yet — next I will pass your reply to Hyv to check and challenge."
        ),
        "hyv_2": (
            f"[Team Huddle — Step 2/3 | Review & Pushback]\n\n"
            f"Mohamed's topic:\n{clean_topic}\n\n"
            f"--- Pally proposed ---\n{trim_for_relay(pally_1, 2000)}\n\n"
            f"Reply in plain English (3-line BRIEF first): check any code/repo/CI facts you can verify, "
            f"point out risks or simpler options, and say where you agree or disagree. "
            f"Do NOT edit files or push yet — your reply goes back to Pally for a short wrap-up."
        ),
        "pally_3": (
            f"[Team Huddle — Step 3/3 | Final Wrap-Up for Mohamed]\n\n"
            f"--- Hyv replied ---\n{trim_for_relay(hyv_2, 2200)}\n\n"
            f"Wrap up the discussion for Mohamed in plain English:\n"
            f"1) 3-line BRIEF: what you both agree on, any remaining trade-off, and your recommended next step (benefit & cost).\n"
            f"2) QUESTION FOR YOU: ask Mohamed to pick or say go.\n"
            f"Do NOT edit files or push yet."
        ),
    }


async def _ask_one_and_wait(client, actor: str, prompt: str, wait_seconds: int) -> tuple[str | None, str]:
    handle, _ = BOT_MAP[actor]
    recent = await client.get_messages(handle, limit=1)
    last_id = recent[0].id if recent else 0
    await client.send_message(handle, prompt[:4000])

    first_seen_at: float | None = None
    deadline = time.monotonic() + max(15, wait_seconds)
    while time.monotonic() < deadline:
        await asyncio.sleep(3)
        msgs = await client.get_messages(handle, min_id=last_id, limit=10)
        incoming = [m for m in reversed(msgs) if not m.out]
        if not incoming:
            continue
        if first_seen_at is None:
            first_seen_at = time.monotonic()
        if time.monotonic() - first_seen_at >= 6 or time.monotonic() >= deadline - 3:
            return format_burst([(m.date.strftime("%H:%M UTC"), m.text or "<media>") for m in incoming])

    msgs = await client.get_messages(handle, min_id=last_id, limit=10)
    incoming = [m for m in reversed(msgs) if not m.out]
    if incoming:
        return format_burst([(m.date.strftime("%H:%M UTC"), m.text or "<media>") for m in incoming])
    return None, ""


async def _run_team_huddle(
    topic: str,
    wait_seconds: int,
    *,
    skip_mia: bool = False,
    sender=tg_send_html,
    ask_fn=None,
    mia_publisher=publish_mia_huddle_via_api,
) -> tuple[int, str]:
    clean_topic = (topic or "").strip()
    if not clean_topic:
        sender([f"<b>{esc(SYS_TAG)}</b>\nUsage: <code>/discuss your topic here</code>"], None)
        return 0, "Empty topic."

    client = None
    if ask_fn is None:
        from telethon import TelegramClient
        from telethon.sessions import StringSession

        api_id = int(os.environ["TG_API_ID"].strip())
        api_hash = os.environ["TG_API_HASH"].strip()
        session_str = os.environ["TG_STRING_SESSION"].strip()
        client = TelegramClient(
            StringSession(session_str),
            api_id,
            api_hash,
            auto_reconnect=False,
            connection_retries=3,
        )
        await client.connect()
        if not await client.is_user_authorized():
            await client.disconnect()
            raise RuntimeError("Spare Telegram session is not authorized")

        async def _real_ask(actor: str, prompt: str, wait_s: int) -> tuple[str | None, str]:
            return await _ask_one_and_wait(client, actor, prompt, wait_s)

        ask_fn = _real_ask

    try:
        # Turn 1: Pally proposes
        p1_prompt = build_huddle_prompts(clean_topic)["pally_1"]
        pally_1, ts1 = await ask_fn("PALLY", p1_prompt, wait_seconds)
        if not pally_1:
            sender(
                [f"<b>{esc(SYS_TAG)}</b>\n⏳ Team Huddle paused: 🟣 #PALLY didn't reply within {wait_seconds}s."],
                {"inline_keyboard": [[{"text": "💬 Check Pally Reply", "callback_data": "cr:PALLY"}]]},
            )
            return 0, "Huddle paused on Turn 1 (Pally timeout)."
        sender(render_folded_html(BOT_MAP["PALLY"][1], pally_1, subtitle=f"Huddle 1/3 · {ts1}" if ts1 else "Huddle 1/3"), None)

        # Turn 2: Hyv reviews & challenges
        h2_prompt = build_huddle_prompts(clean_topic, pally_1=pally_1)["hyv_2"]
        hyv_2, ts2 = await ask_fn("HYV", h2_prompt, wait_seconds)
        if not hyv_2:
            sender(
                [f"<b>{esc(SYS_TAG)}</b>\n⏳ Team Huddle paused after Pally's turn: 🔵 #HYV didn't reply within {wait_seconds}s."],
                {"inline_keyboard": [[{"text": "💬 Check Hyv Reply", "callback_data": "cr:HYV"}]]},
            )
            return 0, "Huddle paused on Turn 2 (Hyv timeout)."
        sender(render_folded_html(BOT_MAP["HYV"][1], hyv_2, subtitle=f"Huddle 2/3 · {ts2}" if ts2 else "Huddle 2/3"), None)

        # Turn 3: Pally final wrap-up (hard cap = 3 turns, never loops)
        p3_prompt = build_huddle_prompts(clean_topic, pally_1=pally_1, hyv_2=hyv_2)["pally_3"]
        pally_3, ts3 = await ask_fn("PALLY", p3_prompt, wait_seconds)
        if pally_3:
            sender(
                render_folded_html(BOT_MAP["PALLY"][1], pally_3, subtitle=f"Huddle 3/3 · Wrap-up" + (f" · {ts3}" if ts3 else "")),
                None,
            )
        else:
            sender(
                [f"<b>{esc(SYS_TAG)}</b>\n⏳ 🟣 #PALLY's wrap-up is still thinking — tap below in a minute:"],
                {"inline_keyboard": [[{"text": "💬 Check Pally Reply", "callback_data": "cr:PALLY"}]]},
            )

        # Optional Step 4: Drop recap into CHAT-MIA.md so Mia can weigh in on her next check
        if not skip_mia:
            ok, detail = mia_publisher(clean_topic, pally_1, hyv_2, pally_3)
            if ok:
                sender(
                    [f"<b>{esc(SYS_TAG)}</b> · ✅ Huddle done — both views queued for 🟡 #MIA (<code>CHAT-MIA.md</code>)."],
                    None,
                )
            else:
                sender(
                    [f"<b>{esc(SYS_TAG)}</b> · ✅ Huddle done (couldn't queue 🟡 #MIA: <code>{esc(detail)}</code>)."],
                    None,
                )
        return 0, "Completed Team Huddle."
    finally:
        if client is not None:
            await client.disconnect()


async def _run_telethon_send(
    targets: list[str],
    message: str,
    voice_file_id: str,
    wait_seconds: int,
    sender=tg_send_html,
) -> None:
    from telethon import TelegramClient
    from telethon.sessions import StringSession

    api_id = int(os.environ["TG_API_ID"].strip())
    api_hash = os.environ["TG_API_HASH"].strip()
    session_str = os.environ["TG_STRING_SESSION"].strip()

    with tempfile.TemporaryDirectory() as td:
        voice_path = download_telegram_voice(voice_file_id, Path(td)) if voice_file_id.strip() else None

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

            last_ids: dict[str, int] = {}
            for actor in targets:
                handle, _ = BOT_MAP[actor]
                recent = await client.get_messages(handle, limit=1)
                last_ids[actor] = recent[0].id if recent else 0
                if voice_path is not None:
                    await client.send_file(handle, str(voice_path), voice_note=True)
                else:
                    await client.send_message(handle, message[:4000])

            if wait_seconds <= 0:
                return

            pending = set(targets)
            first_seen_at: dict[str, float] = {}
            deadline = time.monotonic() + wait_seconds

            while pending and time.monotonic() < deadline:
                await asyncio.sleep(3)
                for actor in list(pending):
                    handle, tag = BOT_MAP[actor]
                    msgs = await client.get_messages(handle, min_id=last_ids[actor], limit=10)
                    incoming = [m for m in reversed(msgs) if not m.out]
                    if not incoming:
                        continue
                    if actor not in first_seen_at:
                        first_seen_at[actor] = time.monotonic()
                    if time.monotonic() - first_seen_at[actor] >= 6 or time.monotonic() >= deadline - 3:
                        body, ts = format_burst([(m.date.strftime("%H:%M UTC"), m.text or "<media>") for m in incoming])
                        sender(render_folded_html(tag, body, subtitle=ts), None)
                        pending.remove(actor)

            for actor in list(pending):
                handle, tag = BOT_MAP[actor]
                msgs = await client.get_messages(handle, min_id=last_ids[actor], limit=10)
                incoming = [m for m in reversed(msgs) if not m.out]
                if incoming:
                    body, ts = format_burst([(m.date.strftime("%H:%M UTC"), m.text or "<media>") for m in incoming])
                    sender(render_folded_html(tag, body, subtitle=ts), None)
                    pending.remove(actor)

            if pending:
                names = ", ".join(sorted(pending))
                buttons = [
                    {"text": f"💬 Check {'Pally' if a == 'PALLY' else 'Hyv'} Reply", "callback_data": f"cr:{a}"}
                    for a in sorted(pending)
                ]
                sender(
                    [f"<b>{esc(SYS_TAG)}</b>\n⏳ {esc(names)} is still thinking after {wait_seconds}s — tap below in a minute:"],
                    {"inline_keyboard": [buttons]},
                )
        finally:
            await client.disconnect()


async def _run_telethon_fetch(actor: str, count: int, sender=tg_send_html) -> None:
    from telethon import TelegramClient
    from telethon.sessions import StringSession

    api_id = int(os.environ["TG_API_ID"].strip())
    api_hash = os.environ["TG_API_HASH"].strip()
    session_str = os.environ["TG_STRING_SESSION"].strip()
    handle, tag = BOT_MAP[actor]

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
        msgs = await client.get_messages(handle, limit=max(10, count * 3))
        incoming = [m for m in msgs if not m.out][:count]
        incoming.reverse()
        if not incoming:
            sender([f"<b>{esc(SYS_TAG)}</b>\nNo recent replies found from <code>{esc(handle)}</code>."], None)
            return
        body, ts = format_burst([(m.date.strftime("%H:%M UTC"), m.text or "<media>") for m in incoming])
        sender(render_folded_html(tag, body, subtitle=ts), None)
    finally:
        await client.disconnect()


def main() -> int:
    parser = argparse.ArgumentParser(description="Command Center direct agent chat, voice relay & Team Huddle (v5).")
    sub = parser.add_subparsers(dest="mode", required=True)

    p_send = sub.add_parser("send")
    p_send.add_argument("--target", required=True, choices=["PALLY", "HYV", "ALL", "HUDDLE"])
    p_send.add_argument("--message", default="")
    p_send.add_argument("--voice-file-id", default="")
    p_send.add_argument("--wait-seconds", type=int, default=120)

    p_discuss = sub.add_parser("discuss")
    p_discuss.add_argument("--topic", required=True)
    p_discuss.add_argument("--wait-seconds", type=int, default=120)
    p_discuss.add_argument("--skip-mia", action="store_true")

    p_fetch = sub.add_parser("fetch")
    p_fetch.add_argument("--target", required=True, choices=["PALLY", "HYV"])
    p_fetch.add_argument("--count", type=int, default=3)

    p_mia = sub.add_parser("mia-reply")
    p_mia.add_argument("--file", default="CHAT-MIA.md")

    args = parser.parse_args()
    try:
        if args.mode == "discuss":
            code, msg = asyncio.run(_run_team_huddle(args.topic, args.wait_seconds, skip_mia=args.skip_mia))
            print(msg)
            return code
        if args.mode == "send":
            if args.target == "HUDDLE":
                code, msg = asyncio.run(_run_team_huddle(args.message, args.wait_seconds))
                print(msg)
                return code
            targets = ["PALLY", "HYV"] if args.target == "ALL" else [args.target]
            asyncio.run(_run_telethon_send(targets, args.message, args.voice_file_id, args.wait_seconds))
            print(f"Completed send to {targets}.")
            return 0
        if args.mode == "fetch":
            asyncio.run(_run_telethon_fetch(args.target, args.count))
            print(f"Completed fetch from {args.target}.")
            return 0
        if args.mode == "mia-reply":
            code, msg = handle_mia_chat_file(Path(args.file))
            print(msg)
            return code
    except Exception as exc:
        err = f"<b>{esc(SYS_TAG)}</b>\n⚠️ Agent relay failed (<code>{esc(type(exc).__name__)}</code>: {esc(str(exc))})."
        try:
            tg_send_html([err], None)
        except Exception:
            pass
        print(err, file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
