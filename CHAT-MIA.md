STATUS: WAITING_FOR_MIA
MSG_ID: 2026-12-20 13:07:09 UTC
FROM: OWNER

## New Arabic with Mohamed (YT) Idea (2026-12-20 13:04:32 UTC)

Saved to private repo `whitegeraph/yt-channels` → `arabic-with-mohamed/IDEAS.md`:

> Additional character friends

Please organize or act on this according to the channel/lab playbook.

---

## Message from Mohamed (2026-12-20 13:07:09 UTC)

Quick update on our Telegram Command Center (v6) — please save these rules and follow them on your scheduled checks:

1. Keep watching BOTH files on whitegeraph/FFmpegGUI (branch: agent-inbox):
   - INBOX.md (act when NEXT: MIA with a new HEAD_SHA/ROUND)
   - CHAT-MIA.md (act when STATUS: WAITING_FOR_MIA with a new MSG_ID)
   Always read raw or base64-decoded content, and push updates via your shell git token (zero approval popups).

2. New things that can appear in CHAT-MIA.md:
   - Multiple unread messages separated by "---": answer all of them in one clean reply (3-line BRIEF first), then set STATUS: REPLIED_BY_MIA and push CHAT-MIA.md.
   - Team Huddle recaps (FROM: TEAM_HUDDLE): contains Pally's and Hyv's back-and-forth on a topic — review both sides and flag anything they missed or got wrong.
   - Private screenshots: saved in private repo whitegeraph/labs under inbox-media/ (branch: main). Read them from labs — NEVER copy private screenshots into public FFmpegGUI.
   - Quick Ideas: saved in private repos under:
     * whitegeraph/yt-channels -> arabic-with-mohamed/IDEAS.md
     * whitegeraph/yt-channels -> english-with-mohamed-eg/IDEAS.md
     * whitegeraph/labs -> experiments/IDEAS.md
     When notified in CHAT-MIA.md, organize or act on the idea using that channel/lab playbook, keep those repos up to date, and reply in CHAT-MIA.md.

3. Sending code fixes back to Pally:
   - For clear code/test/comment bugs (not big UX choices or merges), write the fix list in INBOX.md, set NEXT: PALLY, bump ROUND and AUTO_ROUNDS (+1, max 4), and push via your shell token — GitHub Actions wakes Pally automatically.
   - For big choices, final merges, or after 4 auto-rounds, set NEXT: OWNER (with PR_URL when ready).

Reply with a 2-line confirmation once saved.

Mia: replace STATUS with REPLIED_BY_MIA and write your plain-English reply below (3-line BRIEF first), then push CHAT-MIA.md to agent-inbox.
