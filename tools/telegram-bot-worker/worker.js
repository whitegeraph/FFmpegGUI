// FFmpegGUI Telegram Command Center v2 — Cloudflare Worker (ES Module)
// Zero external dependencies. Features:
// - Direct mentions (@pally, @hyv/@hyve, @mia/@muse, @all) + swipe-reply auto-routing
// - Searchable badges on every message: 🟣 #PALLY, 🔵 #HYV, 🟡 #MIA, ⚙️ #SYSTEM
// - Live refresh-in-place Status Card (pinnable), /ci Failure Inspector, /yt & /labs Browser, /digest (24h)
// - Full controls: /task, /reply, /wake, /pause, /resume, /reset, /inbox, /report, /file, /apk, /prs, 2-tap /merge, /backup

const DEFAULT_OWNER = "whitegeraph";
const MAIN_REPO = "FFmpegGUI";
const ALL_REPOS = ["FFmpegGUI", "labs", "yt-channels"];

const BOT_COMMANDS = [
  { command: "menu", description: "Open tap-button Command Center" },
  { command: "status", description: "Live pinnable dashboard (refresh in place)" },
  { command: "digest", description: "24-hour 3-line summary across all 3 repos" },
  { command: "ci", description: "CI runs + 1-tap red error log inspector" },
  { command: "reply", description: "Check latest reply (/reply pally or /reply hyv)" },
  { command: "yt", description: "Browse YouTube channel playbooks" },
  { command: "labs", description: "Browse labs style experiments" },
  { command: "inbox", description: "Download full INBOX.md" },
  { command: "report", description: "Tap to download handoff & context reports" },
  { command: "file", description: "Fetch any file (/file path or /file repo path)" },
  { command: "apk", description: "Send latest green APK straight here" },
  { command: "prs", description: "List open PRs with 2-tap Merge buttons" },
  { command: "merge", description: "Two-tap merge PR (/merge 1)" },
  { command: "task", description: "Start a new task for Pally (/task ...)" },
  { command: "wake", description: "Force wake agent (/wake pally or /wake hyv)" },
  { command: "pause", description: "Pause automatic agent loop" },
  { command: "resume", description: "Resume automatic agent loop" },
  { command: "reset", description: "Reset AUTO_ROUNDS to 0/4" },
  { command: "backup", description: "Trigger GitLab backup on all 3 repos" },
];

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

export function detectReplyAgent(replyToText) {
  const s = String(replyToText || "");
  if (s.includes("#PALLY")) return "PALLY";
  if (s.includes("#HYV")) return "HYV";
  if (s.includes("#MIA")) return "MIA";
  return null;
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

function encodeBase64Utf8(str) {
  const bytes = new TextEncoder().encode(str);
  let bin = "";
  for (let i = 0; i < bytes.length; i++) bin += String.fromCharCode(bytes[i]);
  return btoa(bin);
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

export function mainMenuKeyboard() {
  return {
    inline_keyboard: [
      [
        { text: "📊 Status", callback_data: "act:status" },
        { text: "📈 24h Digest", callback_data: "act:digest" },
      ],
      [
        { text: "🔧 CI Logs", callback_data: "act:ci" },
        { text: "📱 Get APK", callback_data: "act:apk" },
      ],
      [
        { text: "💬 Pally Reply", callback_data: "cr:PALLY" },
        { text: "💬 Hyv Reply", callback_data: "cr:HYV" },
      ],
      [
        { text: "📄 Full Inbox", callback_data: "act:inbox" },
        { text: "📑 Reports", callback_data: "act:reports" },
      ],
      [
        { text: "🎬 YT Playbooks", callback_data: "act:yt" },
        { text: "🧪 Labs", callback_data: "act:labs" },
      ],
      [
        { text: "🔀 Open PRs", callback_data: "act:prs" },
        { text: "💾 Backup All 3", callback_data: "act:backup" },
      ],
      [
        { text: "⏸ Pause", callback_data: "act:pause" },
        { text: "▶ Resume", callback_data: "act:resume" },
        { text: "🔄 Reset 0/4", callback_data: "act:reset" },
      ],
    ],
  };
}

function makeClients(env, fetchImpl = fetch) {
  const owner = env.GH_OWNER || DEFAULT_OWNER;
  const ghHeaders = {
    Authorization: `Bearer ${env.GH_TOKEN}`,
    Accept: "application/vnd.github+json",
    "User-Agent": "FFmpegGUI-Telegram-Bot-v2",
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

  async function tgSend(chatId, text, extra = {}) {
    return tg("sendMessage", {
      chat_id: chatId,
      text: String(text).slice(0, 4000),
      disable_web_page_preview: true,
      ...extra,
    });
  }

  async function tgEdit(chatId, messageId, text, extra = {}) {
    return tg("editMessageText", {
      chat_id: chatId,
      message_id: messageId,
      text: String(text).slice(0, 4000),
      disable_web_page_preview: true,
      ...extra,
    });
  }

  async function tgSendDoc(chatId, filename, bytes, caption = "") {
    const form = new FormData();
    form.append("chat_id", String(chatId));
    if (caption) form.append("caption", String(caption).slice(0, 1000));
    form.append("document", new Blob([bytes]), filename);
    const res = await fetchImpl(`https://api.telegram.org/bot${env.TG_BOT_TOKEN}/sendDocument`, {
      method: "POST",
      body: form,
    });
    return res.json();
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

  async function getInbox() {
    const f = await getRepoFile(MAIN_REPO, "agent-inbox", "INBOX.md");
    if (!f) throw new Error("Could not read INBOX.md");
    return { sha: f.sha, text: f.text, parsed: parseInbox(f.text) };
  }

  async function putInbox(newText, sha, message) {
    return putRepoFile(MAIN_REPO, "agent-inbox", "INBOX.md", newText, sha, message);
  }

  return { owner, gh, ghRaw, tg, tgSend, tgEdit, tgSendDoc, getRepoFile, putRepoFile, getInbox, putInbox };
}

async function buildStatusPayload(c) {
  const [inboxRes, prsRes, runsRes, bMain, bLabs, bYt] = await Promise.all([
    c.getInbox().catch((e) => ({ error: e.message })),
    c.gh(`/repos/${c.owner}/${MAIN_REPO}/pulls?state=open&per_page=5`),
    c.gh(`/repos/${c.owner}/${MAIN_REPO}/actions/runs?per_page=4`),
    c.gh(`/repos/${c.owner}/FFmpegGUI/actions/workflows/backup-gitlab.yml/runs?per_page=1`),
    c.gh(`/repos/${c.owner}/labs/actions/workflows/backup-gitlab.yml/runs?per_page=1`),
    c.gh(`/repos/${c.owner}/yt-channels/actions/workflows/backup-gitlab.yml/runs?per_page=1`),
  ]);

  const lines = ["⚙️ #SYSTEM — Live Status"];
  const buttons = [];

  if (inboxRes.error) {
    lines.push(`Inbox: error (${inboxRes.error})`);
  } else {
    const p = inboxRes.parsed;
    const pauseTag = p.paused ? " [PAUSED]" : "";
    lines.push(
      `Task: ${p.taskId} | Next: ${p.next}${pauseTag}`,
      `Branch: ${p.branch} (${p.headSha.slice(0, 7)}) | Round ${p.round} | Auto ${p.autoRounds}/4`
    );
  }

  const prs = prsRes.ok && Array.isArray(prsRes.json) ? prsRes.json : [];
  if (prs.length === 0) {
    lines.push("Open PRs: none");
  } else {
    lines.push(`Open PRs (${prs.length}):`);
    for (const pr of prs.slice(0, 3)) {
      lines.push(`• #${pr.number} ${pr.title} (${pr.head.ref} → ${pr.base.ref})`);
      buttons.push([{ text: `🔀 Merge PR #${pr.number}`, callback_data: `m:ask:${pr.number}` }]);
    }
  }

  const runs = runsRes.ok && runsRes.json?.workflow_runs ? runsRes.json.workflow_runs : [];
  if (runs.length) {
    lines.push("Latest CI:");
    for (const r of runs.slice(0, 3)) {
      const st = r.conclusion || r.status;
      const icon = st === "success" ? "✅" : st === "failure" ? "❌" : "⏳";
      lines.push(`${icon} ${r.name}: ${st} (${r.head_branch})`);
    }
  }

  const fmtB = (name, r) => {
    const run = r.ok && r.json?.workflow_runs?.[0];
    const st = run ? run.conclusion || run.status : "none";
    return `${name}:${st === "success" ? "✅" : st}`;
  };
  lines.push(`GitLab backups: ${fmtB("FFmpeg", bMain)} | ${fmtB("labs", bLabs)} | ${fmtB("yt", bYt)}`);
  lines.push(`Updated: ${new Date().toISOString().slice(11, 19)} UTC (pin this card!)`);

  buttons.push([
    { text: "🔄 Refresh", callback_data: "act:status_edit" },
    { text: "🔧 CI Logs", callback_data: "act:ci" },
    { text: "📱 APK", callback_data: "act:apk" },
  ]);
  buttons.push([
    { text: "⏸ Pause", callback_data: "act:pause" },
    { text: "▶ Resume", callback_data: "act:resume" },
    { text: "🏠 Menu", callback_data: "act:menu" },
  ]);

  return { text: lines.join("\n"), reply_markup: { inline_keyboard: buttons } };
}

async function handleStatus(chatId, c, editMessageId = null) {
  const payload = await buildStatusPayload(c);
  if (editMessageId) {
    const res = await c.tgEdit(chatId, editMessageId, payload.text, { reply_markup: payload.reply_markup });
    if (res && res.ok) return;
  }
  await c.tgSend(chatId, payload.text, { reply_markup: payload.reply_markup });
}

async function handleDigest(chatId, c) {
  const sinceIso = new Date(Date.now() - 24 * 3600 * 1000).toISOString();
  const [cMain, cInbox, cLabs, cYt, prsRes, inboxRes] = await Promise.all([
    c.gh(`/repos/${c.owner}/FFmpegGUI/commits?sha=linux-desktop&since=${sinceIso}&per_page=10`),
    c.gh(`/repos/${c.owner}/FFmpegGUI/commits?sha=agent-inbox&since=${sinceIso}&per_page=10`),
    c.gh(`/repos/${c.owner}/labs/commits?since=${sinceIso}&per_page=10`),
    c.gh(`/repos/${c.owner}/yt-channels/commits?since=${sinceIso}&per_page=10`),
    c.gh(`/repos/${c.owner}/FFmpegGUI/pulls?state=open&per_page=5`),
    c.getInbox().catch(() => null),
  ]);

  const list = (r) => (r.ok && Array.isArray(r.json) ? r.json : []);
  const mainCommits = list(cMain);
  const inboxCommits = list(cInbox);
  const labCommits = list(cLabs);
  const ytCommits = list(cYt);
  const openPrs = list(prsRes);

  const lines = [
    "⚙️ #SYSTEM — 24h Digest",
    `BRIEF: ${mainCommits.length} commit(s) on linux-desktop, ${labCommits.length} on labs, ${ytCommits.length} on yt-channels, ${openPrs.length} open PR(s).`,
  ];
  if (inboxRes) {
    const p = inboxRes.parsed;
    lines.push(`Active task: ${p.taskId} | Next: ${p.next}${p.paused ? " [PAUSED]" : ""} | Round ${p.round} (Auto ${p.autoRounds}/4).`);
  }
  lines.push(`Agent-inbox activity (24h): ${inboxCommits.length} handoff update(s).`);

  if (mainCommits.length) {
    lines.push("\nLatest on linux-desktop:");
    for (const cm of mainCommits.slice(0, 4)) {
      const msg = (cm.commit?.message || "").split("\n")[0].slice(0, 90);
      lines.push(`• ${cm.sha.slice(0, 7)} ${msg}`);
    }
  }
  if (ytCommits.length || labCommits.length) {
    lines.push("\nYT / Labs updates:");
    for (const cm of [...ytCommits.slice(0, 2), ...labCommits.slice(0, 2)]) {
      const msg = (cm.commit?.message || "").split("\n")[0].slice(0, 90);
      lines.push(`• ${cm.sha.slice(0, 7)} ${msg}`);
    }
  }
  await c.tgSend(chatId, lines.join("\n"), {
    reply_markup: { inline_keyboard: [[{ text: "📊 Status", callback_data: "act:status" }, { text: "🏠 Menu", callback_data: "act:menu" }]] },
  });
}

async function handleCiList(chatId, c) {
  const r = await c.gh(`/repos/${c.owner}/${MAIN_REPO}/actions/runs?per_page=6`);
  if (!r.ok || !r.json?.workflow_runs) {
    await c.tgSend(chatId, `⚙️ #SYSTEM\nCould not fetch CI runs (HTTP ${r.status}).`);
    return;
  }
  const lines = ["⚙️ #SYSTEM — Recent CI Runs (tap any run to pull error logs):"];
  const kb = [];
  for (const run of r.json.workflow_runs) {
    const st = run.conclusion || run.status;
    const icon = st === "success" ? "✅" : st === "failure" ? "❌" : "⏳";
    lines.push(`${icon} #${run.id} ${run.name} (${run.head_branch}, ${st})`);
    kb.push([{ text: `${icon} Logs: ${run.name.slice(0, 24)} (${run.head_branch.slice(0, 14)})`, callback_data: `ci:${run.id}` }]);
  }
  kb.push([{ text: "🏠 Menu", callback_data: "act:menu" }]);
  await c.tgSend(chatId, lines.join("\n"), { reply_markup: { inline_keyboard: kb } });
}

async function handleCiInspect(chatId, c, runId) {
  const r = await c.gh(`/repos/${c.owner}/${MAIN_REPO}/actions/workflows/bot-ci-logs.yml/dispatches`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ ref: "agent-inbox", inputs: { run_id: String(runId) } }),
  });
  if (!r.ok) {
    await c.tgSend(
      chatId,
      `⚙️ #SYSTEM\n❌ Could not pull logs for run #${runId} (HTTP ${r.status}). Make sure the v2 workflow PR is merged into linux-desktop first.`
    );
    return;
  }
  await c.tgSend(chatId, `⚙️ #SYSTEM\n🔍 Pulling error lines & log file for run #${runId} (~15s)...`);
}

async function handleAgentMention(chatId, c, target, text) {
  const clean = String(text || "").trim();
  if (!clean) {
    await c.tgSend(chatId, `⚙️ #SYSTEM\nUsage: @pally <message>, @hyv <message>, @mia <message>, or @all <message>`);
    return;
  }
  if (target === "MIA" || target === "ALL") {
    const existing = await c.getRepoFile(MAIN_REPO, "agent-inbox", "CHAT-MIA.md");
    const msgId = new Date().toISOString().slice(0, 19).replace("T", " ") + " UTC";
    const miaDoc =
      `STATUS: WAITING_FOR_MIA\n` +
      `MSG_ID: ${msgId}\n` +
      `FROM: OWNER\n\n` +
      `## Message from Mohamed\n\n${clean}\n\n` +
      `Mia: replace STATUS with REPLIED_BY_MIA and write your plain-English reply below (3-line BRIEF first), then push CHAT-MIA.md to agent-inbox.\n`;
    await c.putRepoFile(
      MAIN_REPO,
      "agent-inbox",
      "CHAT-MIA.md",
      miaDoc,
      existing ? existing.sha : null,
      `Direct chat to Mia from Telegram (${msgId})`
    );
  }
  if (target === "PALLY" || target === "HYV" || target === "ALL") {
    const r = await c.gh(`/repos/${c.owner}/${MAIN_REPO}/actions/workflows/bot-agent-chat.yml/dispatches`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        ref: "agent-inbox",
        inputs: { mode: "send", target, message: clean, wait_seconds: "120", count: "3" },
      }),
    });
    if (!r.ok) {
      await c.tgSend(
        chatId,
        `⚙️ #SYSTEM\n❌ Could not send to ${target} (HTTP ${r.status}). Make sure the v2 workflow PR is merged into linux-desktop first.`
      );
      return;
    }
  }
  if (target === "PALLY") {
    await c.tgSend(chatId, `⚙️ #SYSTEM\n📤 Sent to 🟣 #PALLY. Waiting up to 2 min for reply...`, {
      reply_markup: { inline_keyboard: [[{ text: "💬 Check Pally Reply", callback_data: "cr:PALLY" }]] },
    });
  } else if (target === "HYV") {
    await c.tgSend(chatId, `⚙️ #SYSTEM\n📤 Sent to 🔵 #HYV. Waiting up to 2 min for reply...`, {
      reply_markup: { inline_keyboard: [[{ text: "💬 Check Hyv Reply", callback_data: "cr:HYV" }]] },
    });
  } else if (target === "MIA") {
    await c.tgSend(chatId, `⚙️ #SYSTEM\n📤 Queued for 🟡 #MIA in CHAT-MIA.md — her reply will drop right here automatically after her next poll.`);
  } else {
    await c.tgSend(
      chatId,
      `⚙️ #SYSTEM\n📢 Broadcast sent to 🟣 #PALLY, 🔵 #HYV (waiting up to 2 min), and queued for 🟡 #MIA in CHAT-MIA.md!`,
      {
        reply_markup: {
          inline_keyboard: [[{ text: "💬 Check Pally", callback_data: "cr:PALLY" }, { text: "💬 Check Hyv", callback_data: "cr:HYV" }]],
        },
      }
    );
  }
}

async function handleCheckReply(chatId, c, actorRaw) {
  const actor = String(actorRaw || "").toUpperCase();
  if (actor === "HYVE") return handleCheckReply(chatId, c, "HYV");
  if (actor !== "PALLY" && actor !== "HYV") {
    await c.tgSend(chatId, "⚙️ #SYSTEM\nUsage: /reply pally  or  /reply hyv");
    return;
  }
  const r = await c.gh(`/repos/${c.owner}/${MAIN_REPO}/actions/workflows/bot-agent-chat.yml/dispatches`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      ref: "agent-inbox",
      inputs: { mode: "fetch", target: actor, message: "", wait_seconds: "0", count: "3" },
    }),
  });
  if (!r.ok) {
    await c.tgSend(chatId, `⚙️ #SYSTEM\n❌ Could not fetch ${actor} replies (HTTP ${r.status}).`);
    return;
  }
  await c.tgSend(chatId, `⚙️ #SYSTEM\n💬 Pulling latest replies from ${actor === "PALLY" ? "🟣 #PALLY" : "🔵 #HYV"} (~10s)...`);
}

async function handleRepoBrowser(chatId, c, repo, prefix, subpath = "") {
  const clean = subpath.replace(/^\/+/, "");
  const apiPath = clean ? `/repos/${c.owner}/${repo}/contents/${encodeURI(clean)}?ref=main` : `/repos/${c.owner}/${repo}/contents?ref=main`;
  const r = await c.gh(apiPath);
  if (!r.ok || !Array.isArray(r.json)) {
    await c.tgSend(chatId, `⚙️ #SYSTEM\nCould not browse ${repo}/${clean} (HTTP ${r.status}).`);
    return;
  }
  const kb = [];
  for (const item of r.json) {
    const full = clean ? `${clean}/${item.name}` : item.name;
    if (item.type === "dir") {
      const cb = `d:${prefix}:${full}`;
      if (utf8Len(cb) <= 64) kb.push([{ text: `📁 ${item.name}/`, callback_data: cb }]);
    } else if (item.type === "file") {
      const cb = `r:${prefix}:${full}`;
      if (utf8Len(cb) <= 64) kb.push([{ text: `📄 ${item.name}`, callback_data: cb }]);
    }
  }
  if (clean) kb.push([{ text: "⬅ Back to root", callback_data: repo === "yt-channels" ? "act:yt" : "act:labs" }]);
  kb.push([{ text: "🏠 Menu", callback_data: "act:menu" }]);
  await c.tgSend(chatId, `⚙️ #SYSTEM — ${repo}${clean ? "/" + clean : ""}\nTap any folder or file (or use /file ${repo} <path>):`, {
    reply_markup: { inline_keyboard: kb.slice(0, 18) },
  });
}

async function handleInboxDoc(chatId, c) {
  const { text, parsed } = await c.getInbox();
  const caption = `⚙️ #SYSTEM — INBOX.md | Task: ${parsed.taskId} | Next: ${parsed.next}${parsed.paused ? " [PAUSED]" : ""} | Round ${parsed.round} (Auto ${parsed.autoRounds}/4)`;
  await c.tgSendDoc(chatId, "INBOX.md", new TextEncoder().encode(text), caption);
}

async function handleReportsList(chatId, c) {
  const [handoffs, contexts] = await Promise.all([
    c.gh(`/repos/${c.owner}/${MAIN_REPO}/contents/docs/handoff?ref=linux-desktop`),
    c.gh(`/repos/${c.owner}/${MAIN_REPO}/contents/docs/context?ref=agent-inbox`),
  ]);
  const kb = [];
  const addItems = (prefix, label, res) => {
    if (!res.ok || !Array.isArray(res.json)) return;
    for (const item of res.json) {
      if (item.type !== "file" || !item.name.endsWith(".md")) continue;
      const cb = `${prefix}${item.name}`;
      if (utf8Len(cb) <= 64) kb.push([{ text: `${label} ${item.name}`, callback_data: cb }]);
    }
  };
  addItems("r:c:", "🧠", contexts);
  addItems("r:h:", "📋", handoffs);
  kb.push([
    { text: "🎬 YT Playbooks", callback_data: "act:yt" },
    { text: "🧪 Labs", callback_data: "act:labs" },
  ]);
  kb.push([{ text: "🏠 Menu", callback_data: "act:menu" }]);
  await c.tgSend(chatId, "⚙️ #SYSTEM — Tap any report to download:", { reply_markup: { inline_keyboard: kb.slice(0, 16) } });
}

async function handleFileDownload(chatId, c, repo, branch, path) {
  const cleanPath = path.replace(/^\/+/, "");
  const refQuery = branch ? `?ref=${encodeURIComponent(branch)}` : "";
  const r = await c.gh(`/repos/${c.owner}/${repo}/contents/${encodeURI(cleanPath)}${refQuery}`);
  if (!r.ok || !r.json) {
    await c.tgSend(chatId, `⚙️ #SYSTEM\nFile not found: ${repo}/${cleanPath} (HTTP ${r.status}).`);
    return;
  }
  if (Array.isArray(r.json)) {
    const names = r.json.map((i) => (i.type === "dir" ? `${i.name}/` : i.name)).slice(0, 25);
    await c.tgSend(chatId, `⚙️ #SYSTEM — Folder ${repo}/${cleanPath}:\n${names.join("\n")}`);
    return;
  }
  if (r.json.size > 10 * 1024 * 1024) {
    await c.tgSend(chatId, `⚙️ #SYSTEM\nFile is too large (${(r.json.size / 1048576).toFixed(1)} MB) for direct fetch:\n${r.json.html_url}`);
    return;
  }
  const bytes = r.json.content
    ? decodeBase64ToBytes(r.json.content)
    : await c.ghRaw(`/repos/${c.owner}/${repo}/contents/${encodeURI(cleanPath)}${refQuery}`);
  const filename = cleanPath.split("/").pop() || "file.txt";
  await c.tgSendDoc(chatId, filename, bytes, `⚙️ #SYSTEM — ${repo}/${cleanPath}`);
}

async function handlePrs(chatId, c) {
  const r = await c.gh(`/repos/${c.owner}/${MAIN_REPO}/pulls?state=open&per_page=10`);
  if (!r.ok || !Array.isArray(r.json)) {
    await c.tgSend(chatId, `⚙️ #SYSTEM\nCould not load PRs (HTTP ${r.status}).`);
    return;
  }
  if (r.json.length === 0) {
    await c.tgSend(chatId, "⚙️ #SYSTEM\nNo open Pull Requests on FFmpegGUI right now.", {
      reply_markup: { inline_keyboard: [[{ text: "🏠 Menu", callback_data: "act:menu" }]] },
    });
    return;
  }
  const lines = ["⚙️ #SYSTEM — Open Pull Requests:"];
  const kb = [];
  for (const pr of r.json) {
    lines.push(`• #${pr.number} ${pr.title}\n  ${pr.head.ref} → ${pr.base.ref}`);
    kb.push([{ text: `🔀 Merge PR #${pr.number}`, callback_data: `m:ask:${pr.number}` }]);
  }
  kb.push([{ text: "🏠 Menu", callback_data: "act:menu" }]);
  await c.tgSend(chatId, lines.join("\n"), { reply_markup: { inline_keyboard: kb } });
}

async function handleMergeAsk(chatId, c, prNum) {
  const r = await c.gh(`/repos/${c.owner}/${MAIN_REPO}/pulls/${prNum}`);
  if (!r.ok || !r.json) {
    await c.tgSend(chatId, `⚙️ #SYSTEM\nPR #${prNum} not found (HTTP ${r.status}).`);
    return;
  }
  const pr = r.json;
  if (pr.state !== "open") {
    await c.tgSend(chatId, `⚙️ #SYSTEM\nPR #${prNum} is already ${pr.state}.`);
    return;
  }
  const msg =
    `⚙️ #SYSTEM — Confirm merge?\n` +
    `PR #${pr.number}: ${pr.title}\n` +
    `Branch: ${pr.head.ref} → ${pr.base.ref}\n` +
    `Files: ${pr.changed_files} (+${pr.additions}/-${pr.deletions})\n` +
    `${pr.html_url}`;
  await c.tgSend(chatId, msg, {
    reply_markup: {
      inline_keyboard: [
        [
          { text: `✅ Confirm Merge #${pr.number}`, callback_data: `m:go:${pr.number}` },
          { text: "❌ Cancel", callback_data: `m:no:${pr.number}` },
        ],
      ],
    },
  });
}

async function handleMergeConfirm(chatId, c, prNum) {
  const prRes = await c.gh(`/repos/${c.owner}/${MAIN_REPO}/pulls/${prNum}`);
  if (!prRes.ok || !prRes.json) {
    await c.tgSend(chatId, `⚙️ #SYSTEM\nPR #${prNum} not found (HTTP ${prRes.status}).`);
    return;
  }
  const pr = prRes.json;
  const mRes = await c.gh(`/repos/${c.owner}/${MAIN_REPO}/pulls/${prNum}/merge`, {
    method: "PUT",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ merge_method: "merge" }),
  });
  if (!mRes.ok) {
    await c.tgSend(chatId, `⚙️ #SYSTEM\n❌ Merge failed for PR #${prNum} (HTTP ${mRes.status}): ${mRes.json?.message || mRes.text}`);
    return;
  }
  let extra = "";
  try {
    const inbox = await c.getInbox();
    if (inbox.parsed.branch === pr.head.ref) {
      const updated = updateInboxHeaders(inbox.text, { NEXT: "NONE", AUTO_ROUNDS: "0", PAUSED: "false" });
      await c.putInbox(updated, inbox.sha, `Mark ${inbox.parsed.taskId} merged via Telegram PR #${prNum}`);
      extra = "\nINBOX.md flipped to NEXT: NONE.";
    }
  } catch {
    // non-fatal
  }
  await c.tgSend(chatId, `⚙️ #SYSTEM\n✅ Merged PR #${prNum} (${pr.title}) into ${pr.base.ref}!${extra}`);
}

async function handlePauseResumeReset(chatId, c, mode) {
  const inbox = await c.getInbox();
  if (mode === "pause") {
    const nextText = updateInboxHeaders(inbox.text, { PAUSED: "true" });
    await c.putInbox(nextText, inbox.sha, "Pause agent-inbox auto-loop from Telegram");
    await c.tgSend(chatId, `⚙️ #SYSTEM\n⏸ Auto-loop PAUSED (was NEXT: ${inbox.parsed.next}). Tap Resume anytime.`);
  } else if (mode === "resume") {
    const nextText = updateInboxHeaders(inbox.text, { PAUSED: "false" });
    await c.putInbox(nextText, inbox.sha, "Resume agent-inbox auto-loop from Telegram");
    await c.tgSend(chatId, `⚙️ #SYSTEM\n▶ Auto-loop RESUMED (NEXT: ${inbox.parsed.next}).`);
  } else if (mode === "reset") {
    const nextText = updateInboxHeaders(inbox.text, { AUTO_ROUNDS: "0", PAUSED: "false" });
    await c.putInbox(nextText, inbox.sha, "Reset AUTO_ROUNDS to 0 from Telegram");
    await c.tgSend(chatId, `⚙️ #SYSTEM\n🔄 Reset AUTO_ROUNDS to 0/4 and unpaused (NEXT: ${inbox.parsed.next}).`);
  }
}

async function handleWake(chatId, c, target) {
  const actor = String(target || "").toUpperCase() === "HYVE" ? "HYV" : String(target || "").toUpperCase();
  if (actor !== "PALLY" && actor !== "HYV") {
    await c.tgSend(chatId, "⚙️ #SYSTEM\nUsage: /wake pally  or  /wake hyv");
    return;
  }
  const r = await c.gh(`/repos/${c.owner}/${MAIN_REPO}/actions/workflows/agent-inbox-trigger.yml/dispatches`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      ref: "agent-inbox",
      inputs: { dry_run: "false", force: "true", test_alert: "false", wake_target: actor },
    }),
  });
  if (!r.ok) {
    await c.tgSend(chatId, `⚙️ #SYSTEM\n❌ Could not dispatch wake for ${actor} (HTTP ${r.status}).`);
    return;
  }
  await c.tgSend(chatId, `⚙️ #SYSTEM\n🔔 Dispatched instant Telegram wake to ${actor === "PALLY" ? "🟣 #PALLY" : "🔵 #HYV"}.`);
}

async function handleNewTask(chatId, c, description) {
  const desc = String(description || "").trim();
  if (!desc) {
    await c.tgSend(chatId, "⚙️ #SYSTEM\nUsage: /task <plain English description of what you want built>");
    return;
  }
  const [inbox, headRes] = await Promise.all([
    c.getInbox(),
    c.gh(`/repos/${c.owner}/${MAIN_REPO}/git/ref/heads/linux-desktop`),
  ]);
  const baseSha = headRes.ok && headRes.json?.object?.sha ? headRes.json.object.sha : "linux-desktop";
  const slug = `task-${new Date().toISOString().slice(0, 16).replace(/[-:T]/g, "")}`;
  const newDoc =
    `TASK_ID: ${slug}\n` +
    `BRANCH: none\n` +
    `HEAD_SHA: ${baseSha}\n` +
    `BASE_SHA: ${baseSha}\n` +
    `NEXT: PALLY\n` +
    `ROUND: 1\n` +
    `AUTO_ROUNDS: 0\n` +
    `PAUSED: false\n\n` +
    `## Owner Task (from Telegram)\n\n${desc}\n\n` +
    `Pally: inspect the codebase, find the best approach, and ask me plain-English choices (what it does, benefit, cost, your pick) if anything is ambiguous before building.\n`;
  await c.putInbox(newDoc, inbox.sha, `New owner task from Telegram: ${slug}`);
  await c.tgSend(chatId, `⚙️ #SYSTEM\n🚀 Started ${slug}!\nINBOX.md set to NEXT: PALLY (Round 1, Auto 0/4) — waking 🟣 #PALLY now.`);
}

async function handleBackup(chatId, c) {
  const results = await Promise.all(
    ALL_REPOS.map(async (repo) => {
      const ref = repo === MAIN_REPO ? "linux-desktop" : "main";
      const r = await c.gh(`/repos/${c.owner}/${repo}/actions/workflows/backup-gitlab.yml/dispatches`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ ref }),
      });
      return `${repo}: ${r.ok ? "✅ started" : `❌ HTTP ${r.status}`}`;
    })
  );
  await c.tgSend(chatId, `⚙️ #SYSTEM\n💾 Triggered GitLab backups:\n${results.join("\n")}`);
}

async function handleApk(chatId, c, branchArg = "", variant = "release") {
  let branch = String(branchArg || "").trim();
  if (!branch) {
    try {
      const inbox = await c.getInbox();
      if (inbox.parsed.branch && inbox.parsed.branch !== "none" && !inbox.parsed.branch.includes(" ")) {
        branch = inbox.parsed.branch;
      }
    } catch {
      // ignore
    }
  }
  const r = await c.gh(`/repos/${c.owner}/${MAIN_REPO}/actions/workflows/bot-send-apk.yml/dispatches`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ ref: "agent-inbox", inputs: { branch, variant } }),
  });
  if (!r.ok) {
    await c.tgSend(chatId, `⚙️ #SYSTEM\n❌ Could not start APK delivery (HTTP ${r.status}).`);
    return;
  }
  await c.tgSend(
    chatId,
    `⚙️ #SYSTEM\n⏳ Fetching latest ${variant} APK${branch ? ` (preferring ${branch})` : ""} — dropping it here in ~20s.`
  );
}

export async function processUpdate(update, env, fetchImpl = fetch) {
  const c = makeClients(env, fetchImpl);
  const ownerId = String(env.TG_OWNER_CHAT_ID || "").trim();

  if (update.callback_query) {
    const cq = update.callback_query;
    const chatId = cq.message?.chat?.id;
    const msgId = cq.message?.message_id;
    const fromId = cq.from?.id;
    if (!ownerId || String(chatId) !== ownerId || String(fromId) !== ownerId) {
      return { ignored: true, reason: "unauthorized" };
    }
    await c.tg("answerCallbackQuery", { callback_query_id: cq.id }).catch(() => {});
    const data = String(cq.data || "");
    try {
      if (data === "act:menu") {
        await c.tgSend(chatId, "⚙️ #SYSTEM — Command Center:", { reply_markup: mainMenuKeyboard() });
      } else if (data === "act:status") {
        await handleStatus(chatId, c, null);
      } else if (data === "act:status_edit") {
        await handleStatus(chatId, c, msgId);
      } else if (data === "act:digest") {
        await handleDigest(chatId, c);
      } else if (data === "act:ci") {
        await handleCiList(chatId, c);
      } else if (data === "act:yt") {
        await handleRepoBrowser(chatId, c, "yt-channels", "y", "");
      } else if (data === "act:labs") {
        await handleRepoBrowser(chatId, c, "labs", "l", "");
      } else if (data === "act:inbox") {
        await handleInboxDoc(chatId, c);
      } else if (data === "act:reports") {
        await handleReportsList(chatId, c);
      } else if (data === "act:apk") {
        await handleApk(chatId, c);
      } else if (data === "act:prs") {
        await handlePrs(chatId, c);
      } else if (data === "act:backup") {
        await handleBackup(chatId, c);
      } else if (data === "act:pause") {
        await handlePauseResumeReset(chatId, c, "pause");
      } else if (data === "act:resume") {
        await handlePauseResumeReset(chatId, c, "resume");
      } else if (data === "act:reset") {
        await handlePauseResumeReset(chatId, c, "reset");
      } else if (data.startsWith("cr:")) {
        await handleCheckReply(chatId, c, data.slice(3));
      } else if (data.startsWith("ci:")) {
        await handleCiInspect(chatId, c, data.slice(3));
      } else if (data.startsWith("w:")) {
        await handleWake(chatId, c, data.slice(2));
      } else if (data.startsWith("m:ask:")) {
        await handleMergeAsk(chatId, c, data.slice(6));
      } else if (data.startsWith("m:go:")) {
        await handleMergeConfirm(chatId, c, data.slice(5));
      } else if (data.startsWith("m:no:")) {
        await c.tgSend(chatId, `⚙️ #SYSTEM\nCancelled merge of PR #${data.slice(5)}.`);
      } else if (data.startsWith("d:y:")) {
        await handleRepoBrowser(chatId, c, "yt-channels", "y", data.slice(4));
      } else if (data.startsWith("d:l:")) {
        await handleRepoBrowser(chatId, c, "labs", "l", data.slice(4));
      } else if (data.startsWith("r:c:")) {
        await handleFileDownload(chatId, c, MAIN_REPO, "agent-inbox", `docs/context/${data.slice(4)}`);
      } else if (data.startsWith("r:h:")) {
        await handleFileDownload(chatId, c, MAIN_REPO, "linux-desktop", `docs/handoff/${data.slice(4)}`);
      } else if (data.startsWith("r:y:")) {
        await handleFileDownload(chatId, c, "yt-channels", "main", data.slice(4));
      } else if (data.startsWith("r:l:")) {
        await handleFileDownload(chatId, c, "labs", "main", data.slice(4));
      } else {
        await c.tgSend(chatId, `⚙️ #SYSTEM\nUnknown action: ${data}`);
      }
    } catch (err) {
      await c.tgSend(chatId, `⚙️ #SYSTEM\n⚠️ Error: ${err.message || err}`);
    }
    return { handled: data };
  }

  const msg = update.message;
  if (!msg || !msg.text) return { ignored: true, reason: "no_text" };
  const chatId = msg.chat?.id;
  const fromId = msg.from?.id;
  if (!ownerId || String(chatId) !== ownerId || String(fromId) !== ownerId) {
    return { ignored: true, reason: "unauthorized" };
  }

  const raw = msg.text.trim();

  // 1. Direct @mention routing (@pally, @hyv/@hyve, @mia/@muse, @all)
  const mention = parseMention(raw);
  if (mention) {
    try {
      await handleAgentMention(chatId, c, mention.target, mention.text);
    } catch (err) {
      await c.tgSend(chatId, `⚙️ #SYSTEM\n⚠️ Error: ${err.message || err}`);
    }
    return { handled: `mention:${mention.target}` };
  }

  // 2. Swipe-reply auto-routing (replying to any #PALLY / #HYV / #MIA message without typing @name)
  if (!raw.startsWith("/") && msg.reply_to_message) {
    const replyAgent = detectReplyAgent(msg.reply_to_message.text || msg.reply_to_message.caption || "");
    if (replyAgent) {
      try {
        await handleAgentMention(chatId, c, replyAgent, raw);
      } catch (err) {
        await c.tgSend(chatId, `⚙️ #SYSTEM\n⚠️ Error: ${err.message || err}`);
      }
      return { handled: `swipe:${replyAgent}` };
    }
  }

  // 3. Slash commands
  const [cmdRaw, ...rest] = raw.split(/\s+/);
  const cmd = cmdRaw.toLowerCase().split("@")[0];
  const arg = raw.slice(cmdRaw.length).trim();

  try {
    if (cmd === "/start" || cmd === "/menu" || cmd === "/help") {
      await c.tg("setMyCommands", { commands: BOT_COMMANDS }).catch(() => {});
      await c.tgSend(
        chatId,
        "⚙️ #SYSTEM — Command Center v2\n" +
          "Message agents directly: @pally ..., @hyv ..., @mia ..., @all ...\n" +
          "Swipe-reply any tagged message (#PALLY / #HYV / #MIA) to talk back without @.\n" +
          "Tap any button below:",
        { reply_markup: mainMenuKeyboard() }
      );
    } else if (cmd === "/status") {
      await handleStatus(chatId, c, null);
    } else if (cmd === "/digest") {
      await handleDigest(chatId, c);
    } else if (cmd === "/ci") {
      await handleCiList(chatId, c);
    } else if (cmd === "/reply") {
      await handleCheckReply(chatId, c, rest[0]);
    } else if (cmd === "/yt") {
      await handleRepoBrowser(chatId, c, "yt-channels", "y", arg);
    } else if (cmd === "/labs") {
      await handleRepoBrowser(chatId, c, "labs", "l", arg);
    } else if (cmd === "/inbox") {
      await handleInboxDoc(chatId, c);
    } else if (cmd === "/report" || cmd === "/reports") {
      await handleReportsList(chatId, c);
    } else if (cmd === "/file") {
      if (!arg) {
        await c.tgSend(chatId, "⚙️ #SYSTEM\nUsage: /file CONSTRAINTS.md  or  /file yt-channels Arabic-with-Mohamed.md");
      } else if (ALL_REPOS.includes(rest[0]) && rest.length >= 2) {
        const repo = rest[0];
        const filePath = rest.slice(1).join(" ");
        const branch = repo === MAIN_REPO ? "linux-desktop" : "main";
        await handleFileDownload(chatId, c, repo, branch, filePath);
      } else {
        await handleFileDownload(chatId, c, MAIN_REPO, "linux-desktop", arg);
      }
    } else if (cmd === "/apk") {
      const branch = rest[0] === "debug" || rest[0] === "release" ? "" : rest[0] || "";
      const variant = rest[0] === "debug" || rest[1] === "debug" ? "debug" : "release";
      await handleApk(chatId, c, branch, variant);
    } else if (cmd === "/prs") {
      await handlePrs(chatId, c);
    } else if (cmd === "/merge") {
      if (!/^\d+$/.test(arg)) await handlePrs(chatId, c);
      else await handleMergeAsk(chatId, c, arg);
    } else if (cmd === "/pause") {
      await handlePauseResumeReset(chatId, c, "pause");
    } else if (cmd === "/resume") {
      await handlePauseResumeReset(chatId, c, "resume");
    } else if (cmd === "/reset") {
      await handlePauseResumeReset(chatId, c, "reset");
    } else if (cmd === "/wake") {
      await handleWake(chatId, c, rest[0]);
    } else if (cmd === "/task") {
      await handleNewTask(chatId, c, arg);
    } else if (cmd === "/backup") {
      await handleBackup(chatId, c);
    } else {
      await c.tgSend(
        chatId,
        "⚙️ #SYSTEM\nStart with @pally / @hyv / @mia / @all, swipe-reply an agent message, or tap a button:",
        { reply_markup: mainMenuKeyboard() }
      );
    }
  } catch (err) {
    await c.tgSend(chatId, `⚙️ #SYSTEM\n⚠️ Error: ${err.message || err}`);
  }
  return { handled: cmd };
}

export default {
  async fetch(request, env, ctx) {
    const url = new URL(request.url);
    if (request.method === "GET" && url.pathname === "/health") {
      return new Response(JSON.stringify({ ok: true, version: 2 }), {
        status: 200,
        headers: { "Content-Type": "application/json" },
      });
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
};
