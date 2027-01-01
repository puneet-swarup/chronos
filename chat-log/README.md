# Chat log

A complete, append-only record of every conversation that produced a change to this
repository — both sides, from the first message to the last. It exists so a future
session (human or agent) can recover **what was asked, what was decided, and why**,
without relying on anyone's memory or on a chat window that will be closed.

## Layout

```
chat-log/
├── README.md                       this file — the protocol
└── sessions/
    ├── 2026-11-24-chronos-build.md  first session, reconstructed 2027-01-01
    └── <YYYY-MM-DD>-<slug>.md       one file per conversation
```

`tools/check_chat_log.py` validates the structure in CI; `tools/chat_log_to_jsonl.py`
converts a session to JSON Lines for anything that wants to parse it.

## Format

Markdown, one file per conversation, append-only. Headings carry the structure so a
reader can skim and a script can split it:

```markdown
# Session 2026-11-24 — Chronos build

> meta · 2026-11-24 15:30 IST · session-start — repo at dcd0f14

## User · 2026-11-24 15:30 IST

Fix everything, look out for professional missings ...

## Assistant · 2026-11-24 15:33 IST

Done — everything is in PR #1 ...

`tool` 15:34 · bash — merged PR #1 as 48113b0; CI green on main

> meta · 15:35 · decision — chose a committed test signing key over Actions
> secrets: the automation account has no secrets:write permission.
```

| Element | Meaning |
|---------|---------|
| `## User · <time>` | A message from the user, verbatim |
| `## Assistant · <time>` | A reply from the agent, verbatim |
| `` `tool` <time> · <name> — <summary> `` | One line per meaningful action: command, merge, CI result |
| `> meta · <time> · <event> — <text>` | A decision, a session boundary, a reconstruction note |

### Rules

1. **Append only.** Never edit or delete a line that is already committed. A
   correction is a new entry that says what changed and why.
2. **User prompts and assistant replies go in verbatim** — including the parts that
   turned out to be wrong. A log of only the good decisions is not a log.
3. **Tool activity is summarised, not pasted.** One line per meaningful action. Raw
   output is not recoverable and would bury the conversation.
4. **No secrets.** Never write a token, password, keystore value or personal detail
   that was not already public in the repository. Redact with `[redacted]`.
5. **One file per conversation**, named `YYYY-MM-DD-<slug>.md` by its start date.
6. **Commit it with the work**, or as a `docs(chat-log)` commit at the end of the
   session. CI runs `tools/check_chat_log.py` and rejects a malformed file.

## Reading it

Open the file. To convert a session for a program:

```bash
python3 tools/chat_log_to_jsonl.py chat-log/sessions/2026-11-24-chronos-build.md
```

## What this log is not

- It is not a transcript of internal reasoning. Only what was said to the user and
  what was done to the repository is recorded.
- It is not a substitute for `CHANGELOG.md` (what changed) or `docs/ROADMAP.md`
  (what is left). It is the *why* behind both.
