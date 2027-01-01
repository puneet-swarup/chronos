# Working on Chronos

Notes for whoever picks this repository up next — a person or an automated session.

## Before you start

Read, in this order:

1. `docs/ROADMAP.md` — what is done and what is next.
2. `chat-log/README.md` — the conversation log protocol.
3. `docs/ARCHITECTURE.md` — how the pieces fit.

## The chat log is part of the work

Every conversation that changes this repository is recorded in
`chat-log/sessions/<YYYY-MM-DD>-<slug>.md`, **both sides**, append-only.

- At the start of a session, open the newest file in `chat-log/sessions/` to recover
  the decisions and the reasoning behind them.
- As the session goes on, append each user prompt and each assistant reply verbatim,
  plus one summary line per tool action. Never edit a line already committed.
- Record a `meta` entry for any decision that is not obvious from the diff — a
  rejected alternative, a constraint that forced the choice.
- Commit the log with the work, or as `docs(chat-log)` at the end.
- Never write a secret into it.

`tools/check_chat_log.py` runs in CI and fails on a malformed file.

## House rules that have already cost time

- `./gradlew test` must be green; CI runs it on every push.
- No feature is done until a test covers its decision logic. Pure logic lives in
  `chronos-core` and is tested there; Android layers stay thin.
- Never claim a capability the device cannot deliver. Report a degraded path instead
  of hiding it (see `docs/PERMISSIONS.md`).
- The Gradle wrapper is pinned; the signing key in `keystore/` is public and for test
  builds only (see `keystore/README.md`).
