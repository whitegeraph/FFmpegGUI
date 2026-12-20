#!/usr/bin/env python3
"""Direct chat, voice/photo/media relay, Team Huddle, & Telethon health check — v8.

Upgrades in v8:
- Runs exclusively from protected branch `linux-desktop` inside environment `bot-prod`.
- Removed dead FFmpegGUI/CHAT-MIA.md code (Mia chat lives exclusively in isolated owner-chat).
- Team Huddle 3/3 Wrap-Up now shows both [🚀 Start Task from Huddle] AND 1-tap [🟡 Ask Mia]
  (handled directly by the Cloudflare Worker into private whitegeraph/owner-chat).
- Registers timed-out direct chats in `.github/state/tg-seen.json` (`PENDING`) so the 5-min
  watcher automatically catches and forwards late answers even without `QUESTION FOR YOU:`.
- Attaches 1-tap A/B/C/D answer buttons whenever a direct reply contains structured choices.
"""

from __future__ import annotations

import argparse
import asyncio
import html
import json
import mimetypes
import os
import re
import sys
import tempfile
import time
import urllib.request
import uuid
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import inbox_dispatch as disp

BOT_MAP = {
    "PALLY": ("@PallyAI_bot", "🟣 #PALLY"),
    "HYV": ("@usehyvbot", "🔵 #HYV"),
}
SYS_TAG = "⚙️ #SYSTEM"
IMAGE_EXTS = {".jpg", ".jpeg", ".png", ".webp"}
DETAILS_SPLIT_RE = re.compile(r"\n+(?=(?:#+\s*)?details\b[:.\s]*)", re.I)


def esc(s: str) -> str:
    return html.escape(s or "", quote=False)


def trim_for_relay(text: str, max_chars: int = 2400) -> str:
    clean = (text or "").strip()
    if len(clean) <= max_chars:
        return clean
    return clean[: max_chars - 16].rstrip() + "\n…[truncated]"


def split_brief_and_details(body: str) -> tuple[str, str]:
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
    silent: bool = False,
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
            "disable_notification": bool(silent),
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


def _encode_multipart(fields: list[tuple[str, str]], file_part: tuple[str, str, str, bytes]) -> tuple[bytes, str]:
    boundary = f"----tgMedia{uuid.uuid4().hex}"
    chunks: list[bytes] = []
    for name, val in fields:
        chunks.append(f"--{boundary}\r\n".encode())
        chunks.append(f'Content-Disposition: form-data; name="{name}"\r\n\r\n'.encode())
        chunks.append(val.encode("utf-8"))
        chunks.append(b"\r\n")
    fname_field, filename, ctype, data = file_part
    chunks.append(f"--{boundary}\r\n".encode())
    chunks.append(f'Content-Disposition: form-data; name="{fname_field}"; filename="{filename}"\r\n'.encode())
    chunks.append(f"Content-Type: {ctype}\r\n\r\n".encode())
    chunks.append(data)
    chunks.append(f"\r\n--{boundary}--\r\n".encode())
    return b"".join(chunks), f"multipart/form-data; boundary={boundary}"


def tg_send_media(
    media_path: Path,
    *,
    is_photo: bool,
    caption_html: str = "",
    bot_token: str | None = None,
    chat_id: str | None = None,
) -> None:
    token = (bot_token or os.environ.get("TG_ALERT_BOT_TOKEN", "")).strip()
    cid = (chat_id or os.environ.get("TG_OWNER_CHAT_ID", "")).strip()
    if not token or not cid:
        raise RuntimeError("Missing TG_ALERT_BOT_TOKEN or TG_OWNER_CHAT_ID")

    data = media_path.read_bytes()
    size_mb = len(data) / (1024 * 1024)
    if size_mb > 48:
        tg_send_html([f"{caption_html}\n<i>(Attachment {esc(media_path.name)} is {size_mb:.1f} MB — too large to forward)</i>"], None, token, cid)
        return

    use_photo = is_photo and size_mb <= 9.5 and media_path.suffix.lower() in IMAGE_EXTS
    method = "sendPhoto" if use_photo else "sendDocument"
    field = "photo" if use_photo else "document"
    ctype = mimetypes.guess_type(media_path.name)[0] or "application/octet-stream"

    fields = [("chat_id", cid)]
    if caption_html:
        fields.append(("caption", caption_html[:1000]))
        fields.append(("parse_mode", "HTML"))

    body, content_type = _encode_multipart(fields, (field, media_path.name, ctype, data))
    req = urllib.request.Request(
        f"https://api.telegram.org/bot{token}/{method}",
        data=body,
        headers={"Content-Type": content_type},
        method="POST",
    )
    with urllib.request.urlopen(req, timeout=45) as resp:
        res = json.loads(resp.read().decode("utf-8"))
        if not res.get("ok"):
            raise RuntimeError(f"Telegram {method} error: {res}")


def download_telegram_file(
    file_id: str,
    dest_dir: Path,
    default_name: str = "media.bin",
    preferred_name: str = "",
    bot_token: str | None = None,
) -> Path:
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
    safe_pref = re.sub(r"[^A-Za-z0-9._-]+", "_", Path(preferred_name).name).strip("._") if preferred_name else ""
    out_name = safe_pref or Path(remote_path).name or default_name
    out_path = dest_dir / out_name
    with urllib.request.urlopen(f"https://api.telegram.org/file/bot{token}/{remote_path}", timeout=30) as dl:
        out_path.write_bytes(dl.read())
    return out_path


def parse_media_spec(voice_file_id: str, photo_file_id: str = "") -> tuple[str, str, str]:
    """Return (kind, file_id, preferred_name) where kind is 'photo', 'doc', 'voice', or ''."""
    p = (photo_file_id or "").strip()
    if p:
        return "photo", p, ""
    v = (voice_file_id or "").strip()
    if not v:
        return "", "", ""
    if v.startswith("photo:"):
        return "photo", v[6:].strip(), ""
    if v.startswith("doc:"):
        rest = v[4:].strip()
        if "|" in rest:
            fid, fname = rest.split("|", 1)
            return "doc", fid.strip(), fname.strip()
        return "doc", rest, ""
    return "voice", v, ""


def format_burst(messages: list[tuple[str, str]]) -> tuple[str, str]:
    last_ts = messages[-1][0] if messages else ""
    text_parts = [body.strip() for _, body in messages if body and body.strip()]
    return "\n\n".join(text_parts), last_ts


def _direct_reply_markup(actor: str, body: str) -> dict | None:
    if actor not in BOT_TARGETS:
        return None
    q_lines = disp.extract_question_section(body)
    choices = disp.extract_option_choices(q_lines if q_lines else (body or "").splitlines())
    if not choices:
        return None
    return {"inline_keyboard": [[{"text": f"👉 {k}", "callback_data": f"qans:{actor}:{k}"} for k in choices]]}


async def _deliver_incoming_burst(
    client,
    tag: str,
    incoming: list,
    *,
    actor: str = "",
    subtitle_prefix: str = "",
    reply_markup: dict | None = None,
    sender=tg_send_html,
    media_sender=tg_send_media,
) -> tuple[str, str]:
    """Forward both text and real media attachments (photos/docs) from Telethon messages."""
    text_items: list[tuple[str, str]] = []
    media_msgs = []
    last_ts = ""
    for m in incoming:
        ts = m.date.strftime("%H:%M UTC") if getattr(m, "date", None) else ""
        if ts:
            last_ts = ts
        txt = (getattr(m, "text", None) or "").strip()
        if txt:
            text_items.append((ts, txt))
        if getattr(m, "photo", None) or getattr(m, "document", None):
            media_msgs.append((m, ts))

    body, ts_text = format_burst(text_items)
    ts_final = ts_text or last_ts
    sub = f"{subtitle_prefix} · {ts_final}".strip(" ·") if subtitle_prefix else ts_final

    final_markup = reply_markup if reply_markup is not None else (_direct_reply_markup(actor, body) if body and actor else None)
    if body:
        sender(render_folded_html(tag, body, subtitle=sub), final_markup)
    elif not media_msgs:
        sender(render_folded_html(tag, "(empty reply)", subtitle=sub), final_markup)

    if media_msgs:
        with tempfile.TemporaryDirectory() as td:
            for idx, (m, mts) in enumerate(media_msgs):
                try:
                    downloaded = await client.download_media(m, file=td)
                    if downloaded and Path(downloaded).is_file():
                        p = Path(downloaded)
                        cap = f"<b>{esc(tag)}</b>" + (f" · <i>{esc(mts)}</i>" if mts else "")
                        media_sender(p, is_photo=bool(getattr(m, "photo", None)), caption_html=cap)
                except Exception as exc:
                    sender([f"<b>{esc(SYS_TAG)}</b>\n⚠️ Could not forward media attachment #{idx + 1} from {esc(tag)}: <code>{esc(str(exc))}</code>"], None)

    return body or "(sent media attachment)", ts_final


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


def build_huddle_wrapup_markup() -> dict:
    return {
        "inline_keyboard": [
            [
                {"text": "🚀 Start Task from Huddle", "callback_data": "huddle:task"},
                {"text": "🟡 Ask Mia", "callback_data": "huddle:mia"},
            ]
        ]
    }


async def _ask_one_and_wait(client, actor: str, prompt: str, wait_seconds: int) -> tuple[str | None, str, int]:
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
            body, ts = format_burst([(m.date.strftime("%H:%M UTC"), m.text or "") for m in incoming])
            return body or "(media)", ts, incoming[-1].id

    msgs = await client.get_messages(handle, min_id=last_id, limit=10)
    incoming = [m for m in reversed(msgs) if not m.out]
    if incoming:
        body, ts = format_burst([(m.date.strftime("%H:%M UTC"), m.text or "") for m in incoming])
        return body or "(media)", ts, incoming[-1].id
    return None, "", 0


def _update_seen_state(cursor_updates=None, pending_set=None, pending_clear=None) -> None:
    if not os.environ.get("GITHUB_TOKEN"):
        return
    try:
        import tg_question_watch

        tg_question_watch.update_seen_state_via_api(
            cursor_updates=cursor_updates,
            pending_set=pending_set,
            pending_clear=pending_clear,
        )
    except Exception:
        pass


async def _run_team_huddle(
    topic: str,
    wait_seconds: int,
    *,
    sender=tg_send_html,
    ask_fn=None,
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

        async def _real_ask(actor: str, prompt: str, wait_s: int):
            return await _ask_one_and_wait(client, actor, prompt, wait_s)

        ask_fn = _real_ask

    seen_ids: dict[str, int] = {}
    try:
        p1_prompt = build_huddle_prompts(clean_topic)["pally_1"]
        r1 = await ask_fn("PALLY", p1_prompt, wait_seconds)
        pally_1, ts1 = r1[0], r1[1]
        if len(r1) > 2 and r1[2]:
            seen_ids["PALLY"] = r1[2]
        if not pally_1:
            _update_seen_state(pending_set={"PALLY": int(time.time())})
            sender(
                [f"<b>{esc(SYS_TAG)}</b>\n⏳ Team Huddle paused: 🟣 #PALLY didn't reply within {wait_seconds}s (I'll auto-forward when ready)."],
                {"inline_keyboard": [[{"text": "💬 Check Pally Reply", "callback_data": "cr:PALLY"}]]},
            )
            return 0, "Huddle paused on Turn 1 (Pally timeout)."
        sender(render_folded_html(BOT_MAP["PALLY"][1], pally_1, subtitle=f"Huddle 1/3 · {ts1}" if ts1 else "Huddle 1/3"), None)

        h2_prompt = build_huddle_prompts(clean_topic, pally_1=pally_1)["hyv_2"]
        r2 = await ask_fn("HYV", h2_prompt, wait_seconds)
        hyv_2, ts2 = r2[0], r2[1]
        if len(r2) > 2 and r2[2]:
            seen_ids["HYV"] = r2[2]
        if not hyv_2:
            _update_seen_state(cursor_updates=seen_ids, pending_set={"HYV": int(time.time())})
            sender(
                [f"<b>{esc(SYS_TAG)}</b>\n⏳ Team Huddle paused after Pally's turn: 🔵 #HYV didn't reply within {wait_seconds}s (I'll auto-forward when ready)."],
                {"inline_keyboard": [[{"text": "💬 Check Hyv Reply", "callback_data": "cr:HYV"}]]},
            )
            return 0, "Huddle paused on Turn 2 (Hyv timeout)."
        sender(render_folded_html(BOT_MAP["HYV"][1], hyv_2, subtitle=f"Huddle 2/3 · {ts2}" if ts2 else "Huddle 2/3"), None)

        p3_prompt = build_huddle_prompts(clean_topic, pally_1=pally_1, hyv_2=hyv_2)["pally_3"]
        r3 = await ask_fn("PALLY", p3_prompt, wait_seconds)
        pally_3, ts3 = r3[0], r3[1]
        if len(r3) > 2 and r3[2]:
            seen_ids["PALLY"] = r3[2]
        if pally_3:
            _update_seen_state(cursor_updates=seen_ids, pending_clear=["PALLY", "HYV"])
            sender(
                render_folded_html(BOT_MAP["PALLY"][1], pally_3, subtitle="Huddle 3/3 · Wrap-up" + (f" · {ts3}" if ts3 else "")),
                build_huddle_wrapup_markup(),
            )
        else:
            _update_seen_state(cursor_updates=seen_ids, pending_set={"PALLY": int(time.time())})
            sender(
                [f"<b>{esc(SYS_TAG)}</b>\n⏳ 🟣 #PALLY's wrap-up is still thinking — I'll forward it automatically when ready:"],
                {"inline_keyboard": [[{"text": "💬 Check Pally Reply", "callback_data": "cr:PALLY"}]]},
            )
        return 0, "Completed Team Huddle."
    finally:
        if client is not None:
            await client.disconnect()


async def _run_telethon_health(sender=tg_send_html) -> int:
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
    try:
        if not await client.is_user_authorized():
            sender([f"<b>{esc(SYS_TAG)} — 🩺 Telethon Session</b>\n❌ Spare Telegram session is NOT authorized (needs re-login)."], None)
            return 1
        me = await client.get_me()
        label = getattr(me, "username", None) or getattr(me, "first_name", None) or "authorized"
        sender([f"<b>{esc(SYS_TAG)} — 🩺 Telethon Session</b>\n✅ Spare Telegram account connected (<code>{esc(str(label))}</code>)."], None)
        return 0
    finally:
        await client.disconnect()


async def _run_telethon_send(
    targets: list[str],
    message: str,
    voice_file_id: str,
    photo_file_id: str,
    wait_seconds: int,
    sender=tg_send_html,
    media_sender=tg_send_media,
) -> None:
    from telethon import TelegramClient
    from telethon.sessions import StringSession

    api_id = int(os.environ["TG_API_ID"].strip())
    api_hash = os.environ["TG_API_HASH"].strip()
    session_str = os.environ["TG_STRING_SESSION"].strip()
    media_kind, media_fid, media_name = parse_media_spec(voice_file_id, photo_file_id)

    with tempfile.TemporaryDirectory() as td:
        media_path: Path | None = None
        if media_kind == "voice" and media_fid:
            media_path = download_telegram_file(media_fid, Path(td), default_name="voice.ogg")
        elif media_kind == "photo" and media_fid:
            media_path = download_telegram_file(media_fid, Path(td), default_name="screenshot.jpg")
        elif media_kind == "doc" and media_fid:
            media_path = download_telegram_file(media_fid, Path(td), default_name="document.bin", preferred_name=media_name)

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
                if media_path is not None and media_kind == "voice":
                    await client.send_file(handle, str(media_path), voice_note=True)
                elif media_path is not None and media_kind in ("photo", "doc"):
                    cap = (message or "").strip()
                    force_doc = media_kind == "doc"
                    if len(cap) <= 1000:
                        await client.send_file(handle, str(media_path), caption=cap or None, force_document=force_doc)
                    else:
                        await client.send_file(handle, str(media_path), force_document=force_doc)
                        await client.send_message(handle, cap[:4000])
                else:
                    await client.send_message(handle, message[:4000])

            if wait_seconds <= 0:
                return

            pending = set(targets)
            first_seen_at: dict[str, float] = {}
            deadline = time.monotonic() + wait_seconds
            delivered_ids: dict[str, int] = {}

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
                        await _deliver_incoming_burst(client, tag, incoming, actor=actor, sender=sender, media_sender=media_sender)
                        delivered_ids[actor] = incoming[-1].id
                        pending.remove(actor)

            for actor in list(pending):
                handle, tag = BOT_MAP[actor]
                msgs = await client.get_messages(handle, min_id=last_ids[actor], limit=10)
                incoming = [m for m in reversed(msgs) if not m.out]
                if incoming:
                    await _deliver_incoming_burst(client, tag, incoming, actor=actor, sender=sender, media_sender=media_sender)
                    delivered_ids[actor] = incoming[-1].id
                    pending.remove(actor)

            now_int = int(time.time())
            cursor_seed = {**last_ids, **delivered_ids}
            _update_seen_state(
                cursor_updates=cursor_seed if cursor_seed else None,
                pending_set={a: now_int for a in pending} if pending else None,
                pending_clear=list(delivered_ids.keys()) if delivered_ids else None,
            )

            if pending:
                names = ", ".join(sorted(pending))
                buttons = [
                    {"text": f"💬 Check {'Pally' if a == 'PALLY' else 'Hyv'} Reply", "callback_data": f"cr:{a}"}
                    for a in sorted(pending)
                ]
                sender(
                    [f"<b>{esc(SYS_TAG)}</b>\n⏳ {esc(names)} is still thinking after {wait_seconds}s — I'll auto-forward when ready (or tap below):"],
                    {"inline_keyboard": [buttons]},
                )
        finally:
            await client.disconnect()


async def _run_telethon_fetch(actor: str, count: int, sender=tg_send_html, media_sender=tg_send_media) -> None:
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
        await _deliver_incoming_burst(client, tag, incoming, actor=actor, sender=sender, media_sender=media_sender)
        _update_seen_state(cursor_updates={actor: incoming[-1].id}, pending_clear=[actor])
    finally:
        await client.disconnect()


def main() -> int:
    parser = argparse.ArgumentParser(description="Command Center direct chat, media relay, Team Huddle & health check (v8).")
    sub = parser.add_subparsers(dest="mode", required=True)

    p_send = sub.add_parser("send")
    p_send.add_argument("--target", required=True, choices=["PALLY", "HYV", "ALL", "HUDDLE", "HEALTH"])
    p_send.add_argument("--message", default="")
    p_send.add_argument("--voice-file-id", default="")
    p_send.add_argument("--photo-file-id", default="")
    p_send.add_argument("--wait-seconds", type=int, default=120)

    p_discuss = sub.add_parser("discuss")
    p_discuss.add_argument("--topic", required=True)
    p_discuss.add_argument("--wait-seconds", type=int, default=120)

    sub.add_parser("health")

    p_fetch = sub.add_parser("fetch")
    p_fetch.add_argument("--target", required=True, choices=["PALLY", "HYV"])
    p_fetch.add_argument("--count", type=int, default=3)

    args = parser.parse_args()
    try:
        if args.mode == "health":
            return asyncio.run(_run_telethon_health())
        if args.mode == "discuss":
            code, msg = asyncio.run(_run_team_huddle(args.topic, args.wait_seconds))
            print(msg)
            return code
        if args.mode == "send":
            if args.target == "HEALTH":
                return asyncio.run(_run_telethon_health())
            if args.target == "HUDDLE":
                code, msg = asyncio.run(_run_team_huddle(args.message, args.wait_seconds))
                print(msg)
                return code
            targets = ["PALLY", "HYV"] if args.target == "ALL" else [args.target]
            asyncio.run(_run_telethon_send(targets, args.message, args.voice_file_id, args.photo_file_id, args.wait_seconds))
            print(f"Completed send to {targets}.")
            return 0
        if args.mode == "fetch":
            asyncio.run(_run_telethon_fetch(args.target, args.count))
            print(f"Completed fetch from {args.target}.")
            return 0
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
