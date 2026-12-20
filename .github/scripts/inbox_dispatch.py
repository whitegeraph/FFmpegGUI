#!/usr/bin/env python3
"""Dispatch agent-inbox handoffs from protected linux-desktop to Telegram (v8).

Security & Reliability:
- Runs strictly from protected branch `linux-desktop` inside GitHub Environment `bot-prod`.
- Reads `INBOX.md` and git history from a data-only checkout (`inbox-data/INBOX.md`); never
  executes code from `agent-inbox`.
- Supports 1-tap A/B/C/D (or 1/2/3/4) option buttons on `NEXT: OWNER` alerts AND on urgent
  `QUESTION FOR YOU:` forwards from Pally & Hyv.
- Keeps urgent owner alerts loud 24/7 (`disable_notification: false`).
"""

from __future__ import annotations

import argparse
import asyncio
import html
import json
import os
import re
import subprocess
import sys
import time
import urllib.request
from dataclasses import dataclass
from pathlib import Path

HEADER_RE = re.compile(r"^([A-Z_]+)\s*:\s*(.*)$")
PR_NUM_RE = re.compile(r"/pull/(\d+)")
DETAILS_SPLIT_RE = re.compile(r"\n+(?=(?:#+\s*)?details\b[:.\s(]*)", re.I)
QUESTION_LINE_RE = re.compile(
    r"^\s*(?:[-*#>]\s*|[^\w\s]\s*)*[*_`~]*questions?\s+for\s+(?:you|mohamed|owner)[*_`~]*(?:\s*[:\-—–?]+\s*[*_`~]*|\s*$)(.*)$",
    re.I,
)
NONE_ANSWER_RE = re.compile(r"^(?:none|no|n/a|nothing)\b[\s.!—–-]*$", re.I)
APPROVAL_PHRASE_RE = re.compile(
    r"\b(?:approve the card|approval card|need(?:s)? your (?:approval|go|decision|call|input)|waiting (?:on|for) your (?:approval|go|decision|call|input|reply))\b",
    re.I,
)
LETTER_OPT_RE = re.compile(r"^\s*(?:[-*]\s*)?[*_`]*([A-D])\s*[).:\-]\s+\S")
NUMBER_OPT_RE = re.compile(r"^\s*(?:[-*]\s*)?[*_`]*([1-4])\s*[).:\-]\s+\S")

BOT_TARGETS = {
    "PALLY": "@PallyAI_bot",
    "HYV": "@usehyvbot",
}
AGENT_TAGS = {
    "PALLY": "🟣 #PALLY",
    "HYV": "🔵 #HYV",
}
SYS_TAG = "⚙️ #SYSTEM"
DEFAULT_REPO = "whitegeraph/FFmpegGUI"


def esc(s: str) -> str:
    return html.escape(s or "", quote=False)


def extract_option_choices(lines: list[str] | tuple[str, ...]) -> list[str]:
    """Detect sequential A/B/C/D or 1/2/3/4 choices in a QUESTION FOR YOU section."""
    letters: list[str] = []
    numbers: list[str] = []
    for raw in lines:
        s = raw.strip()
        if not s:
            continue
        if re.match(r"^(?:#+\s*)?details\b", s, re.I) or s == "---":
            break
        m_let = LETTER_OPT_RE.match(s)
        if m_let:
            k = m_let.group(1).upper()
            if k not in letters:
                letters.append(k)
            continue
        m_num = NUMBER_OPT_RE.match(s)
        if m_num:
            k = m_num.group(1)
            if k not in numbers:
                numbers.append(k)

    if len(letters) >= 2 and letters[0] == "A":
        expected = ["A", "B", "C", "D"][: len(letters)]
        if letters == expected:
            return letters
    if len(numbers) >= 2 and numbers[0] == "1":
        expected = ["1", "2", "3", "4"][: len(numbers)]
        if numbers == expected:
            return numbers
    return []


def extract_question_section(text: str) -> list[str]:
    """Return lines from the last QUESTION FOR YOU: heading up to Details/next section."""
    lines = (text or "").splitlines()
    last_q = -1
    for i, raw in enumerate(lines):
        if QUESTION_LINE_RE.match(raw):
            last_q = i
    if last_q == -1:
        return []
    out: list[str] = []
    for raw in lines[last_q : last_q + 20]:
        s = raw.strip()
        if not s:
            if len(out) > 1 and extract_option_choices(out):
                break
            continue
        if re.match(r"^(?:#+\s*)?details\b", s, re.I) or s == "---":
            break
        if s.startswith("#") and out:
            break
        if HEADER_RE.match(s) and not QUESTION_LINE_RE.match(s) and out:
            break
        out.append(s)
    return out


def classify_agent_reply(text: str) -> str:
    """Classify an agent reply (single message or multi-message burst):
    - 'question': ANY QUESTION FOR YOU section is non-'none', asks for approval, or presents A/B/1/2 choices.
    - 'routine_done': ALL QUESTION FOR YOU sections explicitly say 'none' (and no approval prompt).
    - 'interim': short progress note with no QUESTION FOR YOU yet -> keep waiting.
    """
    clean = (text or "").strip()
    if not clean:
        return "interim"

    lines = clean.splitlines()
    saw_routine_none = False
    for idx, line in enumerate(lines):
        m = QUESTION_LINE_RE.match(line)
        if not m:
            continue
        ans = m.group(1).strip().strip("*_`~").strip()
        if not ans:
            for nxt in lines[idx + 1 :]:
                s = nxt.strip().strip("*_`~").strip()
                if not s:
                    continue
                if re.match(r"^(?:#+\s*)?(?:details|brief|status)\b", s, re.I) or s == "---":
                    break
                ans = s
                break
        if not ans or NONE_ANSWER_RE.match(ans):
            saw_routine_none = True
            continue
        return "question"

    if APPROVAL_PHRASE_RE.search(clean):
        return "question"
    if saw_routine_none:
        return "routine_done"
    if "?" in clean and extract_option_choices(lines):
        return "question"
    return "interim"


def build_question_markup(actor: str, body: str) -> dict | None:
    """Attach 1-tap A/B/C/D (or 1/2/3/4) quick-answer buttons when choices exist."""
    if actor not in BOT_TARGETS:
        return None
    q_lines = extract_question_section(body)
    choices = extract_option_choices(q_lines if q_lines else (body or "").splitlines())
    rows: list[list[dict[str, str]]] = []
    if choices:
        rows.append([{"text": f"👉 {k}", "callback_data": f"qans:{actor}:{k}"} for k in choices])
    label = "Pally" if actor == "PALLY" else "Hyv"
    rows.append([{"text": f"💬 Reply to {label}", "callback_data": f"ask:{actor}"}])
    return {"inline_keyboard": rows}


def render_question_html(actor: str, body: str, ts: str = "") -> list[str]:
    """Format an agent question cleanly in Telegram HTML with visible choices and folded Details."""
    tag = AGENT_TAGS.get(actor, SYS_TAG)
    sub = f"❓ Question for you · {ts}" if ts else "❓ Question for you"
    header = f"<b>{esc(tag)}</b> · <i>{esc(sub)}</i>"
    clean = (body or "").strip()

    m = DETAILS_SPLIT_RE.search(clean)
    if m:
        head = clean[: m.start()].strip()
        tail = clean[m.start() :].strip()
        if head and tail:
            first = f"{header}\n{esc(head)}\n<blockquote expandable>{esc(tail[:3400])}</blockquote>"
            if len(first) <= 3950:
                return [first]

    full = f"{header}\n{esc(clean)}"
    if len(full) <= 3950:
        return [full]
    return [f"{header}\n{esc(clean[:3800])}\n<i>…(truncated)</i>"]


@dataclass(frozen=True)
class InboxHeader:
    task_id: str = "unknown"
    branch: str = "unknown"
    head_sha: str = "unknown"
    base_sha: str = "unknown"
    next_actor: str = "NONE"
    round_num: str = "0"
    auto_rounds: int = 0
    paused: bool = False
    pr_url: str = ""
    summary_lines: tuple[str, ...] = ()
    question_lines: tuple[str, ...] = ()

    def dedupe_key(self) -> tuple[str, str, str, str, int, bool]:
        return (self.task_id, self.next_actor, self.head_sha, self.round_num, self.auto_rounds, self.paused)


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
        if len(summary) >= 5:
            break

    q_lines = extract_question_section("\n".join(lines[body_start:]))

    auto_raw = fields.get("AUTO_ROUNDS", "0")
    try:
        m_num = re.match(r"^\d+", auto_raw)
        auto_rounds = int(m_num.group(0)) if m_num else 0
    except ValueError:
        auto_rounds = 0

    paused = fields.get("PAUSED", "false").lower() == "true"

    return InboxHeader(
        task_id=fields.get("TASK_ID", "unknown"),
        branch=fields.get("BRANCH", "unknown"),
        head_sha=fields.get("HEAD_SHA", "unknown"),
        base_sha=fields.get("BASE_SHA", "unknown"),
        next_actor=fields.get("NEXT", "NONE").upper(),
        round_num=fields.get("ROUND", "0"),
        auto_rounds=auto_rounds,
        paused=paused,
        pr_url=fields.get("PR_URL", ""),
        summary_lines=tuple(summary),
        question_lines=tuple(q_lines),
    )


def _git_repo_and_relpath(inbox_path: str) -> tuple[str | None, str]:
    """Support reading git history from a separate data-only checkout folder (e.g. inbox-data/INBOX.md)."""
    p = Path(inbox_path)
    parent = p.parent
    if str(parent) not in ("", ".") and (parent / ".git").exists():
        return str(parent), p.name
    return None, inbox_path


def _git_cmd(repo_dir: str | None, args: list[str]) -> list[str]:
    return (["git", "-C", repo_dir] if repo_dir else ["git"]) + args


def git_show_inbox(ref: str, inbox_path: str = "INBOX.md") -> str | None:
    repo_dir, rel = _git_repo_and_relpath(inbox_path)
    proc = subprocess.run(
        _git_cmd(repo_dir, ["show", f"{ref}:{rel}"]),
        capture_output=True,
        text=True,
        check=False,
    )
    if proc.returncode != 0:
        return None
    return proc.stdout


def count_consecutive_pally_rounds(task_id: str, inbox_path: str = "INBOX.md", limit: int = 25) -> int:
    repo_dir, _ = _git_repo_and_relpath(inbox_path)
    proc = subprocess.run(
        _git_cmd(repo_dir, ["rev-list", f"--max-count={limit}", "HEAD"]),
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
        if hdr.next_actor in ("OWNER", "NONE") or hdr.auto_rounds == 0:
            if hdr.next_actor == "PALLY" and hdr.auto_rounds == 0:
                seen_pally_rounds.add((hdr.round_num, hdr.head_sha))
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


def build_agent_wake_message(hdr: InboxHeader, actor: str, repo: str, max_auto_rounds: int) -> str:
    short_sha = hdr.head_sha[:7] if hdr.head_sha != "unknown" else "unknown"
    return (
        f"INBOX.md updated on {repo} (branch agent-inbox) — NEXT: {actor}\n"
        f"Task: {hdr.task_id} | Branch: {hdr.branch} | Head: {short_sha} | Round: {hdr.round_num} | Auto-rounds: {hdr.auto_rounds}/{max_auto_rounds}\n"
        f"Please read INBOX.md on branch agent-inbox in https://github.com/{repo} and take your turn."
    )


def build_owner_alert_markup(hdr: InboxHeader, tripped: bool = False) -> dict:
    choices = extract_option_choices(hdr.question_lines)
    rows: list[list[dict[str, str]]] = []
    if choices:
        rows.append([{"text": f"👉 {k}", "callback_data": f"inb:opt:{k}"} for k in choices])
        rows.append(
            [
                {"text": "▶️ Reset & Continue", "callback_data": "act:reset"},
                {"text": "💬 Custom", "callback_data": "ask:INBOX_REPLY"},
            ]
        )
    else:
        rows.append(
            [
                {"text": "▶️ Reset 0/4 & Continue → Pally", "callback_data": "act:reset"},
                {"text": "💬 Pick Option", "callback_data": "ask:INBOX_REPLY"},
            ]
        )
    if hdr.pr_url:
        m = PR_NUM_RE.search(hdr.pr_url)
        if m:
            pr_num = m.group(1)
            rows.append(
                [
                    {"text": f"🔀 Merge PR #{pr_num}", "callback_data": f"m:ask:{pr_num}"},
                    {"text": f"💬 Changes #{pr_num}", "callback_data": f"pr:chg:{pr_num}"},
                ]
            )
    rows.append(
        [
            {"text": "📱 Get APK", "callback_data": "act:apk"},
            {"text": "📄 Full Inbox", "callback_data": "act:inbox"},
        ]
    )
    rows.append(
        [
            {"text": "📊 Status", "callback_data": "act:status"},
            {"text": "⏸ Pause Loop", "callback_data": "act:pause"},
        ]
    )
    return {"inline_keyboard": rows}


def build_owner_alert_message(hdr: InboxHeader, repo: str, reason: str | None = None) -> str:
    short_sha = hdr.head_sha[:7] if hdr.head_sha != "unknown" else "unknown"
    inbox_url = f"https://github.com/{repo}/blob/agent-inbox/INBOX.md"
    if reason:
        title = f"<b>{esc(SYS_TAG)} — 🛑 Safety Stop</b>\nReason: {esc(reason)}"
    else:
        title = f"<b>{esc(SYS_TAG)} — 🔔 Your Turn (NEXT: OWNER)</b>"

    top = [
        title,
        f"Task: <code>{esc(hdr.task_id)}</code> · Branch: <code>{esc(hdr.branch)}</code> (<code>{esc(short_sha)}</code>) · Round {esc(hdr.round_num)}",
    ]
    if hdr.pr_url:
        top.append(f"PR: {esc(hdr.pr_url)}")
    if hdr.summary_lines:
        top.append(esc(hdr.summary_lines[0][:240]))

    details: list[str] = []
    if hdr.question_lines:
        for line in hdr.question_lines:
            details.append(esc(line[:260]))
        details.append("")
    if len(hdr.summary_lines) > 1:
        for line in hdr.summary_lines[1:]:
            details.append(f"• {esc(line[:220])}")
    details.append(f"Inbox: {esc(inbox_url)}")

    return "\n".join(top) + f"\n<blockquote expandable>{chr(10).join(details)}</blockquote>"


def send_botfather_alert(
    text: str,
    reply_markup: dict | None = None,
    bot_token: str | None = None,
    chat_id: str | None = None,
    silent: bool = False,
) -> None:
    token = bot_token if bot_token is not None else os.environ.get("TG_ALERT_BOT_TOKEN", "").strip()
    cid = chat_id if chat_id is not None else os.environ.get("TG_OWNER_CHAT_ID", "").strip()
    if not token or not cid:
        raise RuntimeError("Missing TG_ALERT_BOT_TOKEN or TG_OWNER_CHAT_ID")
    url = f"https://api.telegram.org/bot{token}/sendMessage"
    body_obj: dict = {
        "chat_id": cid,
        "text": text[:4000],
        "parse_mode": "HTML",
        "disable_web_page_preview": True,
        "disable_notification": bool(silent),
    }
    if reply_markup:
        body_obj["reply_markup"] = reply_markup
    payload = json.dumps(body_obj).encode("utf-8")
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


async def _telethon_send_and_listen_async(
    target: str,
    text: str,
    api_id: int,
    api_hash: str,
    session_str: str,
    wait_seconds: int = 90,
) -> tuple[str | None, str, int]:
    """Send wake message via spare Telegram account, then listen for any QUESTION FOR YOU reply."""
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

        recent = await client.get_messages(target, limit=1)
        last_id = recent[0].id if recent else 0
        await client.send_message(target, text)

        if wait_seconds <= 0:
            return None, "", 0

        deadline = time.monotonic() + wait_seconds
        seen_first_at: float | None = None
        while time.monotonic() < deadline:
            await asyncio.sleep(3)
            msgs = await client.get_messages(target, min_id=last_id, limit=10)
            incoming = [m for m in reversed(msgs) if not m.out]
            if not incoming:
                continue
            if seen_first_at is None:
                seen_first_at = time.monotonic()
            if time.monotonic() - seen_first_at < 6 and time.monotonic() < deadline - 3:
                continue

            combined = "\n\n".join((getattr(m, "raw_text", None) or m.text or "").strip() for m in incoming if (getattr(m, "raw_text", None) or m.text or "").strip())
            ts = incoming[-1].date.strftime("%H:%M UTC") if incoming[-1].date else ""
            newest_id = incoming[-1].id
            verdict = classify_agent_reply(combined)
            if verdict == "question":
                return combined, ts, newest_id
            if verdict == "routine_done":
                return None, "", newest_id

            last_id = newest_id
            seen_first_at = None

        msgs = await client.get_messages(target, min_id=last_id, limit=10)
        incoming = [m for m in reversed(msgs) if not m.out]
        if incoming:
            combined = "\n\n".join((getattr(m, "raw_text", None) or m.text or "").strip() for m in incoming if (getattr(m, "raw_text", None) or m.text or "").strip())
            ts = incoming[-1].date.strftime("%H:%M UTC") if incoming[-1].date else ""
            newest_id = incoming[-1].id
            if classify_agent_reply(combined) == "question":
                return combined, ts, newest_id
            if classify_agent_reply(combined) == "routine_done":
                return None, "", newest_id
        return None, "", 0
    finally:
        await client.disconnect()


def send_spare_telegram_message(target: str, text: str, wait_seconds: int = 90) -> tuple[str | None, str, int]:
    api_id_raw = os.environ.get("TG_API_ID", "").strip()
    api_hash = os.environ.get("TG_API_HASH", "").strip()
    session_str = os.environ.get("TG_STRING_SESSION", "").strip()
    if not api_id_raw or not api_hash or not session_str:
        raise RuntimeError("Missing TG_API_ID, TG_API_HASH, or TG_STRING_SESSION")
    return asyncio.run(_telethon_send_and_listen_async(target, text, int(api_id_raw), api_hash, session_str, wait_seconds))


def _record_seen_cursor(actor: str, msg_id: int) -> None:
    if not msg_id or not os.environ.get("GITHUB_TOKEN"):
        return
    try:
        sys.path.insert(0, str(Path(__file__).resolve().parent))
        import tg_question_watch

        tg_question_watch.update_seen_state_via_api(cursor_updates={actor: msg_id})
    except Exception:
        pass


def _forward_if_question(actor: str, result, alert_sender) -> bool:
    if not result:
        return False
    if isinstance(result, tuple):
        reply_text = result[0]
        ts = result[1] if len(result) > 1 else ""
        msg_id = result[2] if len(result) > 2 else 0
    else:
        reply_text, ts, msg_id = str(result), "", 0
    if msg_id:
        _record_seen_cursor(actor, msg_id)
    if reply_text and classify_agent_reply(reply_text) == "question":
        chunks = render_question_html(actor, reply_text, ts)
        markup = build_question_markup(actor, reply_text)
        for idx, chunk in enumerate(chunks):
            alert_sender(chunk, markup if idx == len(chunks) - 1 else None)
        return True
    return False


def dispatch(
    inbox_text: str,
    prev_inbox_text: str | None,
    consecutive_pally_count: int,
    *,
    repo: str = DEFAULT_REPO,
    max_auto_rounds: int = 4,
    wait_seconds: int = 90,
    dry_run: bool = False,
    force: bool = False,
    test_alert: bool = False,
    wake_target: str = "",
    telethon_sender=send_spare_telegram_message,
    alert_sender=send_botfather_alert,
) -> tuple[int, str]:
    if test_alert:
        msg = f"<b>{esc(SYS_TAG)}</b>\n✅ Test alert from <code>{esc(repo)}</code> — your owner alert bot is connected."
        if dry_run:
            return 0, f"[DRY RUN] Would send test alert: {msg}"
        alert_sender(msg, None)
        return 0, "Sent live test alert via BotFather alert bot."

    hdr = parse_inbox(inbox_text)
    explicit_actor = wake_target.strip().upper()

    if explicit_actor in BOT_TARGETS:
        target = BOT_TARGETS[explicit_actor]
        wake_msg = build_agent_wake_message(hdr, explicit_actor, repo, max_auto_rounds)
        if dry_run:
            return 0, f"[DRY RUN] Would force-wake {target}: {wake_msg}"
        try:
            res = telethon_sender(target, wake_msg) if telethon_sender is not send_spare_telegram_message else send_spare_telegram_message(target, wake_msg, wait_seconds)
            forwarded = _forward_if_question(explicit_actor, res, alert_sender)
            suffix = " (forwarded owner question!)" if forwarded else ""
            return 0, f"Force-woke {target} for task={hdr.task_id}{suffix}."
        except Exception as exc:
            err_msg = f"<b>{esc(SYS_TAG)}</b>\n⚠️ Manual wake to <code>{esc(target)}</code> failed (<code>{esc(type(exc).__name__)}</code>: {esc(str(exc))})."
            try:
                alert_sender(err_msg, None)
            except Exception:
                pass
            return 1, f"Telethon failed ({exc})."

    if hdr.paused:
        return 0, f"Loop is PAUSED (task={hdr.task_id}, next={hdr.next_actor}); skipping wake."

    if not force and prev_inbox_text is not None:
        prev_hdr = parse_inbox(prev_inbox_text)
        if hdr.dedupe_key() == prev_hdr.dedupe_key():
            return 0, f"Skipped duplicate dispatch for {hdr.dedupe_key()}."

    tripped, reason = check_circuit_breaker(hdr, max_auto_rounds, consecutive_pally_count)
    if tripped:
        alert_msg = build_owner_alert_message(hdr, repo, reason=reason)
        markup = build_owner_alert_markup(hdr, tripped=True)
        if dry_run:
            return 0, f"[DRY RUN] Circuit breaker tripped ({reason}). Would alert owner."
        alert_sender(alert_msg, markup)
        return 0, f"Circuit breaker tripped ({reason}); alerted owner."

    if hdr.next_actor in BOT_TARGETS:
        target = BOT_TARGETS[hdr.next_actor]
        wake_msg = build_agent_wake_message(hdr, hdr.next_actor, repo, max_auto_rounds)
        if dry_run:
            return 0, f"[DRY RUN] Would wake {target}: {wake_msg}"
        try:
            res = telethon_sender(target, wake_msg) if telethon_sender is not send_spare_telegram_message else send_spare_telegram_message(target, wake_msg, wait_seconds)
            forwarded = _forward_if_question(hdr.next_actor, res, alert_sender)
            suffix = " (forwarded owner question!)" if forwarded else ""
            return 0, f"Woke {target} for task={hdr.task_id} round={hdr.round_num}{suffix}."
        except Exception as exc:
            err_msg = (
                f"<b>{esc(SYS_TAG)}</b>\n"
                f"⚠️ Auto-wake to <code>{esc(target)}</code> failed (<code>{esc(type(exc).__name__)}</code>: {esc(str(exc))}).\n"
                f"Task: <code>{esc(hdr.task_id)}</code> · Round {esc(hdr.round_num)}"
            )
            try:
                alert_sender(err_msg, None)
            except Exception as alert_exc:
                return 1, f"Telethon failed ({exc}) AND alert fallback failed ({alert_exc})."
            return 1, f"Telethon failed ({exc}); sent owner fallback alert."

    if hdr.next_actor == "MIA":
        return 0, f"NEXT: MIA (task={hdr.task_id}, round={hdr.round_num}) — handled by Mia's watcher."

    if hdr.next_actor == "OWNER":
        alert_msg = build_owner_alert_message(hdr, repo)
        markup = build_owner_alert_markup(hdr, tripped=False)
        if dry_run:
            return 0, f"[DRY RUN] Would send owner alert:\n{alert_msg}"
        alert_sender(alert_msg, markup)
        return 0, f"Alerted owner for task={hdr.task_id} round={hdr.round_num}."

    if hdr.next_actor == "NONE":
        return 0, f"NEXT: NONE (task={hdr.task_id}) — idle."

    unknown_msg = f"<b>{esc(SYS_TAG)}</b>\n⚠️ Unknown NEXT value in <code>INBOX.md</code>: <code>{esc(hdr.next_actor)}</code> (task=<code>{esc(hdr.task_id)}</code>)."
    if dry_run:
        return 0, f"[DRY RUN] {unknown_msg}"
    alert_sender(unknown_msg, None)
    return 0, unknown_msg


def main() -> int:
    parser = argparse.ArgumentParser(description="Dispatch agent-inbox updates to Telegram (v8).")
    parser.add_argument("--inbox", default="INBOX.md", help="Path to INBOX.md (or inbox-data/INBOX.md)")
    parser.add_argument("--repo", default=os.environ.get("GITHUB_REPOSITORY", DEFAULT_REPO))
    parser.add_argument("--max-auto-rounds", type=int, default=4)
    parser.add_argument("--wait-seconds", type=int, default=90)
    parser.add_argument("--dry-run", action="store_true")
    parser.add_argument("--force", action="store_true")
    parser.add_argument("--test-alert", action="store_true")
    parser.add_argument("--wake-target", default="")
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
        wait_seconds=args.wait_seconds,
        dry_run=args.dry_run,
        force=args.force,
        wake_target=args.wake_target,
    )
    print(msg)
    return code


if __name__ == "__main__":
    sys.exit(main())
