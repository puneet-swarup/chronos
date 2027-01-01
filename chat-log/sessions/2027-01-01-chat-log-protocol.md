# Session 2027-01-01 — chat log protocol

> meta · 2027-01-01 15:28 IST · session-start — repo at `f8a30d9`

## User · 2027-01-01 15:28 IST

we should design a new protocol whereby we record whole chat, from start to end, for both sides - your response and my prompts, totally in any format you feel right (json or txt file) within the repo. this would allow to move/take whole context as memory for any future reference to understand whole situation and why any decision was made and what information or prompt input we had. Lets do that at high priority and without any loss i.e. from day 0 till date and also for evry future conversation..

## Assistant · 2027-01-01 15:45 IST

Protocol in place and merged as `d4771c3`.

**Where it lives.** `chat-log/README.md` is the protocol; `chat-log/sessions/<YYYY-MM-DD>-<slug>.md` is one file per conversation; `AGENTS.md` at the repository root is what a future session reads before starting.

**Format.** Markdown, append-only: `## User · <time>` and `## Assistant · <time>` for each turn, one `` `tool` `` line per meaningful action, and `> meta · <time> · <event>` notes for decisions that are not obvious from the diff. Chosen over JSONL because the log is meant to be read by a person; `tools/chat_log_to_jsonl.py` converts a session for anything that wants to parse it.

**From day 0.** `chat-log/sessions/2026-11-24-chronos-build.md` reconstructs the whole conversation from the first message (the repo link and the GitHub Desktop screenshot) to today — 45 turns across 2026-11-24, 2026-11-25, 2026-11-26, 2026-12-14 and 2027-01-01. It is marked `reconstructed`: prompts and replies are reproduced from the conversation context, tool activity is summarised, and reply headings are shifted one level so they cannot be mistaken for turn headings.

**For every future conversation.** `AGENTS.md` says: open the newest file in `chat-log/sessions/` first, append each prompt and reply verbatim as the work happens, never edit a committed line, never write a secret. `tools/check_chat_log.py` runs in CI and fails on a malformed file.

**What is not recorded.** Internal reasoning, and raw tool output — only what was said to the user and what was done to the repository.

`tool` 15:31 · bash — created `chat-log/README.md`, `AGENTS.md`, `tools/check_chat_log.py`, `tools/chat_log_to_jsonl.py`
`tool` 15:36 · bash — CI step added: `python3 tools/check_chat_log.py`
`tool` 15:40 · bash — opened PR #30; CI green (validator + tests); merged as `d4771c3`
