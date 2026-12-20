#!/usr/bin/env python3
"""Direct chat, voice-note, & reply relay — v4 Clean HTML + Auto-Folded Details Edition.

- Formats every agent reply in clean Telegram HTML (<b>🟣 #PALLY</b>, <b>🔵 #HYV</b>, <b>🟡 #MIA</b>)
- Automatically folds long 'Details' sections (or long messages > 6 lines) into <blockquote expandable>
- Whisper-clean agent bubbles: zero clutter buttons under normal replies (buttons only on timeout!)
"""

from __future__ import annotations

import argparse
import asyncio
import html
import json
import os
import re
import sys
import tempfile
import time
import urllib.request
from pathlib import Path

BOT_MAP = {
    "PALLY": ("@PallyAI_bot", "🟣 #PALLY"),
    "HYV": ("@usehyvbot", "🔵 #HYV"),
}
MIA_TAG = "🟡 #MIA"
SYS_TAG = "⚙️ #SYSTEM"

DETAILS_SPLIT_RE = re.compile(r"\n+(?=(?:#+\s*)?details\b[:.\s]*)", re.I)


def esc(s: str) -> str:
    return html.escape(s or "", quote=False)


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
        # Rare single-paragraph long block: chunk safely
        return _chunk_plain_html(header, body)

    first_budget = 3850 - len(header) - len(head_html) - len("\n\n<blockquote expandable></blockquote>")
    if first_budget < 200:
        # Head itself is huge; chunk head then fold tail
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
        # Find safe cut point on raw text so escaped output fits limit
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
    # Whisper-clean: zero clutter buttons under normal Mia reply!
    sender(msgs, None)
    return 0, "Forwarded Mia reply to owner."


def format_burst(messages: list[tuple[str, str]]) -> tuple[str, str]:
    last_ts = messages[-1][0] if messages else ""
    combined = "\n\n".join((body or "<media>").strip() for _, body in messages)
    return combined, last_ts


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
                    await client.send_message(handle, message)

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
    parser = argparse.ArgumentParser(description="Command Center direct agent chat & voice relay (v4 HTML).")
    sub = parser.add_subparsers(dest="mode", required=True)

    p_send = sub.add_parser("send")
    p_send.add_argument("--target", required=True, choices=["PALLY", "HYV", "ALL"])
    p_send.add_argument("--message", default="")
    p_send.add_argument("--voice-file-id", default="")
    p_send.add_argument("--wait-seconds", type=int, default=120)

    p_fetch = sub.add_parser("fetch")
    p_fetch.add_argument("--target", required=True, choices=["PALLY", "HYV"])
    p_fetch.add_argument("--count", type=int, default=3)

    p_mia = sub.add_parser("mia-reply")
    p_mia.add_argument("--file", default="CHAT-MIA.md")

    args = parser.parse_args()
    try:
        if args.mode == "send":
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
