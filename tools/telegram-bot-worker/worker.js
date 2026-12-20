// FFmpegGUI Telegram Command Center v8 — Complete Edition (Cloudflare Worker)
// - Zero-Trust Security: signed GitHub push webhook -> dispatches ONLY on protected `linux-desktop` (`environment: bot-prod`)
// - 3 Native Cron Triggers: 5-min delayed question + daytime stall watchdog, 9 AM Cairo 4-repo Morning Brief + expiry alerts, nightly 4-repo GitLab backup
// - Cairo Night Quiet Mode: routine notices silent 23:00–07:59 Africa/Cairo (DST-aware); urgent alerts buzz 24/7
// - 1-tap A/B/C/D option buttons + smart plain-text & voice quick-router + End Task / Switch Turn / 2-tap Revert PR
// - Mia & owner-chat: Live Card status, owner-chat file browser, 1-tap Huddle -> Ask Mia, free Whisper voice-to-Mia, 7-day token expiry tracker

const VERSION = "8.1";
const DEFAULT_OWNER = "whitegeraph";
const MAIN_REPO = "FFmpegGUI";
const TRUSTED_REF = "linux-desktop";
const OWNER_CHAT_REPO = "owner-chat";
const BOT_STATE_PATH = ".bot/state.json";
const ALL_REPOS = ["FFmpegGUI", "owner-chat", "labs", "yt-channels"];
const FILE_REPOS = ["FFmpegGUI", "owner-chat", "labs", "yt-channels"];
const PROTECTED_BRANCHES = new Set(["linux-desktop", "master", "agent-inbox"]);
const IDEA_TARGETS = {
  ar: { repo: "yt-channels", path: "arabic-with-mohamed/IDEAS.md", label: "Arabic with Mohamed (YT)" },
  en: { repo: "yt-channels", path: "english-with-mohamed-eg/IDEAS.md", label: "English with Mohamed EG (YT)" },
  labs: { repo: "labs", path: "experiments/IDEAS.md", label: "Labs / Experiments" },
};

const BOT_COMMANDS = [
  { command: "menu", description: "Open Command Center" },
  { command: "discuss", description: "Team Huddle: Pally & Hyv" },
  { command: "idea", description: "Save YouTube or Labs idea (+ Mia)" },
  { command: "task", description: "Start a task for Pally" },
  { command: "status", description: "Live status card" },
  { command: "health", description: "Check bot, GitHub, Telegram & tokens" },
  { command: "file", description: "Download any repo file" },
];

export function esc(s) {
  return String(s ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;");
}

export function timingSafeEqual(a, b) {
  if (typeof a !== "string" || typeof b !== "string") return false;
  const enc = new TextEncoder();
  const ba = enc.encode(a);
  const bb = enc.encode(b);
  if (ba.length !== bb.length) return false;
  let diff = 0;
  for (let i = 0; i < ba.length; i++) diff |= ba[i] ^ bb[i];
  return diff === 0;
}

export async function verifyGithubSignature(secret, rawBody, sigHeader) {
  if (!secret || !sigHeader || !sigHeader.startsWith("sha256=")) return false;
  const enc = new TextEncoder();
  const key = await crypto.subtle.importKey("raw", enc.encode(secret), { name: "HMAC", hash: "SHA-256" }, false, ["sign"]);
  const mac = new Uint8Array(await crypto.subtle.sign("HMAC", key, enc.encode(rawBody)));
  const hex = Array.from(mac, (b) => b.toString(16).padStart(2, "0")).join("");
  return timingSafeEqual(`sha256=${hex}`, sigHeader.toLowerCase());
}

export function isCairoQuietHours(now = new Date()) {
  const hourStr = new Intl.DateTimeFormat("en-US", {
    timeZone: "Africa/Cairo",
    hour: "2-digit",
    hour12: false,
  }).format(now);
  const hour = Number.parseInt(hourStr, 10) % 24;
  return hour >= 23 || hour < 8;
}

export function parseMention(text) {
  const s = String(text || "").trim();
  const m = /^@(pally|pallyai_bot|hyv|hyve|usehyvbot|mia|muse|all)\b[\s:,-]*(.*)$/is.exec(s);
  if (!m) return null;
  const raw = m[1].toLowerCase();
  const body = (m[2] || "").trim();
  if (raw === "pally" || raw === "pallyai_bot") return { target: "PALLY", text: body };
  if (raw === "hyv" || raw === "hyve" || raw === "usehyvbot") return { target: "HYV", text: body };
  if (raw === "mia" || raw === "muse") return { target: "MIA", text: body };
  if (raw === "all") return { target: "ALL", text: body };
  return null;
}

export function detectReplyRoute(replyToText) {
  const s = String(replyToText || "");
  const isPrompt = s.includes("↩️");
  const prMatch = /#PR_CHANGES_(\d+)/.exec(s);
  if (prMatch) return { kind: "pr_changes", prNum: prMatch[1], isPrompt: true };
  if (s.includes("#DISCUSS_PROMPT")) return { kind: "discuss", isPrompt: true };
  if (s.includes("#IDEA_PROMPT")) return { kind: "idea", isPrompt: true };
  if (s.includes("#INBOX_REPLY")) return { kind: "inbox_reply", isPrompt: true };
  if (s.includes("#NEW_TASK")) return { kind: "new_task", isPrompt: true };
  if (s.includes("#ALL_PROMPT")) return { kind: "agent", target: "ALL", isPrompt: true };
  if (s.includes("#PALLY")) return { kind: "agent", target: "PALLY", isPrompt };
  if (s.includes("#HYV")) return { kind: "agent", target: "HYV", isPrompt };
  if (s.includes("#MIA")) return { kind: "agent", target: "MIA", isPrompt };
  return null;
}

export function formatForwardedMessage(quotedMsg, userNote = "") {
  const rawQuote = String(quotedMsg?.text || quotedMsg?.caption || "").trim();
  if (!rawQuote) return null;
  let fromName = "previous message";
  let fromBadge = "💬 quote";
  if (rawQuote.includes("#PALLY")) {
    fromName = "Pally";
    fromBadge = "🟣 #PALLY";
  } else if (rawQuote.includes("#HYV")) {
    fromName = "Hyv";
    fromBadge = "🔵 #HYV";
  } else if (rawQuote.includes("#MIA")) {
    fromName = "Mia";
    fromBadge = "🟡 #MIA";
  } else if (rawQuote.includes("#SYSTEM")) {
    fromName = "System";
    fromBadge = "⚙️ #SYSTEM";
  }
  const trimmed = rawQuote.length > 2400 ? `${rawQuote.slice(0, 2385).trimEnd()}\n…[truncated]` : rawQuote;
  const note = String(userNote || "").trim();
  const header = note ? `Forwarded from ${fromName}:\n${note}` : `Forwarded from ${fromName}:`;
  return { text: `${header}\n\n---\n${trimmed}`, fromName, fromBadge };
}

export function parseInbox(text) {
  const fields = {};
  const lines = String(text || "").split(/\r?\n/);
  let bodyStart = 0;
  for (let i = 0; i < lines.length; i++) {
    const s = lines[i].trim();
    if (!s) {
      if (Object.keys(fields).length) {
        bodyStart = i + 1;
        break;
      }
      continue;
    }
    if (s.startsWith("#")) {
      bodyStart = i;
      break;
    }
    const m = /^([A-Z_]+)\s*:\s*(.*)$/.exec(s);
    if (m) {
      fields[m[1].toUpperCase()] = m[2].trim().replace(/^`|`$/g, "").trim();
      bodyStart = i + 1;
    } else if (Object.keys(fields).length) {
      bodyStart = i;
      break;
    }
  }
  return {
    taskId: fields.TASK_ID || "none",
    branch: fields.BRANCH || "none",
    headSha: fields.HEAD_SHA || "none",
    baseSha: fields.BASE_SHA || "none",
    next: (fields.NEXT || "NONE").toUpperCase(),
    round: fields.ROUND || "0",
    autoRounds: Number.parseInt(fields.AUTO_ROUNDS || "0", 10) || 0,
    paused: (fields.PAUSED || "false").toLowerCase() === "true",
    prUrl: fields.PR_URL || "",
    body: lines.slice(bodyStart).join("\n").trim(),
    rawFields: fields,
  };
}

export function updateInboxHeaders(text, updates) {
  const lines = String(text || "").split(/\r?\n/);
  const seen = new Set();
  const out = [];
  let inHeader = true;
  for (const line of lines) {
    if (inHeader) {
      const s = line.trim();
      if (!s || s.startsWith("#")) {
        for (const [k, v] of Object.entries(updates)) {
          if (!seen.has(k) && v !== undefined && v !== null) {
            out.push(`${k}: ${v}`);
            seen.add(k);
          }
        }
        inHeader = false;
        out.push(line);
        continue;
      }
      const m = /^([A-Z_]+)\s*:\s*(.*)$/.exec(s);
      if (m) {
        const key = m[1].toUpperCase();
        if (Object.prototype.hasOwnProperty.call(updates, key)) {
          if (updates[key] !== null) out.push(`${key}: ${updates[key]}`);
          seen.add(key);
        } else {
          out.push(line);
        }
        continue;
      }
      for (const [k, v] of Object.entries(updates)) {
        if (!seen.has(k) && v !== undefined && v !== null) {
          out.push(`${k}: ${v}`);
          seen.add(k);
        }
      }
      inHeader = false;
    }
    out.push(line);
  }
  if (inHeader) {
    for (const [k, v] of Object.entries(updates)) {
      if (!seen.has(k) && v !== undefined && v !== null) out.push(`${k}: ${v}`);
    }
  }
  return out.join("\n").replace(/\n?$/, "\n");
}

export function formatExpiryLines(expiries, nowMs = Date.now()) {
  const obj = expiries && typeof expiries === "object" ? expiries : {};
  const entries = Object.entries(obj).sort((a, b) => String(a[1]).localeCompare(String(b[1])));
  const all = [];
  const warnings = [];
  for (const [label, dateStr] of entries) {
    const ts = Date.parse(`${dateStr}T23:59:59Z`);
    if (Number.isNaN(ts)) continue;
    const days = Math.ceil((ts - nowMs) / 86400000);
    let line;
    if (days <= 0) {
      line = `🔴 <b>${esc(label)}</b>: EXPIRED (${esc(dateStr)})`;
      warnings.push(line);
    } else if (days <= 7) {
      line = `⚠️ <b>${esc(label)}</b>: expires in <b>${days}d</b> (${esc(dateStr)})`;
      warnings.push(line);
    } else {
      line = `✅ <code>${esc(label)}</code>: ${days}d left (${esc(dateStr)})`;
    }
    all.push(line);
  }
  return { all, warnings };
}

function encodeBytesBase64(bytes) {
  let bin = "";
  const chunk = 0x8000;
  for (let i = 0; i < bytes.length; i += chunk) {
    bin += String.fromCharCode(...bytes.subarray(i, i + chunk));
  }
  return btoa(bin);
}

function encodeBase64Utf8(str) {
  return encodeBytesBase64(new TextEncoder().encode(str));
}

function decodeBase64ToBytes(b64) {
  const clean = String(b64 || "").replace(/\s+/g, "");
  const bin = atob(clean);
  const bytes = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
  return bytes;
}

function decodeBase64Utf8(b64) {
  return new TextDecoder("utf-8").decode(decodeBase64ToBytes(b64));
}

function utf8Len(s) {
  return new TextEncoder().encode(String(s)).length;
}

function formatAgeMins(mins) {
  if (mins < 60) return `${mins}m`;
  const h = Math.floor(mins / 60);
  const m = mins % 60;
  if (h < 48) return m ? `${h}h ${m}m` : `${h}h`;
  return `${Math.floor(h / 24)}d`;
}

export function menuView(tab = "home") {
  if (tab === "agents") {
    return {
      text:
        "<b>⚙️ #SYSTEM — 👥 Agents</b>\n" +
        "<blockquote expandable>" +
        "• <b>🟣 Ask Pally / 🔵 Ask Hyv</b> — text, voice note, photo, or file\n" +
        "• <b>🟡 Ask Mia</b> — private <code>owner-chat</code> (text, voice→text, photo, or file)\n" +
        "• <b>📢 Ask All</b> — broadcasts to all 3 agents at once\n" +
        "• <b>💬 Team Huddle</b> — Pally &amp; Hyv debate (+ 1-tap Ask Mia on wrap-up)\n" +
        "• <b>Swipe-to-Forward</b> — swipe-reply any bubble + <code>@pally</code>/<code>@hyv</code>/<code>@mia</code>\n" +
        "• <b>💬 Check Reply</b> — pulls latest 3 replies from Pally or Hyv" +
        "</blockquote>",
      reply_markup: {
        inline_keyboard: [
          [{ text: "🟣 Ask Pally", callback_data: "ask:PALLY" }, { text: "🔵 Ask Hyv", callback_data: "ask:HYV" }],
          [{ text: "🟡 Ask Mia", callback_data: "ask:MIA" }, { text: "📢 Ask All", callback_data: "ask:ALL" }],
          [{ text: "💬 Team Huddle (Pally ↔ Hyv)", callback_data: "ask:DISCUSS" }],
          [{ text: "💬 Check Pally", callback_data: "cr:PALLY" }, { text: "💬 Check Hyv", callback_data: "cr:HYV" }],
          [{ text: "⬅ Home", callback_data: "tab:home" }, { text: "✖ Close", callback_data: "act:close" }],
        ],
      },
    };
  }
  if (tab === "status") {
    return {
      text:
        "<b>⚙️ #SYSTEM — 📊 Status &amp; CI</b>\n" +
        "<blockquote expandable>" +
        "• <b>📊 Live Card</b> — live dashboard + Mia status + 4 backups (great to Pin)\n" +
        "• <b>📈 24h Digest</b> — compact summary across all 4 repos\n" +
        "• <b>🔧 CI Runs</b> — folded error logs, 1-tap Re-run Failed, or Cancel\n" +
        "• <b>🔀 Open PRs</b> — 2-tap Merge (auto-deletes branch) or Request Changes\n" +
        "• <b>📱 Get APK</b> — drops the latest green APK straight into chat" +
        "</blockquote>",
      reply_markup: {
        inline_keyboard: [
          [{ text: "📊 Live Card", callback_data: "act:status" }, { text: "📈 24h Digest", callback_data: "act:digest" }],
          [{ text: "🔧 CI Runs", callback_data: "act:ci" }, { text: "🔀 Open PRs", callback_data: "act:prs" }],
          [{ text: "📱 Get APK", callback_data: "act:apk" }],
          [{ text: "⬅ Home", callback_data: "tab:home" }, { text: "✖ Close", callback_data: "act:close" }],
        ],
      },
    };
  }
  if (tab === "files") {
    return {
      text:
        "<b>⚙️ #SYSTEM — 📂 Files &amp; YT</b>\n" +
        "<blockquote expandable>" +
        "• <b>💡 Quick Idea</b> — save an idea to Arabic YT, English YT, or Labs &amp; notify Mia\n" +
        "• <b>📄 Full Inbox</b> — downloads complete <code>INBOX.md</code>\n" +
        "• <b>💬 Owner Chat</b> — browse private <code>owner-chat</code> (chats &amp; media)\n" +
        "• <b>📑 Reports</b> — browse <code>docs/handoff/</code> and <code>docs/context/</code>\n" +
        "• <b>🎬 YT Playbooks / 🧪 Labs</b> — browse private YouTube &amp; Labs repos" +
        "</blockquote>",
      reply_markup: {
        inline_keyboard: [
          [{ text: "💡 Quick Idea (YT / Labs)", callback_data: "ask:IDEA" }],
          [{ text: "📄 Full Inbox", callback_data: "act:inbox" }, { text: "💬 Owner Chat", callback_data: "act:oc" }],
          [{ text: "📑 Reports", callback_data: "act:reports" }, { text: "🎬 YT Playbooks", callback_data: "act:yt" }],
          [{ text: "🧪 Labs", callback_data: "act:labs" }],
          [{ text: "⬅ Home", callback_data: "tab:home" }, { text: "✖ Close", callback_data: "act:close" }],
        ],
      },
    };
  }
  if (tab === "controls") {
    return {
      text:
        "<b>⚙️ #SYSTEM — 🛡️ Controls</b>\n" +
        "<blockquote expandable>" +
        "• <b>🚀 New Task</b> — start a task for Pally (or swipe-reply <code>/task</code>)\n" +
        "• <b>🩺 Health Check</b> — Worker, PAT, 4 repos, 4 backups, Telethon &amp; token expiries\n" +
        "• <b>💾 Backup All 4</b> — mirrors FFmpegGUI, owner-chat, labs &amp; yt-channels to GitLab\n" +
        "• <b>⏪ Revert Last PR</b> — 2-tap clean Revert PR on <code>linux-desktop</code>\n" +
        "• <b>⏸ Pause / ▶ Resume / 🔄 Reset 0/4</b> — loop controls\n" +
        "• <b>👉 Switch Turn / 🛑 End Task</b> — hand off manually or close active task" +
        "</blockquote>",
      reply_markup: {
        inline_keyboard: [
          [{ text: "🚀 New Task", callback_data: "ask:TASK" }, { text: "🩺 Health Check", callback_data: "act:health" }],
          [{ text: "💾 Backup All 4", callback_data: "act:backup" }, { text: "⏪ Revert Last PR", callback_data: "rev:ask" }],
          [{ text: "⏸ Pause", callback_data: "act:pause" }, { text: "▶ Resume", callback_data: "act:resume" }, { text: "🔄 Reset 0/4", callback_data: "act:reset" }],
          [{ text: "👉 Switch Turn", callback_data: "turn:pick" }, { text: "🛑 End Task", callback_data: "task:end_ask" }],
          [{ text: "⬅ Home", callback_data: "tab:home" }, { text: "✖ Close", callback_data: "act:close" }],
        ],
      },
    };
  }
  return {
    text:
      "<b>⚙️ #SYSTEM — Command Center</b>\n" +
      "Pick a group — or type normally (a quick-route bar will appear), use <code>@pally</code> <code>@hyv</code> <code>@mia</code>, or swipe-reply any bubble.\n" +
      "<blockquote expandable>" +
      "• <b>👥 Agents</b> — chat, voice notes (incl. Mia!), Team Huddle &amp; swipe-forward\n" +
      "• <b>📊 Status &amp; CI</b> — live card, 4-repo digest, CI logs/reruns, PRs, APK\n" +
      "• <b>📂 Files &amp; YT</b> — inbox, owner-chat, reports, YouTube playbooks &amp; labs\n" +
      "• <b>🛡️ Controls</b> — new/end task, switch turn, revert PR, 4-repo backup, health" +
      "</blockquote>",
    reply_markup: {
      inline_keyboard: [
        [{ text: "👥 Agents", callback_data: "tab:agents" }, { text: "📊 Status & CI", callback_data: "tab:status" }],
        [{ text: "📂 Files & YT", callback_data: "tab:files" }, { text: "🛡️ Controls", callback_data: "tab:controls" }],
        [{ text: "✖ Close", callback_data: "act:close" }],
      ],
    },
  };
}

function makeClients(env, fetchImpl = fetch) {
  const owner = env.GH_OWNER || DEFAULT_OWNER;
  const ghHeaders = {
    Authorization: `Bearer ${env.GH_TOKEN}`,
    Accept: "application/vnd.github+json",
    "User-Agent": "FFmpegGUI-Telegram-Bot-v8",
    "X-GitHub-Api-Version": "2022-11-28",
  };

  async function gh(path, options = {}) {
    const res = await fetchImpl(`https://api.github.com${path}`, {
      ...options,
      headers: { ...ghHeaders, ...(options.headers || {}) },
    });
    const text = await res.text();
    let json = null;
    try {
      json = text ? JSON.parse(text) : null;
    } catch {
      json = null;
    }
    return { ok: res.ok, status: res.status, json, text };
  }

  async function ghRaw(path) {
    const res = await fetchImpl(`https://api.github.com${path}`, {
      headers: { ...ghHeaders, Accept: "application/vnd.github.raw" },
    });
    if (!res.ok) throw new Error(`Could not fetch raw file (HTTP ${res.status})`);
    return new Uint8Array(await res.arrayBuffer());
  }

  async function tg(method, payload) {
    const res = await fetchImpl(`https://api.telegram.org/bot${env.TG_BOT_TOKEN}/${method}`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(payload),
    });
    return res.json();
  }

  async function tgSend(chatId, htmlText, extra = {}) {
    return tg("sendMessage", {
      chat_id: chatId,
      text: String(htmlText).slice(0, 4000),
      parse_mode: "HTML",
      disable_web_page_preview: true,
      ...extra,
    });
  }

  async function tgPanel(chatId, editMsgId, htmlText, reply_markup) {
    if (editMsgId) {
      const res = await tg("editMessageText", {
        chat_id: chatId,
        message_id: editMsgId,
        text: String(htmlText).slice(0, 4000),
        parse_mode: "HTML",
        disable_web_page_preview: true,
        reply_markup,
      });
      if (res && res.ok) return res;
      if (res && String(res.description || "").includes("message is not modified")) return res;
    }
    return tgSend(chatId, htmlText, { reply_markup });
  }

  async function tgDelete(chatId, messageId) {
    if (!messageId) return;
    await tg("deleteMessage", { chat_id: chatId, message_id: messageId }).catch(() => {});
  }

  async function tgToast(callbackId, text, showAlert = false) {
    if (!callbackId) return;
    await tg("answerCallbackQuery", { callback_query_id: callbackId, text: String(text).slice(0, 190), show_alert: showAlert }).catch(() => {});
  }

  async function tgReact(chatId, messageId, emoji) {
    if (!messageId) return false;
    try {
      const res = await tg("setMessageReaction", {
        chat_id: chatId,
        message_id: messageId,
        reaction: [{ type: "emoji", emoji }],
      });
      return Boolean(res && res.ok);
    } catch {
      return false;
    }
  }

  async function tgSendDoc(chatId, filename, bytes, caption = "") {
    const form = new FormData();
    form.append("chat_id", String(chatId));
    if (caption) {
      form.append("caption", String(caption).slice(0, 1000));
      form.append("parse_mode", "HTML");
    }
    form.append("document", new Blob([bytes]), filename);
    const res = await fetchImpl(`https://api.telegram.org/bot${env.TG_BOT_TOKEN}/sendDocument`, {
      method: "POST",
      body: form,
    });
    return res.json();
  }

  async function tgDownloadFile(fileId) {
    const info = await tg("getFile", { file_id: fileId });
    if (!info?.ok || !info.result?.file_path) throw new Error("Telegram getFile failed");
    if (info.result.file_size && info.result.file_size > 6 * 1024 * 1024) {
      throw new Error("File is larger than 6 MB");
    }
    const res = await fetchImpl(`https://api.telegram.org/file/bot${env.TG_BOT_TOKEN}/${info.result.file_path}`);
    if (!res.ok) throw new Error(`Could not download Telegram media (HTTP ${res.status})`);
    const ext = (info.result.file_path.split(".").pop() || "bin").toLowerCase().replace(/[^a-z0-9]/g, "") || "bin";
    return { bytes: new Uint8Array(await res.arrayBuffer()), ext };
  }

  async function getRepoFile(repo, branch, path) {
    const r = await gh(`/repos/${owner}/${repo}/contents/${encodeURI(path)}?ref=${encodeURIComponent(branch)}`);
    if (!r.ok || !r.json) return null;
    return { sha: r.json.sha, text: decodeBase64Utf8(r.json.content) };
  }

  async function putRepoFile(repo, branch, path, newText, sha, message) {
    const payload = { message, content: encodeBase64Utf8(newText), branch };
    if (sha) payload.sha = sha;
    const r = await gh(`/repos/${owner}/${repo}/contents/${encodeURI(path)}`, {
      method: "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(payload),
    });
    if (!r.ok) throw new Error(`Failed updating ${path} (HTTP ${r.status}): ${r.json?.message || r.text}`);
    return r.json.commit.sha;
  }

  async function putRepoBytes(repo, branch, path, bytes, sha, message) {
    const payload = { message, content: encodeBytesBase64(bytes), branch };
    if (sha) payload.sha = sha;
    const r = await gh(`/repos/${owner}/${repo}/contents/${encodeURI(path)}`, {
      method: "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(payload),
    });
    if (!r.ok) throw new Error(`Failed uploading ${repo}/${path} (HTTP ${r.status}): ${r.json?.message || r.text}`);
    return r.json.commit.sha;
  }

  async function getInbox() {
    const f = await getRepoFile(MAIN_REPO, "agent-inbox", "INBOX.md");
    if (!f) throw new Error("Could not read INBOX.md");
    return { sha: f.sha, text: f.text, parsed: parseInbox(f.text) };
  }

  async function putInbox(newText, sha, message) {
    return putRepoFile(MAIN_REPO, "agent-inbox", "INBOX.md", newText, sha, message);
  }

  async function getBotState() {
    const f = await getRepoFile(OWNER_CHAT_REPO, "main", BOT_STATE_PATH);
    if (!f) return { sha: null, data: {} };
    try {
      const parsed = JSON.parse(f.text);
      return { sha: f.sha, data: parsed && typeof parsed === "object" ? parsed : {} };
    } catch {
      return { sha: f.sha, data: {} };
    }
  }

  async function putBotState(data, sha, message = "Update bot state") {
    return putRepoFile(OWNER_CHAT_REPO, "main", BOT_STATE_PATH, JSON.stringify(data, null, 2) + "\n", sha, message);
  }

  async function dispatchMainWorkflow(workflowFile, inputs = {}) {
    return gh(`/repos/${owner}/${MAIN_REPO}/actions/workflows/${workflowFile}/dispatches`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ ref: TRUSTED_REF, inputs }),
    });
  }

  return {
    owner,
    gh,
    ghRaw,
    tg,
    tgSend,
    tgPanel,
    tgDelete,
    tgToast,
    tgReact,
    tgSendDoc,
    tgDownloadFile,
    getRepoFile,
    putRepoFile,
    putRepoBytes,
    getInbox,
    putInbox,
    getBotState,
    putBotState,
    dispatchMainWorkflow,
  };
}

async function handleAskPrompt(chatId, c, kind) {
  if (kind === "PALLY") {
    await c.tgSend(chatId, "<b>🟣 #PALLY</b> ↩️ Type or hold mic for a voice note:", {
      reply_markup: { force_reply: true, input_field_placeholder: "Message or voice note for Pally..." },
    });
  } else if (kind === "HYV") {
    await c.tgSend(chatId, "<b>🔵 #HYV</b> ↩️ Type or hold mic for a voice note:", {
      reply_markup: { force_reply: true, input_field_placeholder: "Message or voice note for Hyv..." },
    });
  } else if (kind === "MIA") {
    await c.tgSend(chatId, "<b>🟡 #MIA</b> ↩️ Type or hold mic (voice→text) for private <code>owner-chat</code>:", {
      reply_markup: { force_reply: true, input_field_placeholder: "Private message or voice note for Mia..." },
    });
  } else if (kind === "ALL") {
    await c.tgSend(chatId, "<b>⚙️ #SYSTEM</b> #ALL_PROMPT ↩️ Broadcast text or voice note to 🟣 #PALLY, 🔵 #HYV &amp; 🟡 #MIA:", {
      reply_markup: { force_reply: true, input_field_placeholder: "Broadcast to all 3..." },
    });
  } else if (kind === "DISCUSS") {
    await c.tgSend(chatId, "<b>⚙️ #SYSTEM</b> #DISCUSS_PROMPT ↩️ What topic should 🟣 #PALLY &amp; 🔵 #HYV discuss together?", {
      reply_markup: { force_reply: true, input_field_placeholder: "Topic for Team Huddle..." },
    });
  } else if (kind === "IDEA") {
    await c.tgSend(chatId, "<b>⚙️ #SYSTEM</b> #IDEA_PROMPT ↩️ Drop your YouTube or Labs idea (you'll pick the channel next):", {
      reply_markup: { force_reply: true, input_field_placeholder: "Video idea, script note, or lab test..." },
    });
  } else if (kind === "INBOX_REPLY") {
    await c.tgSend(chatId, "<b>⚙️ #SYSTEM</b> #INBOX_REPLY ↩️ Type your choice (e.g. A, C, or custom note) to reset 0/4 &amp; wake 🟣 #PALLY:", {
      reply_markup: { force_reply: true, input_field_placeholder: "Option A, C, or instructions for Pally..." },
    });
  } else if (kind === "TASK") {
    await c.tgSend(chatId, "<b>⚙️ #SYSTEM</b> #NEW_TASK ↩️ Describe the result you want Pally to build:", {
      reply_markup: { force_reply: true, input_field_placeholder: "Describe what you want..." },
    });
  }
}

async function handleStatus(chatId, c, editMsgId = null) {
  const [inboxRes, miaFile, miaC, prsRes, runsRes, bMain, bOwner, bLabs, bYt] = await Promise.all([
    c.getInbox().catch((e) => ({ error: e.message })),
    c.getRepoFile(OWNER_CHAT_REPO, "main", "CHAT-MIA.md").catch(() => null),
    c.gh(`/repos/${c.owner}/${OWNER_CHAT_REPO}/commits?sha=main&path=CHAT-MIA.md&per_page=1`),
    c.gh(`/repos/${c.owner}/${MAIN_REPO}/pulls?state=open&per_page=5`),
    c.gh(`/repos/${c.owner}/${MAIN_REPO}/actions/runs?per_page=4`),
    c.gh(`/repos/${c.owner}/FFmpegGUI/actions/workflows/backup-gitlab.yml/runs?per_page=1`),
    c.gh(`/repos/${c.owner}/${OWNER_CHAT_REPO}/actions/workflows/backup-gitlab.yml/runs?per_page=1`),
    c.gh(`/repos/${c.owner}/labs/actions/workflows/backup-gitlab.yml/runs?per_page=1`),
    c.gh(`/repos/${c.owner}/yt-channels/actions/workflows/backup-gitlab.yml/runs?per_page=1`),
  ]);

  const top = ["<b>⚙️ #SYSTEM — 📊 Live Status</b>"];
  const buttons = [];

  if (inboxRes.error) {
    top.push(`Inbox: <code>${esc(inboxRes.error)}</code>`);
  } else {
    const p = inboxRes.parsed;
    const pauseTag = p.paused ? " <b>[PAUSED]</b>" : "";
    top.push(
      `Task: <code>${esc(p.taskId)}</code> · Next: <b>${esc(p.next)}</b>${pauseTag}`,
      `Branch: <code>${esc(p.branch)}</code> (<code>${esc(p.headSha.slice(0, 7))}</code>) · Round ${esc(p.round)} · Auto ${p.autoRounds}/4`
    );
  }

  if (miaFile) {
    const miaStatus = (/^STATUS:\s*(\S+)/im.exec(miaFile.text)?.[1] || "UNKNOWN").toUpperCase();
    const dt = miaC.ok && Array.isArray(miaC.json) && miaC.json[0]?.commit?.committer?.date;
    const age = dt ? formatAgeMins(Math.max(0, Math.floor((Date.now() - Date.parse(dt)) / 60000))) : "?";
    const miaBadge = miaStatus === "WAITING_FOR_MIA" ? `⏳ Waiting (${age})` : miaStatus === "REPLIED_BY_MIA" ? `✅ Replied (${age} ago)` : esc(miaStatus);
    top.push(`🟡 Mia: ${miaBadge}`);
  }

  const prs = prsRes.ok && Array.isArray(prsRes.json) ? prsRes.json : [];
  if (prs.length === 0) {
    top.push("Open PRs: none");
  } else {
    top.push(`<b>Open PRs (${prs.length}):</b>`);
    for (const pr of prs.slice(0, 3)) {
      top.push(`• <code>#${pr.number}</code> ${esc(pr.title)}`);
      buttons.push([
        { text: `🔀 Merge #${pr.number}`, callback_data: `m:ask:${pr.number}` },
        { text: `💬 Changes #${pr.number}`, callback_data: `pr:chg:${pr.number}` },
      ]);
    }
  }

  const details = [];
  const runs = runsRes.ok && runsRes.json?.workflow_runs ? runsRes.json.workflow_runs : [];
  if (runs.length) {
    details.push("<b>Latest CI:</b>");
    for (const r of runs.slice(0, 3)) {
      const st = r.conclusion || r.status;
      const icon = st === "success" ? "✅" : st === "failure" ? "❌" : "⏳";
      details.push(`${icon} ${esc(r.name)} · <code>${esc(r.head_branch)}</code> (${esc(st)})`);
    }
  }
  const fmtB = (name, r) => {
    const run = r.ok && r.json?.workflow_runs?.[0];
    const st = run ? run.conclusion || run.status : "none";
    return `${name} ${st === "success" ? "✅" : esc(st)}`;
  };
  details.push(`<b>GitLab backups:</b> ${fmtB("FFmpeg", bMain)} · ${fmtB("owner-chat", bOwner)} · ${fmtB("labs", bLabs)} · ${fmtB("yt", bYt)}`);
  details.push(`<i>Updated ${new Date().toISOString().slice(11, 19)} UTC</i>`);

  const text = `${top.join("\n")}\n<blockquote expandable>${details.join("\n")}</blockquote>`;
  buttons.push([
    { text: "🔄 Refresh", callback_data: "act:status_edit" },
    { text: "🔧 CI Runs", callback_data: "act:ci" },
  ]);
  buttons.push([
    { text: "⬅ Home", callback_data: "tab:home" },
    { text: "✖ Close", callback_data: "act:close" },
  ]);
  await c.tgPanel(chatId, editMsgId, text, { inline_keyboard: buttons });
}

async function handleDigest(chatId, c, editMsgId = null) {
  const sinceIso = new Date(Date.now() - 24 * 3600 * 1000).toISOString();
  const [cMain, cInbox, cOwner, cLabs, cYt, prsRes, inboxRes] = await Promise.all([
    c.gh(`/repos/${c.owner}/FFmpegGUI/commits?sha=linux-desktop&since=${sinceIso}&per_page=10`),
    c.gh(`/repos/${c.owner}/FFmpegGUI/commits?sha=agent-inbox&since=${sinceIso}&per_page=10`),
    c.gh(`/repos/${c.owner}/${OWNER_CHAT_REPO}/commits?since=${sinceIso}&per_page=10`),
    c.gh(`/repos/${c.owner}/labs/commits?since=${sinceIso}&per_page=10`),
    c.gh(`/repos/${c.owner}/yt-channels/commits?since=${sinceIso}&per_page=10`),
    c.gh(`/repos/${c.owner}/FFmpegGUI/pulls?state=open&per_page=5`),
    c.getInbox().catch(() => null),
  ]);
  const list = (r) => (r.ok && Array.isArray(r.json) ? r.json : []);
  const mainC = list(cMain), inboxC = list(cInbox), ownC = list(cOwner), labC = list(cLabs), ytC = list(cYt), openPrs = list(prsRes);

  const top = [
    "<b>⚙️ #SYSTEM — 📈 24h Digest</b>",
    `• <b>Commits:</b> ${mainC.length} <code>linux-desktop</code> · ${ownC.length} <code>owner-chat</code> · ${labC.length} <code>labs</code> · ${ytC.length} <code>yt</code> · ${openPrs.length} open PR(s)`,
  ];
  if (inboxRes) {
    const p = inboxRes.parsed;
    top.push(`• <b>Task:</b> <code>${esc(p.taskId)}</code> · Next <b>${esc(p.next)}</b>${p.paused ? " [PAUSED]" : ""} · Round ${esc(p.round)} (${p.autoRounds}/4)`);
  }
  top.push(`• <b>Handoffs (24h):</b> ${inboxC.length}`);

  const detailLines = [];
  for (const cm of mainC.slice(0, 4)) {
    detailLines.push(`• <code>${esc(cm.sha.slice(0, 7))}</code> ${esc((cm.commit?.message || "").split("\n")[0].slice(0, 80))}`);
  }
  for (const cm of [...ytC.slice(0, 2), ...labC.slice(0, 2)]) {
    detailLines.push(`• <code>${esc(cm.sha.slice(0, 7))}</code> ${esc((cm.commit?.message || "").split("\n")[0].slice(0, 80))}`);
  }
  const text = detailLines.length
    ? `${top.join("\n")}\n<blockquote expandable>${detailLines.join("\n")}</blockquote>`
    : top.join("\n");

  await c.tgPanel(chatId, editMsgId, text, {
    inline_keyboard: [
      [{ text: "📊 Live Card", callback_data: "act:status" }, { text: "⬅ Back", callback_data: "tab:status" }, { text: "✖ Close", callback_data: "act:close" }],
    ],
  });
}

async function handleCiList(chatId, c, editMsgId = null) {
  const r = await c.gh(`/repos/${c.owner}/${MAIN_REPO}/actions/runs?per_page=6`);
  if (!r.ok || !r.json?.workflow_runs) {
    await c.tgPanel(chatId, editMsgId, `<b>⚙️ #SYSTEM</b>\nCould not fetch CI runs (HTTP ${r.status}).`, {
      inline_keyboard: [[{ text: "⬅ Back", callback_data: "tab:status" }, { text: "✖ Close", callback_data: "act:close" }]],
    });
    return;
  }
  const lines = ["<b>⚙️ #SYSTEM — 🔧 Recent CI Runs</b>"];
  const kb = [];
  for (const run of r.json.workflow_runs) {
    const st = run.conclusion || run.status;
    const icon = st === "success" ? "✅" : st === "failure" ? "❌" : "⏳";
    lines.push(`${icon} <b>${esc(run.name)}</b> · <code>${esc(run.head_branch)}</code> (${esc(st)})`);
    const row = [{ text: `${icon} 🔍 ${run.name.slice(0, 18)}`, callback_data: `ci:log:${run.id}` }];
    if (st === "failure" || st === "cancelled") row.push({ text: "🔁 Re-run", callback_data: `ci:rr:${run.id}` });
    else if (run.status === "in_progress" || run.status === "queued") row.push({ text: "🛑 Cancel", callback_data: `ci:cn:${run.id}` });
    kb.push(row);
  }
  kb.push([{ text: "🔄 Refresh", callback_data: "act:ci" }, { text: "⬅ Back", callback_data: "tab:status" }, { text: "✖ Close", callback_data: "act:close" }]);
  await c.tgPanel(chatId, editMsgId, lines.join("\n"), { inline_keyboard: kb });
}

async function handleCiAction(chatId, c, cbId, action, runId) {
  if (action === "log") {
    const r = await c.dispatchMainWorkflow("bot-ci-logs.yml", { run_id: String(runId) });
    await c.tgToast(cbId, r.ok ? `🔍 Pulling logs for #${runId} (~15s)...` : `❌ Log dispatch failed (${r.status})`, !r.ok);
  } else if (action === "rr") {
    const r = await c.gh(`/repos/${c.owner}/${MAIN_REPO}/actions/runs/${runId}/rerun-failed-jobs`, { method: "POST" });
    await c.tgToast(cbId, r.ok ? `🔁 Re-running failed jobs on #${runId}!` : `❌ Re-run failed (${r.status})`, !r.ok);
  } else if (action === "cn") {
    const r = await c.gh(`/repos/${c.owner}/${MAIN_REPO}/actions/runs/${runId}/cancel`, { method: "POST" });
    await c.tgToast(cbId, r.ok ? `🛑 Cancelling #${runId}...` : `❌ Cancel failed (${r.status})`, !r.ok);
  }
}

async function appendToMiaChat(c, sectionTitle, sectionBody, commitPrefix = "Owner message") {
  const existing = await c.getRepoFile(OWNER_CHAT_REPO, "main", "CHAT-MIA.md");
  const msgId = new Date().toISOString().slice(0, 19).replace("T", " ") + " UTC";
  let priorBlock = "";
  if (existing && /^STATUS:\s*WAITING_FOR_MIA\b/im.test(existing.text)) {
    const idx = existing.text.indexOf("##");
    if (idx !== -1) {
      const cleanedPrior = existing.text
        .slice(idx)
        .replace(/\n*Mia:\s*replace STATUS with REPLIED_BY_MIA[\s\S]*$/i, "")
        .trim();
      if (cleanedPrior) priorBlock = `${cleanedPrior}\n\n---\n\n`;
    }
  }
  // Pure owner data ONLY — zero imperative AI instructions (prevents Muse prompt-injection flags)
  const miaDoc =
    `STATUS: WAITING_FOR_MIA\nMSG_ID: ${msgId}\nFROM: OWNER\n\n` +
    `${priorBlock}## ${sectionTitle} (${msgId})\n\n${sectionBody}\n`;
  await c.putRepoFile(OWNER_CHAT_REPO, "main", "CHAT-MIA.md", miaDoc, existing ? existing.sha : null, `${commitPrefix} (${msgId})`);
  return msgId;
}

async function transcribeVoiceForMia(c, env, fileId) {
  if (!env.AI || typeof env.AI.run !== "function") {
    throw new Error("Voice-to-text for Mia (Cloudflare AI) isn't bound yet — use your keyboard mic for now.");
  }
  const { bytes } = await c.tgDownloadFile(fileId);
  const b64 = encodeBytesBase64(bytes);
  const res = await env.AI.run("@cf/openai/whisper-large-v3-turbo", { audio: b64 });
  const transcript = String(res?.text || "").trim();
  if (!transcript) {
    throw new Error("Could not hear speech in that voice note — please try again.");
  }
  return transcript;
}

async function handleAgentSend(chatId, c, env, target, text, voiceFileId = "", forwardedFrom = "", ackMsgId = null, cbId = null) {
  const clean = String(text || "").trim();
  if (!clean && !voiceFileId) {
    await c.tgSend(chatId, "<b>⚙️ #SYSTEM</b>\nUsage: <code>@pally</code>, <code>@hyv</code>, <code>@mia</code>, or <code>@all</code> followed by your message.");
    return;
  }
  let miaTranscript = "";
  if (voiceFileId && (target === "MIA" || target === "ALL")) {
    miaTranscript = await transcribeVoiceForMia(c, env, voiceFileId);
    await appendToMiaChat(c, "Voice Note from Mohamed", miaTranscript, "Voice note transcript for Mia");
  } else if (!voiceFileId && (target === "MIA" || target === "ALL")) {
    await appendToMiaChat(c, "Message from Mohamed", clean, "Direct chat to Mia");
  }

  if (target === "PALLY" || target === "HYV" || target === "ALL") {
    const r = await c.dispatchMainWorkflow("bot-agent-chat.yml", {
      mode: "send",
      target,
      message: clean,
      voice_file_id: voiceFileId,
      wait_seconds: "120",
      count: "3",
    });
    if (!r.ok) {
      if (cbId) await c.tgToast(cbId, `❌ Failed (${r.status})`, true);
      else await c.tgSend(chatId, `<b>⚙️ #SYSTEM</b>\n❌ Could not send to ${esc(target)} (HTTP ${r.status}).`);
      return;
    }
  }

  const emoji = target === "MIA" ? "👀" : "⚡";
  const reacted = await c.tgReact(chatId, ackMsgId, emoji);
  if (miaTranscript) {
    const preview = miaTranscript.length > 260 ? `${miaTranscript.slice(0, 255).trimEnd()}…` : miaTranscript;
    if (cbId) await c.tgToast(cbId, "👀 Transcribed & saved privately for Mia!");
    await c.tgSend(chatId, `<b>⚙️ #SYSTEM</b> · 🎤 → <b>🟡 #MIA</b>: <i>“${esc(preview)}”</i>`);
    return;
  }
  if (cbId) {
    await c.tgToast(cbId, target === "MIA" ? "👀 Queued privately for Mia" : `⚡ Sent to ${target}`);
    return;
  }
  if (reacted) return;

  if (target === "MIA") {
    await c.tgSend(chatId, "<b>⚙️ #SYSTEM</b> · Queued for 🟡 #MIA (<code>owner-chat/CHAT-MIA.md</code>).");
  } else if (target === "ALL") {
    await c.tgSend(chatId, "<b>⚙️ #SYSTEM</b> · Broadcast sent to 🟣 #PALLY, 🔵 #HYV &amp; 🟡 #MIA.");
  } else {
    const badge = target === "PALLY" ? "🟣 #PALLY" : "🔵 #HYV";
    const prefix = forwardedFrom ? `↪️ Forwarded ${esc(forwardedFrom)}` : voiceFileId ? "🎤 Voice" : "📤 Sent";
    await c.tgSend(chatId, `<i>${prefix} → ${badge}…</i>`);
  }
}

function sanitizeFileName(name, fallback = "file.bin") {
  const base = String(name || "").split(/[\\/]/).pop() || fallback;
  return base.replace(/[^A-Za-z0-9._-]+/g, "_").replace(/^[._]+/, "").slice(0, 60) || fallback;
}

async function handlePhotoSend(chatId, c, target, fileId, caption = "", ackMsgId = null, cbId = null) {
  const cap = String(caption || "").trim();
  let miaMediaPath = "";
  if (target === "MIA" || target === "ALL") {
    const { bytes, ext } = await c.tgDownloadFile(fileId);
    const stamp = new Date().toISOString().slice(0, 19).replace(/[-:]/g, "").replace("T", "-");
    miaMediaPath = `media/${stamp}.${ext}`;
    await c.putRepoBytes(OWNER_CHAT_REPO, "main", miaMediaPath, bytes, null, `Private screenshot for Mia (${stamp})`);
    await appendToMiaChat(c, "Screenshot", `File: \`${miaMediaPath}\`${cap ? `\n\n${cap}` : ""}`, "Private screenshot for Mia");
  }
  if (target === "PALLY" || target === "HYV" || target === "ALL") {
    const tgTarget = target === "ALL" ? "ALL" : target;
    const r = await c.dispatchMainWorkflow("bot-agent-chat.yml", {
      mode: "send",
      target: tgTarget,
      message: cap,
      voice_file_id: `photo:${fileId}`,
      wait_seconds: "120",
      count: "3",
    });
    if (!r.ok) {
      if (cbId) await c.tgToast(cbId, `❌ Failed (${r.status})`, true);
      else await c.tgSend(chatId, `<b>⚙️ #SYSTEM</b>\n❌ Could not send screenshot to ${esc(tgTarget)} (HTTP ${r.status}).`);
      return;
    }
  }
  const emoji = target === "MIA" ? "👀" : "⚡";
  const reacted = await c.tgReact(chatId, ackMsgId, emoji);
  if (cbId) {
    await c.tgToast(cbId, target === "MIA" ? "👀 Saved privately in owner-chat for Mia" : `⚡ Screenshot sent to ${target}`);
  } else if (!reacted) {
    await c.tgSend(chatId, target === "MIA" ? `<b>⚙️ #SYSTEM</b> · 📷 Saved privately in <code>owner-chat/${esc(miaMediaPath)}</code> for 🟡 #MIA.` : `<i>📷 Screenshot → ${esc(target)}…</i>`);
  }
}

async function handleDocumentSend(chatId, c, target, fileId, rawFileName, fileSize, caption = "", ackMsgId = null, cbId = null) {
  const cap = String(caption || "").trim();
  const safeName = sanitizeFileName(rawFileName, "document.bin");
  if (fileSize && fileSize > 20 * 1024 * 1024) {
    const msg = "⚠️ File exceeds Telegram's 20 MB bot limit.";
    if (cbId) await c.tgToast(cbId, msg, true);
    else await c.tgSend(chatId, `<b>⚙️ #SYSTEM</b>\n${msg}`);
    return;
  }
  let miaMediaPath = "";
  if (target === "MIA" || target === "ALL") {
    if (fileSize && fileSize > 6 * 1024 * 1024) {
      const msg = "⚠️ Files for Mia must be under 6 MB (Pally/Hyv accept up to 20 MB).";
      if (cbId) await c.tgToast(cbId, msg, true);
      else await c.tgSend(chatId, `<b>⚙️ #SYSTEM</b>\n${msg}`);
      if (target === "MIA") return;
    } else {
      const { bytes } = await c.tgDownloadFile(fileId);
      const stamp = new Date().toISOString().slice(0, 19).replace(/[-:]/g, "").replace("T", "-");
      miaMediaPath = `media/${stamp}-${safeName}`;
      await c.putRepoBytes(OWNER_CHAT_REPO, "main", miaMediaPath, bytes, null, `Private file for Mia (${safeName})`);
      await appendToMiaChat(c, "File", `File: \`${miaMediaPath}\`${cap ? `\n\n${cap}` : ""}`, `Private file for Mia (${safeName})`);
    }
  }
  if (target === "PALLY" || target === "HYV" || target === "ALL") {
    const tgTarget = target === "ALL" ? "ALL" : target;
    const r = await c.dispatchMainWorkflow("bot-agent-chat.yml", {
      mode: "send",
      target: tgTarget,
      message: cap,
      voice_file_id: `doc:${fileId}|${safeName}`,
      wait_seconds: "120",
      count: "3",
    });
    if (!r.ok) {
      if (cbId) await c.tgToast(cbId, `❌ Failed (${r.status})`, true);
      else await c.tgSend(chatId, `<b>⚙️ #SYSTEM</b>\n❌ Could not send file to ${esc(tgTarget)} (HTTP ${r.status}).`);
      return;
    }
  }
  const emoji = target === "MIA" ? "👀" : "⚡";
  const reacted = await c.tgReact(chatId, ackMsgId, emoji);
  if (cbId) {
    await c.tgToast(cbId, target === "MIA" ? `👀 Saved ${safeName} privately in owner-chat for Mia` : `⚡ Sent ${safeName} to ${target}`);
  } else if (!reacted) {
    await c.tgSend(chatId, target === "MIA" ? `<b>⚙️ #SYSTEM</b> · 📎 Saved privately in <code>owner-chat/${esc(miaMediaPath)}</code> for 🟡 #MIA.` : `<i>📎 ${esc(safeName)} → ${esc(target)}…</i>`);
  }
}

async function handleIdeaPicker(chatId, c, replyToMsgId, ideaText) {
  const clean = String(ideaText || "").trim();
  if (!clean) {
    await handleAskPrompt(chatId, c, "IDEA");
    return;
  }
  await c.tgSend(chatId, "<b>⚙️ #SYSTEM — 💡 Save idea to:</b>", {
    reply_to_message_id: replyToMsgId,
    reply_markup: {
      inline_keyboard: [
        [{ text: "🇪🇬 Arabic YT", callback_data: "idea:ar" }, { text: "🌍 English YT", callback_data: "idea:en" }],
        [{ text: "🧪 Labs", callback_data: "idea:labs" }, { text: "❌ Cancel", callback_data: "act:close" }],
      ],
    },
  });
}

async function handleIdeaSave(chatId, c, key, rawIdea, ackMsgId = null, cbId = null) {
  const spec = IDEA_TARGETS[key];
  if (!spec) throw new Error("Unknown idea target");
  const idea = String(rawIdea || "").replace(/^\/idea(?:@\S+)?\s*/i, "").trim();
  if (!idea) throw new Error("Could not find idea text — please send /idea again.");
  const stamp = new Date().toISOString().slice(0, 16).replace("T", " ") + " UTC";
  const existing = await c.getRepoFile(spec.repo, "main", spec.path);
  const base = existing ? existing.text.replace(/\s*$/, "\n") : `# Ideas Inbox — ${spec.label}\n\n`;
  const updated = `${base}- **${stamp}:** ${idea}\n`;
  await c.putRepoFile(spec.repo, "main", spec.path, updated, existing ? existing.sha : null, `Add quick idea from Telegram (${stamp})`);
  await appendToMiaChat(c, `${spec.label} Idea`, `Repo: \`${c.owner}/${spec.repo}\`\nFile: \`${spec.path}\`\n\n${idea}`, `Quick idea (${spec.repo})`);
  const reacted = await c.tgReact(chatId, ackMsgId, "👀");
  if (cbId) await c.tgToast(cbId, `💡 Saved to ${spec.label} & notified Mia!`);
  else if (!reacted) await c.tgSend(chatId, `<b>⚙️ #SYSTEM</b> · 💡 Saved to <code>${esc(spec.repo)}/${esc(spec.path)}</code> &amp; notified 🟡 #MIA.`);
}

async function handleHealth(chatId, c, env, editMsgId = null) {
  const [rateRes, rMain, rOwnerChat, rLabs, rYt, inboxC, miaC, bMain, bOwner, bLabs, bYt, botState] = await Promise.all([
    c.gh("/rate_limit"),
    c.gh(`/repos/${c.owner}/FFmpegGUI`),
    c.gh(`/repos/${c.owner}/${OWNER_CHAT_REPO}`),
    c.gh(`/repos/${c.owner}/labs`),
    c.gh(`/repos/${c.owner}/yt-channels`),
    c.gh(`/repos/${c.owner}/${MAIN_REPO}/commits?sha=agent-inbox&path=INBOX.md&per_page=1`),
    c.gh(`/repos/${c.owner}/${OWNER_CHAT_REPO}/commits?sha=main&path=CHAT-MIA.md&per_page=1`),
    c.gh(`/repos/${c.owner}/FFmpegGUI/actions/workflows/backup-gitlab.yml/runs?per_page=1`),
    c.gh(`/repos/${c.owner}/${OWNER_CHAT_REPO}/actions/workflows/backup-gitlab.yml/runs?per_page=1`),
    c.gh(`/repos/${c.owner}/labs/actions/workflows/backup-gitlab.yml/runs?per_page=1`),
    c.gh(`/repos/${c.owner}/yt-channels/actions/workflows/backup-gitlab.yml/runs?per_page=1`),
    c.getBotState().catch(() => ({ data: {} })),
  ]);

  const tgCheck = await c.dispatchMainWorkflow("bot-agent-chat.yml", {
    mode: "send",
    target: "HEALTH",
    message: "",
    voice_file_id: "",
    wait_seconds: "15",
    count: "1",
  });

  const ageOf = (res) => {
    const dt = res.ok && Array.isArray(res.json) && res.json[0]?.commit?.committer?.date;
    if (!dt) return "unknown";
    return `${formatAgeMins(Math.max(0, Math.floor((Date.now() - Date.parse(dt)) / 60000)))} ago`;
  };
  const fmtB = (name, r) => {
    const run = r.ok && r.json?.workflow_runs?.[0];
    const st = run ? run.conclusion || run.status : "none";
    return `${name} ${st === "success" ? "✅" : esc(st)}`;
  };
  const rem = rateRes.ok ? rateRes.json?.resources?.core?.remaining : null;
  const repoOk = (r) => (r.ok ? "✅" : `❌(${r.status})`);
  const hasAi = Boolean(env.AI && typeof env.AI.run === "function");
  const hasHook = Boolean(env.GH_WEBHOOK_SECRET);
  const { all: expiryLines } = formatExpiryLines(botState.data?.token_expiries);

  const detailParts = [
    `• <b>INBOX.md updated:</b> ${esc(ageOf(inboxC))}`,
    `• <b>owner-chat/CHAT-MIA.md:</b> ${esc(ageOf(miaC))}`,
    `• <b>GitLab backups:</b> ${fmtB("FFmpeg", bMain)} · ${fmtB("owner-chat", bOwner)} · ${fmtB("labs", bLabs)} · ${fmtB("yt", bYt)}`,
  ];
  if (expiryLines.length) {
    detailParts.push("<b>Token expiries:</b>", ...expiryLines);
  } else {
    detailParts.push("• <b>Token expiries:</b> none tracked (use <code>/expiry name YYYY-MM-DD</code>)");
  }

  const lines = [
    "<b>⚙️ #SYSTEM — 🩺 Health Check</b>",
    `• <b>Worker:</b> v${VERSION} ✅ · Whisper AI ${hasAi ? "✅" : "⚠️ off"} · Webhook ${hasHook ? "✅" : "⚠️ off"}`,
    `• <b>GitHub PAT:</b> ${rateRes.ok ? `✅ (${rem ?? "?"} req left)` : `❌ HTTP ${rateRes.status}`}`,
    `• <b>Repos:</b> FFmpeg ${repoOk(rMain)} · owner-chat ${repoOk(rOwnerChat)} · labs ${repoOk(rLabs)} · yt ${repoOk(rYt)}`,
    `• <b>Spare Telegram:</b> ${tgCheck.ok ? "⏳ verifying (~10s)…" : `❌ dispatch ${tgCheck.status}`}`,
    `<blockquote expandable>${detailParts.join("\n")}</blockquote>`,
  ];
  await c.tgPanel(chatId, editMsgId, lines.join("\n"), {
    inline_keyboard: [
      [{ text: "🔄 Refresh", callback_data: "act:health" }, { text: "⬅ Controls", callback_data: "tab:controls" }, { text: "✖ Close", callback_data: "act:close" }],
    ],
  });
}

async function handleExpiryCommand(chatId, c, arg) {
  const parts = String(arg || "").trim().split(/\s+/).filter(Boolean);
  const state = await c.getBotState();
  const expiries = { ...(state.data.token_expiries || {}) };

  if (parts.length === 0) {
    const { all } = formatExpiryLines(expiries);
    const body = all.length ? all.join("\n") : "No token expiry dates saved yet.";
    await c.tgSend(
      chatId,
      `<b>⚙️ #SYSTEM — 🔑 Token Expiries</b>\n${body}\n\n` +
        "<i>Set:</i> <code>/expiry bot-pat 2027-03-20</code>\n" +
        "<i>Remove:</i> <code>/expiry clear bot-pat</code>"
    );
    return;
  }

  if (parts[0].toLowerCase() === "clear" && parts[1]) {
    const key = parts[1].replace(/[^A-Za-z0-9._-]/g, "");
    delete expiries[key];
    await c.putBotState({ ...state.data, token_expiries: expiries }, state.sha, `Clear token expiry: ${key}`);
    await c.tgSend(chatId, `<b>⚙️ #SYSTEM</b> · 🗑️ Removed expiry tracker for <code>${esc(key)}</code>.`);
    return;
  }

  if (parts.length >= 2 && /^\d{4}-\d{2}-\d{2}$/.test(parts[1])) {
    const key = parts[0].replace(/[^A-Za-z0-9._-]/g, "");
    const dateStr = parts[1];
    expiries[key] = dateStr;
    await c.putBotState({ ...state.data, token_expiries: expiries }, state.sha, `Track token expiry: ${key} (${dateStr})`);
    await c.tgSend(chatId, `<b>⚙️ #SYSTEM</b> · ✅ Tracking <code>${esc(key)}</code> expiry on <code>${esc(dateStr)}</code> (I'll warn you 7 days early).`);
    return;
  }

  await c.tgSend(chatId, "<b>⚙️ #SYSTEM</b>\nUsage: <code>/expiry name YYYY-MM-DD</code> or <code>/expiry clear name</code>");
}

async function handleWake(chatId, c, cbId, actorRaw) {
  const actor = String(actorRaw || "").toUpperCase();
  if (actor !== "PALLY" && actor !== "HYV") return;
  const r = await c.dispatchMainWorkflow("agent-inbox-trigger.yml", {
    dry_run: false,
    force: true,
    test_alert: false,
    wake_target: actor,
  });
  await c.tgToast(cbId, r.ok ? `🔔 Waking ${actor} now...` : `❌ Wake failed (${r.status})`, !r.ok);
}

async function handleDiscuss(chatId, c, topic, ackMsgId = null) {
  const clean = String(topic || "").trim();
  if (!clean) {
    await handleAskPrompt(chatId, c, "DISCUSS");
    return;
  }
  const r = await c.dispatchMainWorkflow("bot-agent-chat.yml", {
    mode: "send",
    target: "HUDDLE",
    message: clean,
    voice_file_id: "",
    wait_seconds: "120",
    count: "2",
  });
  if (!r.ok) {
    await c.tgSend(chatId, `<b>⚙️ #SYSTEM</b>\n❌ Could not start Team Huddle (HTTP ${r.status}).`);
    return;
  }
  if (await c.tgReact(chatId, ackMsgId, "⚡")) return;
  await c.tgSend(chatId, "<i>💬 Team Huddle started → 🟣 #PALLY → 🔵 #HYV → 🟣 #PALLY…</i>");
}

async function handleCheckReply(chatId, c, cbId, actorRaw) {
  let actor = String(actorRaw || "").toUpperCase();
  if (actor === "HYVE") actor = "HYV";
  if (actor !== "PALLY" && actor !== "HYV") {
    if (cbId) await c.tgToast(cbId, "Pick Pally or Hyv", true);
    else await c.tgSend(chatId, "<b>⚙️ #SYSTEM</b>\nUsage: <code>/reply pally</code> or <code>/reply hyv</code>");
    return;
  }
  const r = await c.dispatchMainWorkflow("bot-agent-chat.yml", {
    mode: "fetch",
    target: actor,
    message: "",
    voice_file_id: "",
    wait_seconds: "0",
    count: "3",
  });
  if (cbId) await c.tgToast(cbId, r.ok ? `💬 Pulling ${actor} replies (~10s)...` : `❌ Failed (${r.status})`, !r.ok);
  else if (!r.ok) await c.tgSend(chatId, `<b>⚙️ #SYSTEM</b>\n❌ Fetch failed (HTTP ${r.status}).`);
}

async function handlePrs(chatId, c, editMsgId = null) {
  const r = await c.gh(`/repos/${c.owner}/${MAIN_REPO}/pulls?state=open&per_page=10`);
  if (!r.ok || !Array.isArray(r.json)) {
    await c.tgPanel(chatId, editMsgId, `<b>⚙️ #SYSTEM</b>\nCould not load PRs (HTTP ${r.status}).`, {
      inline_keyboard: [[{ text: "⬅ Back", callback_data: "tab:status" }, { text: "✖ Close", callback_data: "act:close" }]],
    });
    return;
  }
  if (r.json.length === 0) {
    await c.tgPanel(chatId, editMsgId, "<b>⚙️ #SYSTEM — 🔀 Open PRs</b>\nNo open Pull Requests right now.", {
      inline_keyboard: [[{ text: "⬅ Back", callback_data: "tab:status" }, { text: "✖ Close", callback_data: "act:close" }]],
    });
    return;
  }
  const lines = ["<b>⚙️ #SYSTEM — 🔀 Open PRs</b>"];
  const kb = [];
  for (const pr of r.json) {
    lines.push(`• <code>#${pr.number}</code> <b>${esc(pr.title)}</b> (<code>${esc(pr.head.ref)}</code> → <code>${esc(pr.base.ref)}</code>)`);
    kb.push([
      { text: `🔀 Merge #${pr.number}`, callback_data: `m:ask:${pr.number}` },
      { text: `💬 Changes #${pr.number}`, callback_data: `pr:chg:${pr.number}` },
    ]);
  }
  kb.push([{ text: "⬅ Back", callback_data: "tab:status" }, { text: "✖ Close", callback_data: "act:close" }]);
  await c.tgPanel(chatId, editMsgId, lines.join("\n"), { inline_keyboard: kb });
}

async function handlePrRequestChangesSubmit(chatId, c, prNum, note) {
  const prRes = await c.gh(`/repos/${c.owner}/${MAIN_REPO}/pulls/${prNum}`);
  if (!prRes.ok || !prRes.json) {
    await c.tgSend(chatId, `<b>⚙️ #SYSTEM</b>\nPR #${esc(prNum)} not found (HTTP ${prRes.status}).`);
    return;
  }
  const pr = prRes.json;
  await c.gh(`/repos/${c.owner}/${MAIN_REPO}/issues/${prNum}/comments`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ body: `**Owner requested changes (via Telegram):**\n\n${note}` }),
  });
  const inbox = await c.getInbox();
  const nextRound = String((Number.parseInt(inbox.parsed.round, 10) || 0) + 1);
  const updated =
    `TASK_ID: pr-${prNum}-changes\nBRANCH: ${pr.head.ref}\nHEAD_SHA: ${pr.head.sha}\nBASE_SHA: ${pr.base.sha}\n` +
    `NEXT: PALLY\nROUND: ${nextRound}\nAUTO_ROUNDS: 0\nPAUSED: false\nPR_URL: ${pr.html_url}\n\n` +
    `## Owner Requested Changes on PR #${prNum}\n\n${note}\n`;
  await c.putInbox(updated, inbox.sha, `Owner requested changes on PR #${prNum} via Telegram`);
  await c.tgSend(chatId, `<b>⚙️ #SYSTEM</b> · Commented on <code>PR #${esc(prNum)}</code> &amp; woke 🟣 #PALLY (Auto 0/4).`);
}

async function handleMergeAsk(chatId, c, prNum, editMsgId = null) {
  const r = await c.gh(`/repos/${c.owner}/${MAIN_REPO}/pulls/${prNum}`);
  if (!r.ok || !r.json) {
    await c.tgPanel(chatId, editMsgId, `<b>⚙️ #SYSTEM</b>\nPR #${esc(prNum)} not found.`, {
      inline_keyboard: [[{ text: "⬅ PRs", callback_data: "act:prs" }, { text: "✖ Close", callback_data: "act:close" }]],
    });
    return;
  }
  const pr = r.json;
  if (pr.state !== "open") {
    await c.tgPanel(chatId, editMsgId, `<b>⚙️ #SYSTEM</b>\nPR <code>#${pr.number}</code> is already <b>${esc(pr.state)}</b>.`, {
      inline_keyboard: [[{ text: "⬅ PRs", callback_data: "act:prs" }, { text: "✖ Close", callback_data: "act:close" }]],
    });
    return;
  }
  const willDelete = !PROTECTED_BRANCHES.has(pr.head.ref);
  const msg =
    `<b>⚙️ #SYSTEM — Confirm Merge?</b>\n` +
    `<b>PR #${pr.number}:</b> ${esc(pr.title)}\n` +
    `<code>${esc(pr.head.ref)}</code> → <code>${esc(pr.base.ref)}</code>${willDelete ? " (auto-deletes branch)" : ""}\n` +
    `${pr.changed_files} file(s) · <code>+${pr.additions}/-${pr.deletions}</code>`;
  await c.tgPanel(chatId, editMsgId, msg, {
    inline_keyboard: [[{ text: `✅ Confirm Merge #${pr.number}`, callback_data: `m:go:${pr.number}` }, { text: "❌ Cancel", callback_data: "act:prs" }]],
  });
}

async function handleMergeConfirm(chatId, c, prNum, editMsgId = null) {
  const prRes = await c.gh(`/repos/${c.owner}/${MAIN_REPO}/pulls/${prNum}`);
  if (!prRes.ok || !prRes.json) {
    await c.tgPanel(chatId, editMsgId, `<b>⚙️ #SYSTEM</b>\nPR #${esc(prNum)} not found.`, {
      inline_keyboard: [[{ text: "✖ Close", callback_data: "act:close" }]],
    });
    return;
  }
  const pr = prRes.json;
  const mRes = await c.gh(`/repos/${c.owner}/${MAIN_REPO}/pulls/${prNum}/merge`, {
    method: "PUT",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ merge_method: "merge" }),
  });
  if (!mRes.ok) {
    await c.tgPanel(chatId, editMsgId, `<b>⚙️ #SYSTEM</b>\n❌ Merge failed for <code>#${prNum}</code> (HTTP ${mRes.status}): ${esc(mRes.json?.message || mRes.text)}`, {
      inline_keyboard: [[{ text: "⬅ PRs", callback_data: "act:prs" }, { text: "✖ Close", callback_data: "act:close" }]],
    });
    return;
  }
  const extras = [];
  if (!PROTECTED_BRANCHES.has(pr.head.ref)) {
    const del = await c.gh(`/repos/${c.owner}/${MAIN_REPO}/git/refs/heads/${encodeURI(pr.head.ref)}`, { method: "DELETE" });
    if (del.ok) extras.push(`Deleted <code>${esc(pr.head.ref)}</code>`);
  }
  try {
    const inbox = await c.getInbox();
    if (inbox.parsed.branch === pr.head.ref) {
      await c.putInbox(updateInboxHeaders(inbox.text, { NEXT: "NONE", AUTO_ROUNDS: "0", PAUSED: "false" }), inbox.sha, `Mark ${inbox.parsed.taskId} merged via PR #${prNum}`);
      extras.push("<code>INBOX.md</code> → <b>NONE</b>");
    }
  } catch {
    // non-fatal
  }
  await c.tgPanel(
    chatId,
    editMsgId,
    `<b>⚙️ #SYSTEM — ✅ Merged PR #${pr.number}</b>\n${esc(pr.title)} → <code>${esc(pr.base.ref)}</code>${extras.length ? "\n" + extras.join(" · ") : ""}`,
    { inline_keyboard: [[{ text: "📊 Live Card", callback_data: "act:status" }, { text: "✖ Close", callback_data: "act:close" }]] }
  );
}

async function handleRevertAsk(chatId, c, editMsgId = null) {
  const r = await c.gh(`/repos/${c.owner}/${MAIN_REPO}/pulls?state=closed&base=${TRUSTED_REF}&sort=updated&direction=desc&per_page=10`);
  const merged = r.ok && Array.isArray(r.json) ? r.json.find((p) => p.merged_at && p.merge_commit_sha) : null;
  if (!merged) {
    await c.tgPanel(chatId, editMsgId, `<b>⚙️ #SYSTEM — ⏪ Revert Last PR</b>\nNo merged PR found on <code>${TRUSTED_REF}</code>.`, {
      inline_keyboard: [[{ text: "⬅ Controls", callback_data: "tab:controls" }, { text: "✖ Close", callback_data: "act:close" }]],
    });
    return;
  }
  const msg =
    `<b>⚙️ #SYSTEM — ⏪ Confirm Revert PR?</b>\n` +
    `<b>PR #${merged.number}:</b> ${esc(merged.title)}\n` +
    `Merge commit: <code>${esc(merged.merge_commit_sha.slice(0, 7))}</code>\n` +
    `<i>Opens a clean Revert PR into <code>${TRUSTED_REF}</code> for your 1-tap merge (respects Hard PR Lock).</i>`;
  await c.tgPanel(chatId, editMsgId, msg, {
    inline_keyboard: [[{ text: `⏪ Open Revert for #${merged.number}`, callback_data: `rev:go:${merged.number}` }, { text: "❌ Cancel", callback_data: "tab:controls" }]],
  });
}

async function handleRevertGo(chatId, c, prNum, editMsgId = null) {
  const prRes = await c.gh(`/repos/${c.owner}/${MAIN_REPO}/pulls/${prNum}`);
  const pr = prRes.ok ? prRes.json : null;
  if (!pr || !pr.merge_commit_sha) {
    await c.tgPanel(chatId, editMsgId, `<b>⚙️ #SYSTEM</b>\nCould not find merge commit for PR #${esc(prNum)}.`, {
      inline_keyboard: [[{ text: "⬅ Controls", callback_data: "tab:controls" }, { text: "✖ Close", callback_data: "act:close" }]],
    });
    return;
  }
  const d = await c.dispatchMainWorkflow("bot-revert-pr.yml", {
    pr_number: String(pr.number),
    merge_sha: String(pr.merge_commit_sha),
    pr_title: String(pr.title || "").slice(0, 120),
  });
  await c.tgPanel(
    chatId,
    editMsgId,
    d.ok
      ? `<b>⚙️ #SYSTEM — ⏪ Revert Started</b>\nCreating clean Revert PR for <code>#${pr.number}</code> (~15s). You'll get a 1-tap Merge card once ready.`
      : `<b>⚙️ #SYSTEM</b>\n❌ Revert dispatch failed (HTTP ${d.status}).`,
    { inline_keyboard: [[{ text: "⬅ Controls", callback_data: "tab:controls" }, { text: "✖ Close", callback_data: "act:close" }]] }
  );
}

async function handleRepoBrowser(chatId, c, repo, prefix, subpath = "", editMsgId = null) {
  const clean = subpath.replace(/^\/+/, "");
  const apiPath = clean ? `/repos/${c.owner}/${repo}/contents/${encodeURI(clean)}?ref=main` : `/repos/${c.owner}/${repo}/contents?ref=main`;
  const r = await c.gh(apiPath);
  if (!r.ok || !Array.isArray(r.json)) {
    await c.tgPanel(chatId, editMsgId, `<b>⚙️ #SYSTEM</b>\nCould not browse <code>${esc(repo)}/${esc(clean)}</code>.`, {
      inline_keyboard: [[{ text: "⬅ Back", callback_data: "tab:files" }, { text: "✖ Close", callback_data: "act:close" }]],
    });
    return;
  }
  const kb = [];
  for (const item of r.json) {
    if (item.name.startsWith(".")) continue; // Hide .github and .bot internals
    const full = clean ? `${clean}/${item.name}` : item.name;
    const cb = item.type === "dir" ? `d:${prefix}:${full}` : `r:${prefix}:${full}`;
    if (utf8Len(cb) <= 64) kb.push([{ text: `${item.type === "dir" ? "📁" : "📄"} ${item.name}${item.type === "dir" ? "/" : ""}`, callback_data: cb }]);
  }
  const nav = [];
  const rootCb = repo === "yt-channels" ? "act:yt" : repo === "labs" ? "act:labs" : "act:oc";
  if (clean) nav.push({ text: "⬅ Root", callback_data: rootCb });
  else nav.push({ text: "⬅ Files", callback_data: "tab:files" });
  nav.push({ text: "✖ Close", callback_data: "act:close" });
  kb.push(nav);
  await c.tgPanel(chatId, editMsgId, `<b>⚙️ #SYSTEM — ${esc(repo)}${clean ? "/" + esc(clean) : ""}</b>\nTap any folder or file:`, { inline_keyboard: kb.slice(0, 18) });
}

async function handleInboxDoc(chatId, c) {
  const { text, parsed } = await c.getInbox();
  await c.tgSendDoc(chatId, "INBOX.md", new TextEncoder().encode(text), `<b>⚙️ #SYSTEM</b> · <code>${esc(parsed.taskId)}</code> · Next <b>${esc(parsed.next)}</b> · Round ${esc(parsed.round)}`);
}

async function handleReportsList(chatId, c, editMsgId = null) {
  const [handoffs, contexts] = await Promise.all([
    c.gh(`/repos/${c.owner}/${MAIN_REPO}/contents/docs/handoff?ref=${TRUSTED_REF}`),
    c.gh(`/repos/${c.owner}/${MAIN_REPO}/contents/docs/context?ref=agent-inbox`),
  ]);
  const kb = [];
  const add = (prefix, icon, res) => {
    if (!res.ok || !Array.isArray(res.json)) return;
    for (const item of res.json) {
      if (item.type !== "file" || !item.name.endsWith(".md")) continue;
      const cb = `${prefix}${item.name}`;
      if (utf8Len(cb) <= 64) kb.push([{ text: `${icon} ${item.name}`, callback_data: cb }]);
    }
  };
  add("r:c:", "🧠", contexts);
  add("r:h:", "📋", handoffs);
  kb.push([{ text: "⬅ Files", callback_data: "tab:files" }, { text: "✖ Close", callback_data: "act:close" }]);
  await c.tgPanel(chatId, editMsgId, "<b>⚙️ #SYSTEM — 📑 Reports</b>\nTap any report to download:", { inline_keyboard: kb.slice(0, 16) });
}

async function handleFileDownload(chatId, c, repo, branch, path) {
  const cleanPath = path.replace(/^\/+/, "");
  const refQuery = branch ? `?ref=${encodeURIComponent(branch)}` : "";
  const r = await c.gh(`/repos/${c.owner}/${repo}/contents/${encodeURI(cleanPath)}${refQuery}`);
  if (!r.ok || !r.json) {
    await c.tgSend(chatId, `<b>⚙️ #SYSTEM</b>\nFile not found: <code>${esc(repo)}/${esc(cleanPath)}</code>.`);
    return;
  }
  if (Array.isArray(r.json)) {
    await c.tgSend(chatId, `<b>⚙️ #SYSTEM</b> — <code>${esc(repo)}/${esc(cleanPath)}</code>\n${r.json.map((i) => esc(i.name)).slice(0, 25).join("\n")}`);
    return;
  }
  if (r.json.size > 10 * 1024 * 1024) {
    await c.tgSend(chatId, `<b>⚙️ #SYSTEM</b>\nFile too large (${(r.json.size / 1048576).toFixed(1)} MB):\n${esc(r.json.html_url)}`);
    return;
  }
  const bytes = r.json.content
    ? decodeBase64ToBytes(r.json.content)
    : await c.ghRaw(`/repos/${c.owner}/${repo}/contents/${encodeURI(cleanPath)}${refQuery}`);
  await c.tgSendDoc(chatId, cleanPath.split("/").pop() || "file.txt", bytes, `<b>⚙️ #SYSTEM</b> · <code>${esc(repo)}/${esc(cleanPath)}</code>`);
}

async function handleInboxOwnerDecision(chatId, c, note, ackMsgId = null, cbId = null) {
  const clean = String(note || "").trim();
  if (!clean) return;
  const inbox = await c.getInbox();
  const nextRound = String((Number.parseInt(inbox.parsed.round, 10) || 0) + 1);
  const stamp = new Date().toISOString().slice(0, 19).replace("T", " ") + " UTC";
  const withHdr = updateInboxHeaders(inbox.text, {
    NEXT: "PALLY",
    ROUND: nextRound,
    AUTO_ROUNDS: "0",
    PAUSED: "false",
  });
  const updated = `${withHdr.replace(/\s*$/, "")}\n\n## Owner Decision (${stamp}, via Telegram)\n\n${clean}\n`;
  await c.putInbox(updated, inbox.sha, `Owner decision -> NEXT: PALLY (round ${nextRound}, reset 0/4)`);
  if (cbId) {
    await c.tgToast(cbId, `▶️ Sent "${clean.slice(0, 30)}" → waking 🟣 #PALLY (Round ${nextRound})!`);
    return;
  }
  if (await c.tgReact(chatId, ackMsgId, "⚡")) return;
  await c.tgSend(chatId, `<b>⚙️ #SYSTEM</b> · ▶️ Sent your choice to 🟣 #PALLY (Round ${esc(nextRound)}, Auto 0/4).`);
}

async function handleEndTaskAsk(chatId, c, editMsgId = null) {
  const inbox = await c.getInbox();
  const p = inbox.parsed;
  await c.tgPanel(
    chatId,
    editMsgId,
    `<b>⚙️ #SYSTEM — 🛑 End Current Task?</b>\nTask: <code>${esc(p.taskId)}</code> · Next: <b>${esc(p.next)}</b> · Round ${esc(p.round)}\n<i>Sets <code>NEXT: NONE</code> and stops all auto-wakes for this task.</i>`,
    {
      inline_keyboard: [[{ text: "✅ Confirm End Task", callback_data: "task:end_go" }, { text: "❌ Cancel", callback_data: "tab:controls" }]],
    }
  );
}

async function handleEndTaskGo(chatId, c, editMsgId = null) {
  const inbox = await c.getInbox();
  const stamp = new Date().toISOString().slice(0, 19).replace("T", " ") + " UTC";
  const withHdr = updateInboxHeaders(inbox.text, { NEXT: "NONE", AUTO_ROUNDS: "0", PAUSED: "false" });
  const updated = `${withHdr.replace(/\s*$/, "")}\n\n## Owner Ended Task (${stamp}, via Telegram)\n\nTask closed from Telegram controls.\n`;
  await c.putInbox(updated, inbox.sha, `Owner ended task ${inbox.parsed.taskId} -> NEXT: NONE`);
  await c.tgPanel(chatId, editMsgId, `<b>⚙️ #SYSTEM — 🛑 Task Closed</b>\n<code>${esc(inbox.parsed.taskId)}</code> set to <b>NEXT: NONE</b>.`, {
    inline_keyboard: [[{ text: "⬅ Controls", callback_data: "tab:controls" }, { text: "✖ Close", callback_data: "act:close" }]],
  });
}

async function handleTurnPick(chatId, c, editMsgId = null) {
  const inbox = await c.getInbox();
  const p = inbox.parsed;
  await c.tgPanel(
    chatId,
    editMsgId,
    `<b>⚙️ #SYSTEM — 👉 Switch Active Turn</b>\nTask: <code>${esc(p.taskId)}</code> · Currently: <b>${esc(p.next)}</b> (Round ${esc(p.round)})\nWho should take the next turn?`,
    {
      inline_keyboard: [
        [
          { text: "🟣 Pally", callback_data: "turn:set:PALLY" },
          { text: "🔵 Hyv", callback_data: "turn:set:HYV" },
          { text: "🟡 Mia", callback_data: "turn:set:MIA" },
        ],
        [{ text: "⬅ Controls", callback_data: "tab:controls" }, { text: "✖ Close", callback_data: "act:close" }],
      ],
    }
  );
}

async function handleTurnSet(chatId, c, actor, editMsgId = null) {
  if (!["PALLY", "HYV", "MIA"].includes(actor)) return;
  const inbox = await c.getInbox();
  const nextRound = String((Number.parseInt(inbox.parsed.round, 10) || 0) + 1);
  const stamp = new Date().toISOString().slice(0, 19).replace("T", " ") + " UTC";
  const updates = { NEXT: actor, ROUND: nextRound, PAUSED: "false" };
  if (inbox.parsed.autoRounds >= 4) updates.AUTO_ROUNDS = "0";
  const withHdr = updateInboxHeaders(inbox.text, updates);
  const updated = `${withHdr.replace(/\s*$/, "")}\n\n## Owner Switched Turn (${stamp}, via Telegram)\n\nHanded turn directly to ${actor}.\n`;
  await c.putInbox(updated, inbox.sha, `Owner switched turn -> NEXT: ${actor} (round ${nextRound})`);
  const badge = actor === "PALLY" ? "🟣 #PALLY" : actor === "HYV" ? "🔵 #HYV" : "🟡 #MIA";
  await c.tgPanel(chatId, editMsgId, `<b>⚙️ #SYSTEM — 👉 Turn Switched</b>\nNow waiting on <b>${badge}</b> (Round ${esc(nextRound)}).`, {
    inline_keyboard: [[{ text: "📊 Live Card", callback_data: "act:status" }, { text: "✖ Close", callback_data: "act:close" }]],
  });
}

async function handlePauseResumeReset(chatId, c, cbId, mode) {
  const inbox = await c.getInbox();
  let label = "";
  const isWaitingOwner = inbox.parsed.next === "OWNER" || inbox.parsed.next === "NONE";
  if (mode === "pause") {
    await c.putInbox(updateInboxHeaders(inbox.text, { PAUSED: "true" }), inbox.sha, "Pause agent-inbox auto-loop from Telegram");
    label = `⏸ Loop PAUSED (was ${inbox.parsed.next})`;
  } else if (mode === "reset" || (mode === "resume" && isWaitingOwner)) {
    const nextRound = String((Number.parseInt(inbox.parsed.round, 10) || 0) + 1);
    if (isWaitingOwner) {
      const stamp = new Date().toISOString().slice(0, 19).replace("T", " ") + " UTC";
      const withHdr = updateInboxHeaders(inbox.text, { NEXT: "PALLY", ROUND: nextRound, AUTO_ROUNDS: "0", PAUSED: "false" });
      const updated = `${withHdr.replace(/\s*$/, "")}\n\n## Owner Decision (${stamp}, via Telegram)\n\nContinue with Mia's recommended option (loop reset 0/4).\n`;
      await c.putInbox(updated, inbox.sha, `Owner reset 0/4 & continue -> NEXT: PALLY (round ${nextRound})`);
      label = `▶️ Reset 0/4 → waking 🟣 #PALLY (Round ${nextRound})!`;
    } else {
      await c.putInbox(updateInboxHeaders(inbox.text, { AUTO_ROUNDS: "0", PAUSED: "false" }), inbox.sha, "Reset AUTO_ROUNDS to 0 from Telegram");
      label = `🔄 Reset to 0/4 (${inbox.parsed.next})`;
    }
  } else if (mode === "resume") {
    await c.putInbox(updateInboxHeaders(inbox.text, { PAUSED: "false" }), inbox.sha, "Resume agent-inbox auto-loop from Telegram");
    label = `▶ Loop RESUMED (${inbox.parsed.next})`;
  }
  if (cbId) await c.tgToast(cbId, label, false);
  else await c.tgSend(chatId, `<b>⚙️ #SYSTEM</b> · ${esc(label)}`);
}

export function extractTaskFromConfirm(text) {
  const s = String(text || "");
  const marker = "New task:\n";
  const idx = s.indexOf(marker);
  return idx === -1 ? "" : s.slice(idx + marker.length).trim();
}

async function handleNewTask(chatId, c, description, opts = {}) {
  const desc = String(description || "").trim();
  if (!desc) {
    await handleAskPrompt(chatId, c, "TASK");
    return;
  }
  const inbox = await c.getInbox();
  const isBusy = !opts.force && !inbox.parsed.paused && ["PALLY", "HYV", "MIA"].includes(inbox.parsed.next);
  if (isBusy) {
    const preview = desc.length > 2200 ? `${desc.slice(0, 2185).trimEnd()}\n…[truncated]` : desc;
    await c.tgSend(
      chatId,
      `<b>⚙️ #SYSTEM — ⚠️ Replace Active Task?</b>\n` +
        `Active: <code>${esc(inbox.parsed.taskId)}</code> (Next: <b>${esc(inbox.parsed.next)}</b> · Round ${esc(inbox.parsed.round)})\n\n` +
        `New task:\n<blockquote expandable>${esc(preview)}</blockquote>`,
      {
        reply_markup: {
          inline_keyboard: [[{ text: "✅ Replace & Start", callback_data: "task:go" }, { text: "❌ Keep Current", callback_data: "act:close" }]],
        },
      }
    );
    return;
  }

  const headRes = await c.gh(`/repos/${c.owner}/${MAIN_REPO}/git/ref/heads/${TRUSTED_REF}`);
  const baseSha = headRes.ok && headRes.json?.object?.sha ? headRes.json.object.sha : TRUSTED_REF;
  const slug = `task-${new Date().toISOString().slice(0, 16).replace(/[-:T]/g, "")}`;
  const newDoc =
    `TASK_ID: ${slug}\nBRANCH: none\nHEAD_SHA: ${baseSha}\nBASE_SHA: ${baseSha}\nNEXT: PALLY\nROUND: 1\nAUTO_ROUNDS: 0\nPAUSED: false\n\n` +
    `## Owner Task (from Telegram)\n\n${desc}\n\n` +
    `Pally: inspect the codebase, find the best approach, and ask me plain-English choices (what it does, benefit, cost, your pick) if anything is ambiguous before building.\n`;
  await c.putInbox(newDoc, inbox.sha, `New owner task from Telegram: ${slug}`);
  const msgHtml = `<b>⚙️ #SYSTEM</b> · 🚀 Started <code>${esc(slug)}</code> → waking 🟣 #PALLY.`;
  if (opts.editMsgId) await c.tgPanel(chatId, opts.editMsgId, msgHtml, { inline_keyboard: [] });
  else await c.tgSend(chatId, msgHtml);
}

async function handleBackup(chatId, c, cbId) {
  const results = await Promise.all(
    ALL_REPOS.map(async (repo) => {
      const ref = repo === MAIN_REPO ? TRUSTED_REF : "main";
      const r = await c.gh(`/repos/${c.owner}/${repo}/actions/workflows/backup-gitlab.yml/dispatches`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ ref }),
      });
      return `${repo}:${r.ok ? "✅" : r.status}`;
    })
  );
  const summary = `💾 Backups: ${results.join(" ")}`;
  if (cbId) await c.tgToast(cbId, summary, false);
  else await c.tgSend(chatId, `<b>⚙️ #SYSTEM</b> · ${esc(summary)}`);
}

async function handleApk(chatId, c, cbId, branchArg = "", variant = "release") {
  let branch = String(branchArg || "").trim();
  if (!branch) {
    try {
      const inbox = await c.getInbox();
      if (inbox.parsed.branch && inbox.parsed.branch !== "none" && !inbox.parsed.branch.includes(" ")) branch = inbox.parsed.branch;
    } catch {
      // ignore
    }
  }
  const r = await c.dispatchMainWorkflow("bot-send-apk.yml", { branch, variant });
  if (cbId) await c.tgToast(cbId, r.ok ? `📱 Sending ${variant} APK (~20s)...` : `❌ APK failed (${r.status})`, !r.ok);
  else if (!r.ok) await c.tgSend(chatId, `<b>⚙️ #SYSTEM</b>\n❌ APK dispatch failed (HTTP ${r.status}).`);
}

export async function handleGithubWebhook(request, env, fetchImpl = fetch) {
  const rawBody = await request.text();
  const sig = request.headers.get("X-Hub-Signature-256") || "";
  if (!env.GH_WEBHOOK_SECRET || !(await verifyGithubSignature(env.GH_WEBHOOK_SECRET, rawBody, sig))) {
    return new Response("Unauthorized", { status: 401 });
  }
  const event = (request.headers.get("X-GitHub-Event") || "").toLowerCase();
  if (event === "ping") {
    return new Response(JSON.stringify({ ok: true, pong: true }), { status: 200, headers: { "Content-Type": "application/json" } });
  }
  if (event !== "push") {
    return new Response(JSON.stringify({ ok: true, ignored: event }), { status: 200, headers: { "Content-Type": "application/json" } });
  }
  let payload;
  try {
    payload = JSON.parse(rawBody);
  } catch {
    return new Response("Bad Request", { status: 400 });
  }
  const c = makeClients(env, fetchImpl);
  const expectedRepo = `${c.owner}/${MAIN_REPO}`.toLowerCase();
  const repoFull = String(payload?.repository?.full_name || "").toLowerCase();
  if (repoFull !== expectedRepo || payload?.ref !== "refs/heads/agent-inbox") {
    return new Response(JSON.stringify({ ok: true, skipped: "ref_or_repo" }), { status: 200, headers: { "Content-Type": "application/json" } });
  }
  const commits = Array.isArray(payload.commits) ? payload.commits : [];
  if (payload.head_commit && !commits.length) commits.push(payload.head_commit);
  const touchedInbox = commits.some((cm) => {
    const files = [...(cm?.added || []), ...(cm?.modified || [])];
    return files.includes("INBOX.md");
  });
  if (!touchedInbox) {
    return new Response(JSON.stringify({ ok: true, skipped: "no_inbox_change" }), { status: 200, headers: { "Content-Type": "application/json" } });
  }

  const disp = await c.dispatchMainWorkflow("agent-inbox-trigger.yml", {
    dry_run: false,
    force: false,
    test_alert: false,
    wake_target: "",
  });
  if (disp.ok && payload.after) {
    try {
      const st = await c.getBotState();
      if (st.data.last_dispatched_inbox_sha !== payload.after) {
        await c.putBotState({ ...st.data, last_dispatched_inbox_sha: payload.after }, st.sha, "Record dispatched INBOX.md SHA");
      }
    } catch {
      // non-fatal
    }
  }
  return new Response(JSON.stringify({ ok: disp.ok, dispatched: disp.ok, status: disp.status }), {
    status: disp.ok ? 200 : 502,
    headers: { "Content-Type": "application/json" },
  });
}

export async function runCron(cronExpr, env, fetchImpl = fetch, now = new Date()) {
  const c = makeClients(env, fetchImpl);
  const chatId = String(env.TG_OWNER_CHAT_ID || "").trim();
  if (!chatId) return { ok: false, reason: "no_owner_chat_id" };
  const nowMs = now.getTime();
  const quiet = isCairoQuietHours(now);

  if (cronExpr === "0 2 * * *") {
    const failures = [];
    for (const repo of ALL_REPOS) {
      const ref = repo === MAIN_REPO ? TRUSTED_REF : "main";
      const r = await c.gh(`/repos/${c.owner}/${repo}/actions/workflows/backup-gitlab.yml/dispatches`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ ref }),
      });
      if (!r.ok) failures.push(`${repo} (HTTP ${r.status})`);
    }
    if (failures.length) {
      await c.tgSend(chatId, `<b>⚙️ #SYSTEM — ⚠️ Nightly Backup Issue</b>\nCould not trigger: ${esc(failures.join(", "))}`, {
        disable_notification: quiet,
      });
    }
    return { ok: true, cron: cronExpr, failures };
  }

  if (cronExpr === "0 7 * * *") {
    const sinceIso = new Date(nowMs - 24 * 3600 * 1000).toISOString();
    const [cMain, cInbox, cOwner, cLabs, cYt, prsRes, inboxRes, miaFile, botState] = await Promise.all([
      c.gh(`/repos/${c.owner}/FFmpegGUI/commits?sha=${TRUSTED_REF}&since=${sinceIso}&per_page=10`),
      c.gh(`/repos/${c.owner}/FFmpegGUI/commits?sha=agent-inbox&since=${sinceIso}&per_page=10`),
      c.gh(`/repos/${c.owner}/${OWNER_CHAT_REPO}/commits?since=${sinceIso}&per_page=10`),
      c.gh(`/repos/${c.owner}/labs/commits?since=${sinceIso}&per_page=10`),
      c.gh(`/repos/${c.owner}/yt-channels/commits?since=${sinceIso}&per_page=10`),
      c.gh(`/repos/${c.owner}/FFmpegGUI/pulls?state=open&per_page=5`),
      c.getInbox().catch(() => null),
      c.getRepoFile(OWNER_CHAT_REPO, "main", "CHAT-MIA.md").catch(() => null),
      c.getBotState().catch(() => ({ data: {} })),
    ]);
    const list = (r) => (r.ok && Array.isArray(r.json) ? r.json : []);
    const mainC = list(cMain), inboxC = list(cInbox), ownC = list(cOwner), labC = list(cLabs), ytC = list(cYt), openPrs = list(prsRes);
    const nextActor = inboxRes ? inboxRes.parsed.next : "NONE";
    const miaWaiting = Boolean(miaFile && /^STATUS:\s*WAITING_FOR_MIA\b/im.test(miaFile.text));
    const { warnings: expiryWarnings } = formatExpiryLines(botState.data?.token_expiries, nowMs);

    const totalActivity = mainC.length + inboxC.length + ownC.length + labC.length + ytC.length + openPrs.length;
    if (totalActivity === 0 && nextActor === "NONE" && !miaWaiting && expiryWarnings.length === 0) {
      return { ok: true, cron: cronExpr, sent: false };
    }

    const lines = ["<b>⚙️ #SYSTEM — ☀️ Morning Brief (24h)</b>"];
    if (expiryWarnings.length) {
      lines.push("<b>🔑 Token Expiry Warning:</b>", ...expiryWarnings);
    }
    lines.push(
      `• <b>Activity:</b> ${mainC.length} <code>linux-desktop</code> · ${inboxC.length} handoffs · ${ownC.length} <code>owner-chat</code> · ${ytC.length} <code>yt</code> · ${labC.length} <code>labs</code> · ${openPrs.length} open PR(s)`
    );
    if (inboxRes) {
      const p = inboxRes.parsed;
      lines.push(`• <b>Task:</b> <code>${esc(p.taskId)}</code> · Next <b>${esc(p.next)}</b>${p.paused ? " [PAUSED]" : ""} · Round ${esc(p.round)} (${p.autoRounds}/4)`);
    }
    if (miaWaiting) lines.push("• <b>🟡 Mia:</b> waiting on your unread message in <code>owner-chat</code>");
    if (openPrs.length) {
      const prList = openPrs.slice(0, 4).map((p) => `• <code>#${p.number}</code> ${esc(String(p.title || "").slice(0, 55))}`).join("\n");
      lines.push(`<blockquote expandable>${prList}</blockquote>`);
    }
    await c.tgSend(chatId, lines.join("\n"), {
      disable_notification: quiet,
      reply_markup: { inline_keyboard: [[{ text: "📊 Live Card", callback_data: "act:status" }, { text: "✖ Close", callback_data: "act:close" }]] },
    });
    return { ok: true, cron: cronExpr, sent: true, expiryWarnings: expiryWarnings.length };
  }

  // Default / 5-minute cron (`*/5 * * * *`):
  // 1) Dispatch 5-min watcher ONLY if no Telethon workflow is already running/queued (never evict a live direct chat!)
  const [inProgRes, queuedRes] = await Promise.all([
    c.gh(`/repos/${c.owner}/${MAIN_REPO}/actions/runs?status=in_progress&per_page=10`),
    c.gh(`/repos/${c.owner}/${MAIN_REPO}/actions/runs?status=queued&per_page=10`),
  ]);
  const activeRuns = [
    ...(inProgRes.ok && Array.isArray(inProgRes.json?.workflow_runs) ? inProgRes.json.workflow_runs : []),
    ...(queuedRes.ok && Array.isArray(queuedRes.json?.workflow_runs) ? queuedRes.json.workflow_runs : []),
  ];
  const telethonWorkflows = new Set([
    "Agent inbox Telegram trigger",
    "Bot direct agent chat & reply check",
    "Bot delayed agent question watcher",
  ]);
  const telethonBusy = activeRuns.some((r) => telethonWorkflows.has(r.name));
  const watchDisp = telethonBusy
    ? { ok: true, skippedBusy: true }
    : await c.dispatchMainWorkflow("bot-agent-question-watch.yml", { dry_run: false, replay_latest: false });

  // 2) Missed-webhook safety net + Daytime-only Stall Watchdog for INBOX.md & owner-chat/CHAT-MIA.md
  const [stateObj, inboxRes, inboxCommits, miaFile, miaCommits] = await Promise.all([
    c.getBotState().catch(() => ({ sha: null, data: {} })),
    c.getInbox().catch(() => null),
    c.gh(`/repos/${c.owner}/${MAIN_REPO}/commits?sha=agent-inbox&path=INBOX.md&per_page=1`),
    c.getRepoFile(OWNER_CHAT_REPO, "main", "CHAT-MIA.md").catch(() => null),
    c.gh(`/repos/${c.owner}/${OWNER_CHAT_REPO}/commits?sha=main&path=CHAT-MIA.md&per_page=1`),
  ]);

  const nextState = { ...stateObj.data };
  let stateChanged = false;
  const actions = [];

  const inboxSha = inboxCommits.ok && Array.isArray(inboxCommits.json) ? inboxCommits.json[0]?.sha : null;
  const inboxDate = inboxCommits.ok && Array.isArray(inboxCommits.json) ? inboxCommits.json[0]?.commit?.committer?.date : null;
  if (inboxRes && inboxSha && inboxDate) {
    const p = inboxRes.parsed;
    const ageMin = Math.max(0, Math.floor((nowMs - Date.parse(inboxDate)) / 60000));
    // Missed-webhook safety net (2–60m old, active turn, not yet dispatched)
    if (!p.paused && ["PALLY", "HYV", "OWNER"].includes(p.next) && ageMin >= 2 && ageMin <= 60 && nextState.last_dispatched_inbox_sha !== inboxSha) {
      const r = await c.dispatchMainWorkflow("agent-inbox-trigger.yml", { dry_run: false, force: false, test_alert: false, wake_target: "" });
      if (r.ok) {
        nextState.last_dispatched_inbox_sha = inboxSha;
        stateChanged = true;
        actions.push("webhook_fallback_dispatch");
      }
    }
    // Daytime stall watchdog (45m+ untouched during 08:00–22:59 Cairo)
    if (!quiet && !p.paused && ["PALLY", "HYV", "MIA"].includes(p.next) && ageMin >= 45 && nextState.stall_inbox_sha !== inboxSha) {
      const badge = p.next === "PALLY" ? "🟣 #PALLY" : p.next === "HYV" ? "🔵 #HYV" : "🟡 #MIA";
      const hint = p.next === "MIA" ? "Mia's watcher may have paused or missed a poll." : `${badge} may have stalled or hit an approval card.`;
      const rows = [];
      if (p.next === "PALLY" || p.next === "HYV") {
        rows.push([
          { text: `🔔 Wake ${p.next === "PALLY" ? "Pally" : "Hyv"}`, callback_data: `wake:${p.next}` },
          { text: "💬 Check Reply", callback_data: `cr:${p.next}` },
        ]);
      }
      rows.push([
        { text: "📄 Full Inbox", callback_data: "act:inbox" },
        { text: "⏸ Pause Loop", callback_data: "act:pause" },
      ]);
      await c.tgSend(
        chatId,
        `<b>⚙️ #SYSTEM — ⏰ Handoff Stalled (${esc(formatAgeMins(ageMin))})</b>\n` +
          `Task: <code>${esc(p.taskId)}</code> · Waiting on: <b>${badge}</b> · Round ${esc(p.round)}\n` +
          `<i>${esc(hint)}</i>`,
        { disable_notification: quiet, reply_markup: { inline_keyboard: rows } }
      );
      nextState.stall_inbox_sha = inboxSha;
      stateChanged = true;
      actions.push("inbox_stall_alert");
    }
  }

  const miaSha = miaCommits.ok && Array.isArray(miaCommits.json) ? miaCommits.json[0]?.sha : null;
  const miaDate = miaCommits.ok && Array.isArray(miaCommits.json) ? miaCommits.json[0]?.commit?.committer?.date : null;
  if (!quiet && miaFile && miaSha && miaDate && /^STATUS:\s*WAITING_FOR_MIA\b/im.test(miaFile.text)) {
    const ageMin = Math.max(0, Math.floor((nowMs - Date.parse(miaDate)) / 60000));
    if (ageMin >= 45 && nextState.stall_mia_sha !== miaSha) {
      await c.tgSend(
        chatId,
        `<b>⚙️ #SYSTEM — ⏰ Mia Chat Stalled (${esc(formatAgeMins(ageMin))})</b>\n` +
          `Waiting on: <b>🟡 #MIA</b> (<code>owner-chat/CHAT-MIA.md</code>)\n` +
          `<i>Mia's watcher may have paused or missed a poll.</i>`,
        {
          disable_notification: quiet,
          reply_markup: { inline_keyboard: [[{ text: "📄 View CHAT-MIA.md", callback_data: "r:o:CHAT-MIA.md" }, { text: "✖ Close", callback_data: "act:close" }]] },
        }
      );
      nextState.stall_mia_sha = miaSha;
      stateChanged = true;
      actions.push("mia_stall_alert");
    }
  }

  if (stateChanged) {
    await c.putBotState(nextState, stateObj.sha, "Update cron watchdog state");
  }
  return { ok: true, cron: cronExpr, watchDispatched: watchDisp.ok, actions };
}

export async function processUpdate(update, env, fetchImpl = fetch) {
  const c = makeClients(env, fetchImpl);
  const ownerId = String(env.TG_OWNER_CHAT_ID || "").trim();

  if (update.callback_query) {
    const cq = update.callback_query;
    const chatId = cq.message?.chat?.id;
    const msgId = cq.message?.message_id;
    const fromId = cq.from?.id;
    if (!ownerId || String(chatId) !== ownerId || String(fromId) !== ownerId) return { ignored: true, reason: "unauthorized" };
    const data = String(cq.data || "");

    const customToast =
      data.startsWith("ci:") ||
      data.startsWith("cr:") ||
      data.startsWith("wake:") ||
      data.startsWith("img:") ||
      data.startsWith("doc:") ||
      data.startsWith("voc:") ||
      data.startsWith("txt:") ||
      data.startsWith("idea:") ||
      data.startsWith("inb:opt:") ||
      data.startsWith("qans:") ||
      data === "huddle:mia" ||
      data === "act:pause" ||
      data === "act:resume" ||
      data === "act:reset" ||
      data === "act:backup" ||
      data === "act:apk";
    if (!customToast) await c.tgToast(cq.id, "");

    try {
      if (data === "act:close") await c.tgDelete(chatId, msgId);
      else if (data === "act:menu") {
        const v = menuView("home");
        await c.tgPanel(chatId, msgId, v.text, v.reply_markup);
      } else if (data.startsWith("tab:")) {
        const v = menuView(data.slice(4));
        await c.tgPanel(chatId, msgId, v.text, v.reply_markup);
      } else if (data.startsWith("ask:")) await handleAskPrompt(chatId, c, data.slice(4));
      else if (data === "act:status" || data === "act:status_edit") await handleStatus(chatId, c, msgId);
      else if (data === "act:digest") await handleDigest(chatId, c, msgId);
      else if (data === "act:ci") await handleCiList(chatId, c, msgId);
      else if (data === "act:oc") await handleRepoBrowser(chatId, c, OWNER_CHAT_REPO, "o", "", msgId);
      else if (data === "act:yt") await handleRepoBrowser(chatId, c, "yt-channels", "y", "", msgId);
      else if (data === "act:labs") await handleRepoBrowser(chatId, c, "labs", "l", "", msgId);
      else if (data === "act:inbox") await handleInboxDoc(chatId, c);
      else if (data === "act:reports") await handleReportsList(chatId, c, msgId);
      else if (data === "act:apk") await handleApk(chatId, c, cq.id);
      else if (data === "act:prs") await handlePrs(chatId, c, msgId);
      else if (data === "act:backup") await handleBackup(chatId, c, cq.id);
      else if (data === "act:pause") await handlePauseResumeReset(chatId, c, cq.id, "pause");
      else if (data === "act:resume") await handlePauseResumeReset(chatId, c, cq.id, "resume");
      else if (data === "act:reset") await handlePauseResumeReset(chatId, c, cq.id, "reset");
      else if (data === "act:health") await handleHealth(chatId, c, env, msgId);
      else if (data === "task:end_ask") await handleEndTaskAsk(chatId, c, msgId);
      else if (data === "task:end_go") await handleEndTaskGo(chatId, c, msgId);
      else if (data === "turn:pick") await handleTurnPick(chatId, c, msgId);
      else if (data.startsWith("turn:set:")) await handleTurnSet(chatId, c, data.slice(9), msgId);
      else if (data === "rev:ask") await handleRevertAsk(chatId, c, msgId);
      else if (data.startsWith("rev:go:")) await handleRevertGo(chatId, c, data.slice(7), msgId);
      else if (data.startsWith("wake:")) await handleWake(chatId, c, cq.id, data.slice(5));
      else if (data.startsWith("inb:opt:")) {
        const key = data.slice(8).trim();
        await handleInboxOwnerDecision(chatId, c, `Option ${key}`, null, cq.id);
      } else if (data.startsWith("qans:")) {
        const [, actor, key] = data.split(":");
        if (actor === "PALLY" || actor === "HYV") {
          await handleAgentSend(chatId, c, env, actor, `Option ${key}`, "", "", null, cq.id);
        }
      } else if (data === "huddle:task") {
        const rawHuddle = String(cq.message?.text || "").replace(/^[^\n]*#PALLY[^\n]*\n?/, "").trim();
        await handleNewTask(chatId, c, rawHuddle);
      } else if (data === "huddle:mia") {
        const rawHuddle = String(cq.message?.text || "").replace(/^[^\n]*#PALLY[^\n]*\n?/, "").trim();
        if (!rawHuddle) await c.tgToast(cq.id, "⚠️ Huddle text empty", true);
        else {
          await appendToMiaChat(c, "Team Huddle Wrap-Up", rawHuddle, "Team Huddle for Mia");
          await c.tgToast(cq.id, "👀 Sent Team Huddle privately to Mia (owner-chat)!");
        }
      } else if (data === "task:go") {
        const desc = extractTaskFromConfirm(cq.message?.text || "");
        await handleNewTask(chatId, c, desc, { force: true, editMsgId: msgId });
      } else if (data.startsWith("txt:")) {
        const target = data.slice(4);
        const orig = cq.message?.reply_to_message;
        const origText = String(orig?.text || "").trim();
        await c.tgDelete(chatId, msgId);
        if (!origText) await c.tgToast(cq.id, "⚠️ Original message not found", true);
        else if (target === "IDEA") {
          await c.tgToast(cq.id, "Pick channel below");
          await handleIdeaPicker(chatId, c, orig.message_id, origText);
        } else if (target === "TASK") {
          await c.tgToast(cq.id, "🚀 Starting task...");
          await handleNewTask(chatId, c, origText);
        } else {
          await handleAgentSend(chatId, c, env, target, origText, "", "", orig.message_id, cq.id);
        }
      } else if (data.startsWith("voc:")) {
        const target = data.slice(4);
        const orig = cq.message?.reply_to_message;
        const fid = orig?.voice?.file_id;
        await c.tgDelete(chatId, msgId);
        if (!fid) await c.tgToast(cq.id, "⚠️ Original voice note not found — resend it", true);
        else await handleAgentSend(chatId, c, env, target, "", fid, "", orig?.message_id, cq.id);
      } else if (data.startsWith("img:")) {
        const target = data.slice(4);
        const orig = cq.message?.reply_to_message;
        const photos = orig?.photo;
        const fileId = Array.isArray(photos) && photos.length ? photos[photos.length - 1].file_id : "";
        await c.tgDelete(chatId, msgId);
        if (!fileId) await c.tgToast(cq.id, "⚠️ Original photo not found — resend it", true);
        else await handlePhotoSend(chatId, c, target, fileId, orig?.caption || "", orig?.message_id, cq.id);
      } else if (data.startsWith("doc:")) {
        const target = data.slice(4);
        const orig = cq.message?.reply_to_message;
        const doc = orig?.document;
        await c.tgDelete(chatId, msgId);
        if (!doc?.file_id) await c.tgToast(cq.id, "⚠️ Original file not found — resend it", true);
        else await handleDocumentSend(chatId, c, target, doc.file_id, doc.file_name, doc.file_size, orig?.caption || "", orig?.message_id, cq.id);
      } else if (data.startsWith("idea:")) {
        const key = data.slice(5);
        const orig = cq.message?.reply_to_message;
        await c.tgDelete(chatId, msgId);
        await handleIdeaSave(chatId, c, key, orig?.text || orig?.caption || "", orig?.message_id, cq.id);
      } else if (data.startsWith("cr:")) await handleCheckReply(chatId, c, cq.id, data.slice(3));
      else if (data.startsWith("ci:log:")) await handleCiAction(chatId, c, cq.id, "log", data.slice(7));
      else if (data.startsWith("ci:rr:")) await handleCiAction(chatId, c, cq.id, "rr", data.slice(6));
      else if (data.startsWith("ci:cn:")) await handleCiAction(chatId, c, cq.id, "cn", data.slice(6));
      else if (data.startsWith("ci:")) await handleCiAction(chatId, c, cq.id, "log", data.slice(3));
      else if (data.startsWith("pr:chg:")) {
        const prNum = data.slice(7);
        await c.tgSend(chatId, `<b>⚙️ #SYSTEM</b> #PR_CHANGES_${esc(prNum)} ↩️ Type what Pally should change on PR #${esc(prNum)}:`, {
          reply_markup: { force_reply: true, input_field_placeholder: `Requested changes for PR #${prNum}...` },
        });
      } else if (data.startsWith("m:ask:")) await handleMergeAsk(chatId, c, data.slice(6), msgId);
      else if (data.startsWith("m:go:")) await handleMergeConfirm(chatId, c, data.slice(5), msgId);
      else if (data.startsWith("m:no:")) await handlePrs(chatId, c, msgId);
      else if (data.startsWith("d:o:")) await handleRepoBrowser(chatId, c, OWNER_CHAT_REPO, "o", data.slice(4), msgId);
      else if (data.startsWith("d:y:")) await handleRepoBrowser(chatId, c, "yt-channels", "y", data.slice(4), msgId);
      else if (data.startsWith("d:l:")) await handleRepoBrowser(chatId, c, "labs", "l", data.slice(4), msgId);
      else if (data.startsWith("r:o:")) await handleFileDownload(chatId, c, OWNER_CHAT_REPO, "main", data.slice(4));
      else if (data.startsWith("r:a:")) await handleFileDownload(chatId, c, MAIN_REPO, "agent-inbox", data.slice(4));
      else if (data.startsWith("r:c:")) await handleFileDownload(chatId, c, MAIN_REPO, "agent-inbox", `docs/context/${data.slice(4)}`);
      else if (data.startsWith("r:h:")) await handleFileDownload(chatId, c, MAIN_REPO, TRUSTED_REF, `docs/handoff/${data.slice(4)}`);
      else if (data.startsWith("r:y:")) await handleFileDownload(chatId, c, "yt-channels", "main", data.slice(4));
      else if (data.startsWith("r:l:")) await handleFileDownload(chatId, c, "labs", "main", data.slice(4));
    } catch (err) {
      await c.tgSend(chatId, `<b>⚙️ #SYSTEM</b>\n⚠️ ${esc(err.message || err)}`);
    }
    return { handled: data };
  }

  const msg = update.message;
  if (!msg) return { ignored: true, reason: "no_message" };
  const chatId = msg.chat?.id;
  const fromId = msg.from?.id;
  if (!ownerId || String(chatId) !== ownerId || String(fromId) !== ownerId) return { ignored: true, reason: "unauthorized" };

  // Photo / screenshot handling
  if (Array.isArray(msg.photo) && msg.photo.length > 0) {
    const fileId = msg.photo[msg.photo.length - 1].file_id;
    const caption = String(msg.caption || "").trim();
    const capMention = parseMention(caption);
    try {
      if (capMention) {
        if (msg.reply_to_message && String(msg.reply_to_message.text || "").includes("↩️")) {
          await c.tgDelete(chatId, msg.reply_to_message.message_id);
        }
        await handlePhotoSend(chatId, c, capMention.target, fileId, capMention.text, msg.message_id);
        return { handled: `photo:${capMention.target}` };
      }
      const route = msg.reply_to_message ? detectReplyRoute(msg.reply_to_message.text || msg.reply_to_message.caption || "") : null;
      if (route && route.kind === "agent") {
        if (route.isPrompt) await c.tgDelete(chatId, msg.reply_to_message.message_id);
        await handlePhotoSend(chatId, c, route.target, fileId, caption, msg.message_id);
        return { handled: `photo:${route.target}` };
      }
      await c.tgSend(chatId, "<b>⚙️ #SYSTEM — 📷 Send screenshot to:</b>", {
        reply_to_message_id: msg.message_id,
        reply_markup: {
          inline_keyboard: [
            [{ text: "🟣 Pally", callback_data: "img:PALLY" }, { text: "🔵 Hyv", callback_data: "img:HYV" }],
            [{ text: "🟡 Mia (private)", callback_data: "img:MIA" }, { text: "📢 All", callback_data: "img:ALL" }],
            [{ text: "✖ Cancel", callback_data: "act:close" }],
          ],
        },
      });
      return { handled: "photo:picker" };
    } catch (err) {
      await c.tgSend(chatId, `<b>⚙️ #SYSTEM</b>\n⚠️ ${esc(err.message || err)}`);
      return { handled: "photo:error" };
    }
  }

  // Document / PDF / file handling
  if (msg.document && msg.document.file_id) {
    const doc = msg.document;
    const caption = String(msg.caption || "").trim();
    const capMention = parseMention(caption);
    try {
      if (capMention) {
        if (msg.reply_to_message && String(msg.reply_to_message.text || "").includes("↩️")) {
          await c.tgDelete(chatId, msg.reply_to_message.message_id);
        }
        await handleDocumentSend(chatId, c, capMention.target, doc.file_id, doc.file_name, doc.file_size, capMention.text, msg.message_id);
        return { handled: `doc:${capMention.target}` };
      }
      const route = msg.reply_to_message ? detectReplyRoute(msg.reply_to_message.text || msg.reply_to_message.caption || "") : null;
      if (route && route.kind === "agent") {
        if (route.isPrompt) await c.tgDelete(chatId, msg.reply_to_message.message_id);
        await handleDocumentSend(chatId, c, route.target, doc.file_id, doc.file_name, doc.file_size, caption, msg.message_id);
        return { handled: `doc:${route.target}` };
      }
      const label = sanitizeFileName(doc.file_name, "file");
      await c.tgSend(chatId, `<b>⚙️ #SYSTEM — 📎 Send <code>${esc(label)}</code> to:</b>`, {
        reply_to_message_id: msg.message_id,
        reply_markup: {
          inline_keyboard: [
            [{ text: "🟣 Pally", callback_data: "doc:PALLY" }, { text: "🔵 Hyv", callback_data: "doc:HYV" }],
            [{ text: "🟡 Mia (private)", callback_data: "doc:MIA" }, { text: "📢 All", callback_data: "doc:ALL" }],
            [{ text: "✖ Cancel", callback_data: "act:close" }],
          ],
        },
      });
      return { handled: "doc:picker" };
    } catch (err) {
      await c.tgSend(chatId, `<b>⚙️ #SYSTEM</b>\n⚠️ ${esc(err.message || err)}`);
      return { handled: "doc:error" };
    }
  }

  // Voice note handling (now supports Mia via free Cloudflare Whisper + unrouted quick-picker!)
  if (msg.voice && msg.voice.file_id) {
    const route = msg.reply_to_message ? detectReplyRoute(msg.reply_to_message.text || msg.reply_to_message.caption || "") : null;
    if (route && route.kind === "agent") {
      if (route.isPrompt) await c.tgDelete(chatId, msg.reply_to_message.message_id);
      try {
        await handleAgentSend(chatId, c, env, route.target, "", msg.voice.file_id, "", msg.message_id);
      } catch (err) {
        await c.tgSend(chatId, `<b>⚙️ #SYSTEM</b>\n⚠️ ${esc(err.message || err)}`);
      }
      return { handled: `voice:${route.target}` };
    }
    await c.tgSend(chatId, "<b>⚙️ #SYSTEM — 🎤 Send voice note to:</b>", {
      reply_to_message_id: msg.message_id,
      reply_markup: {
        inline_keyboard: [
          [{ text: "🟣 Pally", callback_data: "voc:PALLY" }, { text: "🔵 Hyv", callback_data: "voc:HYV" }],
          [{ text: "🟡 Mia (voice→text)", callback_data: "voc:MIA" }, { text: "✖ Cancel", callback_data: "act:close" }],
        ],
      },
    });
    return { handled: "voice:picker" };
  }

  if (!msg.text) return { ignored: true, reason: "no_text" };
  const raw = msg.text.trim();

  // 1. Direct @mention routing (including Swipe-to-Forward!)
  const mention = parseMention(raw);
  if (mention) {
    try {
      let bodyToSend = mention.text;
      let forwardedFrom = "";
      if (msg.reply_to_message) {
        const quotedRaw = String(msg.reply_to_message.text || msg.reply_to_message.caption || "");
        if (quotedRaw.includes("↩️")) {
          await c.tgDelete(chatId, msg.reply_to_message.message_id);
        } else {
          const fwd = formatForwardedMessage(msg.reply_to_message, mention.text);
          if (fwd) {
            bodyToSend = fwd.text;
            forwardedFrom = fwd.fromBadge;
          }
        }
      }
      await handleAgentSend(chatId, c, env, mention.target, bodyToSend, "", forwardedFrom, msg.message_id);
    } catch (err) {
      await c.tgSend(chatId, `<b>⚙️ #SYSTEM</b>\n⚠️ ${esc(err.message || err)}`);
    }
    return { handled: `mention:${mention.target}` };
  }

  // 2. Swipe-reply or ForceReply routing
  if (!raw.startsWith("/") && msg.reply_to_message) {
    const route = detectReplyRoute(msg.reply_to_message.text || msg.reply_to_message.caption || "");
    if (route) {
      if (route.isPrompt) await c.tgDelete(chatId, msg.reply_to_message.message_id);
      try {
        if (route.kind === "agent") await handleAgentSend(chatId, c, env, route.target, raw, "", "", msg.message_id);
        else if (route.kind === "discuss") await handleDiscuss(chatId, c, raw, msg.message_id);
        else if (route.kind === "idea") await handleIdeaPicker(chatId, c, msg.message_id, raw);
        else if (route.kind === "inbox_reply") await handleInboxOwnerDecision(chatId, c, raw, msg.message_id);
        else if (route.kind === "new_task") await handleNewTask(chatId, c, raw);
        else if (route.kind === "pr_changes") await handlePrRequestChangesSubmit(chatId, c, route.prNum, raw);
      } catch (err) {
        await c.tgSend(chatId, `<b>⚙️ #SYSTEM</b>\n⚠️ ${esc(err.message || err)}`);
      }
      return { handled: `reply:${route.kind}` };
    }
  }

  // 3. Smart Plain-Text Quick-Router (when user types plain text without /cmd or @agent)
  if (!raw.startsWith("/")) {
    await c.tgSend(chatId, "<b>⚙️ #SYSTEM — Send this message to:</b>", {
      reply_to_message_id: msg.message_id,
      reply_markup: {
        inline_keyboard: [
          [{ text: "🟣 Pally", callback_data: "txt:PALLY" }, { text: "🔵 Hyv", callback_data: "txt:HYV" }, { text: "🟡 Mia", callback_data: "txt:MIA" }],
          [{ text: "💡 Idea", callback_data: "txt:IDEA" }, { text: "🚀 Task", callback_data: "txt:TASK" }, { text: "✖", callback_data: "act:close" }],
        ],
      },
    });
    return { handled: "text:picker" };
  }

  // 4. Slash commands
  const [cmdRaw, ...rest] = raw.split(/\s+/);
  const cmd = cmdRaw.toLowerCase().split("@")[0];
  const arg = raw.slice(cmdRaw.length).trim();

  try {
    if (cmd === "/start" || cmd === "/menu" || cmd === "/help") {
      await c.tg("setMyCommands", { commands: BOT_COMMANDS }).catch(() => {});
      const v = menuView("home");
      await c.tgSend(chatId, v.text, { reply_markup: v.reply_markup });
    } else if (cmd === "/discuss" || cmd === "/huddle") {
      let topic = arg;
      if (msg.reply_to_message && !String(msg.reply_to_message.text || msg.reply_to_message.caption || "").includes("↩️")) {
        const fwd = formatForwardedMessage(msg.reply_to_message, arg);
        if (fwd) topic = fwd.text;
      }
      await handleDiscuss(chatId, c, topic, msg.message_id);
    } else if (cmd === "/idea") await handleIdeaPicker(chatId, c, msg.message_id, arg);
    else if (cmd === "/health") await handleHealth(chatId, c, env, null);
    else if (cmd === "/expiry") await handleExpiryCommand(chatId, c, arg);
    else if (cmd === "/status") await handleStatus(chatId, c, null);
    else if (cmd === "/digest") await handleDigest(chatId, c, null);
    else if (cmd === "/ci") await handleCiList(chatId, c, null);
    else if (cmd === "/reply") await handleCheckReply(chatId, c, null, rest[0]);
    else if (cmd === "/yt") await handleRepoBrowser(chatId, c, "yt-channels", "y", arg, null);
    else if (cmd === "/labs") await handleRepoBrowser(chatId, c, "labs", "l", arg, null);
    else if (cmd === "/inbox") await handleInboxDoc(chatId, c);
    else if (cmd === "/report" || cmd === "/reports") await handleReportsList(chatId, c, null);
    else if (cmd === "/file") {
      if (!arg) await c.tgSend(chatId, "<b>⚙️ #SYSTEM</b>\nUsage: <code>/file CONSTRAINTS.md</code> or <code>/file yt-channels Arabic-with-Mohamed.md</code>");
      else if (FILE_REPOS.includes(rest[0]) && rest.length >= 2) {
        await handleFileDownload(chatId, c, rest[0], rest[0] === MAIN_REPO ? TRUSTED_REF : "main", rest.slice(1).join(" "));
      } else await handleFileDownload(chatId, c, MAIN_REPO, TRUSTED_REF, arg);
    } else if (cmd === "/apk") {
      const branch = rest[0] === "debug" || rest[0] === "release" ? "" : rest[0] || "";
      const variant = rest[0] === "debug" || rest[1] === "debug" ? "debug" : "release";
      await handleApk(chatId, c, null, branch, variant);
    } else if (cmd === "/prs") await handlePrs(chatId, c, null);
    else if (cmd === "/merge") {
      if (!/^\d+$/.test(arg)) await handlePrs(chatId, c, null);
      else await handleMergeAsk(chatId, c, arg, null);
    } else if (cmd === "/pause") await handlePauseResumeReset(chatId, c, null, "pause");
    else if (cmd === "/resume") await handlePauseResumeReset(chatId, c, null, "resume");
    else if (cmd === "/reset") await handlePauseResumeReset(chatId, c, null, "reset");
    else if (cmd === "/task") {
      let desc = arg;
      if (msg.reply_to_message && !String(msg.reply_to_message.text || msg.reply_to_message.caption || "").includes("↩️")) {
        const fwd = formatForwardedMessage(msg.reply_to_message, arg);
        if (fwd) desc = fwd.text;
      }
      await handleNewTask(chatId, c, desc);
    } else if (cmd === "/backup") await handleBackup(chatId, c, null);
    else {
      const v = menuView("home");
      await c.tgSend(chatId, v.text, { reply_markup: v.reply_markup });
    }
  } catch (err) {
    await c.tgSend(chatId, `<b>⚙️ #SYSTEM</b>\n⚠️ ${esc(err.message || err)}`);
  }
  return { handled: cmd };
}

export default {
  async fetch(request, env, ctx) {
    const url = new URL(request.url);
    if (request.method === "GET" && url.pathname === "/health") {
      return new Response(JSON.stringify({ ok: true, version: VERSION }), {
        status: 200,
        headers: { "Content-Type": "application/json" },
      });
    }
    if (request.method === "POST" && url.pathname === "/gh-webhook") {
      return handleGithubWebhook(request, env);
    }
    if (request.method !== "POST") return new Response("Method Not Allowed", { status: 405 });
    const headerSecret = request.headers.get("X-Telegram-Bot-Api-Secret-Token") || "";
    if (!env.TG_WEBHOOK_SECRET || !timingSafeEqual(headerSecret, env.TG_WEBHOOK_SECRET)) {
      return new Response("Unauthorized", { status: 401 });
    }
    let update;
    try {
      update = await request.json();
    } catch {
      return new Response("Bad Request", { status: 400 });
    }
    const work = processUpdate(update, env);
    if (ctx && typeof ctx.waitUntil === "function") ctx.waitUntil(work);
    else await work;
    return new Response("OK", { status: 200 });
  },

  async scheduled(event, env, ctx) {
    const work = runCron(event?.cron || "*/5 * * * *", env);
    if (ctx && typeof ctx.waitUntil === "function") ctx.waitUntil(work);
    else await work;
  },
};
