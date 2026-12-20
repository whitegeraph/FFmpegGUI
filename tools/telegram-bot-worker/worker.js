// FFmpegGUI Telegram Command Center v3 — Cloudflare Worker (ES Module)
// Zero external dependencies. Features:
// - Clean 4-tab grouped /menu that edits in place, with plain-English helper hints ("alt text") per group
// - 1-tap ForceReply Ask buttons (🟣 Pally, 🔵 Hyv, 🟡 Mia, 📢 All, 🚀 New Task) + @mentions + swipe-reply
// - Zero-key raw Telegram voice-note forwarding to Pally & Hyv
// - Live Refresh-in-Place Status Card, /digest (24h), /ci (Logs + 1-tap Rerun Failed + Cancel)
// - /prs with 2-tap Merge (auto-deletes merged branch) + [💬 Request Changes] ForceReply back to Pally
// - /yt & /labs browser, /inbox, /report, /file, /apk, /pause, /resume, /reset, /backup

const DEFAULT_OWNER = "whitegeraph";
const MAIN_REPO = "FFmpegGUI";
const ALL_REPOS = ["FFmpegGUI", "labs", "yt-channels"];
const PROTECTED_BRANCHES = new Set(["linux-desktop", "master", "agent-inbox"]);

const BOT_COMMANDS = [
  { command: "menu", description: "Open clean 4-group Command Center" },
  { command: "status", description: "Live pinnable dashboard (refresh in place)" },
  { command: "digest", description: "24-hour 3-line summary across all 3 repos" },
  { command: "ci", description: "CI runs: logs, 1-tap rerun failed, cancel" },
  { command: "prs", description: "Open PRs: 2-tap merge or request changes" },
  { command: "reply", description: "Check latest reply (/reply pally or /reply hyv)" },
  { command: "yt", description: "Browse YouTube channel playbooks" },
  { command: "labs", description: "Browse labs style experiments" },
  { command: "apk", description: "Send latest green APK straight here" },
  { command: "inbox", description: "Download full INBOX.md" },
  { command: "report", description: "Download handoff & context reports" },
  { command: "file", description: "Fetch any file (/file path or /file repo path)" },
  { command: "task", description: "Start a new task for Pally (/task ...)" },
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

export function detectReplyRoute(replyToText) {
  const s = String(replyToText || "");
  const prMatch = /#PR_CHANGES_(\d+)/.exec(s);
  if (prMatch) return { kind: "pr_changes", prNum: prMatch[1] };
  if (s.includes("#NEW_TASK")) return { kind: "new_task" };
  if (s.includes("#ALL_PROMPT")) return { kind: "agent", target: "ALL" };
  if (s.includes("#PALLY")) return { kind: "agent", target: "PALLY" };
  if (s.includes("#HYV")) return { kind: "agent", target: "HYV" };
  if (s.includes("#MIA")) return { kind: "agent", target: "MIA" };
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

export function menuView(tab = "home") {
  if (tab === "agents") {
    return {
      text:
        "⚙️ #SYSTEM — 👥 Talk to Agents\n" +
        "• 🟣 Ask Pally / 🔵 Ask Hyv — pops keyboard ready to type OR send a voice note\n" +
        "• 🟡 Ask Mia — queues a question in CHAT-MIA.md (text / keyboard mic)\n" +
        "• 📢 Ask All — broadcasts one message to all 3 agents\n" +
        "• 💬 Check Reply — pulls the latest 3 messages from Pally or Hyv anytime",
      reply_markup: {
        inline_keyboard: [
          [{ text: "🟣 Ask Pally", callback_data: "ask:PALLY" }, { text: "🔵 Ask Hyv", callback_data: "ask:HYV" }],
          [{ text: "🟡 Ask Mia", callback_data: "ask:MIA" }, { text: "📢 Ask All", callback_data: "ask:ALL" }],
          [{ text: "💬 Check Pally", callback_data: "cr:PALLY" }, { text: "💬 Check Hyv", callback_data: "cr:HYV" }],
          [{ text: "⬅ Home", callback_data: "tab:home" }],
        ],
      },
    };
  }
  if (tab === "status") {
    return {
      text:
        "⚙️ #SYSTEM — 📊 Status, CI & Releases\n" +
        "• 📊 Live Card — pinnable status card that updates in place on Refresh\n" +
        "• 📈 24h Digest — 3-line summary across FFmpegGUI, labs & yt-channels\n" +
        "• 🔧 CI Runs — inspect red error logs, 1-tap Re-run Failed, or Cancel\n" +
        "• 🔀 Open PRs — 2-tap Merge (auto-deletes branch) or Request Changes\n" +
        "• 📱 Get APK — drops the latest green APK straight into this chat",
      reply_markup: {
        inline_keyboard: [
          [{ text: "📊 Live Card", callback_data: "act:status" }, { text: "📈 24h Digest", callback_data: "act:digest" }],
          [{ text: "🔧 CI Runs", callback_data: "act:ci" }, { text: "🔀 Open PRs", callback_data: "act:prs" }],
          [{ text: "📱 Get APK", callback_data: "act:apk" }, { text: "⬅ Home", callback_data: "tab:home" }],
        ],
      },
    };
  }
  if (tab === "files") {
    return {
      text:
        "⚙️ #SYSTEM — 📂 Files, Reports & YouTube\n" +
        "• 📄 Full Inbox — downloads complete INBOX.md\n" +
        "• 📑 Reports — browse docs/handoff/ and docs/context/ files\n" +
        "• 🎬 YT Playbooks — browse your private yt-channels repo\n" +
        "• 🧪 Labs — browse your private labs style experiments\n" +
        "Tip: type /file <path> or /file yt-channels <path> for any file.",
      reply_markup: {
        inline_keyboard: [
          [{ text: "📄 Full Inbox", callback_data: "act:inbox" }, { text: "📑 Reports", callback_data: "act:reports" }],
          [{ text: "🎬 YT Playbooks", callback_data: "act:yt" }, { text: "🧪 Labs", callback_data: "act:labs" }],
          [{ text: "⬅ Home", callback_data: "tab:home" }],
        ],
      },
    };
  }
  if (tab === "controls") {
    return {
      text:
        "⚙️ #SYSTEM — 🛡️ Task & Loop Controls\n" +
        "• 🚀 New Task — pops keyboard to start a brand-new task for Pally\n" +
        "• 💾 Backup All 3 — mirrors FFmpegGUI, labs & yt-channels to GitLab now\n" +
        "• ⏸ Pause / ▶ Resume — freeze or restart automatic agent wakes\n" +
        "• 🔄 Reset 0/4 — resets the 4-round safety cap so the loop continues",
      reply_markup: {
        inline_keyboard: [
          [{ text: "🚀 New Task", callback_data: "ask:TASK" }, { text: "💾 Backup All 3", callback_data: "act:backup" }],
          [{ text: "⏸ Pause", callback_data: "act:pause" }, { text: "▶ Resume", callback_data: "act:resume" }, { text: "🔄 Reset 0/4", callback_data: "act:reset" }],
          [{ text: "⬅ Home", callback_data: "tab:home" }],
        ],
      },
    };
  }
  return {
    text:
      "⚙️ #SYSTEM — Command Center\n" +
      "Pick a group (or type @pally / @hyv / @mia / @all, or swipe-reply any tagged message):\n\n" +
      "• 👥 Agents — message Pally, Hyv (text or voice), Mia, or check replies\n" +
      "• 📊 Status & CI — live pinnable card, digest, CI logs/reruns, PRs, APK\n" +
      "• 📂 Files & YT — inbox, reports, YouTube playbooks & labs\n" +
      "• 🛡️ Controls — new task, pause/resume/reset loop, backup all 3 repos",
    reply_markup: {
      inline_keyboard: [
        [{ text: "👥 Agents", callback_data: "tab:agents" }, { text: "📊 Status & CI", callback_data: "tab:status" }],
        [{ text: "📂 Files & YT", callback_data: "tab:files" }, { text: "🛡️ Controls", callback_data: "tab:controls" }],
      ],
    },
  };
}

function makeClients(env, fetchImpl = fetch) {
  const owner = env.GH_OWNER || DEFAULT_OWNER;
  const ghHeaders = {
    Authorization: `Bearer ${env.GH_TOKEN}`,
    Accept: "application/vnd.github+json",
    "User-Agent": "FFmpegGUI-Telegram-Bot-v3",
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

async function showMenu(chatId, c, tab = "home", editMsgId = null) {
  const v = menuView(tab);
  if (editMsgId) {
    const res = await c.tgEdit(chatId, editMsgId, v.text, { reply_markup: v.reply_markup });
    if (res && res.ok) return;
  }
  await c.tgSend(chatId, v.text, { reply_markup: v.reply_markup });
}

async function handleAskPrompt(chatId, c, kind) {
  if (kind === "PALLY") {
    await c.tgSend(chatId, "🟣 #PALLY — Type OR hold the mic button for a voice note to Pally:", {
      reply_markup: { force_reply: true, input_field_placeholder: "Message or voice note for Pally..." },
    });
  } else if (kind === "HYV") {
    await c.tgSend(chatId, "🔵 #HYV — Type OR hold the mic button for a voice note to Hyv:", {
      reply_markup: { force_reply: true, input_field_placeholder: "Message or voice note for Hyv..." },
    });
  } else if (kind === "MIA") {
    await c.tgSend(chatId, "🟡 #MIA — Type (or use keyboard mic) to message Mia via CHAT-MIA.md:", {
      reply_markup: { force_reply: true, input_field_placeholder: "Question for Mia..." },
    });
  } else if (kind === "ALL") {
    await c.tgSend(chatId, "⚙️ #SYSTEM — #ALL_PROMPT\nType your broadcast to 🟣 #PALLY, 🔵 #HYV & 🟡 #MIA:", {
      reply_markup: { force_reply: true, input_field_placeholder: "Broadcast to all 3 agents..." },
    });
  } else if (kind === "TASK") {
    await c.tgSend(chatId, "⚙️ #SYSTEM — #NEW_TASK\nDescribe in plain English what you want Pally to plan & build:", {
      reply_markup: { force_reply: true, input_field_placeholder: "Describe the result you want..." },
    });
  }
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
      buttons.push([
        { text: `🔀 Merge #${pr.number}`, callback_data: `m:ask:${pr.number}` },
        { text: `💬 Changes #${pr.number}`, callback_data: `pr:chg:${pr.number}` },
      ]);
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
    { text: "🔧 CI Runs", callback_data: "act:ci" },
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
  lines.push(`Agent-inbox handoffs (24h): ${inboxCommits.length}.`);
  if (mainCommits.length) {
    lines.push("\nLatest on linux-desktop:");
    for (const cm of mainCommits.slice(0, 4)) {
      lines.push(`• ${cm.sha.slice(0, 7)} ${(cm.commit?.message || "").split("\n")[0].slice(0, 90)}`);
    }
  }
  if (ytCommits.length || labCommits.length) {
    lines.push("\nYT / Labs updates:");
    for (const cm of [...ytCommits.slice(0, 2), ...labCommits.slice(0, 2)]) {
      lines.push(`• ${cm.sha.slice(0, 7)} ${(cm.commit?.message || "").split("\n")[0].slice(0, 90)}`);
    }
  }
  await c.tgSend(chatId, lines.join("\n"), {
    reply_markup: { inline_keyboard: [[{ text: "📊 Live Card", callback_data: "act:status" }, { text: "🏠 Menu", callback_data: "act:menu" }]] },
  });
}

async function handleCiList(chatId, c) {
  const r = await c.gh(`/repos/${c.owner}/${MAIN_REPO}/actions/runs?per_page=6`);
  if (!r.ok || !r.json?.workflow_runs) {
    await c.tgSend(chatId, `⚙️ #SYSTEM\nCould not fetch CI runs (HTTP ${r.status}).`);
    return;
  }
  const lines = [
    "⚙️ #SYSTEM — Recent CI Runs",
    "Tap 🔍 Logs for error lines, 🔁 Re-run to retry failed/flaky jobs, or 🛑 Cancel if stuck:",
  ];
  const kb = [];
  for (const run of r.json.workflow_runs) {
    const st = run.conclusion || run.status;
    const icon = st === "success" ? "✅" : st === "failure" ? "❌" : "⏳";
    lines.push(`${icon} #${run.id} ${run.name} (${run.head_branch}, ${st})`);
    const row = [{ text: `${icon} 🔍 ${run.name.slice(0, 18)}`, callback_data: `ci:log:${run.id}` }];
    if (st === "failure" || st === "cancelled") {
      row.push({ text: "🔁 Re-run Failed", callback_data: `ci:rr:${run.id}` });
    } else if (run.status === "in_progress" || run.status === "queued") {
      row.push({ text: "🛑 Cancel", callback_data: `ci:cn:${run.id}` });
    }
    kb.push(row);
  }
  kb.push([{ text: "🔄 Refresh CI", callback_data: "act:ci" }, { text: "🏠 Menu", callback_data: "act:menu" }]);
  await c.tgSend(chatId, lines.join("\n"), { reply_markup: { inline_keyboard: kb } });
}

async function handleCiAction(chatId, c, action, runId) {
  if (action === "log") {
    const r = await c.gh(`/repos/${c.owner}/${MAIN_REPO}/actions/workflows/bot-ci-logs.yml/dispatches`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ ref: "agent-inbox", inputs: { run_id: String(runId) } }),
    });
    await c.tgSend(chatId, r.ok ? `⚙️ #SYSTEM\n🔍 Pulling error lines & log file for run #${runId} (~15s)...` : `⚙️ #SYSTEM\n❌ Log dispatch failed (HTTP ${r.status}).`);
  } else if (action === "rr") {
    const r = await c.gh(`/repos/${c.owner}/${MAIN_REPO}/actions/runs/${runId}/rerun-failed-jobs`, { method: "POST" });
    await c.tgSend(chatId, r.ok ? `⚙️ #SYSTEM\n🔁 Re-running failed jobs on run #${runId}!` : `⚙️ #SYSTEM\n❌ Could not re-run #${runId} (HTTP ${r.status}): ${r.json?.message || ""}`);
  } else if (action === "cn") {
    const r = await c.gh(`/repos/${c.owner}/${MAIN_REPO}/actions/runs/${runId}/cancel`, { method: "POST" });
    await c.tgSend(chatId, r.ok ? `⚙️ #SYSTEM\n🛑 Cancel requested for run #${runId}.` : `⚙️ #SYSTEM\n❌ Could not cancel #${runId} (HTTP ${r.status}): ${r.json?.message || ""}`);
  }
}

async function handleAgentSend(chatId, c, target, text, voiceFileId = "") {
  const clean = String(text || "").trim();
  if (!clean && !voiceFileId) {
    await c.tgSend(chatId, "⚙️ #SYSTEM\nUsage: @pally <msg>, @hyv <msg>, @mia <msg>, or @all <msg>");
    return;
  }
  if (voiceFileId && (target === "MIA" || target === "ALL")) {
    await c.tgSend(chatId, "⚙️ #SYSTEM\n🎤 Raw voice notes forward straight to 🟣 #PALLY and 🔵 #HYV, but 🟡 #MIA reads text files (`CHAT-MIA.md`) — tap your phone keyboard's mic button to dictate text for Mia!");
    if (target === "MIA") return;
  }
  if (!voiceFileId && (target === "MIA" || target === "ALL")) {
    const existing = await c.getRepoFile(MAIN_REPO, "agent-inbox", "CHAT-MIA.md");
    const msgId = new Date().toISOString().slice(0, 19).replace("T", " ") + " UTC";
    const miaDoc =
      `STATUS: WAITING_FOR_MIA\nMSG_ID: ${msgId}\nFROM: OWNER\n\n` +
      `## Message from Mohamed\n\n${clean}\n\n` +
      `Mia: replace STATUS with REPLIED_BY_MIA and write your plain-English reply below (3-line BRIEF first), then push CHAT-MIA.md to agent-inbox.\n`;
    await c.putRepoFile(MAIN_REPO, "agent-inbox", "CHAT-MIA.md", miaDoc, existing ? existing.sha : null, `Direct chat to Mia from Telegram (${msgId})`);
  }
  const tgTarget = voiceFileId && target === "ALL" ? "ALL" : target;
  if (tgTarget === "PALLY" || tgTarget === "HYV" || tgTarget === "ALL") {
    const r = await c.gh(`/repos/${c.owner}/${MAIN_REPO}/actions/workflows/bot-agent-chat.yml/dispatches`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        ref: "agent-inbox",
        inputs: { mode: "send", target: tgTarget, message: clean, voice_file_id: voiceFileId, wait_seconds: "120", count: "3" },
      }),
    });
    if (!r.ok) {
      await c.tgSend(chatId, `⚙️ #SYSTEM\n❌ Could not send to ${tgTarget} (HTTP ${r.status}).`);
      return;
    }
  }
  const kindLabel = voiceFileId ? "🎤 Voice note sent" : "📤 Sent";
  if (target === "PALLY") {
    await c.tgSend(chatId, `⚙️ #SYSTEM\n${kindLabel} to 🟣 #PALLY. Waiting up to 2 min for reply...`, {
      reply_markup: { inline_keyboard: [[{ text: "💬 Check Pally Reply", callback_data: "cr:PALLY" }]] },
    });
  } else if (target === "HYV") {
    await c.tgSend(chatId, `⚙️ #SYSTEM\n${kindLabel} to 🔵 #HYV. Waiting up to 2 min for reply...`, {
      reply_markup: { inline_keyboard: [[{ text: "💬 Check Hyv Reply", callback_data: "cr:HYV" }]] },
    });
  } else if (target === "MIA") {
    await c.tgSend(chatId, "⚙️ #SYSTEM\n📤 Queued for 🟡 #MIA in CHAT-MIA.md — her reply will drop here automatically after her next poll.");
  } else {
    await c.tgSend(chatId, "⚙️ #SYSTEM\n📢 Broadcast sent to 🟣 #PALLY, 🔵 #HYV (waiting up to 2 min), and queued for 🟡 #MIA!", {
      reply_markup: { inline_keyboard: [[{ text: "💬 Check Pally", callback_data: "cr:PALLY" }, { text: "💬 Check Hyv", callback_data: "cr:HYV" }]] },
    });
  }
}

async function handleCheckReply(chatId, c, actorRaw) {
  let actor = String(actorRaw || "").toUpperCase();
  if (actor === "HYVE") actor = "HYV";
  if (actor !== "PALLY" && actor !== "HYV") {
    await c.tgSend(chatId, "⚙️ #SYSTEM\nUsage: /reply pally  or  /reply hyv");
    return;
  }
  const r = await c.gh(`/repos/${c.owner}/${MAIN_REPO}/actions/workflows/bot-agent-chat.yml/dispatches`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ ref: "agent-inbox", inputs: { mode: "fetch", target: actor, message: "", voice_file_id: "", wait_seconds: "0", count: "3" } }),
  });
  await c.tgSend(chatId, r.ok ? `⚙️ #SYSTEM\n💬 Pulling latest replies from ${actor === "PALLY" ? "🟣 #PALLY" : "🔵 #HYV"} (~10s)...` : `⚙️ #SYSTEM\n❌ Fetch failed (HTTP ${r.status}).`);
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
  const lines = ["⚙️ #SYSTEM — Open Pull Requests (Merge auto-deletes the branch; Changes sends note to Pally):"];
  const kb = [];
  for (const pr of r.json) {
    lines.push(`• #${pr.number} ${pr.title}\n  ${pr.head.ref} → ${pr.base.ref}`);
    kb.push([
      { text: `🔀 Merge #${pr.number}`, callback_data: `m:ask:${pr.number}` },
      { text: `💬 Changes #${pr.number}`, callback_data: `pr:chg:${pr.number}` },
    ]);
  }
  kb.push([{ text: "🏠 Menu", callback_data: "act:menu" }]);
  await c.tgSend(chatId, lines.join("\n"), { reply_markup: { inline_keyboard: kb } });
}

async function handlePrRequestChangesSubmit(chatId, c, prNum, note) {
  const prRes = await c.gh(`/repos/${c.owner}/${MAIN_REPO}/pulls/${prNum}`);
  if (!prRes.ok || !prRes.json) {
    await c.tgSend(chatId, `⚙️ #SYSTEM\nPR #${prNum} not found (HTTP ${prRes.status}).`);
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
    `TASK_ID: pr-${prNum}-changes\n` +
    `BRANCH: ${pr.head.ref}\n` +
    `HEAD_SHA: ${pr.head.sha}\n` +
    `BASE_SHA: ${pr.base.sha}\n` +
    `NEXT: PALLY\n` +
    `ROUND: ${nextRound}\n` +
    `AUTO_ROUNDS: 0\n` +
    `PAUSED: false\n` +
    `PR_URL: ${pr.html_url}\n\n` +
    `## Owner Requested Changes on PR #${prNum}\n\n${note}\n`;
  await c.putInbox(updated, inbox.sha, `Owner requested changes on PR #${prNum} via Telegram`);
  await c.tgSend(chatId, `⚙️ #SYSTEM\n💬 Posted your comment on PR #${prNum} and set INBOX.md → NEXT: PALLY (Auto 0/4) — waking 🟣 #PALLY now!`);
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
  const willDelete = !PROTECTED_BRANCHES.has(pr.head.ref);
  const msg =
    `⚙️ #SYSTEM — Confirm merge?\n` +
    `PR #${pr.number}: ${pr.title}\n` +
    `Branch: ${pr.head.ref} → ${pr.base.ref}${willDelete ? " (will auto-delete branch after merge)" : ""}\n` +
    `Files: ${pr.changed_files} (+${pr.additions}/-${pr.deletions})\n${pr.html_url}`;
  await c.tgSend(chatId, msg, {
    reply_markup: {
      inline_keyboard: [[{ text: `✅ Confirm Merge #${pr.number}`, callback_data: `m:go:${pr.number}` }, { text: "❌ Cancel", callback_data: `m:no:${pr.number}` }]],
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
  const extras = [];
  if (!PROTECTED_BRANCHES.has(pr.head.ref)) {
    const del = await c.gh(`/repos/${c.owner}/${MAIN_REPO}/git/refs/heads/${encodeURI(pr.head.ref)}`, { method: "DELETE" });
    if (del.ok) extras.push(`Deleted merged branch ${pr.head.ref}.`);
  }
  try {
    const inbox = await c.getInbox();
    if (inbox.parsed.branch === pr.head.ref) {
      const updated = updateInboxHeaders(inbox.text, { NEXT: "NONE", AUTO_ROUNDS: "0", PAUSED: "false" });
      await c.putInbox(updated, inbox.sha, `Mark ${inbox.parsed.taskId} merged via Telegram PR #${prNum}`);
      extras.push("INBOX.md flipped to NEXT: NONE.");
    }
  } catch {
    // non-fatal
  }
  await c.tgSend(chatId, `⚙️ #SYSTEM\n✅ Merged PR #${prNum} (${pr.title}) into ${pr.base.ref}!${extras.length ? "\n" + extras.join("\n") : ""}`);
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
    const cb = item.type === "dir" ? `d:${prefix}:${full}` : `r:${prefix}:${full}`;
    if (utf8Len(cb) <= 64) kb.push([{ text: `${item.type === "dir" ? "📁" : "📄"} ${item.name}${item.type === "dir" ? "/" : ""}`, callback_data: cb }]);
  }
  if (clean) kb.push([{ text: "⬅ Back to root", callback_data: repo === "yt-channels" ? "act:yt" : "act:labs" }]);
  kb.push([{ text: "🏠 Menu", callback_data: "act:menu" }]);
  await c.tgSend(chatId, `⚙️ #SYSTEM — ${repo}${clean ? "/" + clean : ""}\nTap any folder or file:`, { reply_markup: { inline_keyboard: kb.slice(0, 18) } });
}

async function handleInboxDoc(chatId, c) {
  const { text, parsed } = await c.getInbox();
  await c.tgSendDoc(chatId, "INBOX.md", new TextEncoder().encode(text), `⚙️ #SYSTEM — Task: ${parsed.taskId} | Next: ${parsed.next}${parsed.paused ? " [PAUSED]" : ""} | Round ${parsed.round} (Auto ${parsed.autoRounds}/4)`);
}

async function handleReportsList(chatId, c) {
  const [handoffs, contexts] = await Promise.all([
    c.gh(`/repos/${c.owner}/${MAIN_REPO}/contents/docs/handoff?ref=linux-desktop`),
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
  kb.push([{ text: "⬅ Files Menu", callback_data: "tab:files" }, { text: "🏠 Home", callback_data: "tab:home" }]);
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
    await c.tgSend(chatId, `⚙️ #SYSTEM — Folder ${repo}/${cleanPath}:\n${r.json.map((i) => i.name).slice(0, 25).join("\n")}`);
    return;
  }
  if (r.json.size > 10 * 1024 * 1024) {
    await c.tgSend(chatId, `⚙️ #SYSTEM\nFile too large (${(r.json.size / 1048576).toFixed(1)} MB) for direct fetch:\n${r.json.html_url}`);
    return;
  }
  const bytes = r.json.content
    ? decodeBase64ToBytes(r.json.content)
    : await c.ghRaw(`/repos/${c.owner}/${repo}/contents/${encodeURI(cleanPath)}${refQuery}`);
  await c.tgSendDoc(chatId, cleanPath.split("/").pop() || "file.txt", bytes, `⚙️ #SYSTEM — ${repo}/${cleanPath}`);
}

async function handlePauseResumeReset(chatId, c, mode) {
  const inbox = await c.getInbox();
  if (mode === "pause") {
    await c.putInbox(updateInboxHeaders(inbox.text, { PAUSED: "true" }), inbox.sha, "Pause agent-inbox auto-loop from Telegram");
    await c.tgSend(chatId, `⚙️ #SYSTEM\n⏸ Auto-loop PAUSED (was NEXT: ${inbox.parsed.next}). Tap Resume anytime.`);
  } else if (mode === "resume") {
    await c.putInbox(updateInboxHeaders(inbox.text, { PAUSED: "false" }), inbox.sha, "Resume agent-inbox auto-loop from Telegram");
    await c.tgSend(chatId, `⚙️ #SYSTEM\n▶ Auto-loop RESUMED (NEXT: ${inbox.parsed.next}).`);
  } else if (mode === "reset") {
    await c.putInbox(updateInboxHeaders(inbox.text, { AUTO_ROUNDS: "0", PAUSED: "false" }), inbox.sha, "Reset AUTO_ROUNDS to 0 from Telegram");
    await c.tgSend(chatId, `⚙️ #SYSTEM\n🔄 Reset AUTO_ROUNDS to 0/4 and unpaused (NEXT: ${inbox.parsed.next}).`);
  }
}

async function handleNewTask(chatId, c, description) {
  const desc = String(description || "").trim();
  if (!desc) {
    await handleAskPrompt(chatId, c, "TASK");
    return;
  }
  const [inbox, headRes] = await Promise.all([c.getInbox(), c.gh(`/repos/${c.owner}/${MAIN_REPO}/git/ref/heads/linux-desktop`)]);
  const baseSha = headRes.ok && headRes.json?.object?.sha ? headRes.json.object.sha : "linux-desktop";
  const slug = `task-${new Date().toISOString().slice(0, 16).replace(/[-:T]/g, "")}`;
  const newDoc =
    `TASK_ID: ${slug}\nBRANCH: none\nHEAD_SHA: ${baseSha}\nBASE_SHA: ${baseSha}\nNEXT: PALLY\nROUND: 1\nAUTO_ROUNDS: 0\nPAUSED: false\n\n` +
    `## Owner Task (from Telegram)\n\n${desc}\n\n` +
    `Pally: inspect the codebase, find the best approach, and ask me plain-English choices (what it does, benefit, cost, your pick) if anything is ambiguous before building.\n`;
  await c.putInbox(newDoc, inbox.sha, `New owner task from Telegram: ${slug}`);
  await c.tgSend(chatId, `⚙️ #SYSTEM\n🚀 Started ${slug}! INBOX.md → NEXT: PALLY (Round 1, Auto 0/4) — waking 🟣 #PALLY now.`);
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
      if (inbox.parsed.branch && inbox.parsed.branch !== "none" && !inbox.parsed.branch.includes(" ")) branch = inbox.parsed.branch;
    } catch {
      // ignore
    }
  }
  const r = await c.gh(`/repos/${c.owner}/${MAIN_REPO}/actions/workflows/bot-send-apk.yml/dispatches`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ ref: "agent-inbox", inputs: { branch, variant } }),
  });
  await c.tgSend(chatId, r.ok ? `⚙️ #SYSTEM\n⏳ Fetching latest ${variant} APK${branch ? ` (preferring ${branch})` : ""} (~20s)...` : `⚙️ #SYSTEM\n❌ APK dispatch failed (HTTP ${r.status}).`);
}

function toastForCallback(data) {
  if (data.startsWith("tab:")) return "Switching tab...";
  if (data.startsWith("ask:")) return "Opening reply box...";
  if (data === "act:status_edit") return "Refreshing live status...";
  if (data.startsWith("ci:rr:")) return "Re-running failed jobs...";
  if (data.startsWith("ci:cn:")) return "Cancelling run...";
  if (data.startsWith("m:go:")) return "Merging PR...";
  return "Working...";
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
    await c.tg("answerCallbackQuery", { callback_query_id: cq.id, text: toastForCallback(data) }).catch(() => {});
    try {
      if (data === "act:menu") await showMenu(chatId, c, "home", null);
      else if (data.startsWith("tab:")) await showMenu(chatId, c, data.slice(4), msgId);
      else if (data.startsWith("ask:")) await handleAskPrompt(chatId, c, data.slice(4));
      else if (data === "act:status") await handleStatus(chatId, c, null);
      else if (data === "act:status_edit") await handleStatus(chatId, c, msgId);
      else if (data === "act:digest") await handleDigest(chatId, c);
      else if (data === "act:ci") await handleCiList(chatId, c);
      else if (data === "act:yt") await handleRepoBrowser(chatId, c, "yt-channels", "y", "");
      else if (data === "act:labs") await handleRepoBrowser(chatId, c, "labs", "l", "");
      else if (data === "act:inbox") await handleInboxDoc(chatId, c);
      else if (data === "act:reports") await handleReportsList(chatId, c);
      else if (data === "act:apk") await handleApk(chatId, c);
      else if (data === "act:prs") await handlePrs(chatId, c);
      else if (data === "act:backup") await handleBackup(chatId, c);
      else if (data === "act:pause") await handlePauseResumeReset(chatId, c, "pause");
      else if (data === "act:resume") await handlePauseResumeReset(chatId, c, "resume");
      else if (data === "act:reset") await handlePauseResumeReset(chatId, c, "reset");
      else if (data.startsWith("cr:")) await handleCheckReply(chatId, c, data.slice(3));
      else if (data.startsWith("ci:log:")) await handleCiAction(chatId, c, "log", data.slice(7));
      else if (data.startsWith("ci:rr:")) await handleCiAction(chatId, c, "rr", data.slice(6));
      else if (data.startsWith("ci:cn:")) await handleCiAction(chatId, c, "cn", data.slice(6));
      else if (data.startsWith("ci:")) await handleCiAction(chatId, c, "log", data.slice(3));
      else if (data.startsWith("pr:chg:")) {
        const prNum = data.slice(7);
        await c.tgSend(chatId, `⚙️ #SYSTEM — #PR_CHANGES_${prNum}\nType what Pally should change on PR #${prNum}:`, {
          reply_markup: { force_reply: true, input_field_placeholder: `Requested changes for PR #${prNum}...` },
        });
      } else if (data.startsWith("m:ask:")) await handleMergeAsk(chatId, c, data.slice(6));
      else if (data.startsWith("m:go:")) await handleMergeConfirm(chatId, c, data.slice(5));
      else if (data.startsWith("m:no:")) await c.tgSend(chatId, `⚙️ #SYSTEM\nCancelled merge of PR #${data.slice(5)}.`);
      else if (data.startsWith("d:y:")) await handleRepoBrowser(chatId, c, "yt-channels", "y", data.slice(4));
      else if (data.startsWith("d:l:")) await handleRepoBrowser(chatId, c, "labs", "l", data.slice(4));
      else if (data.startsWith("r:c:")) await handleFileDownload(chatId, c, MAIN_REPO, "agent-inbox", `docs/context/${data.slice(4)}`);
      else if (data.startsWith("r:h:")) await handleFileDownload(chatId, c, MAIN_REPO, "linux-desktop", `docs/handoff/${data.slice(4)}`);
      else if (data.startsWith("r:y:")) await handleFileDownload(chatId, c, "yt-channels", "main", data.slice(4));
      else if (data.startsWith("r:l:")) await handleFileDownload(chatId, c, "labs", "main", data.slice(4));
      else await c.tgSend(chatId, `⚙️ #SYSTEM\nUnknown action: ${data}`);
    } catch (err) {
      await c.tgSend(chatId, `⚙️ #SYSTEM\n⚠️ Error: ${err.message || err}`);
    }
    return { handled: data };
  }

  const msg = update.message;
  if (!msg) return { ignored: true, reason: "no_message" };
  const chatId = msg.chat?.id;
  const fromId = msg.from?.id;
  if (!ownerId || String(chatId) !== ownerId || String(fromId) !== ownerId) return { ignored: true, reason: "unauthorized" };

  // Voice note handling (zero-key forwarding to Pally / Hyv when replying to tagged prompt or message)
  if (msg.voice && msg.voice.file_id) {
    const route = msg.reply_to_message ? detectReplyRoute(msg.reply_to_message.text || msg.reply_to_message.caption || "") : null;
    if (route && route.kind === "agent") {
      try {
        await handleAgentSend(chatId, c, route.target, "", msg.voice.file_id);
      } catch (err) {
        await c.tgSend(chatId, `⚙️ #SYSTEM\n⚠️ Voice forward error: ${err.message || err}`);
      }
      return { handled: `voice:${route.target}` };
    }
    await c.tgSend(chatId, "⚙️ #SYSTEM\n🎤 To send a voice note, tap 👥 Agents → 🟣 Ask Pally or 🔵 Ask Hyv (or swipe-reply one of their messages) first!", {
      reply_markup: menuView("agents").reply_markup,
    });
    return { handled: "voice:unrouted" };
  }

  if (!msg.text) return { ignored: true, reason: "no_text" };
  const raw = msg.text.trim();

  // 1. Direct @mention routing
  const mention = parseMention(raw);
  if (mention) {
    try {
      await handleAgentSend(chatId, c, mention.target, mention.text);
    } catch (err) {
      await c.tgSend(chatId, `⚙️ #SYSTEM\n⚠️ Error: ${err.message || err}`);
    }
    return { handled: `mention:${mention.target}` };
  }

  // 2. Swipe-reply or ForceReply routing (agents, new task, or PR request-changes)
  if (!raw.startsWith("/") && msg.reply_to_message) {
    const route = detectReplyRoute(msg.reply_to_message.text || msg.reply_to_message.caption || "");
    if (route) {
      try {
        if (route.kind === "agent") await handleAgentSend(chatId, c, route.target, raw);
        else if (route.kind === "new_task") await handleNewTask(chatId, c, raw);
        else if (route.kind === "pr_changes") await handlePrRequestChangesSubmit(chatId, c, route.prNum, raw);
      } catch (err) {
        await c.tgSend(chatId, `⚙️ #SYSTEM\n⚠️ Error: ${err.message || err}`);
      }
      return { handled: `reply:${route.kind}` };
    }
  }

  // 3. Slash commands
  const [cmdRaw, ...rest] = raw.split(/\s+/);
  const cmd = cmdRaw.toLowerCase().split("@")[0];
  const arg = raw.slice(cmdRaw.length).trim();

  try {
    if (cmd === "/start" || cmd === "/menu" || cmd === "/help") {
      await c.tg("setMyCommands", { commands: BOT_COMMANDS }).catch(() => {});
      await showMenu(chatId, c, "home", null);
    } else if (cmd === "/status") await handleStatus(chatId, c, null);
    else if (cmd === "/digest") await handleDigest(chatId, c);
    else if (cmd === "/ci") await handleCiList(chatId, c);
    else if (cmd === "/reply") await handleCheckReply(chatId, c, rest[0]);
    else if (cmd === "/yt") await handleRepoBrowser(chatId, c, "yt-channels", "y", arg);
    else if (cmd === "/labs") await handleRepoBrowser(chatId, c, "labs", "l", arg);
    else if (cmd === "/inbox") await handleInboxDoc(chatId, c);
    else if (cmd === "/report" || cmd === "/reports") await handleReportsList(chatId, c);
    else if (cmd === "/file") {
      if (!arg) await c.tgSend(chatId, "⚙️ #SYSTEM\nUsage: /file CONSTRAINTS.md  or  /file yt-channels Arabic-with-Mohamed.md");
      else if (ALL_REPOS.includes(rest[0]) && rest.length >= 2) {
        await handleFileDownload(chatId, c, rest[0], rest[0] === MAIN_REPO ? "linux-desktop" : "main", rest.slice(1).join(" "));
      } else await handleFileDownload(chatId, c, MAIN_REPO, "linux-desktop", arg);
    } else if (cmd === "/apk") {
      const branch = rest[0] === "debug" || rest[0] === "release" ? "" : rest[0] || "";
      const variant = rest[0] === "debug" || rest[1] === "debug" ? "debug" : "release";
      await handleApk(chatId, c, branch, variant);
    } else if (cmd === "/prs") await handlePrs(chatId, c);
    else if (cmd === "/merge") {
      if (!/^\d+$/.test(arg)) await handlePrs(chatId, c);
      else await handleMergeAsk(chatId, c, arg);
    } else if (cmd === "/pause") await handlePauseResumeReset(chatId, c, "pause");
    else if (cmd === "/resume") await handlePauseResumeReset(chatId, c, "resume");
    else if (cmd === "/reset") await handlePauseResumeReset(chatId, c, "reset");
    else if (cmd === "/task") await handleNewTask(chatId, c, arg);
    else if (cmd === "/backup") await handleBackup(chatId, c);
    else await showMenu(chatId, c, "home", null);
  } catch (err) {
    await c.tgSend(chatId, `⚙️ #SYSTEM\n⚠️ Error: ${err.message || err}`);
  }
  return { handled: cmd };
}

export default {
  async fetch(request, env, ctx) {
    const url = new URL(request.url);
    if (request.method === "GET" && url.pathname === "/health") {
      return new Response(JSON.stringify({ ok: true, version: 3 }), {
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
