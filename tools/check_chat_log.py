#!/usr/bin/env python3
"""Validate chat-log/sessions/*.md against the protocol in chat-log/README.md.

Run in CI. Exits non-zero on the first problem so a malformed log cannot be merged.
"""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
SESSIONS = ROOT / "chat-log" / "sessions"

TURN_HEADING = re.compile(r"^## (User|Assistant) · \S")
ALLOWED_H2 = ("## User ·", "## Assistant ·")
SECRET_PATTERNS = [
    re.compile(r"github_pat_[A-Za-z0-9_]{10,}"),
    re.compile(r"ghp_[A-Za-z0-9]{20,}"),
    re.compile(r"gho_[A-Za-z0-9]{20,}"),
]


def main() -> int:
    if not SESSIONS.is_dir():
        print("chat-log/sessions is missing")
        return 1

    files = sorted(SESSIONS.glob("*.md"))
    if not files:
        print("no session files found")
        return 1

    problems = []
    for path in files:
        raw = path.read_text(encoding="utf-8")
        if not raw.endswith("\n"):
            problems.append(f"{path.name}: file does not end with a newline")
        lines = raw.splitlines()
        if not lines or not lines[0].startswith("# Session "):
            problems.append(f"{path.name}: first line must be '# Session <date> — <name>'")
        if not any(TURN_HEADING.match(line) for line in lines):
            problems.append(f"{path.name}: no '## User · <time>' / '## Assistant · <time>' turns")
        for number, line in enumerate(lines, start=1):
            where = f"{path.name}:{number}"
            if line.startswith("## ") and not line.startswith(ALLOWED_H2):
                problems.append(f"{where}: unexpected level-2 heading {line[:40]!r}")
            for pattern in SECRET_PATTERNS:
                if pattern.search(line):
                    problems.append(f"{where}: looks like a token — redact it")

    if problems:
        print("\n".join(problems))
        print(f"{len(problems)} problem(s) in the chat log")
        return 1

    turns = sum(
        sum(1 for line in p.read_text(encoding="utf-8").splitlines() if TURN_HEADING.match(line))
        for p in files
    )
    print(f"chat log OK: {len(files)} session file(s), {turns} turns")
    return 0


if __name__ == "__main__":
    sys.exit(main())
