// FFmpegGUI Telegram Command Center — Cloudflare Worker (ES Module)
// Zero external dependencies. Triple security lock:
// 1. Constant-time X-Telegram-Bot-Api-Secret-Token verification
// 2. Strict TG_OWNER_CHAT_ID check on both chat.id and from.id
// 3. Two-tap confirmation before merging any Pull Request

const DEFAULT_OWNER = "whitegeraph";
const MAIN_REPO = "FFmpegGUI";
const ALL_REPOS = ["FFmpegGUI", "labs", "yt-channels"];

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

export function mainMenuKeyboard() {
  return {
    inline_keyboard: [
      [
        { text: "📊 Status", callback_data: "act:status" },
        { text: "📄 Full Inbox", callback_data: "act:inbox" },
      ],
      [
        { text: "📑 Reports", callback_data: "act:reports" },
        { text: "📱 Get APK", callback_data: "act:apk" },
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
      [
        { text: "🔔 Wake Pally", callback_data: "w:PALLY" },
        { text: "🔔 Wake Hyv", callback_data: "w:HYV" },
      ],
    ],
  };
}

function makeClients(env, fetchImpl = fetch) {
  const owner = env.GH_OWNER || DEFAULT_OWNER;
  const ghHeaders = {
    Authorization: `Bearer ${env.GH_TOKEN}`,
    Accept: "application/vnd.github+json",
    "User-Agent": "FFmpegGUI-Telegram-Bot",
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

  async function getInbox() {
    const r = await gh(`/repos/${owner}/${MAIN_REPO}/contents/INBOX.md?ref=agent-inbox`);
    if (!r.ok || !r.json) throw new Error(`Could not read INBOX.md (HTTP ${r.status})`);
    const text = decodeBase64Utf8(r.json.content);
    return { sha: r.json.sha, text, parsed: parseInbox(text) };
  }

  async function putInbox(newText, sha, message) {
    const r = await gh(`/repos/${owner}/${MAIN_REPO}/contents/INBOX.md`, {
      method: "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        message,
        content: encodeBase64Utf8(newText),
        sha,
        branch: "agent-inbox",
      }),
    });
    if (!r.ok) throw new Error(`Failed updating INBOX.md (HTTP ${r.status}): ${r.json?.message || r.text}`);
    return r.json.commit.sha;
  }

  async function ghRaw(path) {
    const res = await fetchImpl(`https://api.github.com${path}`, {
      headers: { ...ghHeaders, Accept: "application/vnd.github.raw" },
    });
    if (!res.ok) throw new Error(`Could not fetch raw file (HTTP ${res.status})`);
    return new Uint8Array(await res.arrayBuffer());
  }

  return { owner, gh, ghRaw, tg, tgSend, tgSendDoc, getInbox, putInbox };
}

async function handleStatus(chatId, c) {
  const [inboxRes, prsRes, runsRes, bMain, bLabs, bYt] = await Promise.all([
    c.getInbox().catch((e) => ({ error: e.message })),
    c.gh(`/repos/${c.owner}/${MAIN_REPO}/pulls?state=open&per_page=5`),
    c.gh(`/repos/${c.owner}/${MAIN_REPO}/actions/runs?per_page=4`),
    c.gh(`/repos/${c.owner}/FFmpegGUI/actions/workflows/backup-gitlab.yml/runs?per_page=1`),
    c.gh(`/repos/${c.owner}/labs/actions/workflows/backup-gitlab.yml/runs?per_page=1`),
    c.gh(`/repos/${c.owner}/yt-channels/actions/workflows/backup-gitlab.yml/runs?per_page=1`),
  ]);

  const lines = ["📊 FFmpegGUI Command Center"];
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
      lines.push(`• ${r.name}: ${st} (${r.head_branch})`);
    }
  }

  const fmtB = (name, r) => {
    const run = r.ok && r.json?.workflow_runs?.[0];
    return `${name}:${run ? run.conclusion || run.status : "none"}`;
  };
  lines.push(`GitLab backups: ${fmtB("FFmpeg", bMain)} | ${fmtB("labs", bLabs)} | ${fmtB("yt", bYt)}`);

  buttons.push([
    { text: "📄 Full Inbox", callback_data: "act:inbox" },
    { text: "📱 Get APK", callback_data: "act:apk" },
    { text: "🔄 Refresh", callback_data: "act:status" },
  ]);
  buttons.push([
    { text: "⏸ Pause", callback_data: "act:pause" },
    { text: "▶ Resume", callback_data: "act:resume" },
    { text: "🏠 Menu", callback_data: "act:menu" },
  ]);

  await c.tgSend(chatId, lines.join("\n"), { reply_markup: { inline_keyboard: buttons } });
}

async function handleInboxDoc(chatId, c) {
  const { text, parsed } = await c.getInbox();
  const caption = `INBOX.md — Task: ${parsed.taskId} | Next: ${parsed.next}${parsed.paused ? " [PAUSED]" : ""} | Round ${parsed.round} (Auto ${parsed.autoRounds}/4)`;
  await c.tgSendDoc(chatId, "INBOX.md", new TextEncoder().encode(text), caption);
}

async function handleReportsList(chatId, c) {
  const [handoffs, contexts, ytDocs] = await Promise.all([
    c.gh(`/repos/${c.owner}/${MAIN_REPO}/contents/docs/handoff?ref=linux-desktop`),
    c.gh(`/repos/${c.owner}/${MAIN_REPO}/contents/docs/context?ref=agent-inbox`),
    c.gh(`/repos/${c.owner}/yt-channels/contents`),
  ]);

  const kb = [];
  const addItems = (prefix, label, res) => {
    if (!res.ok || !Array.isArray(res.json)) return;
    for (const item of res.json) {
      if (item.type !== "file" || !item.name.endsWith(".md")) continue;
      const cb = `${prefix}${item.name}`;
      if (new TextEncoder().encode(cb).length <= 64) {
        kb.push([{ text: `${label} ${item.name}`, callback_data: cb }]);
      }
    }
  };

  addItems("r:c:", "🧠", contexts);
  addItems("r:h:", "📋", handoffs);
  addItems("r:y:", "🎬", ytDocs);

  if (kb.length === 0) {
    await c.tgSend(chatId, "No markdown reports found yet. Use /file <path> to fetch any repo file.");
    return;
  }
  kb.push([{ text: "🏠 Menu", callback_data: "act:menu" }]);
  await c.tgSend(chatId, "Tap any report to download it here (or use /file <path> or /file <repo> <path>):", {
    reply_markup: { inline_keyboard: kb.slice(0, 15) },
  });
}

async function handleFileDownload(chatId, c, repo, branch, path) {
  const cleanPath = path.replace(/^\/+/, "");
  const refQuery = branch ? `?ref=${encodeURIComponent(branch)}` : "";
  const r = await c.gh(`/repos/${c.owner}/${repo}/contents/${encodeURI(cleanPath)}${refQuery}`);
  if (!r.ok || !r.json) {
    await c.tgSend(chatId, `File not found: ${repo}/${cleanPath} (HTTP ${r.status}).`);
    return;
  }
  if (Array.isArray(r.json)) {
    const names = r.json.map((i) => (i.type === "dir" ? `${i.name}/` : i.name)).slice(0, 25);
    await c.tgSend(chatId, `Folder ${repo}/${cleanPath}:\n${names.join("\n")}`);
    return;
  }
  if (r.json.size > 10 * 1024 * 1024) {
    await c.tgSend(chatId, `File is too large (${(r.json.size / 1048576).toFixed(1)} MB) for direct Worker fetch. Open on GitHub:\n${r.json.html_url}`);
    return;
  }
  let bytes;
  if (r.json.content) {
    bytes = decodeBase64ToBytes(r.json.content);
  } else {
    bytes = await c.ghRaw(`/repos/${c.owner}/${repo}/contents/${encodeURI(cleanPath)}${refQuery}`);
  }
  const filename = cleanPath.split("/").pop() || "file.txt";
  await c.tgSendDoc(chatId, filename, bytes, `${repo}/${cleanPath}`);
}

async function handlePrs(chatId, c) {
  const r = await c.gh(`/repos/${c.owner}/${MAIN_REPO}/pulls?state=open&per_page=10`);
  if (!r.ok || !Array.isArray(r.json)) {
    await c.tgSend(chatId, `Could not load PRs (HTTP ${r.status}).`);
    return;
  }
  if (r.json.length === 0) {
    await c.tgSend(chatId, "No open Pull Requests on FFmpegGUI right now.", {
      reply_markup: { inline_keyboard: [[{ text: "🏠 Menu", callback_data: "act:menu" }]] },
    });
    return;
  }
  const lines = ["🔀 Open Pull Requests:"];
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
    await c.tgSend(chatId, `PR #${prNum} not found (HTTP ${r.status}).`);
    return;
  }
  const pr = r.json;
  if (pr.state !== "open") {
    await c.tgSend(chatId, `PR #${prNum} is already ${pr.state}.`);
    return;
  }
  const msg =
    `⚠️ Confirm merge?\n` +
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
    await c.tgSend(chatId, `PR #${prNum} not found (HTTP ${prRes.status}).`);
    return;
  }
  const pr = prRes.json;
  const mRes = await c.gh(`/repos/${c.owner}/${MAIN_REPO}/pulls/${prNum}/merge`, {
    method: "PUT",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ merge_method: "merge" }),
  });
  if (!mRes.ok) {
    await c.tgSend(chatId, `❌ Merge failed for PR #${prNum} (HTTP ${mRes.status}): ${mRes.json?.message || mRes.text}`);
    return;
  }
  let extra = "";
  try {
    const inbox = await c.getInbox();
    if (inbox.parsed.branch === pr.head.ref) {
      const updated = updateInboxHeaders(inbox.text, {
        NEXT: "NONE",
        AUTO_ROUNDS: "0",
        PAUSED: "false",
      });
      await c.putInbox(updated, inbox.sha, `Mark ${inbox.parsed.taskId} merged via Telegram PR #${prNum}`);
      extra = "\nINBOX.md flipped to NEXT: NONE.";
    }
  } catch {
    // Non-fatal
  }
  await c.tgSend(chatId, `✅ Merged PR #${prNum} (${pr.title}) into ${pr.base.ref}!${extra}`);
}

async function handlePauseResumeReset(chatId, c, mode) {
  const inbox = await c.getInbox();
  if (mode === "pause") {
    const nextText = updateInboxHeaders(inbox.text, { PAUSED: "true" });
    await c.putInbox(nextText, inbox.sha, "Pause agent-inbox auto-loop from Telegram");
    await c.tgSend(chatId, `⏸ Auto-loop PAUSED (was NEXT: ${inbox.parsed.next}). No agent will auto-wake until you tap Resume.`);
  } else if (mode === "resume") {
    const nextText = updateInboxHeaders(inbox.text, { PAUSED: "false" });
    await c.putInbox(nextText, inbox.sha, "Resume agent-inbox auto-loop from Telegram");
    await c.tgSend(chatId, `▶ Auto-loop RESUMED (NEXT: ${inbox.parsed.next}). If Pally/Hyv is up, GitHub Actions will wake them in seconds.`);
  } else if (mode === "reset") {
    const nextText = updateInboxHeaders(inbox.text, { AUTO_ROUNDS: "0", PAUSED: "false" });
    await c.putInbox(nextText, inbox.sha, "Reset AUTO_ROUNDS to 0 from Telegram");
    await c.tgSend(chatId, `🔄 Reset AUTO_ROUNDS to 0/4 and unpaused (NEXT: ${inbox.parsed.next}).`);
  }
}

async function handleWake(chatId, c, target) {
  const actor = String(target || "").toUpperCase();
  if (actor !== "PALLY" && actor !== "HYV") {
    await c.tgSend(chatId, "Usage: /wake pally  or  /wake hyv");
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
    await c.tgSend(chatId, `❌ Could not dispatch wake for ${actor} (HTTP ${r.status}): ${r.json?.message || r.text}`);
    return;
  }
  await c.tgSend(chatId, `🔔 Dispatched instant Telegram wake to ${actor} via GitHub Actions.`);
}

async function handleNewTask(chatId, c, description) {
  const desc = String(description || "").trim();
  if (!desc) {
    await c.tgSend(chatId, "Usage: /task <plain English description of what you want built>");
    return;
  }
  const [inbox, headRes] = await Promise.all([
    c.getInbox(),
    c.gh(`/repos/${c.owner}/${MAIN_REPO}/git/ref/heads/linux-desktop`),
  ]);
  const baseSha = headRes.ok && headRes.json?.object?.sha ? headRes.json.object.sha : "linux-desktop";
  const now = new Date();
  const slug = `task-${now.toISOString().slice(0, 16).replace(/[-:T]/g, "")}`;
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
  await c.tgSend(
    chatId,
    `🚀 Started ${slug}!\nINBOX.md set to NEXT: PALLY (Round 1, Auto 0/4) — GitHub Actions is waking @PallyAI_bot now.`
  );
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
  await c.tgSend(chatId, `💾 Triggered GitLab backups:\n${results.join("\n")}`);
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
    body: JSON.stringify({
      ref: "agent-inbox",
      inputs: { branch, variant },
    }),
  });
  if (!r.ok) {
    await c.tgSend(
      chatId,
      `❌ Could not start APK delivery (HTTP ${r.status}): ${r.json?.message || r.text}\n(Make sure the bot-control PR is merged into linux-desktop first!)`
    );
    return;
  }
  await c.tgSend(
    chatId,
    `⏳ Fetching latest ${variant} APK${branch ? ` (preferring ${branch})` : ""} — GitHub Actions will drop the file right here in ~20 seconds.`
  );
}

export async function processUpdate(update, env, fetchImpl = fetch) {
  const c = makeClients(env, fetchImpl);
  const ownerId = String(env.TG_OWNER_CHAT_ID || "").trim();

  if (update.callback_query) {
    const cq = update.callback_query;
    const chatId = cq.message?.chat?.id;
    const fromId = cq.from?.id;
    if (!ownerId || String(chatId) !== ownerId || String(fromId) !== ownerId) {
      return { ignored: true, reason: "unauthorized" };
    }
    await c.tg("answerCallbackQuery", { callback_query_id: cq.id }).catch(() => {});
    const data = String(cq.data || "");
    try {
      if (data === "act:menu") {
        await c.tgSend(chatId, "🎛 FFmpegGUI Command Center:", { reply_markup: mainMenuKeyboard() });
      } else if (data === "act:status") {
        await handleStatus(chatId, c);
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
      } else if (data.startsWith("w:")) {
        await handleWake(chatId, c, data.slice(2));
      } else if (data.startsWith("m:ask:")) {
        await handleMergeAsk(chatId, c, data.slice(6));
      } else if (data.startsWith("m:go:")) {
        await handleMergeConfirm(chatId, c, data.slice(5));
      } else if (data.startsWith("m:no:")) {
        await c.tgSend(chatId, `Cancelled merge of PR #${data.slice(5)}.`);
      } else if (data.startsWith("r:c:")) {
        await handleFileDownload(chatId, c, MAIN_REPO, "agent-inbox", `docs/context/${data.slice(4)}`);
      } else if (data.startsWith("r:h:")) {
        await handleFileDownload(chatId, c, MAIN_REPO, "linux-desktop", `docs/handoff/${data.slice(4)}`);
      } else if (data.startsWith("r:y:")) {
        await handleFileDownload(chatId, c, "yt-channels", "main", data.slice(4));
      } else if (data.startsWith("r:l:")) {
        await handleFileDownload(chatId, c, "labs", "main", data.slice(4));
      } else {
        await c.tgSend(chatId, `Unknown action: ${data}`);
      }
    } catch (err) {
      await c.tgSend(chatId, `⚠️ Error: ${err.message || err}`);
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
  const [cmdRaw, ...rest] = raw.split(/\s+/);
  const cmd = cmdRaw.toLowerCase().split("@")[0];
  const arg = raw.slice(cmdRaw.length).trim();

  try {
    if (cmd === "/start" || cmd === "/menu" || cmd === "/help") {
      await c.tgSend(
        chatId,
        "🎛 FFmpegGUI Command Center\nTap any button below, or type:\n• /task <what you want built>\n• /file <path>  (or /file yt-channels <path>)\n• /apk [branch]  • /merge <pr#>",
        { reply_markup: mainMenuKeyboard() }
      );
    } else if (cmd === "/status") {
      await handleStatus(chatId, c);
    } else if (cmd === "/inbox") {
      await handleInboxDoc(chatId, c);
    } else if (cmd === "/report" || cmd === "/reports") {
      await handleReportsList(chatId, c);
    } else if (cmd === "/file") {
      if (!arg) {
        await c.tgSend(chatId, "Usage: /file CONSTRAINTS.md  or  /file yt-channels Arabic-with-Mohamed.md");
      } else if (ALL_REPOS.includes(rest[0]) && rest.length >= 2) {
        const repo = rest[0];
        const filePath = rest.slice(1).join(" ");
        const branch = repo === MAIN_REPO ? "linux-desktop" : "main";
        await handleFileDownload(chatId, c, repo, branch, filePath);
      } else {
        await handleFileDownload(chatId, c, MAIN_REPO, "linux-desktop", arg);
      }
    } else if (cmd === "/apk") {
      const variant = rest[1] === "debug" ? "debug" : "release";
      const branch = rest[0] === "debug" || rest[0] === "release" ? "" : rest[0] || "";
      const v = rest[0] === "debug" ? "debug" : variant;
      await handleApk(chatId, c, branch, v);
    } else if (cmd === "/prs") {
      await handlePrs(chatId, c);
    } else if (cmd === "/merge") {
      if (!/^\d+$/.test(arg)) {
        await handlePrs(chatId, c);
      } else {
        await handleMergeAsk(chatId, c, arg);
      }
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
      await c.tgSend(chatId, "Tap a button below or use /menu:", { reply_markup: mainMenuKeyboard() });
    }
  } catch (err) {
    await c.tgSend(chatId, `⚠️ Error: ${err.message || err}`);
  }
  return { handled: cmd };
}

export default {
  async fetch(request, env, ctx) {
    const url = new URL(request.url);
    if (request.method === "GET" && url.pathname === "/health") {
      return new Response(JSON.stringify({ ok: true }), {
        status: 200,
        headers: { "Content-Type": "application/json" },
      });
    }
    if (request.method !== "POST") {
      return new Response("Method Not Allowed", { status: 405 });
    }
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
    if (ctx && typeof ctx.waitUntil === "function") {
      ctx.waitUntil(work);
    } else {
      await work;
    }
    return new Response("OK", { status: 200 });
  },
};
