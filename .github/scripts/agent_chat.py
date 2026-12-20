#!/usr/bin/env python3
"""Direct chat, voice-note, & reply relay between Command Center bot and Pally / Hyv / Mia."""

from __future__ import annotations

import argparse
import asyncio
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


def tg_send(
    text: str,
    reply_markup: dict | None = None,
    bot_token: str | None = None,
    chat_id: str | None = None,
) -> None:
    token = (bot_token or os.environ.get("TG_ALERT_BOT_TOKEN", "")).strip()
    cid = (chat_id or os.environ.get("TG_OWNER_CHAT_ID", "")).strip()
    if not token or not cid:
        raise RuntimeError("Missing TG_ALERT_BOT_TOKEN or TG_OWNER_CHAT_ID")

    chunks = split_tagged_message(text, max_len=3900)
    for idx, chunk in enumerate(chunks):
        payload: dict = {
            "chat_id": cid,
            "text": chunk,
            "disable_web_page_preview": True,
        }
        if reply_markup and idx == len(chunks) - 1:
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


def split_tagged_message(text: str, max_len: int = 3900) -> list[str]:
    if len(text) <= max_len:
        return [text]
    first_nl = text.find("\n")
    tag_line = text[:first_nl].strip() if first_nl != -1 else ""
    body = text[first_nl + 1 :] if first_nl != -1 else text
    is_tagged = tag_line.startswith(("🟣", "🔵", "🟡", "⚙️"))
    prefix = f"{tag_line} (cont.)\n" if is_tagged else ""
    first_prefix = f"{tag_line}\n" if is_tagged else ""

    chunks: list[str] = []
    remaining = body
    first = True
    while remaining:
        p = first_prefix if first else prefix
        budget = max_len - len(p)
        if len(remaining) <= budget:
            chunks.append(p + remaining)
            break
        cut = remaining.rfind("\n", 0, budget)
        if cut < budget // 2:
            cut = budget
        chunks.append(p + remaining[:cut])
        remaining = remaining[cut:].lstrip("\n")
        first = False
    return chunks


def format_agent_reply(actor: str, messages: list[tuple[str, str]]) -> str:
    _, tag = BOT_MAP[actor]
    blocks = []
    for ts, body in messages:
        clean = (body or "<non-text message>").strip()
        blocks.append(f"[{ts}] {clean}" if ts else clean)
    return f"{tag}\n" + "\n\n---\n\n".join(blocks)


def reply_keyboard(actor: str) -> dict:
    label = "Pally" if actor == "PALLY" else "Hyv"
    return {
        "inline_keyboard": [
            [
                {"text": f"💬 Check More from {label}", "callback_data": f"cr:{actor}"},
                {"text": "🏠 Menu", "callback_data": "act:menu"},
            ]
        ]
    }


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


def handle_mia_chat_file(chat_path: Path, sender=tg_send) -> tuple[int, str]:
    if not chat_path.exists():
        return 0, f"{chat_path} not found; skipping."
    parsed = parse_mia_chat(chat_path.read_text(encoding="utf-8"))
    status = parsed.get("STATUS", "").upper()
    if status != "REPLIED_BY_MIA":
        return 0, f"CHAT-MIA.md status is '{status}' (not REPLIED_BY_MIA); skipping."
    body = parsed.get("BODY", "").strip()
    if not body:
        return 0, "CHAT-MIA.md reply body is empty; skipping."

    msg_id = parsed.get("MSG_ID", "")
    header_meta = f" ({msg_id})" if msg_id else ""
    out = f"{MIA_TAG}{header_meta}\n{body}"
    kb = {"inline_keyboard": [[{"text": "📊 Status", "callback_data": "act:status"}, {"text": "🏠 Menu", "callback_data": "act:menu"}]]}
    sender(out, kb)
    return 0, f"Forwarded Mia reply ({msg_id}) to owner."


async def _run_telethon_send(
    targets: list[str],
    message: str,
    voice_file_id: str,
    wait_seconds: int,
    sender=tg_send,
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
                    handle, _ = BOT_MAP[actor]
                    msgs = await client.get_messages(handle, min_id=last_ids[actor], limit=10)
                    incoming = [m for m in reversed(msgs) if not m.out]
                    if not incoming:
                        continue
                    if actor not in first_seen_at:
                        first_seen_at[actor] = time.monotonic()
                    if time.monotonic() - first_seen_at[actor] >= 6 or time.monotonic() >= deadline - 3:
                        formatted = [(m.date.strftime("%H:%M UTC"), m.text or "<media>") for m in incoming]
                        sender(format_agent_reply(actor, formatted), reply_keyboard(actor))
                        pending.remove(actor)

            for actor in list(pending):
                handle, _ = BOT_MAP[actor]
                msgs = await client.get_messages(handle, min_id=last_ids[actor], limit=10)
                incoming = [m for m in reversed(msgs) if not m.out]
                if incoming:
                    formatted = [(m.date.strftime("%H:%M UTC"), m.text or "<media>") for m in incoming]
                    sender(format_agent_reply(actor, formatted), reply_keyboard(actor))
                    pending.remove(actor)

            if pending:
                names = ", ".join(sorted(pending))
                buttons = [
                    {"text": f"💬 Check {'Pally' if a == 'PALLY' else 'Hyv'} Reply", "callback_data": f"cr:{a}"}
                    for a in sorted(pending)
                ]
                sender(
                    f"{SYS_TAG}\n⏳ {names} is still thinking after {wait_seconds}s. Tap below in a minute to pull the reply:",
                    {"inline_keyboard": [buttons]},
                )
        finally:
            await client.disconnect()


async def _run_telethon_fetch(actor: str, count: int, sender=tg_send) -> None:
    from telethon import TelegramClient
    from telethon.sessions import StringSession

    api_id = int(os.environ["TG_API_ID"].strip())
    api_hash = os.environ["TG_API_HASH"].strip()
    session_str = os.environ["TG_STRING_SESSION"].strip()
    handle, _ = BOT_MAP[actor]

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
            sender(f"{SYS_TAG}\nNo recent replies found from {handle}.", None)
            return
        formatted = [(m.date.strftime("%H:%M UTC"), m.text or "<media>") for m in incoming]
        sender(format_agent_reply(actor, formatted), reply_keyboard(actor))
    finally:
        await client.disconnect()


def main() -> int:
    parser = argparse.ArgumentParser(description="Command Center direct agent chat & voice relay.")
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
        err = f"{SYS_TAG}\n⚠️ Agent relay failed ({type(exc).__name__}: {exc})."
        try:
            tg_send(err, None)
        except Exception:
            pass
        print(err, file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
